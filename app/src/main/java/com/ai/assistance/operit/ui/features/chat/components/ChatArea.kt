package com.ai.assistance.operit.ui.features.chat.components

import android.widget.Toast
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ai.assistance.operit.R
import com.ai.assistance.operit.data.model.AiReference
import com.ai.assistance.operit.data.model.ChatMessage
import com.ai.assistance.operit.data.model.ChatMessageDisplayMode
import com.ai.assistance.operit.data.model.ChatMessageLocatorPreview
import com.ai.assistance.operit.data.model.UserStickerMarkup
import com.ai.assistance.operit.data.model.VoiceTranscriptMarkup
import com.ai.assistance.operit.core.chat.ReplyQuoteFormat

import androidx.compose.ui.window.PopupProperties

import androidx.compose.material.icons.filled.AutoFixHigh

import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Reply
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Summarize
import androidx.compose.ui.draw.alpha
import com.ai.assistance.operit.api.chat.llmprovider.MediaLinkParser
import com.ai.assistance.operit.plugins.chatmessage.ChatMessageMenuDialogRequest
import com.ai.assistance.operit.plugins.chatmessage.ChatMessageMenuItemDefinition
import com.ai.assistance.operit.plugins.chatmessage.ChatMessageMenuItemParams
import com.ai.assistance.operit.plugins.chatmessage.ChatMessageMenuItemRegistry
import com.ai.assistance.operit.ui.common.composedsl.ToolPkgComposeDslDialogHost
import com.ai.assistance.operit.ui.common.icons.MaterialIconNameResolver
import com.ai.assistance.operit.ui.common.markdown.markdownToPlainTextForCopy
import com.ai.assistance.operit.ui.features.chat.components.segment.AiMessageSegmenter
import com.ai.assistance.operit.ui.features.chat.components.segment.LocalStickerAnimationEnabled
import com.ai.assistance.operit.ui.features.chat.components.segment.StickerViewportContext
import com.ai.assistance.operit.ui.features.chat.components.segment.LocalStickerViewport
import com.ai.assistance.operit.ui.features.chat.components.segment.STICKERS_ANIMATE_LAST_MESSAGES
import com.ai.assistance.operit.ui.features.chat.components.style.cursor.CursorStyleChatMessage
import com.ai.assistance.operit.ui.features.chat.components.style.bubble.BUBBLE_SIDE_AI_TO_USER_GAP_DP
import com.ai.assistance.operit.ui.features.chat.components.style.bubble.BubbleImageStyleConfig
import com.ai.assistance.operit.ui.features.chat.components.style.bubble.shouldAddSideAiToUserGap
import com.ai.assistance.operit.ui.features.chat.components.style.bubble.BubbleStyleChatMessage
import com.ai.assistance.operit.ui.theme.LocalThemePreferenceSnapshot
import com.ai.assistance.operit.util.AppLogger
import com.ai.assistance.operit.util.ChatMarkupRegex
import com.ai.assistance.operit.util.LatexMathMlConverter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.ai.assistance.operit.core.chat.receipt.LovmeReceiptState

/**
 * 清理复制文本中的内部标记，保留Markdown格式和纯文本内容
 */
internal fun cleanMessageContentForCopy(content: String): String {
    return content
        // Provider元数据必须保留在消息中供后续轮次使用，但不能暴露在复制内容中
        .let(ChatMarkupRegex::removeGeminiThoughtSignatureMeta)
        .let(ChatMarkupRegex::removeOpenAiResponsesProtocolMeta)
        // 移除状态标签
        .replace(ChatMarkupRegex.statusTag, "")
        .replace(ChatMarkupRegex.statusSelfClosingTag, "")
        // 移除思考标签（包括 <think> 和 <thinking>）
        .replace(ChatMarkupRegex.thinkTag, "")
        .replace(ChatMarkupRegex.thinkSelfClosingTag, "")
        // 移除搜索来源标签
        .replace(ChatMarkupRegex.searchTag, "")
        .replace(ChatMarkupRegex.searchSelfClosingTag, "")
        // 移除工具标签
        .replace(ChatMarkupRegex.toolTag, "")
        .replace(ChatMarkupRegex.toolSelfClosingTag, "")
        // 移除工具结果标签
        .replace(ChatMarkupRegex.toolResultTag, "")
        .replace(ChatMarkupRegex.toolResultSelfClosingTag, "")
        // 移除emotion标签
        .replace(ChatMarkupRegex.emotionTag, "")
        // 移除附件与工作区上下文
        .replace(ChatMarkupRegex.workspaceAttachmentTag, "")
        .replace(ChatMarkupRegex.attachmentTag, "")
        .replace(ChatMarkupRegex.attachmentSelfClosingTag, "")
        // 移除多媒体链接标签
        .let(MediaLinkParser::removeImageLinks)
        .let(MediaLinkParser::removeMediaLinks)
        // AI 语音条标签：复制文本时只留朗读文字，不把 XML 带出去
        .let(AiMessageSegmenter::stripVoiceTags)
        // 分条标记：纯文本与 Markdown 页换成一个空行，代码块与行内代码里的保留
        .let(AiMessageSegmenter::blankLineBubbleBreaks)
        .trim()
}

/** 保留结构化标记用于复制，同时移除供应商协议元数据。 */
internal fun cleanMessageContentForXmlCopy(content: String): String {
    return content
        .let(ChatMarkupRegex::removeGeminiThoughtSignatureMeta)
        .let(ChatMarkupRegex::removeOpenAiResponsesProtocolMeta)
        .trim()
}

internal data class MessageCopyContent(
    val markdownSource: String,
    val xmlSource: String,
)

internal suspend fun buildSelectedMessagesPlainText(
    messages: List<ChatMessage>,
    markdownToPlainText: suspend (String) -> String,
): String {
    return messages
        .filter { message -> message.sender == "user" || message.sender == "ai" }
        .filterNot(::isHiddenUserPlaceholder)
        .mapNotNull { message ->
            markdownToPlainText(cleanMessageContentForCopy(message.content))
                .trim()
                .takeIf(String::isNotEmpty)
        }
        .joinToString("\n\n")
}

private fun isHiddenUserPlaceholder(message: ChatMessage): Boolean {
    return message.sender == "user" &&
        message.displayMode == ChatMessageDisplayMode.HIDDEN_PLACEHOLDER
}

enum class ChatStyle {
    CURSOR,
    BUBBLE
}

@Composable
fun ChatArea(
    chatHistory: List<ChatMessage>,
    currentChatId: String,
    scrollState: ScrollState,
    aiReferences: List<AiReference> = emptyList(),
    isLoading: Boolean,
    enableDialogs: Boolean = true,
    userMessageColor: Color,
    aiMessageColor: Color,
    userTextColor: Color,
    aiTextColor: Color,
    systemMessageColor: Color,
    systemTextColor: Color,
    thinkingBackgroundColor: Color,
    thinkingTextColor: Color,
    hasBackgroundImage: Boolean = false,
    modifier: Modifier = Modifier,
    onSelectMessageToEdit: ((Int, ChatMessage, String) -> Unit)? = null,
    onCopyMessage: ((ChatMessage) -> Unit)? = null,
    onDeleteMessage: ((Int) -> Unit)? = null,
    onDeleteCurrentMessageVariant: ((Int) -> Unit)? = null,
    onDeleteMessagesFrom: ((Int) -> Unit)? = null,
    onRollbackToMessage: ((ChatMessage) -> Unit)? = null, // 回滚到指定消息的回调（直接传被点击的那条消息）
    onRegenerateMessage: ((ChatMessage) -> Unit)? = null,
    onSwitchMessageVariant: ((Int, Int) -> Unit)? = null,
    onSpeakMessage: ((String) -> Unit)? = null, // 添加朗读回调参数
    onAutoReadMessage: ((String) -> Unit)? = null, // 添加自动朗读回调参数
    onReplyToMessage: ((ChatMessage) -> Unit)? = null, // 添加回复回调参数
    onToggleFavoriteMessage: ((Long, Boolean) -> Unit)? = null,
    onCreateBranch: ((Long) -> Unit)? = null, // 添加创建分支回调参数
    onInsertSummary: ((ChatMessage) -> Unit)? = null, // 添加插入总结回调参数
    onMentionRoleFromAvatar: ((String) -> Unit)? = null, // 长按角色头像提及
    /** 长按气泡里的转写正文。参数是消息时间戳、音频路径、新正文。 */
    onCorrectVoiceTranscript: ((timestamp: Long, filePath: String, newText: String) -> Unit)? = null,
    autoScrollToBottom: Boolean = true,
    onAutoScrollToBottomChange: ((Boolean) -> Unit)? = null,
    hasOlderDisplayHistory: Boolean = false,
    hasNewerDisplayHistory: Boolean = false,
    isLoadingDisplayWindow: Boolean = false,
    onLoadOlderDisplayWindow: (() -> Unit)? = null,
    onLoadNewerDisplayWindow: (() -> Unit)? = null,
    onShowLatestDisplayWindow: (() -> Unit)? = null,
    loadMessageLocatorEntries: (suspend (String, String) -> List<ChatMessageLocatorPreview>)? = null,
    /** 会话消息总数，给定位进度条算分母。只走索引计数，不读消息正文。 */
    countMessagesForChat: (suspend (String) -> Int)? = null,
    /** 会话里不晚于给定时间戳的消息条数，给定位进度条算当前消息位置。 */
    countMessagesUpTo: (suspend (String, Long) -> Int)? = null,
    onRevealMessageForLocator: (suspend (Long) -> Boolean)? = null,
    topPadding: Dp = 0.dp,
    bottomPadding: Dp = 0.dp,
    chatStyle: ChatStyle = ChatStyle.CURSOR, // 新增参数，默认为CURSOR风格
    cursorUserBubbleLiquidGlass: Boolean = false,
    cursorUserBubbleWaterGlass: Boolean = false,
    bubbleUserBubbleLiquidGlass: Boolean = false,
    bubbleUserBubbleWaterGlass: Boolean = false,
    bubbleAiBubbleLiquidGlass: Boolean = false,
    bubbleAiBubbleWaterGlass: Boolean = false,
    isMultiSelectMode: Boolean = false, // 是否处于多选模式
    selectedMessageIndices: Set<Int> = emptySet(), // 已选中的消息索引集合
    onToggleMultiSelectMode: ((Int?) -> Unit)? = null, // 切换多选模式的回调，可传入要初始选中的消息索引
    onToggleMessageSelection: ((Int) -> Unit)? = null, // 切换消息选中状态的回调
    horizontalPadding: Dp = 16.dp, // 水平内边距，可自定义
    bubbleUserImageStyle: BubbleImageStyleConfig? = null,
    bubbleAiImageStyle: BubbleImageStyleConfig? = null,
    bubbleUserRoundedCornersEnabled: Boolean = true,
    bubbleAiRoundedCornersEnabled: Boolean = true,
    bubbleUserContentPaddingLeft: Float = 12f,
    bubbleUserContentPaddingRight: Float = 12f,
    bubbleAiContentPaddingLeft: Float = 12f,
    bubbleAiContentPaddingRight: Float = 12f,
    showChatFloatingDotsAnimation: Boolean = true,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    // 送达 / 已读：整个聊天一次订阅，不在每条消息里各开一个流——这里是 Column +
    // verticalScroll，不是 LazyColumn，逐条订阅会在打开聊天页时开出一屏的流。
    val lovmeReceipts: Map<Long, com.ai.assistance.operit.data.model.MessageReceiptEntity> =
        remember(currentChatId) {
            com.ai.assistance.operit.core.chat.receipt.MessageReceiptStore
                .observeChat(context, currentChatId)
        }.collectAsState(initial = emptyMap()).value
    // AI 语音条选音色：当前聊天的角色卡 ID（按 chat.characterCardName 再查卡 ID）。
    // 查不到就 null，语音条跟随默认音色。
    var aiVoiceCardId by remember(currentChatId) { mutableStateOf<String?>(null) }
    LaunchedEffect(currentChatId) {
        aiVoiceCardId =
            withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    val chat =
                        com.ai.assistance.operit.data.db.AppDatabase.getDatabase(context)
                            .chatDao()
                            .getChatById(currentChatId)
                    val cardName = chat?.characterCardName?.trim()?.takeIf { it.isNotBlank() }
                    if (cardName == null) null
                    else
                        com.ai.assistance.operit.data.preferences.CharacterCardManager
                            .getInstance(context)
                            .findCharacterCardByName(cardName)
                            ?.id
                            ?.takeIf { it.isNotBlank() }
                }.getOrNull()
            }
    }
    val themeSnapshot = LocalThemePreferenceSnapshot.current
    val showMessageTokenStats = themeSnapshot.showMessageTokenStats
    val showMessageTimingStats = themeSnapshot.showMessageTimingStats
    val showMessageTokenSpeed = themeSnapshot.showMessageTokenSpeed
    val showMessageTimestamp = themeSnapshot.showMessageTimestamp
    var viewportHeightPx by remember { mutableStateOf(0) }
    // 传给导航器的是「取当前高度」的函数，不是高度本身。
    //
    // 传值会让导航器每帧重组：键盘弹出/收起时 IME inset 每帧变一次，容器高度跟着
    // 每帧变，而导航器的 LaunchedEffect 键里带着它——每帧取消并重启一次居中定位。
    // 而 ChatArea 内部是 Column + verticalScroll（不是 LazyColumn），重组没有按需
    // 裁剪，等于每帧把窗口里所有气泡重新组合一遍（实测 380 条的会话 99th 105ms）。
    // 包成函数之后，高度只在 effect 内部、在布局高度真的被用到时读。
    val viewportHeightProvider =
        remember { { viewportHeightPx } }
    // 每条消息的屏幕位置。改成普通 map：布局回调里写它不再触发重组。
    // 原先用 mutableStateMapOf，而这份表只在布局时写入（每次布局全表写一遍），
    // 任何一次重排——加载更早的消息、键盘弹起——都会把它写成“变过了”，
    // 于是读这份表的地方跟着重组，重排又触发下一轮写入。
    val messageAnchors = remember(currentChatId) { mutableMapOf<Long, ChatScrollMessageAnchor>() }
    // 锚点集合的版本号。写入 map 时一起加一，需要感知“锚点变了”的地方读它；
    // 同一帧里连续写多次只会触发一次重组。
    var anchorsVersion by remember(currentChatId) { mutableStateOf(0) }
    var pendingJumpToMessageTimestamp by remember(currentChatId) { mutableStateOf<Long?>(null) }
    // 进入对话或从其他应用内页面返回时，要对最新消息末尾做一次定位。
    // 组合被销毁重建时它恢复为 true，键盘、弹窗和流式分段不会重建这段组合，不会触发它。
    var pendingEntryPositionToLatest by remember(currentChatId) { mutableStateOf(true) }
    val lastMessage = chatHistory.lastOrNull()
    val pendingTargetAnchor =
        remember(pendingJumpToMessageTimestamp, anchorsVersion) {
            pendingJumpToMessageTimestamp?.let { targetTimestamp -> messageAnchors[targetTimestamp] }
        }
    var hasLastAiMessageStartedStreaming by remember(lastMessage?.timestamp) {
        mutableStateOf(lastMessage?.run { sender == "ai" && content.isNotBlank() } == true)
    }

    val messagesCount = chatHistory.size
    LaunchedEffect(currentChatId, chatHistory.isEmpty()) {
        if (chatHistory.isEmpty()) {
            pendingJumpToMessageTimestamp = null
        }
    }

    val lastMessageContentLength = lastMessage?.content?.length
    LaunchedEffect(
        autoScrollToBottom,
        messagesCount,
        hasNewerDisplayHistory,
        isLoadingDisplayWindow,
        lastMessageContentLength,
    ) {
        if (!autoScrollToBottom) {
            // 用户上滑或明确跳到旧消息后，取消尚未完成的一次性进入定位，避免把阅读位置拉回底部。
            pendingEntryPositionToLatest = false
        }
        val wantsLatestEnd = autoScrollToBottom || pendingEntryPositionToLatest
        if (wantsLatestEnd) {
            if (hasNewerDisplayHistory) {
                // 显示窗口还没停在最新页：先切到最新窗口，等窗口就绪后再定位，
                // 加载途中不要拿旧窗口的最后一条当目标。
                if (!isLoadingDisplayWindow && onShowLatestDisplayWindow != null) {
                    onShowLatestDisplayWindow.invoke()
                }
            } else if (messagesCount > 0) {
                pendingJumpToMessageTimestamp = lastMessage?.timestamp
            }
        }
    }

    LaunchedEffect(
        pendingJumpToMessageTimestamp,
        messagesCount,
        chatHistory.firstOrNull()?.timestamp,
        chatHistory.lastOrNull()?.timestamp,
        pendingTargetAnchor,
        scrollState.maxValue,
    ) {
        val targetTimestamp = pendingJumpToMessageTimestamp ?: return@LaunchedEffect
        val targetIndex = chatHistory.indexOfFirst { it.timestamp == targetTimestamp }
        if (targetIndex < 0) {
            return@LaunchedEffect
        }

        val targetAnchor = pendingTargetAnchor ?: return@LaunchedEffect
        val isActualLatestMessage = targetIndex == messagesCount - 1 && !hasNewerDisplayHistory
        onAutoScrollToBottomChange?.invoke(isActualLatestMessage)

        if (targetIndex == messagesCount - 1) {
            if (scrollState.isScrollInProgress) {
                pendingJumpToMessageTimestamp = null
                pendingEntryPositionToLatest = false
                return@LaunchedEffect
            }
            if (pendingEntryPositionToLatest) {
                // 进入/返回对话的一次性定位：不要求当前偏移在底部，直接对齐到最新消息末尾。
                scrollState.scrollTo(scrollState.maxValue)
            } else {
                // 流式输出期间每来一段内容都会走到这里。用户已经上滑时不要抢滚动，
                // 否则手指拖不动；位置也只做无动画对齐，避免持续动画造成整页抖动。
                val atBottom = scrollState.value >= scrollState.maxValue - BottomFollowTolerancePx
                if (!atBottom) {
                    pendingJumpToMessageTimestamp = null
                    return@LaunchedEffect
                }
                scrollState.scrollTo(scrollState.maxValue)
            }
        } else {
            val targetOffset =
                targetAnchor.absoluteTopPx.roundToInt().coerceIn(0, scrollState.maxValue)
            scrollState.animateScrollTo(targetOffset)
        }
        pendingEntryPositionToLatest = false
        pendingJumpToMessageTimestamp = null
    }

    LaunchedEffect(lastMessage?.timestamp, lastMessage?.contentStream) {
        val lastAiMessageHasStaticContent =
            lastMessage?.let { it.sender == "ai" && it.content.isNotBlank() } == true
        hasLastAiMessageStartedStreaming = lastAiMessageHasStaticContent

        val shouldAwaitFirstChunk =
            lastMessage?.let {
                it.sender == "ai" && it.content.isBlank() && it.contentStream != null
            } == true
        val stream = lastMessage?.contentStream

        if (!lastAiMessageHasStaticContent && shouldAwaitFirstChunk && stream != null) {
            stream.collect { chunk ->
                if (!hasLastAiMessageStartedStreaming && chunk.isNotEmpty()) {
                    hasLastAiMessageStartedStreaming = true
                }
            }
        }
    }

    LaunchedEffect(
        messagesCount,
        chatHistory.firstOrNull()?.timestamp,
        chatHistory.lastOrNull()?.timestamp,
    ) {
        val visibleTimestamps = chatHistory.mapTo(mutableSetOf()) { it.timestamp }
        val removed =
            messageAnchors.keys
                .filterNot { it in visibleTimestamps }
        if (removed.isNotEmpty()) {
            removed.forEach(messageAnchors::remove)
            anchorsVersion++
        }
    }

    val isLatestMessageVisible = messagesCount > 0 && !hasNewerDisplayHistory
    val showLoadingIndicator =
        isLatestMessageVisible &&
            isLoading &&
            (
                lastMessage?.sender == "user" ||
                    lastMessage?.let {
                        it.sender == "ai" &&
                            it.content.isBlank() &&
                            !hasLastAiMessageStartedStreaming
                    } == true
            )
    val shouldHideLastAiMessage =
        isLatestMessageVisible &&
            showLoadingIndicator &&
            chatStyle == ChatStyle.BUBBLE &&
            lastMessage?.sender == "ai"
    androidx.compose.runtime.CompositionLocalProvider(
        com.ai.assistance.operit.core.chat.voice.LocalAiVoiceCardId provides aiVoiceCardId
    ) {
        Box(
        modifier =
            modifier
                .background(Color.Transparent)
                .onGloballyPositioned { coordinates ->
                    viewportHeightPx = coordinates.size.height
                },
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPadding)
                    .verticalScroll(scrollState)
                    .background(Color.Transparent)
                    .padding(top = topPadding, bottom = bottomPadding),
        ) {
            if (hasOlderDisplayHistory) {
                Text(
                    text = stringResource(id = R.string.load_more_history),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                pendingEntryPositionToLatest = false
                                onAutoScrollToBottomChange?.invoke(false)
                                if (!isLoadingDisplayWindow) {
                                    onLoadOlderDisplayWindow?.invoke()
                                }
                            }
                            .padding(vertical = 16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.Gray,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(4.dp))
            }

            // 只有最近几条消息里的表情让它动：动图不进内存缓存、不按显示尺寸解码，
            // 而且自己不会停，历史里每个都动的话一屏几十个动画一起跑。
            val animatedStickerFromIndex = messagesCount - STICKERS_ANIMATE_LAST_MESSAGES
            // 五分钟内连续的用户文字只显示第一条的头部。整张列表先算一遍再逐条取：
            // 判断要用到「组起点」，逐条各自判断会退化成比较相邻两条。
            val userMessageShowHeader =
                remember(chatHistory) { UserMessageGrouping.computeShowHeader(chatHistory) }
            val timestampKeyOccurrences = mutableMapOf<Long, Int>()
            chatHistory.forEachIndexed { actualIndex, message ->
                val isLastAiMessage = actualIndex == messagesCount - 1 && message.sender == "ai"
                val shouldHide = shouldHideLastAiMessage && isLastAiMessage
                val timestampKeyOccurrence = timestampKeyOccurrences[message.timestamp] ?: 0
                timestampKeyOccurrences[message.timestamp] = timestampKeyOccurrence + 1
                // 关闭宽布局的侧排气泡：只在 AI 最后一条到紧接用户第一条之间多留 8dp。
                // 同轮 AI 分段、连续用户消息和用户到 AI 的反向间距都保持原样。
                val sideLayoutAiToUserGap =
                    shouldAddSideAiToUserGap(
                        isBubbleStyle = chatStyle == ChatStyle.BUBBLE,
                        wideLayoutEnabled = themeSnapshot.bubbleWideLayoutEnabled,
                        sender = message.sender,
                        nextSender = chatHistory.getOrNull(actualIndex + 1)?.sender,
                    )

                // 我方状态从它后面那条 AI 回复推；AI 状态的已读读旁挂表。
                val lovmeUserReceipt =
                    if (message.sender == com.ai.assistance.operit.core.chat.receipt.MessageReceiptStore.SENDER_USER)
                        com.ai.assistance.operit.core.chat.receipt.LovmeMessageReceiptLogic
                            .userStateAt(chatHistory, actualIndex)
                    else com.ai.assistance.operit.core.chat.receipt.LovmeReceiptState.NONE
                val lovmeAiReceipt =
                    if (message.sender == com.ai.assistance.operit.core.chat.receipt.MessageReceiptStore.SENDER_AI) {
                        if ((lovmeReceipts[message.timestamp]?.readAt ?: 0L) > 0L)
                            com.ai.assistance.operit.core.chat.receipt.LovmeReceiptState.READ
                        else com.ai.assistance.operit.core.chat.receipt.LovmeReceiptState.DELIVERED
                    } else com.ai.assistance.operit.core.chat.receipt.LovmeReceiptState.NONE

                // 「屏幕中间」：上一条气泡下方、本条头像上方，所以画在本条之前。
                // 一组只在首段前画一次，判据沿用头像行那一个，两处用两套判据会错开半组。
                val lovmeMiddleForAi =
                    message.sender == com.ai.assistance.operit.core.chat.receipt.MessageReceiptStore.SENDER_AI
                if (com.ai.assistance.operit.core.chat.receipt.lovmeResolveReceiptPosition(
                        if (lovmeMiddleForAi) themeSnapshot.receiptAiPosition else themeSnapshot.receiptUserPosition
                    ) == com.ai.assistance.operit.core.chat.receipt.LovmeReceiptPosition.SCREEN_MIDDLE &&
                    com.ai.assistance.operit.core.chat.receipt.LovmeMessageReceiptLogic
                        .isGroupHead(chatHistory, actualIndex)
                ) {
                    com.ai.assistance.operit.core.chat.receipt.LovmeReceiptLabel(
                        state = if (lovmeMiddleForAi) lovmeAiReceipt else lovmeUserReceipt,
                        forAi = lovmeMiddleForAi,
                        modifier = Modifier.padding(start = 16.dp, bottom = 2.dp),
                    )
                }

                key(message.timestamp, timestampKeyOccurrence) {
                    Box(
                        modifier =
                            Modifier
                                .padding(
                                    bottom =
                                        if (sideLayoutAiToUserGap) {
                                            BUBBLE_SIDE_AI_TO_USER_GAP_DP.dp
                                        } else {
                                            0.dp
                                        },
                                )
                                .onGloballyPositioned { coordinates ->
                                    val anchor =
                                        ChatScrollMessageAnchor(
                                            absoluteTopPx = coordinates.positionInParent().y,
                                            heightPx = coordinates.size.height,
                                        )
                                    // 位置没变就不弄脏版本号。滚动和无关的重组会把这里调用很多次，
                                    // 每次都当“变了”的话，版本号会白白推动下游重组。
                                    if (messageAnchors.put(message.timestamp, anchor) != anchor) {
                                        anchorsVersion++
                                    }
                                },
                    ) {
                        // 表情判断自己还在不在可视区里要用到三样东西：这条消息在内容
                        // 坐标里的顶部、聊天可视区多高、现在滚到哪。前两样在别处已经算好
                        // 了，这里只是把它们和滚动偏移一起递给表情。
                        //
                        // 传的是读取函数而不是数值：滚动时 scrollState.value 每一像素都在
                        // 变，如果把它当 CompositionLocal 的值传下去，整份消息列表会跟着
                        // 逐个重组。包成函数之后，值只在表情自己 derivedStateOf 里被读，
                        // 重组范围就锁在那一个表情上。
                        val isLatestStickerMessage = actualIndex == messagesCount - 1
                        val stickerViewport =
                            remember(message.timestamp, isLatestStickerMessage) {
                                StickerViewportContext(
                                    messageTopPx = {
                                        messageAnchors[message.timestamp]?.absoluteTopPx ?: 0f
                                    },
                                    viewportHeightPx = { viewportHeightPx },
                                    scrollOffsetPx = { scrollState.value },
                                    isLatestMessage = isLatestStickerMessage,
                                )
                            }
                        CompositionLocalProvider(
                            LocalStickerAnimationEnabled provides (actualIndex >= animatedStickerFromIndex),
                            LocalStickerViewport provides stickerViewport,
                        ) {
                            MessageItem(
                                index = actualIndex,
                                currentChatId = currentChatId,
                                message = message,
                                showMessageHeader =
                                    userMessageShowHeader.getOrElse(actualIndex) { true },
                                enableDialogs = enableDialogs,
                                userMessageColor = userMessageColor,
                                aiMessageColor = aiMessageColor,
                                userTextColor = userTextColor,
                                aiTextColor = aiTextColor,
                                systemMessageColor = systemMessageColor,
                                systemTextColor = systemTextColor,
                                thinkingBackgroundColor = thinkingBackgroundColor,
                                thinkingTextColor = thinkingTextColor,
                                onSelectMessageToEdit = onSelectMessageToEdit,
                                onCopyMessage = onCopyMessage,
                                onDeleteMessage = onDeleteMessage,
                                onDeleteCurrentMessageVariant = onDeleteCurrentMessageVariant,
                                onDeleteMessagesFrom = onDeleteMessagesFrom,
                                onRollbackToMessage = onRollbackToMessage,
                                onRegenerateMessage = onRegenerateMessage,
                                onSwitchMessageVariant = onSwitchMessageVariant,
                                onSpeakMessage = onSpeakMessage,
                                onReplyToMessage = onReplyToMessage,
                                onToggleFavoriteMessage = onToggleFavoriteMessage,
                                onCreateBranch = onCreateBranch,
                                onInsertSummary = onInsertSummary,
                                onMentionRoleFromAvatar = onMentionRoleFromAvatar,
                                onCorrectVoiceTranscript = onCorrectVoiceTranscript,
                                chatStyle = chatStyle,
                                showMessageTokenStats = showMessageTokenStats,
                                showMessageTimingStats = showMessageTimingStats,
                                showMessageTokenSpeed = showMessageTokenSpeed,
                                showMessageTimestamp = showMessageTimestamp,
                                cursorUserBubbleLiquidGlass = cursorUserBubbleLiquidGlass,
                                cursorUserBubbleWaterGlass = cursorUserBubbleWaterGlass,
                                bubbleUserBubbleLiquidGlass = bubbleUserBubbleLiquidGlass,
                                bubbleUserBubbleWaterGlass = bubbleUserBubbleWaterGlass,
                                bubbleAiBubbleLiquidGlass = bubbleAiBubbleLiquidGlass,
                                bubbleAiBubbleWaterGlass = bubbleAiBubbleWaterGlass,
                                isHidden = shouldHide,
                                isMultiSelectMode = isMultiSelectMode,
                                isSelected = selectedMessageIndices.contains(actualIndex),
                                onToggleSelection = { onToggleMessageSelection?.invoke(actualIndex) },
                                onToggleMultiSelectMode = onToggleMultiSelectMode,
                                messageIndex = actualIndex,
                                bubbleUserImageStyle = bubbleUserImageStyle,
                                bubbleAiImageStyle = bubbleAiImageStyle,
                                bubbleUserRoundedCornersEnabled = bubbleUserRoundedCornersEnabled,
                                bubbleAiRoundedCornersEnabled = bubbleAiRoundedCornersEnabled,
                                bubbleUserContentPaddingLeft = bubbleUserContentPaddingLeft,
                                bubbleUserContentPaddingRight = bubbleUserContentPaddingRight,
                                bubbleAiContentPaddingLeft = bubbleAiContentPaddingLeft,
                                bubbleAiContentPaddingRight = bubbleAiContentPaddingRight,
                                chatId = currentChatId,
                                userReceiptState = lovmeUserReceipt,
                                aiReceiptState = lovmeAiReceipt,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
            }

            if (hasNewerDisplayHistory) {
                Text(
                    text = stringResource(id = R.string.load_newer_history),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (!isLoadingDisplayWindow) {
                                    onLoadNewerDisplayWindow?.invoke()
                                }
                            }
                            .padding(vertical = 16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.Gray,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(4.dp))
            }

            if (showLoadingIndicator) {
                when (chatStyle) {
                    ChatStyle.BUBBLE -> {
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 0.dp)
                                    .offset(y = (-24).dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.padding(start = 16.dp)) {
                                    if (showChatFloatingDotsAnimation) {
                                        LoadingDotsIndicator(aiTextColor)
                                    }
                                }
                                // AI 正在出字这一段就是「输入中」：复用这一份现成的
                                // showLoadingIndicator，不另造一套流式状态，也不轮询模型。
                                if (themeSnapshot.receiptShowAiStatus) {
                                    com.ai.assistance.operit.core.chat.receipt.LovmeReceiptLabel(
                                        state = com.ai.assistance.operit.core.chat.receipt
                                            .LovmeReceiptState.TYPING,
                                        forAi = true,
                                        modifier = Modifier.padding(start = 6.dp),
                                        color = aiTextColor.copy(alpha = 0.6f),
                                    )
                                }
                            }
                        }
                    }

                    ChatStyle.CURSOR -> {
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 0.dp),
                        ) {
                            Box(modifier = Modifier.padding(start = 16.dp)) {
                                if (showChatFloatingDotsAnimation) {
                                    LoadingDotsIndicator(aiTextColor)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }

        ChatScrollNavigator(
            chatHistory = chatHistory,
            currentChatId = currentChatId,
            scrollState = scrollState,
            messageAnchors = messageAnchors,
            anchorsVersion = anchorsVersion,
            viewportHeightPx = viewportHeightProvider,
            autoScrollToBottom = autoScrollToBottom,
            hasNewerDisplayHistory = hasNewerDisplayHistory,
            loadLocatorEntries = loadMessageLocatorEntries,
            countMessagesForChat = countMessagesForChat,
            countMessagesUpTo = countMessagesUpTo,
            onRequestLatestMessages = onShowLatestDisplayWindow,
            onAutoScrollToBottomChange = onAutoScrollToBottomChange,
            onToggleFavoriteMessage = onToggleFavoriteMessage,
            onJumpToMessageTimestamp = { targetTimestamp ->
                pendingEntryPositionToLatest = false
                pendingJumpToMessageTimestamp = targetTimestamp
                val targetIndex = chatHistory.indexOfFirst { it.timestamp == targetTimestamp }
                if (targetIndex >= 0) {
                    val isActualLatestMessage =
                        targetIndex == messagesCount - 1 && !hasNewerDisplayHistory
                    onAutoScrollToBottomChange?.invoke(isActualLatestMessage)
                } else if (onRevealMessageForLocator != null) {
                    onAutoScrollToBottomChange?.invoke(false)
                    coroutineScope.launch {
                        val didReveal = onRevealMessageForLocator.invoke(targetTimestamp)
                        if (
                            !didReveal &&
                            pendingJumpToMessageTimestamp == targetTimestamp &&
                            chatHistory.none { it.timestamp == targetTimestamp }
                        ) {
                            pendingJumpToMessageTimestamp = null
                        }
                    }
                } else {
                    pendingJumpToMessageTimestamp = null
                }
            },
            onJumpToMessage = { targetIndex ->
                chatHistory.getOrNull(targetIndex)?.let { targetMessage ->
                    pendingEntryPositionToLatest = false
                    val isActualLatestMessage =
                        targetIndex == messagesCount - 1 && !hasNewerDisplayHistory
                    onAutoScrollToBottomChange?.invoke(isActualLatestMessage)
                    pendingJumpToMessageTimestamp = targetMessage.timestamp
                }
            },
            modifier =
                Modifier
                    .align(Alignment.CenterEnd)
                    .offset(y = (-56).dp)
                    .padding(end = 10.dp),
        )
    }
}
    }

/** 单个消息项组件 将消息渲染逻辑提取到单独的组件，减少重组范围 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageItem(
    index: Int,
    currentChatId: String,
    message: ChatMessage,
    enableDialogs: Boolean,
    userMessageColor: Color,
    aiMessageColor: Color,
    userTextColor: Color,
    aiTextColor: Color,
    systemMessageColor: Color,
    systemTextColor: Color,
    thinkingBackgroundColor: Color,
    thinkingTextColor: Color,
    onSelectMessageToEdit: ((Int, ChatMessage, String) -> Unit)?,
    onCopyMessage: ((ChatMessage) -> Unit)?,
    onDeleteMessage: ((Int) -> Unit)?,
    onDeleteCurrentMessageVariant: ((Int) -> Unit)?,
    onDeleteMessagesFrom: ((Int) -> Unit)?,
    onRollbackToMessage: ((ChatMessage) -> Unit)? = null, // 回滚到指定消息的回调（直接传被点击的那条消息）
    onRegenerateMessage: ((ChatMessage) -> Unit)? = null,
    onSwitchMessageVariant: ((Int, Int) -> Unit)? = null,
    onSpeakMessage: ((String) -> Unit)? = null, // 添加朗读回调
    onReplyToMessage: ((ChatMessage) -> Unit)? = null, // 添加回复回调
    onToggleFavoriteMessage: ((Long, Boolean) -> Unit)? = null,
    onCreateBranch: ((Long) -> Unit)? = null, // 添加创建分支回调
    onInsertSummary: ((ChatMessage) -> Unit)? = null, // 添加插入总结回调
    onMentionRoleFromAvatar: ((String) -> Unit)? = null, // 长按角色头像提及
    onCorrectVoiceTranscript: ((timestamp: Long, filePath: String, newText: String) -> Unit)? = null,
    chatStyle: ChatStyle, // 新增参数
    showMessageTokenStats: Boolean = false,
    showMessageTimingStats: Boolean = false,
    showMessageTokenSpeed: Boolean = false,
    showMessageTimestamp: Boolean = false,
    cursorUserBubbleLiquidGlass: Boolean = false,
    cursorUserBubbleWaterGlass: Boolean = false,
    bubbleUserBubbleLiquidGlass: Boolean = false,
    bubbleUserBubbleWaterGlass: Boolean = false,
    bubbleAiBubbleLiquidGlass: Boolean = false,
    bubbleAiBubbleWaterGlass: Boolean = false,
    isHidden: Boolean = false, // 新增参数控制隐藏
    isMultiSelectMode: Boolean = false, // 是否处于多选模式
    isSelected: Boolean = false, // 是否被选中
    onToggleSelection: (() -> Unit)? = null, // 切换选中状态的回调
    onToggleMultiSelectMode: ((Int?) -> Unit)? = null, // 切换多选模式的回调，可传入要初始选中的消息索引
    messageIndex: Int, // 消息索引，用于进入多选时自动选中
    bubbleUserImageStyle: BubbleImageStyleConfig? = null,
    bubbleAiImageStyle: BubbleImageStyleConfig? = null,
    bubbleUserRoundedCornersEnabled: Boolean = true,
    bubbleAiRoundedCornersEnabled: Boolean = true,
    bubbleUserContentPaddingLeft: Float = 12f,
    bubbleUserContentPaddingRight: Float = 12f,
    bubbleAiContentPaddingLeft: Float = 12f,
    bubbleAiContentPaddingRight: Float = 12f,
    /**
     * 这条消息要不要显示自己的头部（头像、名字、日期时间）。
     *
     * 五分钟内的连续用户文字只有组内第一条为 true。默认 true，其它调用方和
     * 非用户消息的行为一字不变。
     */
    showMessageHeader: Boolean = true,
    /** 送达 / 已读：写 AI 已读要知道是哪条聊天。 */
    chatId: String = "",
    userReceiptState: LovmeReceiptState = LovmeReceiptState.NONE,
    aiReceiptState: LovmeReceiptState = LovmeReceiptState.NONE,
) {
    var showContextMenu by remember { mutableStateOf(false) }
    /**
     * 这次菜单是由长按哪一个气泡打开的；null 表示没按在气泡上（名字行、折叠行、
     * 头像，或者用户消息）。只有「回复」会读它，其它菜单项一律还是整条消息。
     */
    var pressedSegmentText by remember { mutableStateOf<String?>(null) }
    var showMessageInfoDialog by remember { mutableStateOf(false) }
    var showHiddenUserMessageDialog by remember { mutableStateOf(false) }
    var showDeleteMessageConfirmDialog by remember { mutableStateOf(false) }
    var copyPreviewContent by remember { mutableStateOf<MessageCopyContent?>(null) }
    var toolPkgDialogRequest by remember(currentChatId, message.timestamp) {
        mutableStateOf<ChatMessageMenuDialogRequest?>(null)
    }
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val messageInteractionSource = remember { MutableInteractionSource() }

    // 只有用户和AI的消息才能被操作
    val isActionable = message.sender == "user" || message.sender == "ai"
    val isHiddenUserMessage = isHiddenUserPlaceholder(message)
    var pluginMenuItems by remember(currentChatId, message.timestamp) {
        mutableStateOf<List<ChatMessageMenuItemDefinition>>(emptyList())
    }

    fun buildPluginMenuItemParams(): ChatMessageMenuItemParams =
        ChatMessageMenuItemParams(
            context = context,
            chatId = currentChatId,
            messageIndex = messageIndex,
            message = message
        )

    // 打开这条消息的操作菜单。抽成一份是因为现在有三个入口：整条消息的长按、
    // 表情图自己的长按，以及 AI 每个气泡自己的长按（点击手势在气泡内部，
    // 被消费掉的按下事件传不到外层）。
    val openMessageMenu: (String?) -> Unit = { segmentText ->
        if (!isMultiSelectMode && isActionable) {
            pressedSegmentText = segmentText
            pluginMenuItems =
                if (!isHiddenUserMessage) {
                    ChatMessageMenuItemRegistry.createMenuItems(buildPluginMenuItemParams())
                } else {
                    emptyList()
                }
            showContextMenu = true
        }
    }

    Box(
        modifier =
        Modifier
            .alpha(if (isHidden) 0f else 1f)
            .then(
                if (isSelected) {
                    Modifier.background(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(8.dp)
                    )
                } else Modifier
            )
            .combinedClickable(
                interactionSource = messageInteractionSource,
                indication = null,
                onClick = {
                    if (isMultiSelectMode && isActionable) {
                        onToggleSelection?.invoke()
                    } else if (!isMultiSelectMode && enableDialogs && isHiddenUserMessage) {
                        showHiddenUserMessageDialog = true
                    }
                },
                onLongClick = { openMessageMenu(null) },
            ),
    ) {
        Column {
            androidx.compose.runtime.CompositionLocalProvider(
                com.ai.assistance.operit.ui.features.chat.components.segment.LocalDirectOptionChatId
                    provides currentChatId,
            ) {
            when (chatStyle) {
                ChatStyle.CURSOR -> {
                    CursorStyleChatMessage(
                        message = message,
                        userMessageColor = userMessageColor,
                        userMessageLiquidGlassEnabled = cursorUserBubbleLiquidGlass,
                        userMessageWaterGlassEnabled = cursorUserBubbleWaterGlass,
                        aiMessageColor = aiMessageColor,
                        userTextColor = userTextColor,
                        aiTextColor = aiTextColor,
                        systemMessageColor = systemMessageColor,
                        systemTextColor = systemTextColor,
                        thinkingBackgroundColor = thinkingBackgroundColor,
                        thinkingTextColor = thinkingTextColor,
                        supportToolMarkup = true,
                        initialThinkingExpanded = false,
                        onDeleteMessage = onDeleteMessage,
                        index = index,
                        enableDialogs = enableDialogs,
                        onEditSummary = { summaryMessage ->
                            onSelectMessageToEdit?.invoke(index, summaryMessage, "summary")
                        }
                    )
                }

                ChatStyle.BUBBLE -> {
                    BubbleStyleChatMessage(
                        message = message,
                        userMessageColor = userMessageColor,
                        aiMessageColor = aiMessageColor,
                        userTextColor = userTextColor,
                        aiTextColor = aiTextColor,
                        systemMessageColor = systemMessageColor,
                        systemTextColor = systemTextColor,
                        userMessageLiquidGlassEnabled = bubbleUserBubbleLiquidGlass,
                        userMessageWaterGlassEnabled = bubbleUserBubbleWaterGlass,
                        aiMessageLiquidGlassEnabled = bubbleAiBubbleLiquidGlass,
                        aiMessageWaterGlassEnabled = bubbleAiBubbleWaterGlass,
                        userBubbleImageStyle = bubbleUserImageStyle,
                        aiBubbleImageStyle = bubbleAiImageStyle,
                        bubbleUserRoundedCornersEnabled = bubbleUserRoundedCornersEnabled,
                        bubbleAiRoundedCornersEnabled = bubbleAiRoundedCornersEnabled,
                        bubbleUserContentPaddingLeft = bubbleUserContentPaddingLeft,
                        bubbleUserContentPaddingRight = bubbleUserContentPaddingRight,
                        bubbleAiContentPaddingLeft = bubbleAiContentPaddingLeft,
                        bubbleAiContentPaddingRight = bubbleAiContentPaddingRight,
                        showMessageHeader = showMessageHeader,
                        isHidden = isHidden,
                        onDeleteMessage = onDeleteMessage,
                        index = index,
                        enableDialogs = enableDialogs,
                        onRoleAvatarLongPress = onMentionRoleFromAvatar,
                        onEditSummary = { summaryMessage ->
                            onSelectMessageToEdit?.invoke(index, summaryMessage, "summary")
                        },
                        onContentLongPress = { openMessageMenu(null) },
                        // 多选模式下单击要落到外层统一处理，这里不接气泡长按。
                        onSegmentLongPress =
                            if (isMultiSelectMode) {
                                null
                            } else {
                                { segmentText -> openMessageMenu(segmentText) }
                            },
                        onEditVoiceTranscript =
                            onCorrectVoiceTranscript?.let { correct ->
                                { filePath, newText ->
                                    correct(message.timestamp, filePath, newText)
                                }
                            },
                        chatId = chatId,
                        userReceiptState = userReceiptState,
                        aiReceiptState = aiReceiptState,
                    )
                }
            }

            if (message.sender == "ai" &&
                (
                    message.variantCount > 1 ||
                        (showMessageTokenStats && hasDisplayableTokenStats(message)) ||
                        (showMessageTimingStats && hasDisplayableTimingStats(message)) ||
                        (showMessageTokenSpeed && hasDisplayableTokenSpeedStats(message)) ||
                        (showMessageTimestamp && hasDisplayableMessageTimestamp(message))
                )
            ) {
                MessageFooterBar(
                    message = message,
                    showMessageTokenStats = showMessageTokenStats,
                    showMessageTimingStats = showMessageTimingStats,
                    showMessageTokenSpeed = showMessageTokenSpeed,
                    showMessageTimestamp = showMessageTimestamp,
                    onSelectVariant = { targetVariantIndex ->
                        onSwitchMessageVariant?.invoke(index, targetVariantIndex)
                    },
                )
            }
            }
        }

        DropdownMenu(
            expanded = showContextMenu,
            onDismissRequest = { showContextMenu = false },
            modifier = Modifier
                .width(180.dp)
                .background(MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(6.dp)),
            properties = PopupProperties(
                focusable = true,
                dismissOnBackPress = true,
                dismissOnClickOutside = true
            )
        ) {
            if (!isHiddenUserMessage) {
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(id = R.string.copy_message),
                            style = MaterialTheme.typography.bodyMedium,
                            fontSize = 13.sp
                        )
                    },
                    onClick = {
                        copyPreviewContent = MessageCopyContent(
                            markdownSource = cleanMessageContentForCopy(message.content),
                            xmlSource = cleanMessageContentForXmlCopy(message.content),
                        )
                        onCopyMessage?.invoke(message)
                        showContextMenu = false
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = stringResource(id = R.string.copy_message),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.height(36.dp)
                )

                // 朗读消息选项
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(R.string.read_message),
                            style = MaterialTheme.typography.bodyMedium,
                            fontSize = 13.sp
                        )
                    },
                    onClick = {
                        onSpeakMessage?.invoke(message.content)
                        showContextMenu = false
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = stringResource(R.string.read_message),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.height(36.dp)
                )
            }

            if (isActionable && !isHiddenUserMessage && pluginMenuItems.isNotEmpty()) {
                pluginMenuItems.forEach { pluginMenuItem ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                pluginMenuItem.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontSize = 13.sp
                            )
                        },
                        onClick = {
                            val clickParams = buildPluginMenuItemParams()
                            showContextMenu = false
                            coroutineScope.launch {
                                try {
                                    val result = pluginMenuItem.onClick(clickParams)
                                    val dialogRequest = result?.dialog
                                    if (dialogRequest != null && enableDialogs) {
                                        toolPkgDialogRequest = dialogRequest
                                    }
                                } catch (error: Exception) {
                                    AppLogger.e(
                                        "ChatArea",
                                        "chat message menu item failed: ${pluginMenuItem.id}",
                                        error
                                    )
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.operation_failed),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        },
                        leadingIcon = {
                            Icon(
                                imageVector =
                                    MaterialIconNameResolver.resolveOrDefault(
                                        pluginMenuItem.icon,
                                        Icons.Default.Extension
                                    ),
                                contentDescription = pluginMenuItem.title,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.height(36.dp)
                    )
                }
            }

            // 根据消息发送者显示不同的操作
            if (message.sender == "user") {
                if (!isHiddenUserMessage) {
                    // 编辑并重发选项
                    DropdownMenuItem(
                        text = {
                            Text(
                                stringResource(id = R.string.edit_and_resend),
                                style = MaterialTheme.typography.bodyMedium,
                                fontSize = 13.sp
                            )
                        },
                        onClick = {
                            onSelectMessageToEdit?.invoke(index, message, "user")
                            showContextMenu = false
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = stringResource(id = R.string.edit_and_resend),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.height(36.dp)
                    )
                }
                // 回滚到此处
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(id = R.string.rollback_to_here),
                            style = MaterialTheme.typography.bodyMedium,
                            fontSize = 13.sp
                        )
                    },
                    onClick = {
                        onRollbackToMessage?.invoke(message)
                        showContextMenu = false
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = stringResource(id = R.string.rollback_to_here),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.height(36.dp)
                )
            } else if (message.sender == "ai") {
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(id = R.string.chat_regenerate_single),
                            style = MaterialTheme.typography.bodyMedium,
                            fontSize = 13.sp
                        )
                    },
                    onClick = {
                        onRegenerateMessage?.invoke(message)
                        showContextMenu = false
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = stringResource(id = R.string.chat_regenerate_single),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.height(36.dp)
                )
                // 修改记忆选项
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(id = R.string.modify_memory),
                            style = MaterialTheme.typography.bodyMedium,
                            fontSize = 13.sp
                        )
                    },
                    onClick = {
                        onSelectMessageToEdit?.invoke(index, message, "ai")
                        showContextMenu = false
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.AutoFixHigh,
                            contentDescription = stringResource(id = R.string.modify_memory),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.height(36.dp)
                )
            }

            if (message.sender == "ai" && message.variantCount > 1) {
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(id = R.string.chat_delete_single_variant),
                            style = MaterialTheme.typography.bodyMedium,
                            fontSize = 13.sp,
                        )
                    },
                    onClick = {
                        onDeleteCurrentMessageVariant?.invoke(index)
                        showContextMenu = false
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = stringResource(id = R.string.chat_delete_single_variant),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    modifier = Modifier.height(36.dp),
                )
            }

            // 删除
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(id = R.string.delete),
                        style = MaterialTheme.typography.bodyMedium,
                        fontSize = 13.sp
                    )
                },
                onClick = {
                    showContextMenu = false
                    showDeleteMessageConfirmDialog = true
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = stringResource(id = R.string.delete),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                },
                modifier = Modifier.height(36.dp)
            )

            // 回复选项：AI 和自己的话都能引用。
            if (message.sender == "ai" || message.sender == "user") {
                DropdownMenuItem(
                text = {
                        Text(
                            stringResource(R.string.reply_message),
                            style = MaterialTheme.typography.bodyMedium,
                            fontSize = 13.sp
                       )
                },
                onClick = {
                        // 按在哪个气泡上就只引哪一段；没按在气泡上（名字行、折叠行、
                        // 头像、整块布局、光标风格）时引这条回复的全部正文段——同样
                        // 不含思考、工具和标签，不会退回到整段原文。
                        //
                        // 用户自己的消息没有「思考段」也没有标签协议，引的是正文里
                        // 看得见的那部分：先剥掉表情/语音/图片/附件/自己的工作区标记，
                        // 再剥掉它自己带的引用块——否则「引用一条引用」会把旧的引用
                        // 整段抄进去。
                        val pressed = pressedSegmentText
                        val quoteText =
                            if (message.sender == "user") {
                                visibleUserQuoteText(message.content)
                            } else if (pressed != null) {
                                pressed.trim()
                            } else {
                                AiMessageSegmenter.quotedText(
                                    message.content,
                                    AiMessageSegmenter.TagProtocol(
                                        requested = message.requestedTagProtocol,
                                        accepted = message.acceptedTagProtocol,
                                    ),
                                )
                            }
                        if (quoteText.isNotBlank()) {
                            // 只把这一段的文字放进引用目标里。服务层只读 content 与
                            // timestamp，所以不必为引用另造一套类型。
                            onReplyToMessage?.invoke(
                                message.copy(content = quoteText, contentStream = null)
                            )
                        }
                        showContextMenu = false
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Reply,
                            contentDescription = stringResource(R.string.reply_message),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.height(36.dp)
                )
            }

            if (message.sender == "user" || message.sender == "ai") {
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(id = R.string.insert_summary),
                            style = MaterialTheme.typography.bodyMedium,
                            fontSize = 13.sp
                        )
                    },
                    onClick = {
                        onInsertSummary?.invoke(message)
                        showContextMenu = false
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Summarize,
                            contentDescription = stringResource(id = R.string.insert_summary),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.height(36.dp)
                )
            }

            // 创建分支
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(id = R.string.create_branch),
                        style = MaterialTheme.typography.bodyMedium,
                        fontSize = 13.sp
                    )
                },
                onClick = {
                    onCreateBranch?.invoke(message.timestamp)
                    showContextMenu = false
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.AccountTree,
                        contentDescription = stringResource(id = R.string.create_branch),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                },
                modifier = Modifier.height(36.dp)
            )

            // 信息
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(id = R.string.info),
                        style = MaterialTheme.typography.bodyMedium,
                        fontSize = 13.sp
                    )
                },
                onClick = {
                    showContextMenu = false
                    showMessageInfoDialog = true
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = stringResource(id = R.string.info),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                },
                modifier = Modifier.height(36.dp)
            )

            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(id = R.string.multi_select),
                        style = MaterialTheme.typography.bodyMedium,
                        fontSize = 13.sp
                    )
                },
                onClick = {
                    onToggleMultiSelectMode?.invoke(messageIndex) // 传入消息索引
                    showContextMenu = false
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = stringResource(id = R.string.multi_select),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                },
                modifier = Modifier.height(36.dp)
            )
        }

        if (enableDialogs && isHiddenUserMessage && showHiddenUserMessageDialog) {
            AlertDialog(
                onDismissRequest = { showHiddenUserMessageDialog = false },
                title = { Text(text = stringResource(R.string.chat_hidden_user_message_badge)) },
                text = {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        Text(
                            text = message.content,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showHiddenUserMessageDialog = false }) {
                        Text(text = stringResource(R.string.floating_close))
                    }
                },
            )
        }

        if (showMessageInfoDialog) {
            MessageInfoDialog(
                message = message,
                onDismiss = { showMessageInfoDialog = false }
            )
        }

        if (showDeleteMessageConfirmDialog) {
            AlertDialog(
                onDismissRequest = { showDeleteMessageConfirmDialog = false },
                title = { Text(text = stringResource(R.string.confirm_delete)) },
                text = { Text(text = stringResource(R.string.chat_delete_message_confirm_message)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onDeleteMessage?.invoke(index)
                            showDeleteMessageConfirmDialog = false
                        }
                    ) {
                        Text(text = stringResource(R.string.confirm_delete_action))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteMessageConfirmDialog = false }) {
                        Text(text = stringResource(R.string.cancel))
                    }
                },
            )
        }

        copyPreviewContent?.let { previewContent ->
            MessageCopyPreviewBottomSheet(
                content = previewContent,
                onDismiss = { copyPreviewContent = null }
            )
        }

        toolPkgDialogRequest?.let { dialogRequest ->
            ToolPkgComposeDslDialogHost(
                request = dialogRequest,
                onDismiss = { toolPkgDialogRequest = null }
            )
        }
    }
}

private enum class MessageCopyMode {
    PLAIN_TEXT,
    MARKDOWN_SOURCE,
    XML_SOURCE,
}

private const val COPY_PREVIEW_SHEET_HEIGHT_FRACTION = 0.7f

/** 距离底部多近算“仍在跟着底部”，避免一像素误差就停掉自动跟随。 */
private const val BottomFollowTolerancePx = 8

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun MessageCopyPreviewBottomSheet(
    content: MessageCopyContent,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val screenHeightDp = LocalConfiguration.current.screenHeightDp.dp
    val sheetMaxHeight =
        remember(screenHeightDp) {
            (screenHeightDp * COPY_PREVIEW_SHEET_HEIGHT_FRACTION).coerceIn(200.dp, 720.dp)
        }
    var copyMode by remember(content) { mutableStateOf(MessageCopyMode.PLAIN_TEXT) }
    var plainText by remember(content.markdownSource) { mutableStateOf<String?>(null) }
    LaunchedEffect(content.markdownSource, context) {
        plainText =
            withContext(Dispatchers.Default) {
                markdownToPlainTextForCopy(content.markdownSource) { formulas ->
                    LatexMathMlConverter.convertAll(context, formulas)
                }
            }
    }
    val displayedText = when (copyMode) {
        MessageCopyMode.PLAIN_TEXT -> plainText.orEmpty()
        MessageCopyMode.MARKDOWN_SOURCE -> content.markdownSource
        MessageCopyMode.XML_SOURCE -> content.xmlSource
    }
    val copyButtonText = when (copyMode) {
        MessageCopyMode.PLAIN_TEXT -> stringResource(R.string.copy_plain_text)
        MessageCopyMode.MARKDOWN_SOURCE -> stringResource(R.string.copy_markdown_source)
        MessageCopyMode.XML_SOURCE -> stringResource(R.string.copy_xml_source)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = sheetMaxHeight)
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp)
        ) {
            Text(
                text = stringResource(id = R.string.copy_message),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                FilterChip(
                    selected = copyMode == MessageCopyMode.PLAIN_TEXT,
                    onClick = { copyMode = MessageCopyMode.PLAIN_TEXT },
                    label = { Text(stringResource(R.string.plain_text)) }
                )
                FilterChip(
                    selected = copyMode == MessageCopyMode.MARKDOWN_SOURCE,
                    onClick = { copyMode = MessageCopyMode.MARKDOWN_SOURCE },
                    label = { Text(stringResource(R.string.markdown_source)) }
                )
                FilterChip(
                    selected = copyMode == MessageCopyMode.XML_SOURCE,
                    onClick = { copyMode = MessageCopyMode.XML_SOURCE },
                    label = { Text(stringResource(R.string.xml_source)) }
                )
            }
            if (copyMode == MessageCopyMode.PLAIN_TEXT && plainText == null) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .padding(bottom = 12.dp)
                ) {
                    CircularProgressIndicator()
                }
            } else {
                BasicTextField(
                    value = displayedText,
                    onValueChange = {},
                    readOnly = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    // BasicTextField owns selection dragging, so it scrolls itself while a
                    // handle is dragged past an edge and keeps the selection in sync.
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(
                    enabled = copyMode != MessageCopyMode.PLAIN_TEXT || plainText != null,
                    onClick = {
                        clipboardManager.setText(AnnotatedString(displayedText))
                        Toast.makeText(
                            context,
                            context.getString(R.string.message_copied_to_clipboard),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                ) {
                    Text(text = copyButtonText)
                }
            }
        }
    }
}

private fun hasDisplayableTokenStats(message: ChatMessage): Boolean {
    return message.inputTokens > 0 || message.cachedInputTokens > 0 || message.outputTokens > 0
}

internal fun calculateMessageTokenSpeed(outputTokens: Long, outputDurationMs: Long): Double? {
    if (outputTokens <= 0L || outputDurationMs <= 0L) return null
    return outputTokens.toDouble() * 1000.0 / outputDurationMs.toDouble()
}

private fun hasDisplayableTokenSpeedStats(message: ChatMessage): Boolean {
    return calculateMessageTokenSpeed(message.outputTokens, message.outputDurationMs) != null
}

private fun hasDisplayableTimingStats(message: ChatMessage): Boolean {
    return message.waitDurationMs > 0L || message.outputDurationMs > 0L
}

private fun hasDisplayableMessageTimestamp(message: ChatMessage): Boolean {
    return message.completedAt > 0L
}

private fun formatCompactDuration(durationMs: Long): String {
    if (durationMs <= 0L) return "0ms"
    return if (durationMs >= 1000L) {
        if (durationMs >= 10_000L) {
            String.format(Locale.getDefault(), "%.0fs", durationMs / 1000f)
        } else {
            String.format(Locale.getDefault(), "%.1fs", durationMs / 1000f)
        }
    } else {
        "${durationMs}ms"
    }
}

private fun formatCompactTokenSpeed(tokenSpeed: Double): String {
    return String.format(Locale.getDefault(), "%.1f", tokenSpeed)
}

private fun formatCompactTimestamp(completedAt: Long): String {
    if (completedAt <= 0L) return ""
    return SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(completedAt))
}

@Composable
private fun MessageFooterBar(
    message: ChatMessage,
    showMessageTokenStats: Boolean,
    showMessageTimingStats: Boolean,
    showMessageTokenSpeed: Boolean,
    showMessageTimestamp: Boolean,
    onSelectVariant: (Int) -> Unit,
) {
    val hasPrevious = message.selectedVariantIndex > 0
    val hasNext = message.selectedVariantIndex < message.variantCount - 1
    val context = LocalContext.current
    val tokenSummary =
        remember(message.inputTokens, message.cachedInputTokens, message.outputTokens) {
            val totalTokens = message.inputTokens + message.outputTokens
            context.getString(
                R.string.chat_message_token_stats_compact,
                totalTokens,
                message.cachedInputTokens,
                message.inputTokens,
                message.outputTokens,
                formatCacheHitRate(message.cachedInputTokens, message.inputTokens),
            )
        }
    val timeSummary =
        remember(message.waitDurationMs, message.outputDurationMs) {
            val totalDuration = (message.waitDurationMs + message.outputDurationMs).coerceAtLeast(0L)
            context.getString(
                R.string.chat_message_timing_stats_compact,
                formatCompactDuration(totalDuration),
                formatCompactDuration(message.waitDurationMs),
                formatCompactDuration(message.outputDurationMs),
            )
        }
    val tokenSpeedSummary =
        remember(message.outputTokens, message.outputDurationMs) {
            calculateMessageTokenSpeed(
                message.outputTokens,
                message.outputDurationMs,
            )?.let { tokenSpeed ->
                context.getString(
                    R.string.chat_message_token_speed_compact,
                    formatCompactTokenSpeed(tokenSpeed),
                )
            }
        }
    val messageTimeSummary =
        remember(message.completedAt) {
            context.getString(
                R.string.chat_message_timestamp_compact,
                formatCompactTimestamp(message.completedAt),
            )
        }
    val statsTextColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f)

    Column(
        modifier = Modifier.padding(start = 16.dp, top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (message.variantCount > 1) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.chat_previous_variant),
                    tint =
                        if (hasPrevious) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                        },
                    modifier =
                        Modifier
                            .size(16.dp)
                            .clickable(enabled = hasPrevious) {
                                onSelectVariant(message.selectedVariantIndex - 1)
                            },
                )
                Text(
                    text =
                        stringResource(
                            R.string.chat_message_variant_counter,
                            message.selectedVariantIndex + 1,
                            message.variantCount,
                        ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = stringResource(R.string.chat_next_variant),
                    tint =
                        if (hasNext) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                        },
                    modifier =
                        Modifier
                            .size(16.dp)
                            .clickable(enabled = hasNext) {
                                onSelectVariant(message.selectedVariantIndex + 1)
                            },
                )
            }
        }

        if (showMessageTokenStats && hasDisplayableTokenStats(message)) {
            Text(
                text = tokenSummary,
                style = MaterialTheme.typography.labelSmall,
                color = statsTextColor,
            )
        }

        if (showMessageTimingStats && hasDisplayableTimingStats(message)) {
            Text(
                text = timeSummary,
                style = MaterialTheme.typography.labelSmall,
                color = statsTextColor,
            )
        }

        if (showMessageTokenSpeed && tokenSpeedSummary != null) {
            Text(
                text = tokenSpeedSummary,
                style = MaterialTheme.typography.labelSmall,
                color = statsTextColor,
            )
        }

        if (showMessageTimestamp && hasDisplayableMessageTimestamp(message)) {
            Text(
                text = messageTimeSummary,
                style = MaterialTheme.typography.labelSmall,
                color = statsTextColor,
            )
        }
    }
}

@Composable
private fun LoadingDotsIndicator(textColor: Color) {
    val infiniteTransition = rememberInfiniteTransition()

    Row(
        modifier = Modifier.padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val jumpHeight = -5f
        val animationDelay = 160

        (0..2).forEach { index ->
            val offsetY by
            infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = jumpHeight,
                animationSpec =
                infiniteRepeatable(
                    animation =
                    keyframes {
                        durationMillis = 600
                        0f at 0
                        jumpHeight * 0.4f at 100
                        jumpHeight * 0.8f at 200
                        jumpHeight at 300
                        jumpHeight * 0.8f at 400
                        jumpHeight * 0.4f at 500
                        0f at 600
                    },
                    repeatMode = RepeatMode.Restart,
                    initialStartOffset = StartOffset(index * animationDelay),
                ),
                label = "",
            )

            Box(
                modifier =
                Modifier
                    .size(6.dp)
                    .offset(y = offsetY.dp)
                    .background(
                        color = textColor.copy(alpha = 0.6f),
                        shape = CircleShape,
                    ),
            )
        }
    }
}

/**
 * 用户自己那条消息里「看得见的正文」，用来放进引用块。
 *
 * 用户消息的 content 里混着一堆给模型看的东西：表情图片 link + 标记、语音转写块、
 * 图片/音视频 link、附件标签、工作区附件、以及这条消息自己带的历史引用块。整段抄进
 * 引用块会把路径、语气行、JSON 一起带上去，所以这里按界面解析器的同一套顺序逐层剥掉。
 *
 * 只用于「引用」这一处的显示文本；数据库里的消息、发出去的历史一个字都不改。
 */
private fun visibleUserQuoteText(content: String): String {
    var text = ChatMarkupRegex.memoryTag.replace(content, "")
    text = UserStickerMarkup.extract(text).content
    text = VoiceTranscriptMarkup.strip(text)
    text = MediaLinkParser.removeImageLinks(text)
    text = MediaLinkParser.removeMediaLinks(text)
    text = ChatMarkupRegex.workspaceAttachmentTag.replace(text, "")
    text = ChatMarkupRegex.attachmentDataTag.replace(text, " ")
    text = ChatMarkupRegex.attachmentDataSelfClosingTag.replace(text, " ")
    text = ReplyQuoteFormat.parsePlainText(text)?.contentWithoutQuote ?: text
    return text.trim()
}
