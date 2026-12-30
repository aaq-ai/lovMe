
package com.ai.assistance.operit.ui.features.chat.components.style.bubble

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import com.ai.assistance.operit.ui.features.chat.components.segment.SereinOptionCardRow
import androidx.compose.ui.graphics.Color
import com.ai.assistance.operit.data.model.ChatMessage
import com.ai.assistance.operit.ui.features.chat.components.ChatMessageHeightMemory
import com.ai.assistance.operit.ui.features.chat.components.UserBubbleEntranceAnimation
import com.ai.assistance.operit.ui.features.chat.components.style.cursor.SummaryMessageComposable
import com.ai.assistance.operit.util.stream.Stream

/**
 * A composable function that renders chat messages in a bubble chat style.
 * Delegates to specialized composables based on message type.
 */
import com.ai.assistance.operit.core.chat.receipt.LovmeReceiptState
import com.ai.assistance.operit.core.chat.receipt.LovmeReceiptWrapped
import com.ai.assistance.operit.core.chat.receipt.LocalLovmeSegmentReceiptDrawn
import com.ai.assistance.operit.ui.theme.LocalThemePreferenceSnapshot
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.ai.assistance.operit.data.preferences.DisplayPreferencesManager

@Composable
fun BubbleStyleChatMessage(
    message: ChatMessage,
    userMessageColor: Color,
    aiMessageColor: Color,
    userTextColor: Color,
    aiTextColor: Color,
    systemMessageColor: Color,
    systemTextColor: Color,
    userMessageLiquidGlassEnabled: Boolean = false,
    userMessageWaterGlassEnabled: Boolean = false,
    aiMessageLiquidGlassEnabled: Boolean = false,
    aiMessageWaterGlassEnabled: Boolean = false,
    userBubbleImageStyle: BubbleImageStyleConfig? = null,
    aiBubbleImageStyle: BubbleImageStyleConfig? = null,
    bubbleUserRoundedCornersEnabled: Boolean = true,
    bubbleAiRoundedCornersEnabled: Boolean = true,
    bubbleUserContentPaddingLeft: Float = 12f,
    bubbleUserContentPaddingRight: Float = 12f,
    bubbleAiContentPaddingLeft: Float = 12f,
    bubbleAiContentPaddingRight: Float = 12f,
    initialThinkingExpanded: Boolean = false,
    allowExpandedThinkingFullHeight: Boolean = false,
    expandThinkToolsGroups: Boolean = false,
    forceShowThinkingProcess: Boolean = false,
    isHidden: Boolean = false,
    /** 五分钟内的连续用户文字只在组内第一条显示头部；默认 true 不改变其它调用方。 */
    showMessageHeader: Boolean = true,
    heightMemory: ChatMessageHeightMemory? = null,
    onDeleteMessage: ((Int) -> Unit)? = null,
    index: Int = -1,
    enableDialogs: Boolean = true,  // 新增参数：是否启用弹窗功能，默认启用
    onRoleAvatarLongPress: ((String) -> Unit)? = null,
    onEditSummary: ((ChatMessage) -> Unit)? = null,
    /** 长按消息内容（目前只有表情图需要，它自己吃了点击手势）打开消息菜单。 */
    onContentLongPress: (() -> Unit)? = null,
    /** 长按 AI 回复里的某一个正文/表情气泡，参数是那一段看得见的文字。 */
    onSegmentLongPress: ((String) -> Unit)? = null,
    /** 长按用户气泡里的转写正文。参数是音频路径和新正文。 */
    onEditVoiceTranscript: ((filePath: String, newText: String) -> Unit)? = null,
    /** 送达 / 已读：写 AI 已读要知道是哪条聊天，默认空串让别的调用点行为不变。 */
    chatId: String = "",
    /** 我方这条的状态；AI 侧已读走本机可见性，不由外面喂。 */
    userReceiptState: LovmeReceiptState = LovmeReceiptState.NONE,
    /** AI 这条的状态（已读 / 已送达）。 */
    aiReceiptState: LovmeReceiptState = LovmeReceiptState.NONE,
) {
    val lovmeSnapshot = LocalThemePreferenceSnapshot.current
    // 分条气泡开着时，状态由每段自己画（见 SegmentedAiMessageContent），
    // 外层这次只做已读登记，不重复画一份。
    val lovmeContext = LocalContext.current
    val lovmeSegmentedBubbleMode =
        DisplayPreferencesManager.getInstance(lovmeContext)
            .segmentedBubbleMode
            .collectAsState(initial = true)
            .value
    when (message.sender) {
        "user" -> {
            // 只有「用户刚发出去的那一条」播入场动画。历史消息、AI 消息、切会话后
            // 重新画出来的都走原样：UserBubbleEntranceAnimation 内部只认这次刚发出的
            // 时间戳，问过一次就不再是它了。
            UserBubbleEntranceAnimation(message = message) {
                LovmeReceiptWrapped(
                    chatId = chatId,
                    messageTimestamp = message.timestamp,
                    state = userReceiptState,
                    forAi = false,
                    positionKey = lovmeSnapshot.receiptUserPosition,
                ) {
                BubbleUserMessageComposable(
                    message = message,
                    backgroundColor = userMessageColor,
                    textColor = userTextColor,
                    showMessageHeader = showMessageHeader,
                    enableLiquidGlass = userMessageLiquidGlassEnabled,
                    enableWaterGlass = userMessageWaterGlassEnabled,
                    bubbleImageStyle = userBubbleImageStyle,
                    bubbleRoundedCornersEnabled = bubbleUserRoundedCornersEnabled,
                    bubbleContentPaddingLeft = bubbleUserContentPaddingLeft,
                    bubbleContentPaddingRight = bubbleUserContentPaddingRight,
                    enableDialogs = enableDialogs,
                    onStickerLongPress = onContentLongPress,
                    quotedAiBubbleColor = aiMessageColor,
                    onEditVoiceTranscript = onEditVoiceTranscript,
                    receiptState = userReceiptState,
                )
                }
            }
        }
        "ai" -> {
            CompositionLocalProvider(LocalLovmeSegmentReceiptDrawn provides lovmeSegmentedBubbleMode) {
            Column {
            LovmeReceiptWrapped(
                chatId = chatId,
                messageTimestamp = message.timestamp,
                state = aiReceiptState,
                forAi = true,
                positionKey = lovmeSnapshot.receiptAiPosition,
            ) {
            BubbleAiMessageComposable(
                message = message,
                backgroundColor = aiMessageColor,
                textColor = aiTextColor,
                enableLiquidGlass = aiMessageLiquidGlassEnabled,
                enableWaterGlass = aiMessageWaterGlassEnabled,
                bubbleImageStyle = aiBubbleImageStyle,
                bubbleRoundedCornersEnabled = bubbleAiRoundedCornersEnabled,
                bubbleContentPaddingLeft = bubbleAiContentPaddingLeft,
                bubbleContentPaddingRight = bubbleAiContentPaddingRight,
                initialThinkingExpanded = initialThinkingExpanded,
                allowExpandedThinkingFullHeight = allowExpandedThinkingFullHeight,
                expandThinkToolsGroups = expandThinkToolsGroups,
                forceShowThinkingProcess = forceShowThinkingProcess,
                isHidden = isHidden,
                heightMemory = heightMemory,
                enableDialogs = enableDialogs,
                onAvatarLongPressMention = onRoleAvatarLongPress,
                onSegmentLongPress = onSegmentLongPress,
                aiReceiptState = aiReceiptState,
            )
            }
            SereinOptionCardRow(
                message = message,
                bubbleColor = aiMessageColor,
                textColor = aiTextColor,
            )
            }
            }
        }
        "summary" -> {
            SummaryMessageComposable(
                message = message,
                backgroundColor = systemMessageColor.copy(alpha = 0.7f),
                textColor = systemTextColor,
                onDelete = {
                    if (index != -1) {
                        onDeleteMessage?.invoke(index)
                    }
                },
                enableDialog = enableDialogs,  // 传递弹窗启用状态
                onEdit = { editedMessage ->
                    onEditSummary?.invoke(editedMessage)
                }
            )
        }
    }
}
