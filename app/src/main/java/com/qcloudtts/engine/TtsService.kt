package com.qcloudtts.engine

import android.media.AudioFormat
import android.speech.tts.TextToSpeech
import android.speech.tts.SynthesisCallback
import android.speech.tts.SynthesisRequest
import android.speech.tts.TextToSpeechService
import android.speech.tts.Voice
import android.util.Log

/**
 * 系统级 TTS 引擎服务：继承 [TextToSpeechService]，把系统的合成请求转发给
 * 腾讯云流式语音合成（WebSocket），并将返回的 PCM 音频流实时写回
 * [SynthesisCallback]。
 *
 * Manifest 中以 `android.intent.action.TTS_SERVICE` + `BIND_TTS_SERVICE` 权限注册，
 * 系统设置 → 文字转语音（TTS）中即可选用本引擎。
 */
class TtsService : TextToSpeechService() {

    @Volatile
    private var currentSession: TencentTtsSession? = null

    @Volatile
    private var stopped = false

    // ------------------------------------------------------------------
    // 语言支持：中文为主，兼容英文混读
    // ------------------------------------------------------------------

    override fun onIsLanguageAvailable(language: String?, country: String?, variant: String?): Int {
        val lang = language?.lowercase() ?: return TextToSpeech.LANG_NOT_SUPPORTED
        // 注意：framework 传入 ISO639-2/3 代码（如 eng、zho），需同时兼容 ISO1/ISO3
        return when (lang) {
            "zh", "zho", "cmn", "chi" -> TextToSpeech.LANG_COUNTRY_AVAILABLE
            "en", "eng" -> TextToSpeech.LANG_COUNTRY_AVAILABLE
            else -> TextToSpeech.LANG_NOT_SUPPORTED
        }
    }

    override fun onLoadLanguage(language: String?, country: String?, variant: String?): Int =
        onIsLanguageAvailable(language, country, variant)

    override fun onGetLanguage(): Array<String> = arrayOf("zh-CN", "CN", "")

    // ------------------------------------------------------------------
    // 音色支持：让系统设置页能显示语言、启用试听
    // ------------------------------------------------------------------

    override fun onGetVoices(): List<Voice> = listOf(EngineVoices.defaultVoice())

    override fun onGetDefaultVoiceNameFor(language: String?, country: String?, variant: String?): String =
        EngineVoices.VOICE_NAME

    override fun onLoadVoice(voiceName: String?): Int =
        if (voiceName == EngineVoices.VOICE_NAME) TextToSpeech.SUCCESS else TextToSpeech.ERROR

    override fun onIsValidVoiceName(voiceName: String?): Int =
        if (voiceName == EngineVoices.VOICE_NAME) TextToSpeech.SUCCESS else TextToSpeech.ERROR

    // ------------------------------------------------------------------
    // 核心合成入口
    // ------------------------------------------------------------------

    override fun onSynthesizeText(request: SynthesisRequest, callback: SynthesisCallback) {
        val config = TtsConfigStore.load(this)
        if (!config.isConfigured) {
            Log.w(TAG, "密钥未配置，拒绝合成。请先打开应用完成配置。")
            callback.error()
            return
        }
        val text = request.charSequenceText?.toString()?.trim().orEmpty()
        if (text.isEmpty()) {
            callback.done()
            return
        }

        stopped = false
        val session = TencentTtsSession(
            config = config,
            speed = TencentTtsSession.mapSpeechRate(request.speechRate),
        )
        currentSession = session
        try {
            synthesizeStreaming(request, callback, session, text)
        } catch (e: Exception) {
            Log.e(TAG, "合成异常: ${e.message}", e)
            session.cancel()
            if (!stopped) callback.error()
        } finally {
            currentSession = null
        }
    }

    /** 流式合成：边从腾讯云接收 PCM，边通过 [SynthesisCallback] 回传给系统播放。 */
    private fun synthesizeStreaming(
        request: SynthesisRequest,
        callback: SynthesisCallback,
        session: TencentTtsSession,
        text: String,
    ) {
        Log.i(TAG, "onSynthesizeText: rate=${request.speechRate} pitch=${request.pitch} len=${text.length}")
        if (callback.start(requestSampleRate, AudioFormat.ENCODING_PCM_16BIT, CHANNEL_MONO) == TextToSpeech.ERROR) {
            return
        }

        session.start(text)

        var lastDataAt = System.currentTimeMillis()
        while (!stopped) {
            val chunk = session.pollChunk(POLL_INTERVAL_MS) ?: run {
                // 长时间无数据且未结束，视为网络/服务异常
                if (System.currentTimeMillis() - lastDataAt > IDLE_TIMEOUT_MS && !session.isFinished) {
                    throw IllegalStateException("等待云端音频超时（${IDLE_TIMEOUT_MS / 1000}s）")
                }
                null
            }
            if (chunk != null) {
                lastDataAt = System.currentTimeMillis()
                if (!feedPcm(callback, chunk)) {
                    // 调用方已断开，终止本次合成
                    session.cancel()
                    return
                }
                continue
            }
            if (session.isFinished) {
                // 结束信号到达后排空残余数据
                while (!stopped) {
                    val rest = session.pollChunk(0) ?: break
                    if (!feedPcm(callback, rest)) {
                        session.cancel()
                        return
                    }
                }
                break
            }
        }

        if (stopped) {
            // 框架已自行处理回调停止逻辑，引擎侧只需取消云端任务并返回
            session.cancel()
            return
        }
        session.error?.let { errorMsg ->
            Log.e(TAG, "云端合成失败: $errorMsg")
            callback.error()
            return
        }
        callback.done()
    }

    /**
     * 把一块 PCM 按 [SynthesisCallback.getMaxBufferSize] 上限分片回传。
     * 大模型音色的单帧可达 9600+ 字节，超出框架限制会抛
     * IllegalArgumentException（"buffer is too large"），必须切片。
     * 返回 false 表示调用方已断开。
     */
    private fun feedPcm(callback: SynthesisCallback, data: ByteArray): Boolean {
        var offset = 0
        var remaining = data.size
        val maxChunk = callback.maxBufferSize.coerceAtLeast(1)
        while (remaining > 0) {
            val n = minOf(remaining, maxChunk)
            if (callback.audioAvailable(data, offset, n) == TextToSpeech.ERROR) return false
            offset += n
            remaining -= n
        }
        return true
    }

    // ------------------------------------------------------------------
    // 取消
    // ------------------------------------------------------------------

    override fun onStop() {
        Log.i(TAG, "onStop")
        stopped = true
        currentSession?.cancel()
    }

    private val requestSampleRate: Int
        get() = TtsConfigStore.load(this).sampleRate

    companion object {
        private const val TAG = "TtsService"
        private const val CHANNEL_MONO = 1
        private const val POLL_INTERVAL_MS = 100L
        private const val IDLE_TIMEOUT_MS = 15_000L
    }
}
