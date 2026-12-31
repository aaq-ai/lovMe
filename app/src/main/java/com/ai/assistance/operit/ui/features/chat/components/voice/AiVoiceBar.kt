package com.ai.assistance.operit.ui.features.chat.components.voice

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.drawscope.clipRect

/**
 * AI 语音条：上半是播放按钮+波形+时长，下半是分隔线+朗读文字。
 *
 * 和用户语音条同一套播放器（VoicePlaybackController），同一套波形绘制。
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
    val playback by playbackForClip.collectAsState(initial = null)
    val isPlaying by remember { derivedStateOf { playback?.playing == true } }
    val durationMs by rememberVoiceClipDuration(path, missing = false)
    val label = if (isPlaying) "暂停语音" else "播放语音"
    bubble(
        modifier.clickable(role = Role.Button, onClickLabel = label, enabled = enabled) {
            VoicePlaybackController.toggle(context, path, durationMs ?: 0L)
        }
    ) {
        Column {
            // 上半：播放按钮 + 波形 + 时长
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = textColor,
                    modifier = Modifier.size(20.dp),
                )
                // 波形：复用 VoiceClipBar 里的同一套函数
                androidx.compose.foundation.Canvas(
                    modifier = Modifier.weight(1f).height(20.dp)
                ) {
                    if (size.width <= 0f) return@Canvas
                    val count = (size.width / 4.dp.toPx()).toInt().coerceAtLeast(1)
                    val step = size.width / count
                    val strokeWidth = minOf(2.dp.toPx(), step / 2f)
                    fun drawBars(tint: Color) {
                        repeat(count) { index ->
                            val x = (index + 0.5f) * step
                            val frac = voiceWaveBarFraction(path, index)
                            val halfH = (size.height - strokeWidth) * frac / 2f
                            drawLine(
                                tint,
                                androidx.compose.ui.geometry.Offset(x, center.y - halfH),
                                androidx.compose.ui.geometry.Offset(x, center.y + halfH),
                                strokeWidth,
                                androidx.compose.ui.graphics.StrokeCap.Round,
                            )
                        }
                    }
                    drawBars(textColor.copy(alpha = textColor.alpha * 0.30f))
                    val progressWidth = size.width * (
                        playback?.let { state ->
                            if (state.durationMs > 0L) state.positionMs.toFloat() / state.durationMs else 0f
                        } ?: 0f
                    ).coerceIn(0f, 1f)
                    if (progressWidth > 0f) {
                        clipRect(right = progressWidth) { drawBars(textColor) }
                    }
                }
                Text(
                    text = durationMs?.let(::formatVoiceSeconds) ?: "…",
                    color = textColor,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                )
            }
            // 分隔线
            HorizontalDivider(
                modifier = Modifier.fillMaxWidth(),
                color = textColor.copy(alpha = 0.15f),
            )
            // 下半：朗读文字
            Text(
                text = text,
                color = textColor,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }
}
