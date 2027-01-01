package com.ai.assistance.operit.ui.features.chat.components.voice.call

import android.net.Uri
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import com.ai.assistance.operit.core.chat.voice.call.AiVoiceCallSession
import com.ai.assistance.operit.core.chat.voice.call.AiVoiceCallSession.CallState
import com.ai.assistance.operit.data.preferences.AiVoiceCallPreferences

// ——— 默认粉白渐变色 ———
private val DefaultGradientTop = Color(0xFFFFF5F5)      // 近白微粉
private val DefaultGradientMiddle = Color(0xFFFFE4EC)    // 淡樱花粉
private val DefaultGradientBottom = Color(0xFFFFCDD2)    // 柔粉
private val AccentPink = Color(0xFFE91E63)               // 按钮强调粉
private val SoftPink = Color(0xFFF8BBD0)                 // 柔粉（光环/次要）
private val TextOnPink = Color(0xFF4A2040)               // 深紫褐（粉底上的文字）
private val SubtextOnPink = Color(0xFF88577A)            // 浅紫褐（副文字）

/**
 * AI 语音通话全屏界面。
 *
 * 粉白渐变 + 毛玻璃背景，支持自定义壁纸和可见度调节。
 */
@Composable
fun AiVoiceCallScreen(
    session: AiVoiceCallSession,
    characterName: String,
    characterAvatarUri: String?,
    onMinimize: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val callPrefs = remember { AiVoiceCallPreferences.getInstance(context) }
    val state by session.stateFlow.collectAsState()
    val userSpeaking by session.userSpeakingFlow.collectAsState()
    val aiSpeaking by session.aiSpeakingFlow.collectAsState()
    val userTranscript by session.userTranscriptFlow.collectAsState()
    val aiTranscript by session.aiTranscriptFlow.collectAsState()
    val durationSec by session.durationSecFlow.collectAsState()
    val error by session.errorFlow.collectAsState()
    var micMuted by remember { mutableStateOf(false) }

    val wallpaperUri by callPrefs.wallpaperUriFlow.collectAsState()
    val wallpaperAlpha by callPrefs.wallpaperAlphaFlow.collectAsState()
    val gradientAlpha by callPrefs.gradientAlphaFlow.collectAsState()

    // 通话结束后自动退出
    LaunchedEffect(state) {
        if (state == CallState.IDLE && durationSec > 0) {
            onDismiss()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 层 1：默认粉白渐变底色
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            DefaultGradientTop.copy(alpha = gradientAlpha),
                            DefaultGradientMiddle.copy(alpha = gradientAlpha),
                            DefaultGradientBottom.copy(alpha = gradientAlpha),
                        )
                    )
                )
        )

        // 层 2：自定义壁纸（带模糊 + 可见度）
        if (wallpaperUri.isNotBlank()) {
            Image(
                painter = rememberAsyncImagePainter(model = Uri.parse(wallpaperUri)),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = wallpaperAlpha,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(12.dp),
            )
        }

        // 层 3：毛玻璃叠加层
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White.copy(alpha = 0.25f))
        )

        // 层 4：内容
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp)
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(60.dp))

            // 头像 + 脉冲动画
            Box(contentAlignment = Alignment.Center) {
                if (aiSpeaking) {
                    PulseRing()
                }
                Box(
                    modifier = Modifier
                        .size(100.dp)
                        .clip(CircleShape)
                        .background(SoftPink),
                    contentAlignment = Alignment.Center,
                ) {
                    if (characterAvatarUri != null) {
                        Image(
                            painter = rememberAsyncImagePainter(model = Uri.parse(characterAvatarUri)),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Text(
                            text = characterName.take(1).uppercase(),
                            color = AccentPink,
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 角色名
            Text(
                text = characterName.ifBlank { "AI" },
                color = TextOnPink,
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
                color = SubtextOnPink,
                fontSize = 14.sp,
            )

            // 错误提示
            error?.let { msg ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = msg,
                    color = Color(0xFFD32F2F),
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
                        color = TextOnPink.copy(alpha = 0.85f),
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
                        color = SubtextOnPink,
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
                                if (micMuted) AccentPink.copy(alpha = 0.8f)
                                else SoftPink.copy(alpha = 0.5f)
                            ),
                    ) {
                        Icon(
                            imageVector = if (micMuted) Icons.Default.MicOff else Icons.Default.Mic,
                            contentDescription = if (micMuted) "取消静音" else "静音",
                            tint = if (micMuted) Color.White else TextOnPink,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (micMuted) "已静音" else "静音",
                        color = SubtextOnPink,
                        fontSize = 12.sp,
                    )
                }

                // 缩小按钮
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = { onMinimize() },
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(SoftPink.copy(alpha = 0.5f)),
                    ) {
                        Icon(
                            imageVector = Icons.Default.OpenInNew,
                            contentDescription = "缩小",
                            tint = TextOnPink,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "缩小",
                        color = SubtextOnPink,
                        fontSize = 12.sp,
                    )
                }

                // 挂断按钮
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = { session.disconnect(); onDismiss() },
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(AccentPink),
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
                        color = SubtextOnPink,
                        fontSize = 12.sp,
                    )
                }
            }

            Spacer(modifier = Modifier.height(40.dp))
        }
    }
}

/** AI 说话时头像外围的粉色脉冲光环 */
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
        initialValue = 0.5f,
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
            .background(SoftPink.copy(alpha = alpha)),
    )
}

private fun formatDuration(sec: Int): String {
    val m = sec / 60
    val s = sec % 60
    return "%02d:%02d".format(m, s)
}