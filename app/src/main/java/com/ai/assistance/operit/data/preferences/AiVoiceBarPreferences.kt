package com.ai.assistance.operit.data.preferences

import android.content.Context
import android.content.SharedPreferences

/**
 * AI 语音条开关。
 *
 * 开关关着时：不向模型提这个标签、聊天里也不合成语音。标签文本本身照旧留在消息里，
 * 关开关不会改写历史消息。
 */
object AiVoiceBarPreferences {
    private const val PREFS_NAME = "ai_voice_bar_prefs"
    private const val KEY_ENABLED = "enabled"

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
    }
}
