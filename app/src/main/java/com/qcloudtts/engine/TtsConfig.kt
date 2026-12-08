package com.qcloudtts.engine

import android.content.Context
import android.content.SharedPreferences

/** 腾讯云 TTS 引擎配置（密钥 + 合成参数）。 */
data class TtsConfig(
    /** 腾讯云 APPID（控制台「账号信息」页） */
    val appId: String = "",
    /** API 密钥 SecretId（控制台 [API 密钥管理](https://console.cloud.tencent.com/cam/capi)） */
    val secretId: String = "",
    /** API 密钥 SecretKey */
    val secretKey: String = "",
    /** 音色 ID，默认 101001 智瑜（情感男声），参考官网音色列表文档 */
    val voiceType: Int = DEFAULT_VOICE_TYPE,
    /** 采样率：8000 / 16000 / 24000 Hz */
    val sampleRate: Int = DEFAULT_SAMPLE_RATE,
) {
    /** 密钥是否已配置完整（TTS 引擎是否可用的前提） */
    val isConfigured: Boolean
        get() = appId.isNotBlank() && secretId.isNotBlank() && secretKey.isNotBlank() && voiceType > 0

    companion object {
        const val DEFAULT_VOICE_TYPE = 101001
        const val DEFAULT_SAMPLE_RATE = 16000
    }
}

/** 基于 SharedPreferences 的配置存取。TTS 服务与配置界面运行在同一进程，直接共享。 */
object TtsConfigStore {
    private const val PREFS_NAME = "qcloud_tts_config"
    private const val KEY_APP_ID = "app_id"
    private const val KEY_SECRET_ID = "secret_id"
    private const val KEY_SECRET_KEY = "secret_key"
    private const val KEY_VOICE_TYPE = "voice_type"
    private const val KEY_SAMPLE_RATE = "sample_rate"

    fun load(context: Context): TtsConfig {
        val p = prefs(context)
        return TtsConfig(
            appId = p.getString(KEY_APP_ID, "").orEmpty(),
            secretId = p.getString(KEY_SECRET_ID, "").orEmpty(),
            secretKey = p.getString(KEY_SECRET_KEY, "").orEmpty(),
            voiceType = p.getInt(KEY_VOICE_TYPE, TtsConfig.DEFAULT_VOICE_TYPE),
            sampleRate = p.getInt(KEY_SAMPLE_RATE, TtsConfig.DEFAULT_SAMPLE_RATE),
        )
    }

    fun save(context: Context, config: TtsConfig) {
        // 密钥串中不应存在任何空白字符；粘贴时误带入的换行/空格直接剔除，
        // 避免多行拼接的 SecretId 导致云端鉴权失败（code=10003）
        prefs(context).edit()
            .putString(KEY_APP_ID, sanitize(config.appId))
            .putString(KEY_SECRET_ID, sanitize(config.secretId))
            .putString(KEY_SECRET_KEY, sanitize(config.secretKey))
            .putInt(KEY_VOICE_TYPE, config.voiceType)
            .putInt(KEY_SAMPLE_RATE, config.sampleRate)
            .apply()
    }

    private fun sanitize(raw: String): String = WHITESPACE.replace(raw.trim(), "")

    private val WHITESPACE = Regex("\\s+")

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
