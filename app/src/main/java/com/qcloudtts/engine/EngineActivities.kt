package com.qcloudtts.engine

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import java.util.Locale

/**
 * 系统 TTS 引擎数据自检入口。
 *
 * 系统设置在用户切换引擎后会启动 `CHECK_TTS_DATA` action，
 * 引擎需返回可用语言列表：[TextToSpeech.Engine.EXTRA_AVAILABLE_VOICES]
 * 为 ISO3 格式（如 "zho-CHN"）的字符串列表，与引擎默认语言比对一致后
 * 设置页才会启用「试听」按钮并展示语言列表。
 */
class CheckVoiceDataActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val result = Intent().apply {
            // 中文（简体）：Locale.SIMPLIFIED_CHINESE 的 ISO3 表示
            putStringArrayListExtra(TextToSpeech.Engine.EXTRA_AVAILABLE_VOICES, arrayListOf(AVAILABLE_LANG))
            putStringArrayListExtra(TextToSpeech.Engine.EXTRA_UNAVAILABLE_VOICES, ArrayList())
        }
        setResult(TextToSpeech.Engine.CHECK_VOICE_DATA_PASS, result)
        finish()
    }

    companion object {
        const val AVAILABLE_LANG = "zho-CHN"
    }
}

/**
 * 系统 TTS 设置页「试听」按钮会先向引擎请求示例文本（GET_SAMPLE_TEXT），
 * 返回 [TextToSpeech.Engine.EXTRA_SAMPLE_TEXT] 后由系统调用 speak() 播报。
 */
class GetSampleTextActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val result = Intent().apply {
            putExtra(TextToSpeech.Engine.EXTRA_SAMPLE_TEXT, SAMPLE_TEXT)
        }
        setResult(TextToSpeech.LANG_AVAILABLE, result)
        finish()
    }

    companion object {
        const val SAMPLE_TEXT = "你好，这里是腾讯云语音合成引擎。"
    }
}

/** 引擎对外暴露的音色描述（合成时实际音色以应用内配置为准）。 */
object EngineVoices {
    const val VOICE_NAME = "qcloud-tts"

    fun defaultVoice(): Voice = Voice(
        VOICE_NAME,
        Locale.SIMPLIFIED_CHINESE,
        Voice.QUALITY_NORMAL,
        Voice.LATENCY_NORMAL,
        true,
        HashSet(),
    )
}
