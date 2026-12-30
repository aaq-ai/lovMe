package com.ai.assistance.operit.ui.features.chat.components.style.bubble

import androidx.compose.foundation.clickable
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.compose.rememberAsyncImagePainter
import com.ai.assistance.operit.ui.theme.LocalThemePreferenceSnapshot
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 气泡上下留白的可调范围与 114 默认值。 */
internal const val BUBBLE_VERTICAL_PADDING_MIN_DP = 4f
internal const val BUBBLE_VERTICAL_PADDING_MAX_DP = 16f
internal const val BUBBLE_VERTICAL_PADDING_DEFAULT_DP = 12f

/** 114 文字气泡的基准高度：上下各 12dp，最低 44dp。 */
private const val BUBBLE_BASE_VERTICAL_PADDING_DP = 12f
private const val BUBBLE_BASE_MIN_HEIGHT_DP = 44f

/** 侧排头像尺寸保持 32dp；名字列要能容纳默认字号的三字中文或六字母英文单行。 */
internal const val BUBBLE_SIDE_AVATAR_SIZE_DP = 32f
internal const val BUBBLE_SIDE_AVATAR_GAP_DP = 8f
internal const val BUBBLE_SIDE_NAME_WIDTH_DP = 48f
internal const val BUBBLE_SIDE_AVATAR_COLUMN_DP =
    BUBBLE_SIDE_NAME_WIDTH_DP + BUBBLE_SIDE_AVATAR_GAP_DP

/** 头像正下方名字与头像的间距。 */
private val BUBBLE_SIDE_NAME_SPACING = 2.dp

/** 时间文字和气泡边缘的间距。 */
private val BUBBLE_SIDE_TIMESTAMP_GAP = 4.dp

/** 关闭宽布局时，AI 最后一条消息与紧接用户第一条消息之间的额外间距。 */
internal const val BUBBLE_SIDE_AI_TO_USER_GAP_DP = 8f

/** 只有气泡样式、关闭宽布局、当前是 AI 且紧接的下一条是用户时才加跨轮空隙。 */
internal fun shouldAddSideAiToUserGap(
    isBubbleStyle: Boolean,
    wideLayoutEnabled: Boolean,
    sender: String,
    nextSender: String?,
): Boolean = isBubbleStyle && !wideLayoutEnabled && sender == "ai" && nextSender == "user"

/** 侧排时间只显示小时和分钟，不改消息本身的时间戳数据。 */
internal fun formatBubbleSideClock(timestamp: Long): String {
    if (timestamp <= 0L) return ""
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestamp))
}

internal fun coerceBubbleVerticalPadding(value: Float): Float =
    value.coerceIn(BUBBLE_VERTICAL_PADDING_MIN_DP, BUBBLE_VERTICAL_PADDING_MAX_DP)

internal fun bubbleVerticalPaddingDp(value: Float): Dp =
    coerceBubbleVerticalPadding(value).dp

/**
 * 文字气泡的最低高度跟着上下留白一起变。
 *
 * 114 的 44dp 是「12dp 留白 + 20dp 小字」再加余量定出来的。如果只改 padding 不改
 * 最低高度，留白调到 4dp 时短句仍被 44dp 卡住，字体调小也看不出变化。按同一个
 * 基准线性收缩：44dp + 2 × (留白 − 12dp)。
 */
internal fun bubbleTextMinHeightDp(verticalPadding: Float): Dp {
    val padding = coerceBubbleVerticalPadding(verticalPadding)
    return (BUBBLE_BASE_MIN_HEIGHT_DP + 2f * (padding - BUBBLE_BASE_VERTICAL_PADDING_DP))
        .coerceAtLeast(0f)
        .dp
}

/**
 * 侧排头像列：头像顶部对齐内容组开头，名字居中放在头像正下方。
 *
 * 头像保持 32dp 居中；名字列放宽到 48dp，避免默认字号的三字中文或六字母英文在头像宽度内
 * 被迫折行。长名仍最多两行并在列宽内省略，不伸进内容列。
 */
@Composable
internal fun BubbleSideAvatarColumn(
    name: String,
    nameColor: Color,
    modifier: Modifier = Modifier,
    timestampLabel: String = "",
    timestampClickable: Boolean = false,
    onTimestampClick: () -> Unit = {},
    /** 送达 / 已读「头像上方」：画在名字之后、头像之前，跟着头像列一起居中。 */
    receiptAbove: (@Composable () -> Unit)? = null,
    /** 送达 / 已读「头像下方」：画在头像之后、时间之前。 */
    receiptBelow: (@Composable () -> Unit)? = null,
    avatar: @Composable () -> Unit,
) {
    // lovme：名字在头像上方，时间在头像下方；时间保留点击（额外信息注入）。
    Column(
        modifier = modifier.width(lovmeAvatarColumnWidthDp().dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (name.isNotEmpty()) {
            Text(
                text = name,
                style = MaterialTheme.typography.labelSmall,
                color = nameColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(BUBBLE_SIDE_NAME_SPACING))
        }
        receiptAbove?.invoke()
        avatar()
        receiptBelow?.invoke()
        if (timestampLabel.isNotEmpty()) {
            Spacer(modifier = Modifier.height(BUBBLE_SIDE_NAME_SPACING))
            BubbleSideTimestampText(
                timestampLabel = timestampLabel,
                timestampClickable = timestampClickable,
                onTimestampClick = onTimestampClick,
            )
        }
    }
}

/** 气泡外侧的时间文字；样式沿用 114 头部灰字。 */
@Composable
internal fun BubbleSideTimestampText(
    timestampLabel: String,
    timestampClickable: Boolean = false,
    onTimestampClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Text(
        text = timestampLabel,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
        maxLines = 1,
        softWrap = false,
        modifier =
            if (timestampClickable) {
                modifier.clickable(onClick = onTimestampClick)
            } else {
                modifier
            },
    )
}

/**
 * 侧排：内容（气泡或首个媒体）和它的时间放在同一行，时间贴近内容下沿。
 *
 * AI 时间在内容右侧，用户时间在内容左侧，都朝向屏幕中心。气泡用 weight(fill =
 * false) 量：先给时间留出自然宽度，气泡再取剩下的可用宽度并按自身内容收敛。
 * 这样短句的时间紧贴气泡实际边缘，不会贴到屏幕边；长句和窄屏时气泡会让出时间
 * 的宽度，时间不会被挤出屏幕或裁掉。
 */
@Composable
internal fun BubbleSideTimestampRow(
    timestampLabel: String,
    showTimestamp: Boolean,
    alignEnd: Boolean,
    timestampClickable: Boolean = false,
    onTimestampClick: () -> Unit = {},
    content: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (alignEnd) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom,
    ) {
        if (false && alignEnd && showTimestamp) {
            BubbleSideTimestampText(
                timestampLabel = timestampLabel,
                timestampClickable = timestampClickable,
                onTimestampClick = onTimestampClick,
            )
            Spacer(modifier = Modifier.width(BUBBLE_SIDE_TIMESTAMP_GAP))
        }
        Box(modifier = Modifier.weight(1f, fill = false)) { content() }
        if (false && !alignEnd && showTimestamp) {
            Spacer(modifier = Modifier.width(BUBBLE_SIDE_TIMESTAMP_GAP))
            BubbleSideTimestampText(
                timestampLabel = timestampLabel,
                timestampClickable = timestampClickable,
                onTimestampClick = onTimestampClick,
            )
        }
    }
}

/** 头像列宽度：名字列 48dp 与头像直径取大，再加 8dp 间隔。 */
internal fun lovmeAvatarColumnDp(diameterDp: Float): Float =
    maxOf(BUBBLE_SIDE_NAME_WIDTH_DP, diameterDp) + BUBBLE_SIDE_AVATAR_GAP_DP

/** 带可选头像框的头像。直径与框参数来自主题偏好。 */
@Composable
internal fun LovmeAvatar(
    uri: String?,
    shape: Shape,
    contentDescription: String,
    useAiFrame: Boolean = false,
    modifier: Modifier = Modifier,
    fallback: @Composable () -> Unit,
) {
    val snap = LocalThemePreferenceSnapshot.current
    val diameter = snap.avatarDiameterDp
    // 框的图和它的比例、偏移是配在一起的：角色卡那张框有自己选的图，就得有自己
    // 的尺寸和位置。拿用户侧那套去摆它，只能两边一样大、一样偏，二选一。
    val frame = if (useAiFrame) snap.avatarFrameAiUri else snap.avatarFrameUri
    val frameRatio = if (useAiFrame) snap.avatarFrameAiRatioPercent else snap.avatarFrameRatioPercent
    val frameOffsetX = if (useAiFrame) snap.avatarFrameAiOffsetXDp else snap.avatarFrameOffsetXDp
    val frameOffsetY = if (useAiFrame) snap.avatarFrameAiOffsetYDp else snap.avatarFrameOffsetYDp
    val frameSize = diameter * frameRatio / 100f
    val outerSize = maxOf(diameter, frameSize)
    Box(modifier = modifier.size(outerSize.dp), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier.size(diameter.dp).clip(shape),
            contentAlignment = Alignment.Center,
        ) {
            if (!uri.isNullOrEmpty()) {
                Image(
                    painter = rememberAsyncImagePainter(model = Uri.parse(uri)),
                    contentDescription = contentDescription,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            } else {
                fallback()
            }
        }
        if (!frame.isNullOrEmpty()) {
            AsyncImage(
                model = frame,
                contentDescription = null,
                modifier = Modifier
                    .size(frameSize.dp)
                    .offset(frameOffsetX.dp, frameOffsetY.dp),
                contentScale = ContentScale.Fit,
            )
        }
    }
}

/** 头像列应占宽度：名字列 48dp、头像直径、头像框尺寸三者取大。 */
@Composable
internal fun lovmeAvatarColumnWidthDp(): Float {
    val snap = LocalThemePreferenceSnapshot.current
    val d = snap.avatarDiameterDp
    // 这一列的宽度用户侧和角色卡侧共用。两侧的框现在各调各的比例，列宽要按更大的
    // 那侧算：按小的那侧留位，另一侧的框就会被切掉。
    val frameUser = d * snap.avatarFrameRatioPercent / 100f
    val frameAi = d * snap.avatarFrameAiRatioPercent / 100f
    return maxOf(BUBBLE_SIDE_NAME_WIDTH_DP, d, frameUser, frameAi)
}
