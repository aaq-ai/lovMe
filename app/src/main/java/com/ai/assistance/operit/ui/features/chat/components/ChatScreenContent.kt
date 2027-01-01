package com.ai.assistance.operit.ui.features.chat.components

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.ai.assistance.operit.util.AppLogger
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.ai.assistance.operit.data.model.ChatHistory
import com.ai.assistance.operit.data.model.ChatMessage
import com.ai.assistance.operit.services.core.EditorInjectionProjection
import com.ai.assistance.operit.data.model.ActivePrompt

import com.ai.assistance.operit.data.preferences.UserPreferencesManager
import com.ai.assistance.operit.ui.features.chat.components.voice.VoicePlaybackController
import com.ai.assistance.operit.ui.features.chat.viewmodel.ChatViewModel
import com.ai.assistance.operit.ui.features.chat.viewmodel.ChatHistoryDisplayMode
import com.ai.assistance.operit.ui.features.chat.components.style.bubble.BubbleImageStyleConfig
import com.ai.assistance.operit.ui.features.chat.webview.workspace.WorkspaceBackupManager
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.InputChip
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.PopupProperties
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.ai.assistance.operit.R
import com.ai.assistance.operit.ui.common.markdown.markdownToPlainTextForCopy
import com.ai.assistance.operit.ui.features.chat.components.MessageEditor
import com.ai.assistance.operit.ui.main.screens.GestureStateHolder
import com.ai.assistance.operit.util.LatexMathMlConverter
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 打开编辑器时固定的消息身份：保存正文时按它定位，不再按会移动的列表下标。 */
private data class EditingMessageAnchor(
    val chatId: String,
    val messageId: Long,
    val timestamp: Long,
)

@SuppressLint("UnusedBoxWithConstraintsScope")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreenContent(
        modifier: Modifier = Modifier,
        paddingValues: PaddingValues,
        bottomInset: Dp = 0.dp,
        actualViewModel: ChatViewModel,
        enableMessageDialogs: Boolean = true,
        showChatHistorySelector: Boolean,
        chatHistory: List<ChatMessage>,
        isLoading: Boolean,
        userMessageColor: Color,
        aiMessageColor: Color,
        userTextColor: Color,
        aiTextColor: Color,
        systemMessageColor: Color,
        systemTextColor: Color,
        thinkingBackgroundColor: Color,
        thinkingTextColor: Color,
        hasBackgroundImage: Boolean,
        editingMessageIndex: MutableState<Int?>,
        editingMessageContent: MutableState<String>,
        chatScreenGestureConsumed: Boolean,
        onChatScreenGestureConsumed: (Boolean) -> Unit,
        currentDrag: Float,
        onCurrentDragChange: (Float) -> Unit,
        verticalDrag: Float,
        onVerticalDragChange: (Float) -> Unit,
        dragThreshold: Float,
        scrollState: ScrollState,
        autoScrollToBottom: Boolean,
        onAutoScrollToBottomChange: (Boolean) -> Unit,
        coroutineScope: CoroutineScope,
        chatHistories: List<ChatHistory>,
        currentChatId: String,
        chatHeaderTransparent: Boolean,
        chatHeaderHistoryIconColor: Int?,
          chatHeaderPipIconColor: Int?,
          chatHeaderOverlayMode: Boolean,
        chatStyle: ChatStyle,
        cursorUserBubbleLiquidGlass: Boolean = false,
        cursorUserBubbleWaterGlass: Boolean = false,
        bubbleUserBubbleLiquidGlass: Boolean = false,
        bubbleUserBubbleWaterGlass: Boolean = false,
        bubbleAiBubbleLiquidGlass: Boolean = false,
        bubbleAiBubbleWaterGlass: Boolean = false,
        historyListState: LazyListState,
        showCharacterSelector: Boolean,
        onShowCharacterSelectorChange: (Boolean) -> Unit,
        onSwitchCharacter: (CharacterSelectorTarget) -> Unit,
        onOpenCharacterSettings: () -> Unit,
        onCallClick: (() -> Unit)? = null,
        chatAreaHorizontalPadding: Float = 16f,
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
    val density = LocalDensity.current
    var headerHeight by remember { mutableStateOf(0.dp) }

    // Multi-select mode state
    var isMultiSelectMode by remember { mutableStateOf(false) }
    var selectedMessageIndices by remember { mutableStateOf(setOf<Int>()) }
    var showMultiSelectActionsMenu by remember { mutableStateOf(false) }
    var isCopyingSelectedMessages by remember { mutableStateOf(false) }
    var selectedMessagesCopyJob by remember { mutableStateOf<Job?>(null) }
    val messageOrder = chatHistory.map(ChatMessage::timestamp)
    val selectableMessageIndices = remember(chatHistory) {
        chatHistory.mapIndexedNotNull { index, message ->
            if (message.sender == "user" || message.sender == "ai") index else null
        }.toSet()
    }
    var isGeneratingImage by remember { mutableStateOf(false) }
    var showSharePreviewDialog by remember { mutableStateOf(false) }
    var showDeleteSelectedConfirmDialog by remember { mutableStateOf(false) }
    var sharePreviewUri by remember { mutableStateOf<Uri?>(null) }
    var sharePreviewThinkingExpanded by remember { mutableStateOf(false) }
    var sharePreviewExpandThinkToolsGroups by remember { mutableStateOf(false) }
    var sharePreviewIncludeBackground by remember { mutableStateOf(hasBackgroundImage) }
    var sharePreviewBorderWidth by remember { mutableStateOf(1.5f) }

    // Export state
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val selectedMessagesCopyScope = rememberCoroutineScope()
    var showExportPlatformDialog by remember { mutableStateOf(false) }
    var showAndroidExportDialog by remember { mutableStateOf(false) }
    var showWindowsExportDialog by remember { mutableStateOf(false) }
    var showExportProgressDialog by remember { mutableStateOf(false) }
    var showExportCompleteDialog by remember { mutableStateOf(false) }
    var exportProgress by remember { mutableStateOf(0f) }

    LaunchedEffect(currentChatId, messageOrder) {
        selectedMessagesCopyJob?.cancel()
        selectedMessagesCopyJob = null
        isCopyingSelectedMessages = false
        if (isMultiSelectMode) {
            isMultiSelectMode = false
            selectedMessageIndices = emptySet()
        }
        showMultiSelectActionsMenu = false
    }
    var exportStatus by remember { mutableStateOf("") }
    var exportSuccess by remember { mutableStateOf(false) }
    var exportFilePath by remember { mutableStateOf<String?>(null) }
    var exportErrorMessage by remember { mutableStateOf<String?>(null) }
    var webContentDir by remember { mutableStateOf<File?>(null) }
    var editingMessageType by remember { mutableStateOf<String?>(null) }
    var editingMessageAnchor by remember { mutableStateOf<EditingMessageAnchor?>(null) }
    var editingResendTarget by remember {
        mutableStateOf<com.ai.assistance.operit.services.core.StagedRewindTarget?>(null)
    }
    // 回滚目标同样在入口处固定：会话、持久消息 id、批次、正文摘要。只记下标会让
    // 中间插入的新消息把目标挪走，而回滚是破坏性操作。
    var pendingRollbackTarget by remember {
        mutableStateOf<com.ai.assistance.operit.services.core.StagedRewindTarget?>(null)
    }
    // 打开确认框时固定的操作类型与所见范围（待发删除名单 / 普通历史范围快照）。
    var pendingRollbackScope by remember {
        mutableStateOf<com.ai.assistance.operit.services.core.StagedRollbackScope?>(null)
    }
    // 回溯目标在**打开编辑器的这一刻**固定：会话、持久消息 id、批次、正文摘要。
    // 只记下标的话，中间来一条新消息或切一次会话，提交时那个下标就指向另一条了。
    var pendingRewindTarget by remember {
        mutableStateOf<com.ai.assistance.operit.services.core.StagedRewindTarget?>(null)
    }
    var pendingRewindContent by remember { mutableStateOf<String?>(null) }
    var rollbackPreview by remember { mutableStateOf<List<WorkspaceBackupManager.WorkspaceFileChange>>(emptyList()) }
    var rewindPreview by remember { mutableStateOf<List<WorkspaceBackupManager.WorkspaceFileChange>>(emptyList()) }
    val hasOlderDisplayHistory by actualViewModel.hasOlderDisplayHistory.collectAsState()
    val hasNewerDisplayHistory by actualViewModel.hasNewerDisplayHistory.collectAsState()
    val isLoadingDisplayWindow by actualViewModel.isLoadingDisplayWindow.collectAsState()
    
    // 语音条的播放器活在屏幕这一层：切会话、离开页面、App 进后台都要停。
    //
    // 为什么由这里管：气泡被回收（滑出屏幕、切换会话）时不能停——她可能正听着一条长语音；
    // 而这三种情况她的预期就是「别的地方去了，声音该停」。播放器自己是屏幕级单例，
    // 这里只负责在正确的时机叫停。
    LaunchedEffect(currentChatId) {
        VoicePlaybackController.stop()
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_STOP) {
                    VoicePlaybackController.stop()
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            VoicePlaybackController.stop()
        }
    }

    // 监听朗读状态
    val isSpeechSessionActive by actualViewModel.isSpeechSessionActive.collectAsState()
    val isSpeechPaused by actualViewModel.isSpeechPaused.collectAsState()
    val isAutoReadEnabled by actualViewModel.isAutoReadEnabled.collectAsState()
    LaunchedEffect(isSpeechSessionActive, isSpeechPaused, isAutoReadEnabled) {
        AppLogger.d(
            "ChatScreenContent",
            "speechControls session=$isSpeechSessionActive paused=$isSpeechPaused autoRead=$isAutoReadEnabled visible=${isSpeechSessionActive || isSpeechPaused || isAutoReadEnabled}"
        )
    }
    LaunchedEffect(pendingRollbackTarget) {
        val target = pendingRollbackTarget
        pendingRollbackScope = null
        if (target == null) {
            rollbackPreview = emptyList()
        } else {
            // 待发分条的「回滚到这里」不动工作区（走待发专用事务），不预读工作区差异。
            if (!target.isPendingStagedMember) {
                rollbackPreview = actualViewModel.previewWorkspaceChangesForRewind(target)
            } else {
                rollbackPreview = emptyList()
            }
            val scope = actualViewModel.prepareRollbackScope(target)
            if (scope == null) {
                pendingRollbackTarget = null
            } else if (pendingRollbackTarget == target) {
                if (scope.mode == com.ai.assistance.operit.services.core.StagedRollbackMode.ORDINARY_HISTORY &&
                    rollbackPreview.isEmpty()
                ) {
                    rollbackPreview =
                        actualViewModel.previewWorkspaceChangesForRewind(scope.target)
                }
                pendingRollbackScope = scope
            }
        }
    }

    LaunchedEffect(pendingRewindTarget) {
        val target = pendingRewindTarget
        if (target != null) {
            rewindPreview = actualViewModel.previewWorkspaceChangesForRewind(target)
        } else {
            rewindPreview = emptyList()
        }
    }

    val onSelectMessageToEditCallback =
        remember(editingMessageIndex, editingMessageContent, editingMessageType, currentChatId) {
            { index: Int, message: ChatMessage, senderType: String ->
                editingMessageIndex.value = index
                editingMessageContent.value =
                    if (message.sender == "user") {
                        EditorInjectionProjection.project(message.content)
                    } else {
                        message.content
                    }
                editingMessageType = senderType
                // 打开编辑器这一刻就固定身份：之后消息列表变化，保存/重发仍只作用于这一条。
                // 重发必须使用用户实际点击的那一条，不能拿可能已经漂移的 index 重新取行。
                editingMessageAnchor =
                    EditingMessageAnchor(
                        chatId = currentChatId,
                        messageId = message.persistedMessageId,
                        timestamp = message.timestamp,
                    )
                editingResendTarget =
                    if (senderType == "user") actualViewModel.captureRewindTarget(message) else null
            }
        }

    Box(modifier = modifier.fillMaxSize().padding(paddingValues)) {
        if (chatHeaderOverlayMode && chatHeaderTransparent) {
            // 覆盖模式：Header浮动在ChatArea之上
            Box(modifier = Modifier.fillMaxSize()) {
                ChatArea(
                        chatHistory = chatHistory,
                        currentChatId = currentChatId,
                        scrollState = scrollState,
                        isLoading = isLoading,
                        enableDialogs = enableMessageDialogs,
                        userMessageColor = userMessageColor,
                        aiMessageColor = aiMessageColor,
                        userTextColor = userTextColor,
                        aiTextColor = aiTextColor,
                        systemMessageColor = systemMessageColor,
                        systemTextColor = systemTextColor,
                        thinkingBackgroundColor = thinkingBackgroundColor,
                        thinkingTextColor = thinkingTextColor,
                        hasBackgroundImage = hasBackgroundImage,
                        modifier = Modifier.fillMaxSize(),
                        onSelectMessageToEdit = onSelectMessageToEditCallback,
                        onDeleteMessage = { index -> actualViewModel.deleteMessage(index) },
                        onDeleteCurrentMessageVariant = { index ->
                            actualViewModel.deleteCurrentMessageVariant(index)
                        },
                        onDeleteMessagesFrom = { index -> actualViewModel.deleteMessagesFrom(index) },
                        onRollbackToMessage = { message ->
                            pendingRollbackTarget = actualViewModel.captureRollbackTarget(message)
                        },
                        onRegenerateMessage = { message -> actualViewModel.regenerateSingleAiMessage(message) },
                        onSwitchMessageVariant = { index, targetVariantIndex ->
                            actualViewModel.switchMessageVariant(index, targetVariantIndex)
                        },
                        onSpeakMessage = { content -> actualViewModel.speakMessage(content) },
                        onAutoReadMessage = { content -> actualViewModel.enableAutoReadAndSpeak(content) },
                        onReplyToMessage = { message -> actualViewModel.setReplyToMessage(message) },
                        onToggleFavoriteMessage = { timestamp, isFavorite ->
                            actualViewModel.setMessageFavorite(timestamp, isFavorite)
                        },
                        onCreateBranch = { timestamp -> actualViewModel.createBranch(timestamp) },
                        onInsertSummary = { message -> actualViewModel.insertSummary(message) },
                        onMentionRoleFromAvatar = { roleName -> actualViewModel.insertRoleMention(roleName) },
                        onCorrectVoiceTranscript = { timestamp, filePath, newText ->
                            actualViewModel.correctVoiceTranscript(timestamp, filePath, newText)
                        },
                        autoScrollToBottom = autoScrollToBottom,
                        onAutoScrollToBottomChange = onAutoScrollToBottomChange,
                        hasOlderDisplayHistory = hasOlderDisplayHistory,
                        hasNewerDisplayHistory = hasNewerDisplayHistory,
                        isLoadingDisplayWindow = isLoadingDisplayWindow,
                        onLoadOlderDisplayWindow = {
                            actualViewModel.loadOlderMessagesForCurrentChat()
                        },
                        onLoadNewerDisplayWindow = {
                            actualViewModel.loadNewerMessagesForCurrentChat()
                        },
                        onShowLatestDisplayWindow = {
                            actualViewModel.showLatestMessagesForCurrentChat()
                        },
                        loadMessageLocatorEntries = { chatId, query ->
                            actualViewModel.loadChatMessageLocatorPreviews(chatId, query)
                        },
                        countMessagesForChat = { chatId ->
                            actualViewModel.countMessagesForChat(chatId)
                        },
                        countMessagesUpTo = { chatId, timestamp ->
                            actualViewModel.countMessagesForChatUpTo(chatId, timestamp)
                        },
                        onRevealMessageForLocator = { targetTimestamp ->
                            actualViewModel.revealMessageForCurrentChat(targetTimestamp)
                        },
                        topPadding = headerHeight,
                        bottomPadding = bottomInset,
                        chatStyle = chatStyle,
                        cursorUserBubbleLiquidGlass = cursorUserBubbleLiquidGlass,
                        cursorUserBubbleWaterGlass = cursorUserBubbleWaterGlass,
                        bubbleUserBubbleLiquidGlass = bubbleUserBubbleLiquidGlass,
                        bubbleUserBubbleWaterGlass = bubbleUserBubbleWaterGlass,
                        bubbleAiBubbleLiquidGlass = bubbleAiBubbleLiquidGlass,
                        bubbleAiBubbleWaterGlass = bubbleAiBubbleWaterGlass,
                        isMultiSelectMode = isMultiSelectMode,
                        selectedMessageIndices = selectedMessageIndices,
                        onToggleMultiSelectMode = { initialIndex ->
                            isMultiSelectMode = !isMultiSelectMode
                            if (!isMultiSelectMode) {
                                selectedMessagesCopyJob?.cancel()
                                selectedMessagesCopyJob = null
                                isCopyingSelectedMessages = false
                                selectedMessageIndices = emptySet()
                                showMultiSelectActionsMenu = false
                            } else if (initialIndex != null) {
                                // 进入多选模式时，自动选中触发的消息
                                selectedMessageIndices = setOf(initialIndex)
                            }
                        },
                        onToggleMessageSelection = { index ->
                            selectedMessageIndices = if (selectedMessageIndices.contains(index)) {
                                selectedMessageIndices - index
                            } else {
                                selectedMessageIndices + index
                            }
                        },
                        horizontalPadding = chatAreaHorizontalPadding.dp,
                        bubbleUserImageStyle = bubbleUserImageStyle,
                        bubbleAiImageStyle = bubbleAiImageStyle,
                        bubbleUserRoundedCornersEnabled = bubbleUserRoundedCornersEnabled,
                        bubbleAiRoundedCornersEnabled = bubbleAiRoundedCornersEnabled,
                        bubbleUserContentPaddingLeft = bubbleUserContentPaddingLeft,
                        bubbleUserContentPaddingRight = bubbleUserContentPaddingRight,
                        bubbleAiContentPaddingLeft = bubbleAiContentPaddingLeft,
                        bubbleAiContentPaddingRight = bubbleAiContentPaddingRight,
                        showChatFloatingDotsAnimation = showChatFloatingDotsAnimation,
                )
                ChatScreenHeader(
                        modifier =
                                Modifier.onGloballyPositioned { coordinates ->
                                    headerHeight = with(density) { coordinates.size.height.toDp() }
                                },
                        actualViewModel = actualViewModel,
                        showChatHistorySelector = showChatHistorySelector,
                        chatHeaderTransparent = chatHeaderTransparent,
                        chatHeaderHistoryIconColor = chatHeaderHistoryIconColor,
                        chatHeaderPipIconColor = chatHeaderPipIconColor,
                        onCharacterSwitcherClick = { onShowCharacterSelectorChange(true) },
                        onCallClick = onCallClick,
                )
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                ChatScreenHeader(
                        actualViewModel = actualViewModel,
                        showChatHistorySelector = showChatHistorySelector,
                        chatHeaderTransparent = chatHeaderTransparent,
                        chatHeaderHistoryIconColor = chatHeaderHistoryIconColor,
                        chatHeaderPipIconColor = chatHeaderPipIconColor,
                        onCharacterSwitcherClick = { onShowCharacterSelectorChange(true) },
                        onCallClick = onCallClick,
                )
                ChatArea(
                        chatHistory = chatHistory,
                        currentChatId = currentChatId,
                        scrollState = scrollState,
                        isLoading = isLoading,
                        enableDialogs = enableMessageDialogs,
                        userMessageColor = userMessageColor,
                        aiMessageColor = aiMessageColor,
                        userTextColor = userTextColor,
                        aiTextColor = aiTextColor,
                        systemMessageColor = systemMessageColor,
                        systemTextColor = systemTextColor,
                        thinkingBackgroundColor = thinkingBackgroundColor,
                        thinkingTextColor = thinkingTextColor,
                        hasBackgroundImage = hasBackgroundImage,
                        modifier = Modifier.fillMaxSize(),
                        onSelectMessageToEdit = onSelectMessageToEditCallback,
                        onDeleteMessage = { index -> actualViewModel.deleteMessage(index) },
                        onDeleteCurrentMessageVariant = { index ->
                            actualViewModel.deleteCurrentMessageVariant(index)
                        },
                        onDeleteMessagesFrom = { index -> actualViewModel.deleteMessagesFrom(index) },
                        onRollbackToMessage = { message ->
                            pendingRollbackTarget = actualViewModel.captureRollbackTarget(message)
                        },
                        onRegenerateMessage = { message -> actualViewModel.regenerateSingleAiMessage(message) },
                        onSwitchMessageVariant = { index, targetVariantIndex ->
                            actualViewModel.switchMessageVariant(index, targetVariantIndex)
                        },
                        onSpeakMessage = { content -> actualViewModel.speakMessage(content) },
                        onReplyToMessage = { message -> actualViewModel.setReplyToMessage(message) },
                        onToggleFavoriteMessage = { timestamp, isFavorite ->
                            actualViewModel.setMessageFavorite(timestamp, isFavorite)
                        },
                        onCreateBranch = { timestamp -> actualViewModel.createBranch(timestamp) },
                        onInsertSummary = { message -> actualViewModel.insertSummary(message) },
                        onAutoReadMessage = { content -> actualViewModel.enableAutoReadAndSpeak(content) },
                        onMentionRoleFromAvatar = { roleName -> actualViewModel.insertRoleMention(roleName) },
                        onCorrectVoiceTranscript = { timestamp, filePath, newText ->
                            actualViewModel.correctVoiceTranscript(timestamp, filePath, newText)
                        },
                        autoScrollToBottom = autoScrollToBottom,
                        onAutoScrollToBottomChange = onAutoScrollToBottomChange,
                        hasOlderDisplayHistory = hasOlderDisplayHistory,
                        hasNewerDisplayHistory = hasNewerDisplayHistory,
                        isLoadingDisplayWindow = isLoadingDisplayWindow,
                        onLoadOlderDisplayWindow = {
                            actualViewModel.loadOlderMessagesForCurrentChat()
                        },
                        onLoadNewerDisplayWindow = {
                            actualViewModel.loadNewerMessagesForCurrentChat()
                        },
                        onShowLatestDisplayWindow = {
                            actualViewModel.showLatestMessagesForCurrentChat()
                        },
                        loadMessageLocatorEntries = { chatId, query ->
                            actualViewModel.loadChatMessageLocatorPreviews(chatId, query)
                        },
                        countMessagesForChat = { chatId ->
                            actualViewModel.countMessagesForChat(chatId)
                        },
                        countMessagesUpTo = { chatId, timestamp ->
                            actualViewModel.countMessagesForChatUpTo(chatId, timestamp)
                        },
                        onRevealMessageForLocator = { targetTimestamp ->
                            actualViewModel.revealMessageForCurrentChat(targetTimestamp)
                        },
                        bottomPadding = bottomInset,
                        chatStyle = chatStyle,
                        cursorUserBubbleLiquidGlass = cursorUserBubbleLiquidGlass,
                        cursorUserBubbleWaterGlass = cursorUserBubbleWaterGlass,
                        bubbleUserBubbleLiquidGlass = bubbleUserBubbleLiquidGlass,
                        bubbleUserBubbleWaterGlass = bubbleUserBubbleWaterGlass,
                        bubbleAiBubbleLiquidGlass = bubbleAiBubbleLiquidGlass,
                        bubbleAiBubbleWaterGlass = bubbleAiBubbleWaterGlass,
                        isMultiSelectMode = isMultiSelectMode,
                        selectedMessageIndices = selectedMessageIndices,
                        horizontalPadding = chatAreaHorizontalPadding.dp,
                        onToggleMultiSelectMode = { initialIndex ->
                            isMultiSelectMode = !isMultiSelectMode
                            if (!isMultiSelectMode) {
                                selectedMessagesCopyJob?.cancel()
                                selectedMessagesCopyJob = null
                                isCopyingSelectedMessages = false
                                selectedMessageIndices = emptySet()
                                showMultiSelectActionsMenu = false
                            } else if (initialIndex != null) {
                                // 进入多选模式时，自动选中触发的消息
                                selectedMessageIndices = setOf(initialIndex)
                            }
                        },
                        onToggleMessageSelection = { index ->
                            selectedMessageIndices = if (selectedMessageIndices.contains(index)) {
                                selectedMessageIndices - index
                            } else {
                                selectedMessageIndices + index
                            }
                        },
                        showChatFloatingDotsAnimation = showChatFloatingDotsAnimation,
                        bubbleUserImageStyle = bubbleUserImageStyle,
                        bubbleAiImageStyle = bubbleAiImageStyle,
                        bubbleUserRoundedCornersEnabled = bubbleUserRoundedCornersEnabled,
                        bubbleAiRoundedCornersEnabled = bubbleAiRoundedCornersEnabled,
                        bubbleUserContentPaddingLeft = bubbleUserContentPaddingLeft,
                        bubbleUserContentPaddingRight = bubbleUserContentPaddingRight,
                        bubbleAiContentPaddingLeft = bubbleAiContentPaddingLeft,
                        bubbleAiContentPaddingRight = bubbleAiContentPaddingRight,
                )
            }
        }

        // 多选模式底部操作栏
        AnimatedVisibility(
            visible = isMultiSelectMode,
            enter = fadeIn() + slideInVertically(initialOffsetY = { it }),
            exit = fadeOut() + slideOutVertically(targetOffsetY = { it }),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = bottomInset + 16.dp)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                tonalElevation = 2.dp,
                shadowElevation = 4.dp,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // 显示选中数量
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = {
                                selectedMessagesCopyJob?.cancel()
                                selectedMessagesCopyJob = null
                                isCopyingSelectedMessages = false
                                isMultiSelectMode = false
                                selectedMessageIndices = emptySet()
                                showMultiSelectActionsMenu = false
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.exit_multi_select),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        
                        Text(
                            text = if (selectedMessageIndices.isEmpty()) {
                                stringResource(R.string.multi_select)
                            } else {
                                stringResource(R.string.selected_count, selectedMessageIndices.size)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.wrapContentWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val allSelectableSelected =
                            selectableMessageIndices.isNotEmpty() &&
                                    selectableMessageIndices.all { selectedMessageIndices.contains(it) }

                        IconButton(
                            onClick = {
                                selectedMessageIndices =
                                        if (allSelectableSelected) {
                                            emptySet()
                                        } else {
                                            selectableMessageIndices
                                        }
                            },
                            enabled = selectableMessageIndices.isNotEmpty(),
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.SelectAll,
                                contentDescription = stringResource(
                                    if (allSelectableSelected) R.string.clear_selection else R.string.select_all_messages
                                ),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        Box {
                            IconButton(
                                onClick = { showMultiSelectActionsMenu = true },
                                enabled = selectedMessageIndices.isNotEmpty(),
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = stringResource(R.string.multi_select_actions),
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            DropdownMenu(
                                expanded = showMultiSelectActionsMenu,
                                onDismissRequest = { showMultiSelectActionsMenu = false },
                                modifier = Modifier
                                    .width(180.dp)
                                    .background(
                                        MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(6.dp)
                                    ),
                                properties = PopupProperties(
                                    focusable = true,
                                    dismissOnBackPress = true,
                                    dismissOnClickOutside = true
                                )
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            stringResource(R.string.copy_text),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontSize = 13.sp
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.ContentCopy,
                                            contentDescription = stringResource(R.string.copy_text),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    enabled = !isCopyingSelectedMessages,
                                    modifier = Modifier.height(36.dp),
                                    onClick = {
                                        showMultiSelectActionsMenu = false
                                        val messagesToCopy = selectedMessageIndices
                                            .sorted()
                                            .mapNotNull(chatHistory::getOrNull)
                                        isCopyingSelectedMessages = true
                                        selectedMessagesCopyJob = selectedMessagesCopyScope.launch {
                                            val currentCopyJob = coroutineContext[Job]
                                            try {
                                                val copiedText = withContext(Dispatchers.Default) {
                                                    buildSelectedMessagesPlainText(messages = messagesToCopy) { markdown ->
                                                        markdownToPlainTextForCopy(markdown) { formulas ->
                                                            LatexMathMlConverter.convertAll(context, formulas)
                                                        }
                                                    }
                                                }
                                                if (copiedText.isNotEmpty()) {
                                                    clipboardManager.setText(AnnotatedString(copiedText))
                                                    Toast.makeText(context, context.getString(R.string.message_copied_to_clipboard), Toast.LENGTH_SHORT).show()
                                                    isMultiSelectMode = false
                                                    selectedMessageIndices = emptySet()
                                                } else {
                                                    Toast.makeText(context, context.getString(R.string.no_text_to_copy), Toast.LENGTH_SHORT).show()
                                                }
                                            } catch (cancellation: CancellationException) {
                                                throw cancellation
                                            } catch (error: Exception) {
                                                AppLogger.e("ChatScreenContent", "Failed to copy selected messages", error)
                                                Toast.makeText(context, context.getString(R.string.dialog_copy_failed, error.localizedMessage ?: error.javaClass.simpleName), Toast.LENGTH_SHORT).show()
                                            } finally {
                                                if (selectedMessagesCopyJob === currentCopyJob) {
                                                    selectedMessagesCopyJob = null
                                                    isCopyingSelectedMessages = false
                                                }
                                            }
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            stringResource(R.string.add_selected_to_memory),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontSize = 13.sp
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.CheckCircle,
                                            contentDescription = stringResource(R.string.add_selected_to_memory),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    enabled = selectedMessageIndices.isNotEmpty(),
                                    modifier = Modifier.height(36.dp),
                                    onClick = {
                                        showMultiSelectActionsMenu = false
                                        val selectedMessages = selectedMessageIndices
                                            .mapNotNull { index -> chatHistory.getOrNull(index) }
                                            .sortedBy { it.timestamp }
                                        actualViewModel.enqueueSelectedMessagesForMemoryAutoSave(selectedMessages)
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            stringResource(R.string.share_selected),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontSize = 13.sp
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Share,
                                            contentDescription = stringResource(R.string.share_selected),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    enabled = selectedMessageIndices.isNotEmpty() && !isGeneratingImage,
                                    modifier = Modifier.height(36.dp),
                                    onClick = {
                                        showMultiSelectActionsMenu = false
                                        sharePreviewUri = null
                                        sharePreviewThinkingExpanded = false
                                        sharePreviewExpandThinkToolsGroups = false
                                        sharePreviewIncludeBackground = hasBackgroundImage
                                        sharePreviewBorderWidth = 1.5f
                                        showSharePreviewDialog = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            stringResource(R.string.delete_selected),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontSize = 13.sp
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = stringResource(R.string.delete_selected),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    enabled = selectedMessageIndices.isNotEmpty(),
                                    modifier = Modifier.height(36.dp),
                                    onClick = {
                                        showMultiSelectActionsMenu = false
                                        showDeleteSelectedConfirmDialog = true
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Stop reading button
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            val endPadding = 16.dp
            val bottomPadding = 80.dp
            val fabSize = 40.dp

            val containerWidthPx = with(density) { maxWidth.toPx() }
            val containerHeightPx = with(density) { maxHeight.toPx() }
            val fabSizePx = with(density) { fabSize.toPx() }
            val bottomInsetPx = with(density) { bottomInset.toPx() }

            val initialOffsetXPx =
                (containerWidthPx - with(density) { (endPadding + fabSize).toPx() }).coerceAtLeast(0f)
            val initialOffsetYPx =
                (containerHeightPx - with(density) { (bottomPadding + bottomInset + fabSize).toPx() }).coerceAtLeast(0f)

            var stopButtonOffsetXPx by rememberSaveable { mutableFloatStateOf(initialOffsetXPx) }
            var stopButtonOffsetYPx by rememberSaveable { mutableFloatStateOf(initialOffsetYPx) }

            val maxX = (containerWidthPx - fabSizePx).coerceAtLeast(0f)
            val maxY = (containerHeightPx - fabSizePx - bottomInsetPx).coerceAtLeast(0f)

            // 屏幕尺寸变化（旋转/分屏）时，确保按钮仍然在可见区域内
            LaunchedEffect(maxX, maxY) {
                stopButtonOffsetXPx = stopButtonOffsetXPx.coerceIn(0f, maxX)
                stopButtonOffsetYPx = stopButtonOffsetYPx.coerceIn(0f, maxY)
            }

            AnimatedVisibility(
                visible = isSpeechSessionActive || isSpeechPaused || isAutoReadEnabled,
                enter = fadeIn() + slideInHorizontally(initialOffsetX = { it }),
                exit = fadeOut() + slideOutHorizontally(targetOffsetX = { it }),
                modifier = Modifier
                    .offset {
                        IntOffset(
                            stopButtonOffsetXPx.roundToInt(),
                            stopButtonOffsetYPx.roundToInt()
                        )
                    }
                    .pointerInput(maxX, maxY) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            stopButtonOffsetXPx = (stopButtonOffsetXPx + dragAmount.x).coerceIn(0f, maxX)
                            stopButtonOffsetYPx = (stopButtonOffsetYPx + dragAmount.y).coerceIn(0f, maxY)
                        }
                    }
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SmallFloatingActionButton(
                        modifier = Modifier.align(Alignment.Top),
                        onClick = {
                            AppLogger.d(
                                "ChatScreenContent",
                                "speechControls pauseClick session=$isSpeechSessionActive paused=$isSpeechPaused autoRead=$isAutoReadEnabled"
                            )
                            actualViewModel.pauseSpeaking()
                        },
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Pause,
                            contentDescription = stringResource(R.string.pause_reading),
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    AnimatedVisibility(
                        visible = isSpeechPaused,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.align(Alignment.Top)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SmallFloatingActionButton(
                                onClick = {
                                    AppLogger.d(
                                        "ChatScreenContent",
                                        "speechControls resumeClick session=$isSpeechSessionActive paused=$isSpeechPaused autoRead=$isAutoReadEnabled"
                                    )
                                    actualViewModel.resumeSpeaking()
                                },
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = stringResource(R.string.resume_reading),
                                    modifier = Modifier.size(24.dp)
                                )
                            }

                            SmallFloatingActionButton(
                                onClick = {
                                    AppLogger.d(
                                        "ChatScreenContent",
                                        "speechControls stopClick session=$isSpeechSessionActive paused=$isSpeechPaused autoRead=$isAutoReadEnabled"
                                    )
                                    actualViewModel.stopSpeaking()
                                },
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Stop,
                                    contentDescription = stringResource(R.string.stop_reading),
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 结构异常导致当前轮次没有发出时，只在气泡附近给一句普通提示和行内操作；
        // 不展示声明、批次、成员数或技术处置选项。
        val stagedSendFallback by actualViewModel.stagedSendFallback.collectAsState()
        stagedSendFallback?.takeIf { it.chatId == currentChatId }?.let { notice ->
            Card(
                modifier =
                    Modifier.align(Alignment.TopCenter)
                        .padding(top = 72.dp, start = 16.dp, end = 16.dp)
                        .widthIn(max = 420.dp),
                colors =
                    CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Text(
                        "有消息没发出，内容还在",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(
                            onClick = {
                                coroutineScope.launch {
                                    scrollState.animateScrollTo(scrollState.maxValue)
                                }
                            },
                        ) { Text("查看") }
                        if (notice.canExplicitResend) {
                            TextButton(
                                onClick = { actualViewModel.resendDisplayedStagedTurn() },
                            ) { Text("发送这几条") }
                        }
                        TextButton(
                            onClick = { actualViewModel.dismissStagedSendFallback() },
                        ) { Text("返回编辑") }
                    }
                }
            }
        }

        val regenerateExplicitResend by actualViewModel.regenerateExplicitResend.collectAsState()
        regenerateExplicitResend?.takeIf { it.chatId == currentChatId }?.let {
            Card(
                modifier =
                    Modifier.align(Alignment.TopCenter)
                        .padding(top = 72.dp, start = 16.dp, end = 16.dp)
                        .widthIn(max = 420.dp),
                colors =
                    CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Text(
                        "无法替换这条回复。要把上一个问题再发一次吗？",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        "会作为新的请求重新发送，可能重新处理原问题。",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(
                            onClick = { actualViewModel.confirmRegenerateExplicitResend() },
                        ) { Text("重新发送") }
                        TextButton(
                            onClick = { actualViewModel.dismissRegenerateExplicitResend() },
                        ) { Text("取消") }
                    }
                }
            }
        }

        if (showDeleteSelectedConfirmDialog) {
            AlertDialog(
                onDismissRequest = { showDeleteSelectedConfirmDialog = false },
                title = { Text(stringResource(R.string.confirm_delete)) },
                text = {
                    Text(
                        pluralStringResource(
                            R.plurals.chat_delete_selected_messages_confirm,
                            selectedMessageIndices.size,
                            selectedMessageIndices.size,
                        )
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            actualViewModel.deleteMessages(selectedMessageIndices)
                            selectedMessageIndices = emptySet()
                            isMultiSelectMode = false
                            showDeleteSelectedConfirmDialog = false
                        }
                    ) { Text(stringResource(R.string.confirm_delete_action)) }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteSelectedConfirmDialog = false }) {
                        Text(stringResource(R.string.common_cancel))
                    }
                }
            )
        }

        if (showSharePreviewDialog) {
            LaunchedEffect(
                showSharePreviewDialog,
                selectedMessageIndices,
                sharePreviewThinkingExpanded,
                sharePreviewExpandThinkToolsGroups,
                sharePreviewIncludeBackground,
                sharePreviewBorderWidth
            ) {
                if (showSharePreviewDialog && selectedMessageIndices.isNotEmpty() && !isGeneratingImage) {
                    isGeneratingImage = true
                    actualViewModel.shareMessages(
                        context = context,
                        messageIndices = selectedMessageIndices,
                        userMessageColor = userMessageColor,
                        aiMessageColor = aiMessageColor,
                        userTextColor = userTextColor,
                        aiTextColor = aiTextColor,
                        systemMessageColor = systemMessageColor,
                        systemTextColor = systemTextColor,
                        thinkingBackgroundColor = thinkingBackgroundColor,
                        thinkingTextColor = thinkingTextColor,
                        chatStyle = chatStyle,
                        cursorUserBubbleLiquidGlass = cursorUserBubbleLiquidGlass,
                        cursorUserBubbleWaterGlass = cursorUserBubbleWaterGlass,
                        bubbleUserBubbleLiquidGlass = bubbleUserBubbleLiquidGlass,
                        bubbleUserBubbleWaterGlass = bubbleUserBubbleWaterGlass,
                        bubbleAiBubbleLiquidGlass = bubbleAiBubbleLiquidGlass,
                        bubbleAiBubbleWaterGlass = bubbleAiBubbleWaterGlass,
                        initialThinkingExpanded = sharePreviewThinkingExpanded,
                        expandThinkToolsGroups = sharePreviewExpandThinkToolsGroups,
                        includeBackground = sharePreviewIncludeBackground,
                        borderWidthDp = sharePreviewBorderWidth,
                        forceShowThinkingProcess = true,
                        onSuccess = { uri ->
                            sharePreviewUri = uri
                            isGeneratingImage = false
                        },
                        onError = { error ->
                            isGeneratingImage = false
                            AppLogger.e("ChatScreenContent", "Generate share image failed: $error")
                            android.widget.Toast.makeText(context, error, android.widget.Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
            ShareImagePreviewDialog(
                imageUri = sharePreviewUri,
                isGenerating = isGeneratingImage,
                thinkingExpanded = sharePreviewThinkingExpanded,
                expandThinkToolsGroups = sharePreviewExpandThinkToolsGroups,
                includeBackground = sharePreviewIncludeBackground,
                borderWidth = sharePreviewBorderWidth,
                onThinkingExpandedChange = { sharePreviewThinkingExpanded = it },
                onExpandThinkToolsGroupsChange = { sharePreviewExpandThinkToolsGroups = it },
                onIncludeBackgroundChange = { sharePreviewIncludeBackground = it },
                onBorderWidthChange = { sharePreviewBorderWidth = it },
                onDismiss = {
                    showSharePreviewDialog = false
                    sharePreviewUri = null
                },
                onShare = {
                    sharePreviewUri?.let { uri ->
                        try {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "image/png"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, context.getString(R.string.share_selected)))
                            showSharePreviewDialog = false
                            isMultiSelectMode = false
                            selectedMessageIndices = emptySet()
                            sharePreviewUri = null
                        } catch (e: Exception) {
                            AppLogger.e("ChatScreenContent", "Share failed", e)
                            android.widget.Toast.makeText(context, context.getString(R.string.share_failed), android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                onSave = {
                    sharePreviewUri?.let { uri ->
                        coroutineScope.launch {
                            val saved = saveShareImageToGallery(context, uri)
                            android.widget.Toast.makeText(
                                context,
                                if (saved) context.getString(R.string.image_saved) else context.getString(R.string.save_failed),
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            )
        }

        // 导出平台选择对话框
        if (showExportPlatformDialog) {
            ExportPlatformDialog(
                    onDismiss = { showExportPlatformDialog = false },
                    onSelectAndroid = { showAndroidExportDialog = true },
                    onSelectWindows = { showWindowsExportDialog = true }
            )
        }

        // Android导出设置对话框
        if (showAndroidExportDialog && webContentDir != null) {
            AndroidExportDialog(
                    workDir = webContentDir!!,
                    onDismiss = { showAndroidExportDialog = false },
                    onExport = { packageName, appName, iconUri, versionName, versionCode ->
                        showAndroidExportDialog = false
                        showExportProgressDialog = true
                        exportProgress = 0f
                        exportStatus = context.getString(R.string.chat_starting_export)

                        // 启动导出过程
                        coroutineScope.launch {
                            exportAndroidApp(
                                    context = context,
                                    packageName = packageName,
                                    appName = appName,
                                    versionName = versionName,
                                    versionCode = versionCode,
                                    iconUri = iconUri,
                                    webContentDir = webContentDir!!,
                                    onProgress = { progress, status ->
                                        exportProgress = progress
                                        exportStatus = status
                                    },
                                    onComplete = { success, filePath, errorMessage ->
                                        showExportProgressDialog = false
                                        exportSuccess = success
                                        exportFilePath = filePath
                                        exportErrorMessage = errorMessage
                                        showExportCompleteDialog = true
                                    }
                            )
                        }
                    }
            )
        }

        // Windows导出设置对话框
        if (showWindowsExportDialog && webContentDir != null) {
            WindowsExportDialog(
                    workDir = webContentDir!!,
                    onDismiss = { showWindowsExportDialog = false },
                    onExport = { appName, iconUri ->
                        showWindowsExportDialog = false
                        showExportProgressDialog = true
                        exportProgress = 0f
                        exportStatus = context.getString(R.string.chat_starting_export)

                        // 启动导出过程
                        coroutineScope.launch {
                            exportWindowsApp(
                                    context = context,
                                    appName = appName,
                                    iconUri = iconUri,
                                    webContentDir = webContentDir!!,
                                    onProgress = { progress, status ->
                                        exportProgress = progress
                                        exportStatus = status
                                    },
                                    onComplete = { success, filePath, errorMessage ->
                                        showExportProgressDialog = false
                                        exportSuccess = success
                                        exportFilePath = filePath
                                        exportErrorMessage = errorMessage
                                        showExportCompleteDialog = true
                                    }
                            )
                        }
                    }
            )
        }

        // 导出进度对话框
        if (showExportProgressDialog) {
            ExportProgressDialog(
                    progress = exportProgress,
                    status = exportStatus,
                    onCancel = { showExportProgressDialog = false }
            )
        }

        // 导出完成对话框
        if (showExportCompleteDialog) {
            ExportCompleteDialog(
                    success = exportSuccess,
                    filePath = exportFilePath,
                    errorMessage = exportErrorMessage,
                    onDismiss = { showExportCompleteDialog = false },
                    onOpenFile = { filePath ->
                        try {
                            val file = File(filePath)
                            val fileUri =
                                    FileProvider.getUriForFile(
                                            context,
                                            context.applicationContext.packageName +
                                                    ".fileprovider",
                                            file
                                    )
                            val intent = Intent(Intent.ACTION_VIEW)
                            intent.setDataAndType(
                                    fileUri,
                                    "application/vnd.android.package-archive"
                            )
                            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            context.startActivity(intent)
                        } catch (e: ActivityNotFoundException) {
                            AppLogger.e("ChatScreenContent", "无法打开文件: $filePath", e)
                        } catch (e: Exception) {
                            AppLogger.e("ChatScreenContent", "文件操作错误: ${e.message}", e)
                        }
                    }
            )
        }

        // 当需要编辑消息时，显示消息编辑器
        if (editingMessageIndex.value != null) {
            MessageEditor(
                editingMessageContent = editingMessageContent,
                onCancel = {
                    editingMessageIndex.value = null
                    editingMessageContent.value = ""
                    editingMessageType = null
                    editingMessageAnchor = null
                    editingResendTarget = null
                },
                onSave = {
                    val anchor = editingMessageAnchor
                    if (anchor != null) {
                        actualViewModel.updateMessageByAnchor(
                            chatId = anchor.chatId,
                            messageId = anchor.messageId,
                            timestamp = anchor.timestamp,
                            editedContent = editingMessageContent.value,
                        )
                    }
                    editingMessageIndex.value = null
                    editingMessageContent.value = ""
                    editingMessageType = null
                    editingMessageAnchor = null
                    editingResendTarget = null
                },
                onResend = {
                    val target = editingResendTarget
                    if (target != null) {
                        // 编辑并重发不再自动回滚工作区，也不额外弹技术确认；范围/身份核对
                        // 在事务里完成，被拒时编辑稿由 ViewModel 放回原会话草稿。
                        actualViewModel.rewindAndResendMessage(target, editingMessageContent.value)
                    }
                    editingMessageIndex.value = null
                    editingMessageContent.value = ""
                    editingMessageType = null
                    editingMessageAnchor = null
                    editingResendTarget = null
                },
                showResendButton = editingMessageType == "user"
            )
        }

        if (pendingRollbackScope != null) {
            val scope = pendingRollbackScope
            if (scope != null) {
                if (scope.mode == com.ai.assistance.operit.services.core.StagedRollbackMode.STAGED_BATCH) {
                    // 待发分条回滚：文案明确说明只删这条及其后的同批待发成员、正文放回输入框，
                    // 并提示只想改文字时使用「编辑并重发」。确认后只走待发事务，不按新状态
                    // 切换成普通历史回滚，也不动工作区。
                    StagedBatchRollbackConfirmDialog(
                        expectedDeletedCount = scope.expectedDeletedMessageIds.size,
                        onConfirm = {
                            actualViewModel.rollbackToMessage(scope)
                            pendingRollbackScope = null
                            pendingRollbackTarget = null
                        },
                        onDismiss = {
                            pendingRollbackScope = null
                            pendingRollbackTarget = null
                        },
                    )
                } else {
                    WorkspaceChangeConfirmDialog(
                        mode = WorkspaceChangeConfirmMode.ROLLBACK,
                        changes = rollbackPreview,
                        onConfirm = {
                            actualViewModel.rollbackToMessage(scope)
                            pendingRollbackScope = null
                            pendingRollbackTarget = null
                        },
                        onDismiss = {
                            pendingRollbackScope = null
                            pendingRollbackTarget = null
                        }
                    )
                }
            }
        }

        if (pendingRewindTarget != null && pendingRewindContent != null) {
            WorkspaceChangeConfirmDialog(
                mode = WorkspaceChangeConfirmMode.EDIT_AND_RESEND,
                changes = rewindPreview,
                onConfirm = {
                    val target = pendingRewindTarget
                    val content = pendingRewindContent
                    if (target != null && content != null) {
                        // 提交时用的是同一个目标对象：会话、消息 id、批次都还是打开
                        // 编辑器时那一条，不是按最新列表重新算出来的。
                        actualViewModel.rewindAndResendMessage(target, content)
                    }
                    pendingRewindTarget = null
                    pendingRewindContent = null
                },
                onDismiss = {
                    pendingRewindTarget = null
                    pendingRewindContent = null
                }
            )
        }
    }
}

@Composable
fun ChatHistorySelectorPanel(
        actualViewModel: ChatViewModel,
        chatHistories: List<ChatHistory>,
        currentChatId: String,
        showChatHistorySelector: Boolean,
        historyListState: LazyListState,
        onChatScreenGestureConsumed: (Boolean) -> Unit,
        searchQuery: String,
        onSearchQueryChange: (String) -> Unit,
        activePrompt: ActivePrompt,
        historyDisplayMode: ChatHistoryDisplayMode,
        onDisplayModeChange: (ChatHistoryDisplayMode) -> Unit,
        autoSwitchCharacterCard: Boolean,
        onAutoSwitchCharacterCardChange: (Boolean) -> Unit,
        autoSwitchChatOnCharacterSelect: Boolean,
        onAutoSwitchChatOnCharacterSelectChange: (Boolean) -> Unit
) {
    // 历史选择器面板（不再包含遮罩层，遮罩层已在外部处理）
    Box(
            modifier =
                    Modifier.width(280.dp)
                            .fillMaxHeight()
                            .background(
                                    color =
                                            MaterialTheme.colorScheme.surface.copy(
                                                    alpha = 0.95f
                                            ),
                                    shape = RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp)
                            )
    ) {
        val activeStreamingChatIds by actualViewModel.activeStreamingChatIds.collectAsState()
        // 直接使用ChatHistorySelector
        ChatHistorySelector(
                modifier = Modifier.fillMaxSize().padding(top = 8.dp),
                onNewChat = { characterCardName, characterGroupId ->
                    actualViewModel.createNewChat(characterCardName, characterGroupId)
                    // 创建新对话后自动收起侧边框
                    actualViewModel.showChatHistorySelector(false)
                },
                onSelectChat = { chatId ->
                    actualViewModel.switchChat(chatId)
                    // 切换聊天后也自动收起侧边框
                    actualViewModel.showChatHistorySelector(false)
                },
                onDeleteChat = { chatId -> actualViewModel.deleteChatHistory(chatId) },
                onUpdateChatTitle = { chatId, newTitle ->
                    actualViewModel.updateChatTitle(chatId, newTitle)
                },
                onUpdateChatBinding = { chatId, characterCardName, characterGroupId ->
                    actualViewModel.updateChatCharacterBinding(chatId, characterCardName, characterGroupId)
                },
                onCreateGroup = { groupName, characterCardName, characterGroupId ->
                    actualViewModel.createGroup(groupName, characterCardName, characterGroupId)
                },
                onUpdateChatOrderAndGroup = { reorderedHistories, movedItem, targetGroup ->
                    actualViewModel.updateChatOrderAndGroup(
                            reorderedHistories,
                            movedItem,
                            targetGroup
                    )
                },
                onUpdateGroupName = { oldName, newName, characterCardName ->
                    actualViewModel.updateGroupName(oldName, newName, characterCardName)
                },
                onDeleteGroup = { groupName, deleteChats, characterCardName ->
                    actualViewModel.deleteGroup(groupName, deleteChats, characterCardName)
                },
                chatHistories = chatHistories,
                currentId = currentChatId,
                activeStreamingChatIds = activeStreamingChatIds,
                lazyListState = historyListState,
                onBack = { actualViewModel.toggleChatHistorySelector() },
                searchQuery = searchQuery,
                onSearchQueryChange = onSearchQueryChange,
                historyDisplayMode = historyDisplayMode,
                onDisplayModeChange = onDisplayModeChange,
                autoSwitchCharacterCard = autoSwitchCharacterCard,
                onAutoSwitchCharacterCardChange = onAutoSwitchCharacterCardChange,
                autoSwitchChatOnCharacterSelect = autoSwitchChatOnCharacterSelect,
                onAutoSwitchChatOnCharacterSelectChange = onAutoSwitchChatOnCharacterSelectChange,
                onQuickScrollInteractionChange = { consumed ->
                    GestureStateHolder.isChatScreenGestureConsumed = consumed
                    onChatScreenGestureConsumed(consumed)
                },
                activePrompt = activePrompt
        )
    }
}
