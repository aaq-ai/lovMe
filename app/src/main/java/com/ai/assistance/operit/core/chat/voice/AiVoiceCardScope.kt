package com.ai.assistance.operit.core.chat.voice

import androidx.compose.runtime.compositionLocalOf

/**
 * 当前聊天绑定的角色卡 ID。AI 语音条按它选音色：绑定了音色就用绑定的，
 * 没绑定就跟随默认音色。为 null 表示没绑定角色卡。
 */
val LocalAiVoiceCardId = compositionLocalOf<String?> { null }
