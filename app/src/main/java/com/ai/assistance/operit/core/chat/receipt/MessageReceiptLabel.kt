package com.ai.assistance.operit.core.chat.receipt

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ai.assistance.operit.ui.theme.LocalThemePreferenceSnapshot

/**
 * 分段消息里状态文字已经逐段画过了（见 SegmentedAiMessageContent）。
 * 为 true 时外层的 [LovmeReceiptWrapped] 只做已读登记，不再重复画一份状态。
 */
val LocalLovmeSegmentReceiptDrawn = androidx.compose.runtime.compositionLocalOf { false }

/** 字号钳制范围：偏好里出现陌生值时不该把整条气泡撑出屏幕。 */
private const val MIN_TEXT_SP = 8f
private const val MAX_TEXT_SP = 24f

/**
 * 一条消息的状态文字。偏移和字号从主题偏好读，调用方只交代「这条现在什么状态、是我方还是
 * AI 侧」——两侧偏移本来就各调各的，让调用方自己挑键迟早挑错。
 *
 * 文案口径见 [LovmeMessageReceiptLogic.labelOf]：全部是本机推定，不写「对方已收到」这种
 * 没有依据的说法。对应显示开关关掉、或状态为空时整块不画，也不留占位。
 */
@Composable
fun LovmeReceiptLabel(
    state: LovmeReceiptState,
    forAi: Boolean,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
) {
    val snapshot = LocalThemePreferenceSnapshot.current
    val text = LovmeMessageReceiptLogic.labelOf(state)
    val enabled = if (forAi) snapshot.receiptShowAiStatus else snapshot.receiptShowUserStatus
    if (!enabled || text.isEmpty()) return

    val offsetX =
        LovmeMessageReceiptLogic.clampOffset(
            if (forAi) snapshot.receiptAiOffsetXDp else snapshot.receiptUserOffsetXDp
        )
    val offsetY =
        LovmeMessageReceiptLogic.clampOffset(
            if (forAi) snapshot.receiptAiOffsetYDp else snapshot.receiptUserOffsetYDp
        )
    val textSp = snapshot.receiptTextSp.coerceIn(MIN_TEXT_SP, MAX_TEXT_SP)

    Text(
        text = text,
        modifier = modifier.offset(x = offsetX.dp, y = offsetY.dp),
        style = MaterialTheme.typography.labelSmall.copy(fontSize = textSp.sp),
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * 头像列两档的槽位。不是这一档就返回 null，让头像列什么都不画。
 *
 * 为什么返回可空槽位而不是在里面画：头像列是用户侧和 AI 侧共用的一个函数，画与不画的判据
 * 在各自那一侧（读各自的 position 键）。把判据留在调用方、把位置留在头像列，两边才不用互相猜。
 */
@Composable
fun lovmeAvatarReceiptSlot(
    state: LovmeReceiptState,
    forAi: Boolean,
    above: Boolean,
): (@Composable () -> Unit)? {
    val snapshot = LocalThemePreferenceSnapshot.current
    val position = lovmeResolveReceiptPosition(
        if (forAi) snapshot.receiptAiPosition else snapshot.receiptUserPosition
    )
    val target =
        if (above) LovmeReceiptPosition.AVATAR_ABOVE else LovmeReceiptPosition.AVATAR_BELOW
    if (position != target) return null
    return { LovmeReceiptLabel(state = state, forAi = forAi) }
}

/** 「跟随自定义文字」在 lovme 里没有对应能力（基础版全仓零命中），先按气泡下方落地。 */
fun lovmeResolveReceiptPosition(positionKey: String?): LovmeReceiptPosition =
    when (val position = LovmeReceiptPosition.fromKey(positionKey)) {
        LovmeReceiptPosition.FOLLOW_CUSTOM_TEXT -> LovmeReceiptPosition.BUBBLE_BELOW
        else -> position
    }

/**
 * 把状态文字和气泡按位置档摆在一起，并顺手负责「这条 AI 消息在本机看过」的登记。
 *
 * 登记挂在最外层而不是气泡内部：外层这个 Box 就是整行消息，它可见才真的算「这条被看到了」，
 * 挂在气泡内部会因为气泡只占半宽而给出不一样的判定。
 *
 * 我方登记的活儿不在这里——我方已读是从它对应的 AI 回复推出来的，不靠可见性。
 *
 * 头像列两档和屏幕中间那档这里只原样画气泡，槽位由头像列和列表层自己带：那两处才是它们
 * 该待的位置，在外面套一层再偏移只是把文字贴错地方。
 */
@Composable
fun LovmeReceiptWrapped(
    chatId: String,
    messageTimestamp: Long,
    state: LovmeReceiptState,
    forAi: Boolean,
    positionKey: String?,
    bubble: @Composable () -> Unit,
) {
    val marked =
        if (forAi) {
            lovmeMarkAiReadWhenVisible(chatId = chatId, messageTimestamp = messageTimestamp)
        } else {
            Modifier
        }
    val drawnInSegments = LocalLovmeSegmentReceiptDrawn.current

    when (lovmeResolveReceiptPosition(positionKey)) {
        LovmeReceiptPosition.BUBBLE_BELOW ->
            Column(
                modifier = marked.fillMaxWidth(),
                horizontalAlignment = if (forAi) Alignment.Start else Alignment.End,
            ) {
                bubble()
                if (!drawnInSegments) {
                    LovmeReceiptLabel(state = state, forAi = forAi)
                }
            }

        // 气泡旁边：我方在右，状态放气泡左边；AI 在左，状态放气泡右边。
        // 两边共用「气泡外侧」这个说法，但谁是外侧正好相反，照抄一边另一边就贴到屏外。
        LovmeReceiptPosition.BUBBLE_SIDE ->
            Row(
                modifier = marked.fillMaxWidth(),
                horizontalArrangement = if (forAi) Arrangement.Start else Arrangement.End,
                verticalAlignment = Alignment.Bottom,
            ) {
                // 之前用 weight(1f) 撑满：气泡自己靠边，状态被拍到屏幕最左/最右，
                // 看起来「0dp 就在屏幕边上、拉到头才一半」。现在整行 wrap 内容，
                // 状态紧贴气泡外侧（我方在气泡左边、AI 在气泡右边）。
                if (!forAi) {
                    if (!drawnInSegments) {
                        LovmeReceiptLabel(state = state, forAi = forAi)
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    bubble()
                } else {
                    bubble()
                    Spacer(modifier = Modifier.width(4.dp))
                    if (!drawnInSegments) {
                        LovmeReceiptLabel(state = state, forAi = forAi)
                    }
                }
            }

        else -> Box(modifier = marked) { bubble() }
    }
}

/**
 * 给「这条 AI 消息在本机真正露过面」加登记。
 *
 * 判据是可见 + 在屏上稳定待够 [LovmeMessageReceiptLogic.READ_SETTLE_MS]：只按「被组合过」
 * 判定的话，打开聊天页瞬间可见的几十条历史会一起标成已读；按「划过即读」也不诚实。给一个
 * 短停留，既不跟着手指一路标过去，也不用引入滚动可见性框架。
 *
 * 标记本身幂等（DAO 里只有 `readAt = 0` 才写），重复触发不用去重。
 *
 * 显示开关关掉时**照样**登记：否则用户先关开关、过阵子再打开，会看到一片「已送达」而一条
 * 已读都没有，那份历史等于被自己关掉了。
 */
@Composable
internal fun lovmeMarkAiReadWhenVisible(
    chatId: String,
    messageTimestamp: Long,
): Modifier {
    val context = LocalContext.current
    val view = LocalView.current
    var onScreen by remember(chatId, messageTimestamp) { mutableStateOf(false) }

    LaunchedEffect(onScreen, chatId, messageTimestamp) {
        if (!onScreen) return@LaunchedEffect
        if (chatId.isBlank() || messageTimestamp <= 0L) return@LaunchedEffect
        delay(LovmeMessageReceiptLogic.READ_SETTLE_MS)
        MessageReceiptStore.markRead(
            context = context,
            chatId = chatId,
            messageTimestamp = messageTimestamp,
            sender = MessageReceiptStore.SENDER_AI,
        )
    }

    return Modifier.onGloballyPositioned { coords ->
        onScreen = coords.size.width > 0 &&
            coords.size.height > 0 &&
            view.isAttachedToWindow &&
            view.visibility == android.view.View.VISIBLE
    }
}
