package com.qcloudtts.engine

import android.util.Log
import com.tencent.cloud.stream.tts.FlowingSpeechSynthesizer
import com.tencent.cloud.stream.tts.FlowingSpeechSynthesizerListener
import com.tencent.cloud.stream.tts.SpeechSynthesizerResponse
import com.tencent.cloud.stream.tts.core.ws.Credential
import com.tencent.cloud.stream.tts.core.ws.SpeechClient
import java.nio.ByteBuffer
import java.util.UUID
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors

/**
 * 一次腾讯云流式语音合成会话的封装。
 *
 * 将 SDK 的 WebSocket 事件回调适配为「轮询取 PCM 数据块」的流式接口，
 * 供 TTS 引擎服务（[TtsService]）与设置页试听共用：
 *
 * ```
 * session.start(text)
 * while (!session.isFinished) {
 *     val chunk = session.pollChunk(100) ?: continue
 *     // ... 消费 PCM 块（喂给 SynthesisCallback / AudioTrack）
 * }
 * session.error?.let { /* 失败处理 */ }
 * session.close()
 * ```
 *
 * 注意：[FlowingSpeechSynthesizer] 不可复用，每次合成需新建 [TencentTtsSession]。
 */
class TencentTtsSession(
    private val config: TtsConfig,
    /** 语速参数，腾讯云范围 [-2, 6]，0 为正常 */
    private val speed: Float = 0f,
    /** 音量参数，腾讯云范围 [-10, 10]，0 为正常 */
    private val volume: Float = 0f,
) {
    private val audioQueue = LinkedBlockingQueue<ByteArray>()
    private val finishedLatch = CountDownLatch(1)
    private val errorRef = AtomicReference<String?>(null)

    @Volatile
    private var synthesizer: FlowingSpeechSynthesizer? = null

    @Volatile
    private var cancelled = false

    /** 发起合成：建立 WebSocket 连接、发送文本。阻塞直至文本发送完成（音频随后流式到达）。 */
    fun start(text: String) {
        val credential = Credential(config.appId, config.secretId, config.secretKey, "")
        val request = com.tencent.cloud.stream.tts.FlowingSpeechSynthesizerRequest().apply {
            codec = CODEC_PCM
            sampleRate = config.sampleRate
            voiceType = config.voiceType
            speed = this@TencentTtsSession.speed
            volume = this@TencentTtsSession.volume
            sessionId = UUID.randomUUID().toString()
        }
        val listener = object : FlowingSpeechSynthesizerListener() {
            override fun onSynthesisStart(response: SpeechSynthesizerResponse?) {
                Log.d(TAG, "onSynthesisStart: ${response?.requestId}")
            }

            override fun onAudioResult(buffer: ByteBuffer?) {
                if (buffer == null) return
                val bytes = ByteArray(buffer.remaining())
                buffer.get(bytes)
                audioQueue.offer(bytes)
            }

            override fun onTextResult(response: SpeechSynthesizerResponse?) {
                val code = response?.code ?: 0
                if (code != 0) {
                    errorRef.compareAndSet(null, "code=$code ${response?.message.orEmpty()}")
                    finishedLatch.countDown()
                }
            }

            override fun onSynthesisEnd(response: SpeechSynthesizerResponse?) {
                Log.d(TAG, "onSynthesisEnd")
                finishedLatch.countDown()
            }

            override fun onSynthesisCancel() {
                Log.d(TAG, "onSynthesisCancel")
                finishedLatch.countDown()
            }

            override fun onSynthesisFail(response: SpeechSynthesizerResponse?) {
                Log.e(TAG, "onSynthesisFail: ${response?.code} ${response?.message}")
                errorRef.compareAndSet(null, response?.message ?: "合成失败（code=${response?.code}）")
                finishedLatch.countDown()
            }
        }
        val synth = FlowingSpeechSynthesizer(sharedClient, credential, request, listener)
        synthesizer = synth
        // start() 内部阻塞等待 WebSocket 握手完成（最长 60s）
        synth.start()
        sendTextWithRetry(synth, text)
        // 结束通知放到独立线程发送：stop() 可能等待服务端合成确认，
        // 不能阻塞调用方线程实时消费音频流。
        stopExecutor.execute {
            try {
                synth.stop(20_000)
            } catch (e: Exception) {
                Log.w(TAG, "synth.stop interrupted: $e")
            }
        }
    }

    /**
     * 发送文本，移动网络下握手刚完成时可能瞬时「can't send」（连接被
     * 网络设备掐断或尚未稳定），对这类发送失败做有限重试；
     * 「can't send」意味着数据未出网卡，重试不会造成重复合成。
     */
    private fun sendTextWithRetry(synth: FlowingSpeechSynthesizer, text: String) {
        var attempt = 0
        while (true) {
            try {
                synth.process(text)
                return
            } catch (e: Exception) {
                val sendFailure = e.message?.contains("send", ignoreCase = true) == true
                if (!sendFailure || isFinished || attempt >= SEND_RETRY_TIMES) throw e
                attempt++
                Log.w(TAG, "发送文本失败，重试 $attempt/$SEND_RETRY_TIMES: $e")
                Thread.sleep(300L * attempt)
            }
        }
    }

    /** 阻塞获取下一块 PCM 数据；超时无数据返回 null。 */
    fun pollChunk(timeoutMs: Long): ByteArray? = audioQueue.poll(timeoutMs, TimeUnit.MILLISECONDS)

    /** 合成是否已结束（成功、失败或取消）。 */
    val isFinished: Boolean get() = cancelled || finishedLatch.count == 0L

    /** 合成失败信息；null 表示成功或尚未失败。 */
    val error: String? get() = errorRef.get()

    /** 等待合成结束，返回是否正常结束（非取消）。 */
    fun awaitFinish(timeoutMs: Long): Boolean {
        finishedLatch.await(timeoutMs, TimeUnit.MILLISECONDS)
        return !cancelled
    }

    /** 取消合成并释放连接。 */
    fun cancel() {
        cancelled = true
        finishedLatch.countDown()
        try {
            synthesizer?.cancel()
        } catch (e: Exception) {
            Log.w(TAG, "synth.cancel failed: $e")
        }
    }

    companion object {
        private const val TAG = "TencentTtsSession"
        private const val CODEC_PCM = "pcm"
        private const val SEND_RETRY_TIMES = 3

        /** 网络连接代理，全局唯一即可（官方文档要求） */
        val sharedClient: SpeechClient by lazy { SpeechClient() }

        /** 单独线程负责发送「结束合成」通知，避免阻塞调用方消费音频流 */
        private val stopExecutor = Executors.newSingleThreadExecutor { r ->
            Thread(r, "qcloud-tts-stop").apply { isDaemon = true }
        }

        /** Android 系统语速（100 为 1.0 倍，范围约 50~200）映射到腾讯云语速 [-2, 6]。 */
        fun mapSpeechRate(rate: Int): Float {
            val factor = rate / 100f
            val speed = when {
                factor <= 1f -> (factor - 1f) * 4f // 0.5x -> -2, 1.0x -> 0
                factor <= 1.2f -> (factor - 1f) / 0.2f // 1.0x -> 0, 1.2x -> 1
                factor <= 1.5f -> 1f + (factor - 1.2f) / 0.3f // 1.2x -> 1, 1.5x -> 2
                else -> 2f + (factor - 1.5f) / 1.0f * 4f // 1.5x -> 2, 2.5x -> 6
            }
            return speed.coerceIn(-2f, 6f)
        }
    }
}
