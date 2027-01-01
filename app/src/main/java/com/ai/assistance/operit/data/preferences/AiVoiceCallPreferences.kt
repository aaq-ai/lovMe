package com.ai.assistance.operit.data.preferences

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * AI 语音通话偏好设置。
 * 存储 MOSS-Live API Key、音色、模型等配置。
 */
class AiVoiceCallPreferences private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _enabled = MutableStateFlow(prefs.getBoolean(KEY_ENABLED, false))
    val enabledFlow: StateFlow<Boolean> = _enabled
    val enabled: Boolean get() = _enabled.value

    private val _apiKey = MutableStateFlow(prefs.getString(KEY_API_KEY, "") ?: "")
    val apiKeyFlow: StateFlow<String> = _apiKey

    private val _voiceId = MutableStateFlow(prefs.getString(KEY_VOICE_ID, "") ?: "")
    val voiceIdFlow: StateFlow<String> = _voiceId

    private val _model = MutableStateFlow(prefs.getString(KEY_MODEL, DEFAULT_MODEL) ?: DEFAULT_MODEL)
    val modelFlow: StateFlow<String> = _model

    // —— 通话界面外观 ——

    private val _wallpaperUri = MutableStateFlow(prefs.getString(KEY_WALLPAPER_URI, "") ?: "")
    val wallpaperUriFlow: StateFlow<String> = _wallpaperUri

    private val _wallpaperAlpha = MutableStateFlow(prefs.getFloat(KEY_WALLPAPER_ALPHA, 0.6f))
    val wallpaperAlphaFlow: StateFlow<Float> = _wallpaperAlpha

    private val _gradientAlpha = MutableStateFlow(prefs.getFloat(KEY_GRADIENT_ALPHA, 1.0f))
    val gradientAlphaFlow: StateFlow<Float> = _gradientAlpha

    fun setWallpaperUri(value: String) {
        prefs.edit().putString(KEY_WALLPAPER_URI, value).apply()
        _wallpaperUri.value = value
    }

    fun setWallpaperAlpha(value: Float) {
        prefs.edit().putFloat(KEY_WALLPAPER_ALPHA, value.coerceIn(0f, 1f)).apply()
        _wallpaperAlpha.value = value.coerceIn(0f, 1f)
    }

    fun setGradientAlpha(value: Float) {
        prefs.edit().putFloat(KEY_GRADIENT_ALPHA, value.coerceIn(0f, 1f)).apply()
        _gradientAlpha.value = value.coerceIn(0f, 1f)
    }

    /** 通话结束后是否自动将对话内容同步到聊天记录 */
    private val _syncToChat = MutableStateFlow(prefs.getBoolean(KEY_SYNC_TO_CHAT, true))
    val syncToChatFlow: StateFlow<Boolean> = _syncToChat

    fun setEnabled(value: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLED, value).apply()
        _enabled.value = value
    }

    fun setApiKey(value: String) {
        prefs.edit().putString(KEY_API_KEY, value.trim()).apply()
        _apiKey.value = value.trim()
    }

    fun setVoiceId(value: String) {
        prefs.edit().putString(KEY_VOICE_ID, value.trim()).apply()
        _voiceId.value = value.trim()
    }

    fun setModel(value: String) {
        prefs.edit().putString(KEY_MODEL, value.trim()).apply()
        _model.value = value.trim()
    }

    fun setSyncToChat(value: Boolean) {
        prefs.edit().putBoolean(KEY_SYNC_TO_CHAT, value).apply()
        _syncToChat.value = value
    }

    companion object {
        private const val PREFS_NAME = "ai_voice_call_prefs"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_API_KEY = "api_key"
        private const val KEY_VOICE_ID = "voice_id"
        private const val KEY_MODEL = "model"
        private const val KEY_SYNC_TO_CHAT = "sync_to_chat"
        private const val KEY_WALLPAPER_URI = "wallpaper_uri"
        private const val KEY_WALLPAPER_ALPHA = "wallpaper_alpha"
        private const val KEY_GRADIENT_ALPHA = "gradient_alpha"
        const val DEFAULT_MODEL = "moss-live-1.1"

        @Volatile
        private var instance: AiVoiceCallPreferences? = null

        fun getInstance(context: Context): AiVoiceCallPreferences =
            instance ?: synchronized(this) {
                instance ?: AiVoiceCallPreferences(context.applicationContext).also {
                    instance = it
                }
            }
    }
}
