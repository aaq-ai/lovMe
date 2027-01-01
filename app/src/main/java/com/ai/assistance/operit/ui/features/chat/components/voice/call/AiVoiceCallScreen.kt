package com.ai.assistance.operit.ui.features.chat.components.voice.call

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ai.assistance.operit.core.chat.voice.call.AiVoiceCallSession
import com.ai.assistance.operit.core.chat.voice.call.AiVoiceCallSession.CallState

/**
 * AI 语音通话全屏界面。
 *
 * 显示通话状态、实时转写字幕、通话时长，底部有静音和挂断按钮。
 */
@Composable
fun AiVoiceCallScreen(
    session: AiVoiceCallSession,
    characterName: String,
    characterAvatarUri: String?,
    onDismiss: () -> Unit,
) {
    val state by session.stateFlow.collectAsState()
    val userSpeaking by session.userSpeakingFlow.collectAsState()
    val aiSpeaking by session.aiSpeakingFlow.collectAsState()
    val userTranscript by session.userTranscriptFlow.collectAsState()
    val aiTranscript by session.aiTranscriptFlow.collectAsState()
    val durationSec by session.durationSecFlow.collectAsState()
    val error by session.errorFlow.collectAsState()
    var micMuted by remember { mutableStateOf(false) }

    // 通话结束后自动退出
    LaunchedEffect(state) {
        if (state == CallState.IDLE && durationSec > 0) {
            onDismiss()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF1a1a2e),
                        Color(0xFF16213e),
                        Color(0xFF0f3460),
                    )
                )
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp)
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(60.dp))

            // 头像占位 + 脉冲动画
            Box(contentAlignment = Alignment.Center) {
                if (aiSpeaking) {
                    PulseRing()
                }
                Box(
                    modifier = Modifier
                        .size(100.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF533483)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = characterName.take(1).uppercase(),
                        color = Color.White,
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 角色名
            Text(
                text = characterName.ifBlank { "AI" },
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Medium,
            )

            Spacer(modifier = Modifier.height(8.dp))

            // 通话状态 / 时长
            Text(
                text = when (state) {
                    CallState.IDLE -> "未连接"
                    CallState.CONNECTING -> "正在连接…"
                    CallState.CONNECTED -> "正在建立通话…"
                    CallState.IN_CALL -> formatDuration(durationSec)
                    CallState.DISCONNECTING -> "正在挂断…"
                },
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 14.sp,
            )

            // 错误提示
            error?.let { msg ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = msg,
                    color = Color(0xFFef5350),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            // 实时字幕区
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 80.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (aiTranscript.isNotBlank()) {
                    Text(
                        text = aiTranscript,
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 16.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (userTranscript.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = userTranscript,
                        color = Color(0xFF80cbc4),
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.height(40.dp))

            // 底部按钮行
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 静音按钮
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = {
                            micMuted = !micMuted
                            session.setMicMuted(micMuted)
                        },
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(
                                if (micMuted) Color(0xFFef5350) else Color.White.copy(alpha = 0.15f)
                            ),
                    ) {
                        Icon(
                            imageVector = if (micMuted) Icons.Default.MicOff else Icons.Default.Mic,
                            contentDescription = if (micMuted) "取消静音" else "静音",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (micMuted) "已静音" else "静音",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 12.sp,
                    )
                }

                // 挂断按钮
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = { session.disconnect() },
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFe53935)),
                    ) {
                        Icon(
                            imageVector = Icons.Default.CallEnd,
                            contentDescription = "挂断",
                            tint = Color.White,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "挂断",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 12.sp,
                    )
                }
            }

            Spacer(modifier = Modifier.height(40.dp))
        }
    }
}

/** AI 说话时头像外围的脉冲光环 */
@Composable
private fun PulseRing() {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val scale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulseScale",
    )
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulseAlpha",
    )
    Box(
        modifier = Modifier
            .size(100.dp)
            .scale(scale)
            .clip(CircleShape)
            .background(Color(0xFF533483).copy(alpha = alpha)),
    )
}

private fun formatDuration(sec: Int): String {
    val m = sec / 60
    val s = sec % 60
    return "%02d:%02d".format(m, s)
}