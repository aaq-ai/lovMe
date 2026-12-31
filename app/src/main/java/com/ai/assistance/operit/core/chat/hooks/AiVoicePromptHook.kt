package com.ai.assistance.operit.core.chat.hooks

import com.ai.assistance.operit.core.application.OperitApplication
import com.ai.assistance.operit.data.preferences.AiVoiceBarPreferences

/**
 * 开了「AI 语音条」时，告诉模型可以用 `<xw-voice>…</xw-voice>` 发一段语音。
 *
 * 走系统提示钩子和表情清单同一个思路：不改模板、不改角色卡，关掉开关下一次
 * 装配就不带这段。
 */
object AiVoicePromptHook : SystemPromptComposeHook {
    private const val STAGE_COMPOSE_SECTIONS = "compose_system_prompt_sections"

    val SECTION: String =
        """
        【语音消息】
        你可以用 <xw-voice>文字</xw-voice> 单独发一条语音：客户端会把里面的文字合成成语音条，点一下播放。
        例如：<xw-voice>晚安，早点睡。</xw-voice>
        标签要完整闭合，只包朗读的文字，不要套在代码块里；想正常发文字消息就别用这个标签。
        """.trimIndent()

    override val id: String = "builtin.ai_voice.bar"

    override fun onEvent(context: PromptHookContext): PromptHookMutation? {
        if (context.stage != STAGE_COMPOSE_SECTIONS) return null
        val app = runCatching { OperitApplication.instance.applicationContext }.getOrNull() ?: return null
        if (!AiVoiceBarPreferences.isEnabled(app)) return null
        val base = context.systemPrompt ?: return null
        if (base.contains(SECTION)) return null
        val separator =
            when {
                base.isEmpty() -> ""
                base.endsWith("\n\n") -> ""
                base.endsWith("\n") -> "\n"
                else -> "\n\n"
            }
        return PromptHookMutation(systemPrompt = base + separator + SECTION)
    }
}
