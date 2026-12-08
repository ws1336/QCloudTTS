package com.qcloudtts.engine

import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    ConfigScreen()
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // 试听测试：直接调用与引擎服务相同的合成链路，经 AudioTrack 播放
    // ------------------------------------------------------------------

    internal fun startAudition(config: TtsConfig, text: String, onState: (String) -> Unit) {
        onState("正在连接腾讯云…")
        Thread {
            val session = TencentTtsSession(config)
            val minBuf = AudioTrack.getMinBufferSize(
                config.sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT
            )
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(config.sampleRate)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(maxOf(minBuf, 16 * 1024))
                .build()
            auditionSession = session
            auditionTrack = track
            try {
                track.play()
                session.start(text)
                while (!session.isFinished) {
                    val chunk = session.pollChunk(100) ?: continue
                    track.write(chunk, 0, chunk.size, AudioTrack.WRITE_BLOCKING)
                }
                session.awaitFinish(20_000)
                val err = session.error
                onState(
                    if (err == null) {
                        "✅ 试听成功，链路可用。请在系统 TTS 设置中选择「${getString(R.string.tts_service_label)}」"
                    } else {
                        "❌ 合成失败：$err（请检查密钥 / 网络 / 音色 ID）"
                    }
                )
            } catch (e: Exception) {
                val msg = e.message.orEmpty()
                onState(
                    when {
                        msg.contains("send", true) ->
                            "❌ 到腾讯云的连接不稳定，发送失败。请检查手机网络：" +
                                "VPN/代理/公司 WiFi 可能拦截 wss 长连接，建议切换流量后重试"
                        else -> "❌ 试听异常：${e.message}"
                    }
                )
            } finally {
                try { track.stop() } catch (_: Exception) {}
                try { track.release() } catch (_: Exception) {}
                session.cancel()
                auditionSession = null
                auditionTrack = null
            }
        }.start()
    }

    internal fun stopAudition() {
        auditionTrack?.pause()
        auditionSession?.cancel()
    }

    private var auditionSession: TencentTtsSession? = null
    private var auditionTrack: AudioTrack? = null

    // ------------------------------------------------------------------
    // 系统链路测试：以第三方应用的标准方式（指定引擎的 TextToSpeech 客户端）
    // 发起 speak()，验证系统 TTS 框架 → 本引擎 onSynthesizeText 的完整链路
    // ------------------------------------------------------------------

    internal fun startSystemPipelineTest(onState: (String) -> Unit) {
        systemTts?.shutdown()
        onState("正在绑定系统 TTS 引擎…")
        systemTts = TextToSpeech(this, { status ->
            Log.d(TAG, "init status=$status")
            if (status == TextToSpeech.SUCCESS) {
                onState("系统引擎绑定成功，提交合成请求…")
                systemTts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        Log.d(TAG, "utterance onStart: $utteranceId")
                        onState("系统合成开始（onSynthesizeText 已被调用）…")
                    }

                    override fun onDone(utteranceId: String?) {
                        Log.d(TAG, "utterance onDone: $utteranceId")
                        onState("✅ 系统链路测试完成：框架 → 引擎 → 腾讯云 → PCM 回传 全链路可用")
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        Log.d(TAG, "utterance onError(legacy): $utteranceId")
                        onErrorState(onState)
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        Log.d(TAG, "utterance onError: $utteranceId code=$errorCode")
                        onErrorState(onState, errorCode)
                    }
                })
                val result = systemTts?.speak("系统语音合成链路测试。", TextToSpeech.QUEUE_FLUSH, null, "system-pipeline-test")
                Log.d(TAG, "speak result=$result")
                if (result != TextToSpeech.SUCCESS) {
                    onState("❌ speak() 提交失败 result=$result")
                }
            } else {
                onState("❌ 系统引擎初始化失败 status=$status（请先在系统设置中切换引擎）")
            }
        }, packageName)
    }

    private fun onErrorState(onState: (String) -> Unit, errorCode: Int = -1) {
        onState("❌ 引擎返回错误 code=$errorCode（大概率是密钥未配置或云端鉴权失败，请检查上方配置）")
    }

    private var systemTts: TextToSpeech? = null

    companion object {
        private const val TAG = "SystemPipelineTest"
    }
}

private val SAMPLE_RATES = listOf(8000, 16000, 24000)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConfigScreen() {
    val context = LocalContext.current
    var appId by remember { mutableStateOf("") }
    var secretId by remember { mutableStateOf("") }
    var secretKey by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    var voiceType by remember { mutableStateOf(TtsConfig.DEFAULT_VOICE_TYPE) }
    var sampleRate by remember { mutableStateOf(TtsConfig.DEFAULT_SAMPLE_RATE) }
    var status by remember { mutableStateOf("") }
    var auditioning by remember { mutableStateOf(false) }

    // 音色选择弹窗状态
    var showVoiceSheet by remember { mutableStateOf(false) }
    var voiceQuery by remember { mutableStateOf("") }
    var customVoiceInput by remember { mutableStateOf("") }
    val sheetState = rememberModalBottomSheetState()

    // 进入页面时载入已保存配置
    remember {
        val saved = TtsConfigStore.load(context)
        appId = saved.appId
        secretId = saved.secretId
        secretKey = saved.secretKey
        voiceType = saved.voiceType
        sampleRate = saved.sampleRate
        status = if (saved.isConfigured) "已配置密钥 ✅" else "尚未配置密钥，请填写下方账号信息"
        true
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("腾讯云 TTS 引擎设置", style = MaterialTheme.typography.titleLarge)
        Text(
            status,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
        )

        SectionTitle("① 账号密钥（控制台 API 密钥管理）")
        OutlinedTextField(
            value = appId,
            onValueChange = { appId = it },
            label = { Text("腾讯云 APPID") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = secretId,
            onValueChange = { secretId = it },
            label = { Text("SecretId") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = secretKey,
            onValueChange = { secretKey = it },
            label = { Text("SecretKey") },
            singleLine = true,
            visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                TextButton(onClick = { showKey = !showKey }) {
                    Text(if (showKey) "隐藏" else "显示")
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )

        SectionTitle("② 合成参数")
        OutlinedButton(
            modifier = Modifier.fillMaxWidth(),
            onClick = { showVoiceSheet = true },
        ) {
            Text(
                "🎵 音色：${VoicePresets.label(voiceType)}",
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Text(
            "点按打开音色列表（${VoicePresets.all.size} 种，支持搜索），也可使用自定义音色 ID",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Text("采样率", style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            SAMPLE_RATES.forEach { rate ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { sampleRate = rate },
                ) {
                    RadioButton(selected = sampleRate == rate, onClick = null)
                    Text("${rate}Hz", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        SectionTitle("③ 保存与验证")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = {
                    if (appId.isBlank() || secretId.isBlank() || secretKey.isBlank()) {
                        Toast.makeText(context, "请先填写完整的密钥信息", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    TtsConfigStore.save(context, TtsConfig(appId, secretId, secretKey, voiceType, sampleRate))
                    status = "已保存 ✅"
                    Toast.makeText(context, "配置已保存", Toast.LENGTH_SHORT).show()
                },
            ) { Text("保存配置") }
            OutlinedButton(
                onClick = {
                    if (auditioning) {
                        (context as? MainActivity)?.stopAudition()
                    } else {
                        val cfg = TtsConfig(appId, secretId, secretKey, voiceType, sampleRate)
                        if (!cfg.isConfigured) {
                            Toast.makeText(context, "请先填写并保存完整密钥", Toast.LENGTH_SHORT).show()
                            return@OutlinedButton
                        }
                        auditioning = true
                        (context as? MainActivity)?.startAudition(cfg, "你好，腾讯云语音合成引擎测试。") { msg ->
                            status = msg
                            if (!msg.startsWith("正在")) auditioning = false
                        }
                    }
                },
            ) { Text(if (auditioning) "停止试听" else "🔊 试听测试") }
        }

        OutlinedButton(
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                (context as? MainActivity)?.startSystemPipelineTest { msg -> status = msg }
            },
        ) { Text("⚙️ 系统链路测试（模拟第三方应用调用）") }

        OutlinedButton(
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                try {
                    context.startActivity(Intent("com.android.settings.TTS_SETTINGS"))
                } catch (e: Exception) {
                    Toast.makeText(context, "无法打开系统 TTS 设置：${e.message}", Toast.LENGTH_SHORT).show()
                }
            },
        ) { Text("打开系统 TTS 设置（切换引擎）") }

        SectionTitle("使用说明")
        Text(
            "1. 在腾讯云控制台开通「语音合成」服务，并创建 API 密钥；\n" +
                "2. 填写 APPID、SecretId、SecretKey 并保存；\n" +
                "3. 点击「试听测试」验证连通性；\n" +
                "4. 打开系统设置 → 辅助功能/文字转语音（TTS），将引擎切换为「腾讯云TTS」，\n" +
                "   之后所有应用的朗读请求都会由本引擎经腾讯云实时合成并流式返回。\n" +
                "注意：精品音色与基础音色仅支持 8k/16k 采样率，选择后会自动调整。",
            style = MaterialTheme.typography.bodySmall,
        )
        Spacer(Modifier.height(24.dp))
    }

    // ------------------------------------------------------------------
    // 音色选择弹窗：搜索 + 分组列表 + 自定义 ID
    // ------------------------------------------------------------------
    if (showVoiceSheet) {
        ModalBottomSheet(
            onDismissRequest = { showVoiceSheet = false },
            sheetState = sheetState,
        ) {
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
                Text("选择音色", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = voiceQuery,
                    onValueChange = { voiceQuery = it },
                    label = { Text("搜索音色名称或 ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))

                val query = voiceQuery.trim()
                LazyColumn(modifier = Modifier.height(400.dp)) {
                    if (query.isEmpty()) {
                        VoicePresets.groups.forEach { group ->
                            item(key = "header_$group") {
                                Text(
                                    group,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(vertical = 8.dp),
                                )
                            }
                            items(VoicePresets.byGroup(group), key = { it.id }) { vp ->
                                VoiceRow(vp, voiceType) { selected ->
                                    val newRate = applyVoice(context, selected, sampleRate)
                                    if (newRate != null) sampleRate = newRate
                                    voiceType = selected.id
                                    showVoiceSheet = false
                                }
                            }
                        }
                    } else {
                        items(VoicePresets.search(query), key = { it.id }) { vp ->
                            VoiceRow(vp, voiceType) { selected ->
                                val newRate = applyVoice(context, selected, sampleRate)
                                if (newRate != null) sampleRate = newRate
                                voiceType = selected.id
                                showVoiceSheet = false
                            }
                        }
                    }
                    // 自定义音色 ID 始终置于列表末尾，保证可达
                    item(key = "custom_footer") {
                        CustomVoiceRow(context, customVoiceInput, { customVoiceInput = it }) { customId ->
                            voiceType = customId
                            showVoiceSheet = false
                            Toast.makeText(context, "已选择自定义音色 $customId", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        }
    }
}

/** 弹窗底部的自定义音色输入行 */
@Composable
private fun CustomVoiceRow(
    context: android.content.Context,
    value: String,
    onValueChange: (String) -> Unit,
    onUse: (Int) -> Unit,
) {
    Column {
        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                label = { Text("自定义音色 ID") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
            val customId = value.toIntOrNull() ?: 0
            Button(
                enabled = customId > 0,
                onClick = { onUse(customId) },
            ) { Text("使用") }
        }
    }
}

/** 应用音色选择；若当前采样率超出该音色上限则自动降档，返回调整后的采样率（null 表示沿用） */
private fun applyVoice(context: android.content.Context, vp: VoicePreset, currentRate: Int): Int? {
    return if (currentRate > vp.maxSampleRate) {
        Toast.makeText(
            context,
            "「${vp.name}」最高支持 ${vp.maxSampleRate}Hz，采样率已自动调整为 ${vp.maxSampleRate}Hz",
            Toast.LENGTH_SHORT,
        ).show()
        vp.maxSampleRate
    } else {
        Toast.makeText(context, "已选择：${VoicePresets.label(vp.id)}", Toast.LENGTH_SHORT).show()
        null
    }
}

@Composable
private fun VoiceRow(vp: VoicePreset, selectedId: Int, onSelect: (VoicePreset) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelect(vp) }
            .padding(vertical = 6.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text("${vp.name}（${vp.id}）", style = MaterialTheme.typography.bodyMedium)
            Text(
                "${vp.scene} · ${vp.lang}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (vp.maxSampleRate < 24000) {
            Text(
                "8k/16k",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
            )
            Spacer(Modifier.width(8.dp))
        }
        RadioButton(selected = selectedId == vp.id, onClick = null)
    }
}

@Composable
private fun SectionTitle(text: String) {
    Column {
        Spacer(Modifier.height(8.dp))
        Text(text, style = MaterialTheme.typography.titleSmall)
        HorizontalDivider(modifier = Modifier.padding(top = 4.dp))
    }
}
