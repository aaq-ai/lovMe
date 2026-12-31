package com.ai.assistance.operit.ui.features.chat.components.voice

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.ai.assistance.operit.core.chat.voice.AiVoiceSynthesizer
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.File

/**
 * AI 语音条：把一段文字合成成音频后显示成可点击播放的条。
 *
 * 合成结果按文字哈希缓存到 filesDir/ai_voice，第二次看到同一句直接播放。
 * 合成失败或开关没开时返回 null，调用方不画（退化成没有语音条）。
 */
@Composable
fun AiVoiceBar(
    text: String,
    textColor: Color,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    bubble: @Composable (Modifier, @Composable () -> Unit) -> Unit,
) {
    val context = LocalContext.current
    val cardId = com.ai.assistance.operit.core.chat.voice.LocalAiVoiceCardId.current
    // 读一下音色表：默认音色或角色绑定换了之后要重新合成。
    val toneData = com.ai.assistance.operit.data.preferences.AiVoiceToneStore.getInstance(context).data
    var audioPath by remember(text, cardId, toneData) { mutableStateOf<String?>(null) }
    var failed by remember(text, cardId, toneData) { mutableStateOf(false) }
    LaunchedEffect(text, cardId, toneData) {
        if (!enabled) return@LaunchedEffect
        val file: File? = AiVoiceSynthesizer.audioFor(context, text, cardId)
        if (file != null && file.isFile && file.length() > 0L) {
            audioPath = file.absolutePath
        } else {
            failed = true
        }
    }
    val path = audioPath
    if (path == null) {
        // 还没合成好 / 合成失败：只显示一句灰字，不占一个空条。
        if (failed) {
            Text(
                text = "语音合成失败",
                color = textColor.copy(alpha = 0.55f),
                style = MaterialTheme.typography.bodySmall,
                modifier = modifier.padding(vertical = 4.dp),
            )
        }
        return
    }
    val playbackForClip = remember(path) {
        VoicePlaybackController.state
            .map { it?.takeIf { state -> state.path == path } }
            .distinctUntilChanged()
    }
    val playback = playbackForClip.collectAsState(initial = null)
    val isPlaying by remember(playback) { derivedStateOf { playback.value?.playing == true } }
    val durationMs by rememberVoiceClipDuration(path, missing = false)
    bubble(
        modifier.clickable(role = Role.Button, onClickLabel = if (isPlaying) "暂停语音" else "播放语音") {
            VoicePlaybackController.toggle(context, path, durationMs ?: 0L)
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = null,
                tint = textColor,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = text,
                color = textColor,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
            )
            Text(
                text = durationMs?.let(::formatVoiceSeconds) ?: "…",
                color = textColor.copy(alpha = 0.7f),
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}
