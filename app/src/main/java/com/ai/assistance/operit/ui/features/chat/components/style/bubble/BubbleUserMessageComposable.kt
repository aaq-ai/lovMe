package com.ai.assistance.operit.ui.features.chat.components.style.bubble

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.util.Base64
import com.ai.assistance.operit.util.AppLogger
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.ui.text.style.TextAlign
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Assistant
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ScreenshotMonitor
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.rememberAsyncImagePainter
import com.ai.assistance.operit.R
import com.ai.assistance.operit.core.chat.ReplyQuoteFormat
import com.ai.assistance.operit.data.model.ChatMessage
import com.ai.assistance.operit.core.chat.ProactiveWakeBadgeStore
import com.ai.assistance.operit.data.model.ChatMessageDisplayMode
import com.ai.assistance.operit.data.preferences.CharacterCardManager
import com.ai.assistance.operit.data.preferences.DisplayPreferencesManager
import com.ai.assistance.operit.data.preferences.UserPreferencesManager
import com.ai.assistance.operit.ui.features.chat.components.attachments.AttachmentViewerDialog
import com.ai.assistance.operit.ui.features.chat.components.attachments.ChatAttachment
import com.ai.assistance.operit.ui.features.chat.components.style.common.HiddenUserMessagePlaceholderContent
import com.ai.assistance.operit.ui.features.chat.components.style.common.ReplyQuoteBlock
import com.ai.assistance.operit.ui.features.chat.components.style.common.isReplyQuoteFromUser
import com.ai.assistance.operit.api.chat.llmprovider.MediaLinkParser
import com.ai.assistance.operit.util.ImageBitmapLimiter
import com.ai.assistance.operit.data.model.UserStickerMarkup
import com.ai.assistance.operit.data.model.VoiceTranscriptEntity
import com.ai.assistance.operit.data.model.VoiceTranscriptMarkup
import com.ai.assistance.operit.core.chat.VoiceClip
import com.ai.assistance.operit.core.chat.VoiceClipModel
import com.ai.assistance.operit.ui.features.chat.components.voice.VoiceClipBar
import com.ai.assistance.operit.util.ImagePoolManager
import com.ai.assistance.operit.util.ChatMarkupRegex
import com.ai.assistance.operit.ui.theme.applyFontFamilyToTypography
import com.ai.assistance.operit.ui.theme.isLiquidGlassSupported
import com.ai.assistance.operit.ui.theme.isWaterGlassSupported
import com.ai.assistance.operit.core.chat.receipt.LovmeReceiptState
import com.ai.assistance.operit.core.chat.receipt.lovmeAvatarReceiptSlot
import com.ai.assistance.operit.ui.theme.LocalThemePreferenceSnapshot
import com.ai.assistance.operit.ui.theme.liquidGlass
import com.ai.assistance.operit.ui.theme.resolveConfiguredFontFamily
import com.ai.assistance.operit.ui.theme.waterGlass
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

@SuppressLint("UnusedBoxWithConstraintsScope")
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BubbleUserMessageComposable(
    message: ChatMessage,
    backgroundColor: Color,
    textColor: Color,
    enableLiquidGlass: Boolean = false,
    enableWaterGlass: Boolean = false,
    bubbleImageStyle: BubbleImageStyleConfig? = null,
    bubbleRoundedCornersEnabled: Boolean = true,
    bubbleContentPaddingLeft: Float = 12f,
    bubbleContentPaddingRight: Float = 12f,
    enableDialogs: Boolean = true,
    /**
     * 是否显示这条消息的头部（头像、名字、日期时间）。
     *
     * 五分钟内连续发送的文字里，只有组内第一条显示。隐藏的只是「重复的那份」，
     * 消息本身、它的时间和它的操作能力都还在。
     */
    showMessageHeader: Boolean = true,
    /**
     * 长按这条消息里的表情时调用，用来打开消息菜单。
     *
     * 表情图自己带点击手势（点一下播 GIF），而 clickable 会在按下时消费指针事件，
     * 外层消息那层的 combinedClickable 就再也等不到长按——所以长按必须从表情图
     * 内部接住再往上抛，不能靠冒泡。
     */
    onStickerLongPress: (() -> Unit)? = null,
    /**
     * AI 气泡色，只给引用块上色用：引用的是 AI 的话，引用块底色取它。
     *
     * 默认 Color.Unspecified 时用主题的 surface（和 AI 气泡的默认色一致），
     * 这样没传这个参数的调用方（例如导出图片）画出来仍是原来的观感。
     */
    quotedAiBubbleColor: Color = Color.Unspecified,
    /**
     * 长按某条语音的转写正文，改正这一条的「正文：」。
     *
     * 参数是音频路径和新正文。失败块没有正文，不调用。
     */
    onEditVoiceTranscript: ((filePath: String, newText: String) -> Unit)? = null,
    /** 送达 / 已读：这一条的状态，头像列那两档要按它画。 */
    receiptState: LovmeReceiptState = LovmeReceiptState.NONE,
) {
    val context = LocalContext.current
    // 聊天页根部提供的查看层入口：有了它图片就画在聊天页同一层，能模糊聊天页本身；
    // 没有时（被别处单独调用）退回本组件的独立窗口，行为与以前一致。
    val imageViewerLauncher = com.ai.assistance.operit.ui.features.chat.components.LocalImageViewerLauncher.current
    val isHiddenPlaceholder =
        message.sender == "user" &&
            message.displayMode == ChatMessageDisplayMode.HIDDEN_PLACEHOLDER
    if (message.displayMode == ChatMessageDisplayMode.OPTION_ANSWER) {
        com.ai.assistance.operit.ui.features.chat.components.segment.OptionAnswerCapsule(message.content)
        return
    }
    val effectiveBackgroundColor =
        if (isHiddenPlaceholder) {
            Color.Transparent
        } else {
            backgroundColor
        }
    val effectiveTextColor =
        textColor
    val preferencesManager = remember { UserPreferencesManager.getInstance(context) }
    val displayPreferencesManager = remember { DisplayPreferencesManager.getInstance(context) }
    val characterCardManager = remember { CharacterCardManager.getInstance(context) }
    val themeSnapshot = LocalThemePreferenceSnapshot.current
    val bubbleShowAvatar = themeSnapshot.bubbleShowAvatar
    val showAvatarTimestamp = themeSnapshot.showAvatarTimestamp
    val bubbleWideLayoutEnabled = themeSnapshot.bubbleWideLayoutEnabled
    // 这条消息自己的时间，取 timestamp 而不是从时间胶囊文本里解析 —— 胶囊里没有秒。
    // 关闭「显示头像旁的时间」时直接给空串，复用头部行对空时间的隐藏判断，也不再格式化。
    val timestampLabel =
        remember(message.timestamp, showAvatarTimestamp) {
            if (showAvatarTimestamp) formatMessageClock(message.timestamp) else ""
        }
    // 关闭宽布局时侧排只显示 HH:mm；宽布局继续沿用 A03 的完整日期时间显示。
    val sideTimestampLabel =
        remember(message.timestamp, showAvatarTimestamp) {
            if (showAvatarTimestamp) formatBubbleSideClock(message.timestamp) else ""
        }
    // 点时间打开「额外信息注入」附件：默认关闭，只有这条消息真的带了注入内容时才能打开。
    var showTimeInjection by remember(message.timestamp) { mutableStateOf(false) }
    val customUserAvatarUri = themeSnapshot.customUserAvatarUri
    val globalUserAvatarUri by displayPreferencesManager.globalUserAvatarUri.collectAsState(initial = null)
    val globalUserName by displayPreferencesManager.globalUserName.collectAsState(initial = null)
    val showUserName = themeSnapshot.showUserName
    val avatarShapePref = themeSnapshot.avatarShape
    val avatarCornerRadius = themeSnapshot.avatarCornerRadius
    val bubbleUserUseCustomFont = themeSnapshot.bubbleUserUseCustomFont
    val bubbleUserFontType = themeSnapshot.bubbleUserFontType
    val bubbleUserSystemFontName = themeSnapshot.bubbleUserSystemFontName
    val bubbleUserCustomFontPath = themeSnapshot.bubbleUserCustomFontPath
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    // 用户表情（用户表情）：正文里是「图片 link + 一行标记」。先把这一对整体摘出来，
    // 剩下的正文再交给原来的解析器——否则标记会当成普通文字显示，图片也会当成普通
    // 图片挂在气泡上面，两个都不对。
    val stickerContent = remember(message.content) { UserStickerMarkup.extract(message.content) }

    // 语音转写块是给模型读的（原文件路径、完整转写、一句语气），气泡里一个字都不显示。
    // 不摘掉的话，「文件：/sdcard/…」「语气：…」会当成用户自己打的字排进气泡里。
    val voiceContent =
        remember(stickerContent.content) { VoiceTranscriptMarkup.extract(stickerContent.content) }

    // Parse message content to separate text and attachments
    val parseResult =
        remember(voiceContent.content, isHiddenPlaceholder) {
            if (isHiddenPlaceholder) {
                MessageParseResult(processedText = "", trailingAttachments = emptyList())
            } else {
                parseMessageContent(context, voiceContent.content)
            }
        }
    val textContent = parseResult.processedText
    /**
     * 要画成标签的尾部附件。
     *
     * 图片的 `<attachment type="image/...">` 是给模型看的元数据，图片本身已经由
     * [parseResult].imageLinks 画出来了；再给它画一条 `1000141629.jpg` 标签就成了
     * 图片下面挂着文件名。单图消息以前正好命中「尾部附件」判定，于是有标签；多图
     * 时中间隔着 link 和正文，判定没命中，反而没有标签——同一个东西两种样子，
     * 纯粹是巧合。这里统一按类型排除，跟命中与否无关。
     */
    val visibleTrailingAttachments =
        parseResult.trailingAttachments.filterNot { it.isImageAttachmentData() }

    /**
     * 这条消息里的语音，一条一段，各自带自己的转写。
     *
     * 依据是**正文里的音频附件标签**，不是上面的附件列表：插件在 prompt_input 钩子里直接把
     * `<attachment type="audio/mp4">` 写进正文时，附件列表里什么都没有，只看列表就漏画。
     * 路径同时是转写记录的主键，所以每条语音的状态各归各的，不会串到别的条上。
     */
    val voicePaths =
        remember(stickerContent.content) {
            VoiceTranscriptMarkup.audioAttachmentPaths(stickerContent.content)
        }
    val voiceRecords by
        remember(voicePaths) {
                if (voicePaths.isEmpty()) {
                    flowOf(emptyMap<String, VoiceTranscriptEntity>())
                } else {
                    com.ai.assistance.operit.api.chat.voice.VoiceTranscriptStore.observe(
                        context,
                        voicePaths,
                    )
                }
            }
            .collectAsState(initial = emptyMap())
    val voiceClips: List<VoiceClip> =
        remember(stickerContent.content, voiceRecords) {
            VoiceClipModel.clips(stickerContent.content, voiceRecords)
        }
    /** 语音不进附件标签那一行：它有自己的播放条（见下面的 voiceClips）。 */
    val nonVoiceTrailingAttachments =
        visibleTrailingAttachments.filterNot { it.isAudioAttachmentData() }
    /**
     * 这条消息有没有一块属于自己的文字气泡要画。
     *
     * 纯图片消息的文字部分是空的（图片走 imageLinks，不在正文里）。以前照样画一个
     * `defaultMinSize(minHeight = 44.dp)` 的 Surface 并把空字符串塞进 Text，结果图片
     * 下面挂着一个没有内容的圆角空块。空就是空，不画。
     *
     * 隐藏占位（五分钟分组的后续条）和「正在输入」的占位有自己的内容，照常画。
     */
    val hasTextBubble = shouldRenderTextBubble(textContent, isHiddenPlaceholder)
    val trailingAttachments = parseResult.trailingAttachments
    val replyInfo = parseResult.replyInfo
    val imageLinks = parseResult.imageLinks
    /**
     * 该按附件自带的路径画成图片的那些附件。
     *
     * 开了「模型支持识图」时图片附件会被转成 image link（见 AIMessageManager），走
     * 上面的 imageLinks 画；没开时正文里只剩 `<attachment type="image/...">`，那是
     * 给模型看的元数据，界面上这边不画图片（imageLinks 是空的），上面又不画标签
     * （按类型把图片附件排除了），于是整块是空白——照片发出去了，聊天页看不见，
     * 只有对面 AI 知道收到了。
     *
     * 只在 imageLinks 为空时接管：同一条消息不会两种都有，真有两种也只画 link，
     * 免得同一张照片画两遍。
     */
    val fileImageAttachments =
        if (imageLinks.isEmpty()) {
            parseResult.trailingAttachments.filter { it.isImageAttachmentData() }
        } else {
            emptyList()
        }
    val proxySenderName = if (isHiddenPlaceholder) null else parseResult.proxySenderName

    val isProxySender = !proxySenderName.isNullOrBlank()
    val proxyAvatarUri by remember(proxySenderName, themeSnapshot.customAiAvatarUri) {
        if (isProxySender) {
            try {
                runBlocking {
                    val characterCard = characterCardManager.findCharacterCardByName(proxySenderName!!)
                    if (characterCard != null) {
                        preferencesManager.getAiAvatarForCharacterCardFlow(characterCard.id)
                    } else {
                        flowOf(themeSnapshot.customAiAvatarUri)
                    }
                }
            } catch (_: Exception) {
                flowOf(themeSnapshot.customAiAvatarUri)
            }
        } else {
            flowOf(themeSnapshot.customAiAvatarUri)
        }
    }.collectAsState(initial = null)

    val avatarUri = remember(customUserAvatarUri, globalUserAvatarUri, proxyAvatarUri, isProxySender) {
        when {
            isProxySender && !proxyAvatarUri.isNullOrEmpty() -> proxyAvatarUri
            isProxySender -> null
            !customUserAvatarUri.isNullOrEmpty() -> customUserAvatarUri
            !globalUserAvatarUri.isNullOrEmpty() -> globalUserAvatarUri
            else -> null
        }
    }
    val avatarShape = remember(avatarShapePref, avatarCornerRadius) {
        if (avatarShapePref == UserPreferencesManager.AVATAR_SHAPE_SQUARE) {
            RoundedCornerShape(avatarCornerRadius.dp)
        } else {
            CircleShape
        }
    }
    val resolvedDisplayName = if (isProxySender) proxySenderName else globalUserName
    // 组内后续消息：头部整体让位。这里改的是「要不要画」，不是数据本身——
    // 头像 URI、显示名、时间戳都照常算好，只是不重复画一遍。
    val shouldShowResolvedName =
        showMessageHeader && !isHiddenPlaceholder && if (isProxySender) true else showUserName
    val shouldShowAvatar = showMessageHeader && !isHiddenPlaceholder && bubbleShowAvatar

    // 关闭宽布局时的侧排：头像在内容列外侧、对齐整组内容的开头；时间移到首泡外侧下沿。
    // 空气泡（隐藏占位）没有头像，仍保持原来的居中占位，不跟侧排混在一起。
    val sideLayout = !bubbleWideLayoutEnabled && !isHiddenPlaceholder
    val sideAvatarReserved = sideLayout && bubbleShowAvatar
    val sideAvatarVisible = sideLayout && shouldShowAvatar
    val sideNameVisible =
        sideLayout && shouldShowResolvedName && !resolvedDisplayName.isNullOrEmpty()
    val sideTimestampVisible =
        sideLayout && showMessageHeader && sideTimestampLabel.isNotEmpty()
    val timeInjectionAvailable = !parseResult.timeInjection?.content.isNullOrBlank()
    // 首屏有时间时，文字泡优先；纯媒体无正文时跟首个媒体（表情、图片、语音）。
    val timestampOnText = hasTextBubble
    val timestampOnSticker = !timestampOnText && stickerContent.refs.isNotEmpty()
    val timestampOnImage =
        !timestampOnText &&
            !timestampOnSticker &&
            (imageLinks.isNotEmpty() || fileImageAttachments.isNotEmpty())
    val timestampOnVoice =
        !timestampOnText && !timestampOnSticker && !timestampOnImage && voiceClips.isNotEmpty()
    val timestampOnAttachment =
        !timestampOnText &&
            !timestampOnSticker &&
            !timestampOnImage &&
            !timestampOnVoice &&
            nonVoiceTrailingAttachments.isNotEmpty()
    val bubbleVerticalPadding = bubbleVerticalPaddingDp(themeSnapshot.bubbleContentPaddingVertical)
    val bubbleMinHeight = bubbleTextMinHeightDp(themeSnapshot.bubbleContentPaddingVertical)

    // 添加状态控制内容预览
    val showContentPreview = remember { mutableStateOf(false) }
    val selectedChatAttachment = remember { mutableStateOf<ChatAttachment?>(null) }
    /**
     * 没有聊天页根部查看层时，独立查看窗口要看的那批图。
     *
     * 开识图的照片现成能从 imageLinks 拼出来；没开的那批只有附件路径，图是缩略图
     * 组件解完回传上来的，得在这儿带一下，否则独立窗口那条路没图可看。
     */
    val standaloneViewerImages =
        remember {
            mutableStateOf<List<com.ai.assistance.operit.ui.features.chat.components.ViewerImage>?>(null)
        }

    // 图片查看页：整组图片 + 从第几张开始看。
    // 存整组而不是单张，是为了能在查看页里左右滑看同一条消息的全部图片。
    val showImagePreview = remember { mutableStateOf(false) }
    val imageViewerStart = remember { mutableStateOf(0) }
    val baseTypography = MaterialTheme.typography
    val bubbleTypography =
        remember(
            context,
            bubbleUserUseCustomFont,
            bubbleUserFontType,
            bubbleUserSystemFontName,
            bubbleUserCustomFontPath,
            baseTypography,
        ) {
            applyFontFamilyToTypography(
                baseTypography = baseTypography,
                fontFamily =
                    resolveConfiguredFontFamily(
                        context = context,
                        useCustomFont = bubbleUserUseCustomFont,
                        fontType = bubbleUserFontType,
                        systemFontName = bubbleUserSystemFontName,
                        customFontPath = bubbleUserCustomFontPath,
                    ),
            )
        }
    val waterGlassEnabled = !isHiddenPlaceholder && enableWaterGlass && isWaterGlassSupported()
    val liquidGlassEnabled =
        !isHiddenPlaceholder && !waterGlassEnabled && enableLiquidGlass && isLiquidGlassSupported()
    val effectiveBubbleImageStyle =
        if (isHiddenPlaceholder || liquidGlassEnabled || waterGlassEnabled) {
            null
        } else {
            bubbleImageStyle
        }

    MaterialTheme(typography = bubbleTypography) {
    val bubbleShape =
        if (bubbleRoundedCornersEnabled) RoundedCornerShape(20.dp, 4.dp, 20.dp, 20.dp)
        else RoundedCornerShape(0.dp)

    val replyQuoteBlock: @Composable () -> Unit = {
        // 引用块：颜色跟着被引用的那条消息的气泡色走（见 ReplyQuoteBlock）。
        replyInfo?.let { reply ->
            val quotedColor =
                if (
                    isReplyQuoteFromUser(
                        sender = reply.sender,
                        configuredUserName = globalUserName,
                        userFallbackLabel = context.getString(R.string.ai_message_user),
                    )
                ) {
                    backgroundColor
                } else if (quotedAiBubbleColor == Color.Unspecified) {
                    MaterialTheme.colorScheme.surface
                } else {
                    quotedAiBubbleColor
                }
            ReplyQuoteBlock(
                sender = reply.sender,
                content = reply.content,
                quotedBubbleColor = quotedColor,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(
                            start = if (sideLayout) 0.dp else 32.dp,
                            bottom = 4.dp,
                        ),
            )
        }
    }

    val messageBlocks: @Composable () -> Unit = {
        // 用户表情：不带气泡背景，和 AI 表情同一种画法（GIF 照样能播）。
        // 放在图片区之前，也就是气泡上面——「表情在前、文字在后」和发出去时一致。
        if (stickerContent.refs.isNotEmpty()) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(
                            bottom = 4.dp,
                            start = if (sideLayout) 0.dp else 32.dp,
                        ),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.End,
            ) {
                stickerContent.refs.forEachIndexed { index, ref ->
                    key(ref.name, ref.imageId) {
                        val sticker: @Composable () -> Unit = {
                            com.ai.assistance.operit.ui.features.chat.components.sticker.UserStickerBubble(
                                name = ref.name,
                                imageId = ref.imageId,
                                maxWidth = 160.dp,
                                onLongClick = onStickerLongPress,
                            )
                        }
                        if (sideLayout && sideTimestampVisible && timestampOnSticker && index == 0) {
                            BubbleSideTimestampRow(
                                timestampLabel = sideTimestampLabel,
                                showTimestamp = true,
                                alignEnd = true,
                                timestampClickable = timeInjectionAvailable,
                                onTimestampClick = { showTimeInjection = true },
                            ) { sticker() }
                        } else {
                            sticker()
                        }
                    }
                }
            }
        }

        // Display image links from pool
        if (imageLinks.isNotEmpty()) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(
                            bottom = 4.dp,
                            start = if (sideLayout) 0.dp else 32.dp,
                        ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.End,
            ) {
                imageLinks.forEachIndexed { index, imageLink ->
                    val thumbnail: @Composable () -> Unit = {
                        ChatImageThumbnail(
                            imageLink = imageLink,
                            onClick = {
                                val start = imageLinks.indexOf(imageLink).coerceAtLeast(0)
                                // 查看页要高清：这里只给 id，由查看层自己按屏幕尺寸解，
                                // 不能把 120dp 的缩略图放大了看，那会一片糊。
                                val viewerImages =
                                    imageLinks.map {
                                        com.ai.assistance.operit.ui.features.chat.components.ViewerImage(
                                            bitmap = it.bitmap,
                                            imagePoolId = it.id,
                                        )
                                    }
                                if (imageViewerLauncher != null) {
                                    // 交给聊天页根部的查看层：只有画在同一层才能模糊聊天页本身
                                    imageViewerLauncher.open(viewerImages, start)
                                } else {
                                    imageViewerStart.value = start
                                    showImagePreview.value = true
                                }
                            },
                            enabled = enableDialogs,
                            contentDescription = context.getString(R.string.user_uploaded_image),
                        )
                    }
                    if (sideLayout && sideTimestampVisible && timestampOnImage && index == 0) {
                        BubbleSideTimestampRow(
                            timestampLabel = sideTimestampLabel,
                            showTimestamp = true,
                            alignEnd = true,
                            timestampClickable = timeInjectionAvailable,
                            onTimestampClick = { showTimeInjection = true },
                        ) { thumbnail() }
                    } else {
                        thumbnail()
                    }
                }
            }
        }

        // 没开「模型支持识图」时照片走这里：正文里没有 image link，只有附件标签，
        // 就按附件自带的路径把图画出来（见 fileImageAttachments 的说明）。
        if (fileImageAttachments.isNotEmpty()) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(
                            bottom = 4.dp,
                            start = if (sideLayout) 0.dp else 32.dp,
                        ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.End,
            ) {
                fileImageAttachments.forEachIndexed { index, attachment ->
                    val thumbnail: @Composable () -> Unit = {
                        LovmeAttachmentImageThumbnail(
                            attachment = attachment,
                            textColor = textColor,
                            backgroundColor = backgroundColor,
                            enabled = enableDialogs,
                            contentDescription = context.getString(R.string.user_uploaded_image),
                            onOpen = { bitmap ->
                                if (!enableDialogs) return@LovmeAttachmentImageThumbnail
                                // 点开要看原图：把附件路径带过去，查看页按屏幕尺寸重新解码，
                                // 不能拿 120dp 的缩略图放大（会一片糊）。
                                val viewerImages =
                                    listOf(
                                        com.ai.assistance.operit.ui.features.chat.components.ViewerImage(
                                            bitmap = bitmap,
                                            imageFilePath = attachment.id,
                                        ),
                                    )
                                if (imageViewerLauncher != null) {
                                    imageViewerLauncher.open(viewerImages, 0)
                                } else {
                                    standaloneViewerImages.value = viewerImages
                                    showImagePreview.value = true
                                }
                            },
                        )
                    }
                    if (sideLayout && sideTimestampVisible && timestampOnImage && index == 0) {
                        BubbleSideTimestampRow(
                            timestampLabel = sideTimestampLabel,
                            showTimestamp = true,
                            alignEnd = true,
                            timestampClickable = timeInjectionAvailable,
                            onTimestampClick = { showTimeInjection = true },
                        ) { thumbnail() }
                    } else {
                        thumbnail()
                    }
                }
            }
        }

        if (voiceClips.isNotEmpty()) {
            val voiceContentHorizontalPadding = 12.dp
            BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                val maxBubbleWidth = if (bubbleWideLayoutEnabled) maxWidth else maxWidth * 0.85f
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.End,
                ) {
                    voiceClips.forEachIndexed { index, clip ->
                        key(clip.filePath) {
                            val voiceBar: @Composable () -> Unit = {
                                VoiceClipBar(
                                    clip = clip,
                                    textColor = effectiveTextColor,
                                    maxBubbleWidth = maxBubbleWidth,
                                    contentHorizontalPadding = voiceContentHorizontalPadding,
                                    enabled = enableDialogs,
                                    onCorrectTranscript =
                                        if (enableDialogs && onEditVoiceTranscript != null) {
                                            { newText -> onEditVoiceTranscript(clip.filePath, newText) }
                                        } else {
                                            null
                                        },
                                    bubble = { modifier, content ->
                                        UserBubbleSurface(
                                            modifier = modifier,
                                            shape = bubbleShape,
                                            imageStyle = effectiveBubbleImageStyle,
                                            backgroundColor = effectiveBackgroundColor,
                                            waterGlassEnabled = waterGlassEnabled,
                                            liquidGlassEnabled = liquidGlassEnabled,
                                            contentPadding = PaddingValues(horizontal = voiceContentHorizontalPadding, vertical = 10.dp),
                                            content = content,
                                        )
                                    },
                                )
                            }
                            if (sideLayout && sideTimestampVisible && timestampOnVoice && index == 0) {
                                BubbleSideTimestampRow(
                                    timestampLabel = sideTimestampLabel,
                                    showTimestamp = true,
                                    alignEnd = true,
                                    timestampClickable = timeInjectionAvailable,
                                    onTimestampClick = { showTimeInjection = true },
                                ) { voiceBar() }
                            } else {
                                voiceBar()
                            }
                        }
                    }
                }
            }
        }

        // Display trailing attachments above the message bubble
        if (nonVoiceTrailingAttachments.isNotEmpty()) {
            val attachmentsRow: @Composable () -> Unit = {
                Row(
                    modifier =
                        if (sideLayout) {
                            Modifier.wrapContentWidth(Alignment.End).padding(bottom = 4.dp)
                        } else {
                            Modifier.fillMaxWidth().padding(bottom = 4.dp)
                        },
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    nonVoiceTrailingAttachments.forEach { attachment ->
                        AttachmentTag(
                            attachment = attachment,
                            textColor = textColor,
                            backgroundColor = backgroundColor,
                            enabled = enableDialogs,
                            onClick = { attachmentData ->
                                if (!enableDialogs) return@AttachmentTag
                                selectedChatAttachment.value =
                                    ChatAttachment(
                                        id = attachmentData.id,
                                        filename = attachmentData.filename,
                                        mimeType = attachmentData.type,
                                        size = attachmentData.size,
                                        content = attachmentData.content,
                                    )
                                showContentPreview.value = true
                            },
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                }
            }
            if (sideLayout && sideTimestampVisible && timestampOnAttachment) {
                BubbleSideTimestampRow(
                    timestampLabel = sideTimestampLabel,
                    showTimestamp = true,
                    alignEnd = true,
                    timestampClickable = timeInjectionAvailable,
                    onTimestampClick = { showTimeInjection = true },
                ) { attachmentsRow() }
            } else {
                attachmentsRow()
            }
        }

        if (hasTextBubble) {
            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment =
                    if (isHiddenPlaceholder && !bubbleWideLayoutEnabled) Alignment.TopCenter
                    else Alignment.TopEnd,
            ) {
                val maxBubbleWidth = if (bubbleWideLayoutEnabled) maxWidth else maxWidth * 0.85f
                val verticalPadding = if (isHiddenPlaceholder) 0.dp else bubbleVerticalPadding
                val minHeight = if (isHiddenPlaceholder) 44.dp else bubbleMinHeight
                val textBubble: @Composable () -> Unit = {
                    UserBubbleSurface(
                        modifier = Modifier
                            .widthIn(max = if (isHiddenPlaceholder) minOf(maxBubbleWidth, 320.dp) else maxBubbleWidth)
                            .defaultMinSize(minHeight = minHeight),
                        shape = bubbleShape,
                        imageStyle = effectiveBubbleImageStyle,
                        backgroundColor = effectiveBackgroundColor,
                        waterGlassEnabled = waterGlassEnabled,
                        liquidGlassEnabled = liquidGlassEnabled,
                        isHiddenPlaceholder = isHiddenPlaceholder,
                        contentPadding = PaddingValues(
                            start = bubbleContentPaddingLeft.dp,
                            top = verticalPadding,
                            end = bubbleContentPaddingRight.dp,
                            bottom = verticalPadding,
                        ),
                    ) {
                        if (isHiddenPlaceholder) {
                            HiddenUserMessagePlaceholderContent(
                                badge = ProactiveWakeBadgeStore.badgeFor(message.timestamp),
                                titleColor = effectiveTextColor,
                                subtitleColor = effectiveTextColor.copy(alpha = 0.72f),
                            )
                        } else {
                            Text(
                                text = textContent,
                                color = effectiveTextColor,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
                // 「气泡旁边」的用户侧状态画在气泡左侧的同一行里：这样它紧贴气泡
                // 左边缘，长消息/短消息都跟着气泡实际宽度走（之前画在外层整行里，
                // 会贴到屏幕边上）。
                val textBubbleWithReceipt: @Composable () -> Unit = {
                    if (sideLayout &&
                        receiptState != LovmeReceiptState.NONE &&
                        com.ai.assistance.operit.core.chat.receipt
                            .lovmeResolveReceiptPosition(themeSnapshot.receiptUserPosition) ==
                            com.ai.assistance.operit.core.chat.receipt
                                .LovmeReceiptPosition.BUBBLE_SIDE
                    ) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            com.ai.assistance.operit.core.chat.receipt.LovmeReceiptLabel(
                                state = receiptState,
                                forAi = false,
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            textBubble()
                        }
                    } else {
                        textBubble()
                    }
                }
                if (sideLayout) {
                    BubbleSideTimestampRow(
                        timestampLabel = sideTimestampLabel,
                        showTimestamp = sideTimestampVisible && timestampOnText,
                        alignEnd = true,
                        timestampClickable = timeInjectionAvailable,
                        onTimestampClick = { showTimeInjection = true },
                    ) { textBubbleWithReceipt() }
                } else {
                    textBubbleWithReceipt()
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 0.dp, vertical = if (isHiddenPlaceholder) 0.dp else 4.dp)
    ) {
        if (sideLayout) {
            // 头像固定在整组消息开头：头像顶对齐内容列，名字居中放在头像正下方，
            // 内容列按头像列宽让位；隐藏头像设置关闭时整列都不留空栏。
            Box(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(
                                end =
                                    if (sideAvatarReserved) {
                                        (lovmeAvatarColumnWidthDp() + BUBBLE_SIDE_AVATAR_GAP_DP).dp
                                    } else {
                                        0.dp
                                    },
                                top =
                                    if (sideAvatarVisible && sideNameVisible &&
                                        resolvedDisplayName.orEmpty().isNotEmpty()
                                    ) {
                                        with(LocalDensity.current) {
                                            MaterialTheme.typography.labelSmall.lineHeight.toDp()
                                        } + 2.dp
                                    } else {
                                        0.dp
                                    },
                            ),
                    horizontalAlignment = Alignment.End,
                ) {
                    replyQuoteBlock()
                    // 没有头像时名字仍按显示开关保留，放在内容列上方；
                    // 有头像时名字归头像列，不再挤进内容列。
                    if (sideNameVisible && !sideAvatarVisible) {
                        Text(
                            text = resolvedDisplayName.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color =
                                if (isProxySender) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }
                    messageBlocks()
                }
                if (sideAvatarVisible) {
                    BubbleSideAvatarColumn(
                        name = if (sideNameVisible) resolvedDisplayName.orEmpty() else "",
                        nameColor =
                            if (isProxySender) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        timestampLabel = if (sideTimestampVisible) sideTimestampLabel else "",
                        timestampClickable = timeInjectionAvailable,
                        onTimestampClick = { showTimeInjection = true },
                        receiptAbove = lovmeAvatarReceiptSlot(
                            state = receiptState, forAi = false, above = true,
                        ),
                        receiptBelow = lovmeAvatarReceiptSlot(
                            state = receiptState, forAi = false, above = false,
                        ),
                        modifier = Modifier.align(Alignment.TopEnd),
                    ) {
                        LovmeAvatar(
                            uri = avatarUri,
                            shape = avatarShape,
                            contentDescription = "User Avatar",
                            useAiFrame = false,
                            fallback = {
                                Icon(
                                    imageVector =
                                        if (isProxySender) Icons.Default.Assistant else Icons.Default.Person,
                                    contentDescription = "User Avatar",
                                    modifier = Modifier.fillMaxSize(),
                                    tint =
                                        if (isProxySender) {
                                            MaterialTheme.colorScheme.secondary
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        },
                                )
                            },
                        )
                    }
                }
            }
        } else {
            replyQuoteBlock()

            // 头像、名字、时间：一组里只有第一条画，而且必须在图片和气泡之上。
            //
            // 顺序反过来说明一下为什么必须这样：以前这段画在文字气泡内部，图片区又在
            // 气泡之前，于是「图片」跑到了「头像行」上面，看着像是图片自己发的言。
            // 头部是「谁在说」，内容才是「说了什么」，所以头部要先出来。
            //
            // 组内后续那几条（isHiddenPlaceholder 或 showMessageHeader=false）这里不画，
            // 只是按顺序往下排，和原来一模一样。
            UserMessageHeaderRow(
                timestampLabel = timestampLabel,
                showMessageHeader = showMessageHeader,
                isHiddenPlaceholder = isHiddenPlaceholder,
                shouldShowResolvedName = shouldShowResolvedName,
                shouldShowAvatar = shouldShowAvatar,
                resolvedDisplayName = resolvedDisplayName,
                avatarUri = avatarUri,
                avatarShape = avatarShape,
                isProxySender = isProxySender,
                timeInjectionAvailable = timeInjectionAvailable,
                onTimeInjectionClick = { showTimeInjection = true },
            )

            messageBlocks()
        }

        // 时间注入的附件不在气泡里占位，只从时间文字打开。
        // 没附件时时间就只是普通灰字，不给任何视觉提示。
        if (showTimeInjection) {
            val timeInjection = parseResult.timeInjection
            if (timeInjection != null && !timeInjection.content.isNullOrBlank()) {
                AttachmentViewerDialog(
                    visible = true,
                    attachment =
                        ChatAttachment(
                            id = "time_injection_${message.timestamp}",
                            filename = "额外信息注入",
                            mimeType = "text/plain",
                            size = timeInjection.size,
                            content = timeInjection.content,
                        ),
                    onDismiss = { showTimeInjection = false },
                )
            }
        }
    }
    }

    // 内容预览对话框
    if (enableDialogs && showContentPreview.value) {
        AttachmentViewerDialog(
            visible = true,
            attachment = selectedChatAttachment.value,
            onDismiss = { showContentPreview.value = false }
        )
    }

    // 图片查看页：全屏、可缩放、可左右滑看同一条消息里的全部图片。
    // 以前这里是个带标题栏的对话框，一次只能看一张，也放不大。
    // 有 imageViewerLauncher 时查看页画在聊天页根部，才能模糊聊天页本身；
    // 没有时（其他调用点）仍用本地的独立窗口，行为与以前一致。
    if (imageViewerLauncher == null && enableDialogs && showImagePreview.value) {
        val viewerImages =
                standaloneViewerImages.value
                    ?: imageLinks.map { link ->
                        com.ai.assistance.operit.ui.features.chat.components.ViewerImage(link.bitmap)
                    }
        if (viewerImages.isNotEmpty()) {
            com.ai.assistance.operit.ui.features.chat.components.ImageViewerStandalone(
                    images = viewerImages,
                    initialIndex = imageViewerStart.value,
                    onDismiss = {
                        showImagePreview.value = false
                        standaloneViewerImages.value = null
                    },
            )
        }
    }
}

data class MessageParseResult(
    val processedText: String,
    val trailingAttachments: List<AttachmentData>,
    val replyInfo: ReplyInfo? = null,
    val imageLinks: List<ImageLinkData> = emptyList(),
    val proxySenderName: String? = null,
    /**
     * message_insert 插件塞进来的「时间注入」附件。
     *
     * 它和普通附件不同：平时不画成标签，只让消息头的时间文字可以点开。
     * 所以内容从 trailingAttachments 里摘出来单独带一份，正文里不留 @Time:…。
     */
    val timeInjection: AttachmentData? = null
)

data class ReplyInfo(
    val sender: String,
    val timestamp: Long,
    val content: String
)

data class ImageLinkData(
    val id: String,
    val bitmap: Bitmap?,
    /**
     * 池子里那份图的 base64。
     *
     * 留着它是为了让界面能**按显示尺寸**在后台解一次，而不是解析正文时在主线程上
     * 按 2048 的长边整张解出来。查看页要用高清版时也从这里解，不依赖缩略图那份。
     */
    val base64: String? = null,
)

/**
 * Parses the message content to extract text and attachments Keeps inline attachments as @filename
 * in the text Extracts trailing attachments that appear at the end of the message
 */
/**
 * 这条正文里除了文字还有什么（图片、音视频/文件附件、文件引用）。
 *
 * 五分钟分组能不能把两条并在一起，取决于「它们看起来是不是同一种东西」：一条
 * 纯文字和一条带图片的消息并排放，把第二条的头像和时间藏掉会让人以为图片是前一条
 * 的一部分。这里直接复用 [parseMessageContent] 的判断口径，不另写一套正则，
 * 免得展示和分组对同一条消息得出不同结论。
 */
internal fun String.hasNonTextAttachment(): Boolean {
    val cleaned = replace(ChatMarkupRegex.memoryTag, "").trim()
    if (MediaLinkParser.hasImageLinks(cleaned)) return true
    if (MediaLinkParser.hasMediaLinks(cleaned)) return true
    // 附件标签（文件、工作区文件等）同样是「不只是文字」。
    // 时间注入胶囊要排除在外：message_insert 插件给每条消息都塞了一个
    // filename="Time:..." 的附件，正文本身仍是纯文字。若把它算作非文本附件，
    // 用户发的每一句话都会成为分组边界，五分钟分组永远不可能生效。
    if (hasNonTimeInjectionAttachment(cleaned)) return true
    return false
}

/**
 * 这条正文里除了文字和图片，还有没有别的附件。
 *
 * 和 [hasNonTextAttachment] 的差别只在图片：五分钟分组要把图片消息算进同一组，
 * 所以图片不构成组边界；音频、视频、文件仍然算边界。
 */
internal fun String.hasNonImageAttachment(): Boolean {
    val cleaned = replace(ChatMarkupRegex.memoryTag, "").trim()
    if (MediaLinkParser.hasMediaLinks(cleaned)) return true
    if (hasNonTimeInjectionAttachment(cleaned)) return true
    return false
}

/**
 * 除了时间注入胶囊之外，还有没有任何附件。
 *
 * 判定口径与渲染时隐藏胶囊的那一处完全一致（text/plain 且 filename 以 "Time:" 开头），
 * 否则会出现「画面上看不见这个附件，但分组把它当成了边界」的矛盾。
 */
private fun hasNonTimeInjectionAttachment(content: String): Boolean {
    val paired = ChatMarkupRegex.attachmentTag.findAll(content)
    if (paired.any { !it.isTimeInjectionAttachmentTag() }) return true

    val selfClosing = ChatMarkupRegex.attachmentSelfClosingTag.findAll(content)
    if (selfClosing.any { !it.isTimeInjectionAttachmentTag() }) return true

    return ChatMarkupRegex.workspaceAttachmentTag.containsMatchIn(content)
}

/** 该 <attachment> 标签是不是时间注入胶囊。 */
private fun MatchResult.isTimeInjectionAttachmentTag(): Boolean {
    val parsed =
        ChatMarkupRegex.attachmentDataTag.matchEntire(value)
            ?: ChatMarkupRegex.attachmentDataSelfClosingTag.matchEntire(value)
            ?: return false
    val filename = parsed.groupValues.getOrNull(2).orEmpty()
    val type = parsed.groupValues.getOrNull(3).orEmpty()
    return type == "text/plain" && filename.startsWith("Time:")
}


/** 文字与语音共用背景、圆角、色调海拔，以及当前主题的玻璃或图片效果。 */
@Composable
private fun UserBubbleSurface(
    modifier: Modifier,
    shape: CornerBasedShape,
    imageStyle: BubbleImageStyleConfig?,
    backgroundColor: Color,
    waterGlassEnabled: Boolean,
    liquidGlassEnabled: Boolean,
    contentPadding: PaddingValues,
    isHiddenPlaceholder: Boolean = false,
    content: @Composable () -> Unit,
) {
    if (imageStyle != null) {
        BubbleImageBackgroundSurface(
            imageStyle = imageStyle,
            shape = shape,
            modifier = modifier,
            contentPadding = contentPadding,
        ) { content() }
    } else {
        Surface(
            modifier =
                modifier
                    .waterGlass(
                        enabled = waterGlassEnabled,
                        shape = shape,
                        containerColor = backgroundColor,
                        shadowElevation = 10.dp,
                        borderWidth = 0.7.dp,
                        overlayAlphaBoost = 0.08f,
                    )
                    .liquidGlass(
                        enabled = liquidGlassEnabled,
                        shape = shape,
                        containerColor = backgroundColor,
                        shadowElevation = 10.dp,
                        borderWidth = 0.28.dp,
                        blurRadius = 28.dp,
                        overlayAlphaBoost = 0.10f,
                        enableLens = false,
                    ),
            shape = shape,
            color =
                if (liquidGlassEnabled || waterGlassEnabled) {
                    Color.Transparent
                } else {
                    backgroundColor
                },
            tonalElevation =
                if (liquidGlassEnabled || waterGlassEnabled || isHiddenPlaceholder) {
                    0.dp
                } else {
                    2.dp
                },
        ) {
            Box(modifier = Modifier.padding(contentPadding), propagateMinConstraints = true) { content() }
        }
    }
}

private fun parseMessageContent(context: android.content.Context, content: String): MessageParseResult {
    // First, strip out any <memory> tags so they are not displayed in the UI.
    var cleanedContent =
        content.replace(ChatMarkupRegex.memoryTag, "").trim()

    val proxySenderMatch = ChatMarkupRegex.proxySenderTag.find(cleanedContent)
    val proxySenderName = proxySenderMatch?.groupValues?.getOrNull(1)
    if (proxySenderMatch != null) {
        cleanedContent = cleanedContent.replace(proxySenderMatch.value, "").trim()
    }

    // Extract image link tags and load from pool
    val imageLinks = mutableListOf<ImageLinkData>()
    MediaLinkParser.extractImageLinkIds(cleanedContent).forEach { id ->
        // 这里**不再解码**。原先在 parseMessageContent 里直接 BitmapFactory 解整张，
        // 而它包在 remember 里、跑在 Composition（主线程）上：一张池内的 2048x1536
        // 解出来是 12MB，主线程要为此停顿几十毫秒，一屏几十张图就叠成明显的卡顿。
        // 现在只记下 id 和池里的 base64，真正的解码交给界面按显示尺寸在后台做。
        val imageData = ImagePoolManager.getImage(id)
        imageLinks.add(ImageLinkData(id = id, bitmap = null, base64 = imageData?.base64))
    }
    cleanedContent = MediaLinkParser.removeImageLinks(cleanedContent).trim()

    val mediaLinkAttachments = mutableListOf<AttachmentData>()
    MediaLinkParser.extractMediaLinkTags(cleanedContent).forEach { tag ->
        val filename = when (tag.type) {
            "audio" -> "Audio"
            "video" -> "Video"
            "file" -> tag.fileName.orEmpty()
            else -> tag.type
        }
        val mimeType = when (tag.type) {
            "audio" -> "audio/*"
            "video" -> "video/*"
            "file" -> "application/pdf"
            else -> "application/octet-stream"
        }
        mediaLinkAttachments.add(
            AttachmentData(
                id = "media_pool:${tag.id}",
                filename = filename,
                type = mimeType,
                size = 0L,
                content = ""
            )
        )
    }
    cleanedContent = MediaLinkParser.removeMediaLinks(cleanedContent).trim()

    // Extract reply information
    //
    // 新格式是纯文本块（见 ReplyQuoteFormat），旧消息里仍然是 `<reply_to>`，两种都认。
    // 只认「末尾、标题整行匹配」的这种块，用户自己打的相似文字不会被当成引用。
    val replyParsed =
        ReplyQuoteFormat.parse(
            cleanedContent,
            context.getString(R.string.chat_reply_instruction),
        )
    val replyInfo = replyParsed?.let { parsed ->
        ReplyInfo(
            sender = parsed.quote.sender,
            timestamp = parsed.quote.timestamp,
            content = parsed.quote.text
        )
    }

    // Remove reply block from content
    cleanedContent = replyParsed?.contentWithoutQuote ?: cleanedContent

    val workspaceAttachments = mutableListOf<AttachmentData>()
    // Extract workspace context as a special attachment
    val workspaceMatch = ChatMarkupRegex.workspaceAttachmentTag.find(cleanedContent)
    if (workspaceMatch != null) {
        val workspaceContent = workspaceMatch.value
        workspaceAttachments.add(
            AttachmentData(
                id = "workspace_context",
                filename = context.getString(R.string.chat_workspace_status),
                type = "application/vnd.workspace-context+xml",
                size = workspaceContent.length.toLong(),
                content = workspaceContent
            )
        )
        cleanedContent = cleanedContent.replace(workspaceContent, "").trim()
    }

    val attachments = mutableListOf<AttachmentData>()
    val trailingAttachments = mutableListOf<AttachmentData>()
    var timeInjection: AttachmentData? = null
    val messageText = StringBuilder()

    // 先用简单的分割方式检测有没有附件标签
    if (!cleanedContent.contains("<attachment")) {
        return MessageParseResult(
            cleanedContent,
            workspaceAttachments + mediaLinkAttachments,
            replyInfo,
            imageLinks,
            proxySenderName
        )
    }

    try {
        // Enhanced regex pattern to find attachments in both formats:
        // 1. New format (paired tags): <attachment ...>content</attachment>
        // 2. Old format (self-closing): <attachment ... content="..." />
        // 注意：优先匹配新格式（配对标签），回退到旧格式（自闭合标签）
        val pairedTagPattern = ChatMarkupRegex.attachmentDataTag
        val selfClosingPattern = ChatMarkupRegex.attachmentDataSelfClosingTag

        // Try to find matches with both patterns
        val pairedMatches = pairedTagPattern.findAll(cleanedContent).toList()
        val selfClosingMatches = selfClosingPattern.findAll(cleanedContent).toList()
        
        // Combine and sort all matches by position
        val allMatches = (pairedMatches.map { it to true } + selfClosingMatches.map { it to false })
                .sortedBy { it.first.range.first }
        
        // Remove overlapping matches (prefer paired tag format)
        val matches = mutableListOf<Pair<MatchResult, Boolean>>()
        var lastEnd = -1
        allMatches.forEach { (match, isPaired) ->
                if (match.range.first > lastEnd) {
                        matches.add(match to isPaired)
                        lastEnd = match.range.last
                }
        }
        
        if (matches.isEmpty()) {
                return MessageParseResult(
                    cleanedContent,
                    workspaceAttachments + mediaLinkAttachments,
                    replyInfo,
                    imageLinks,
                    proxySenderName
                )
        }

        // Determine which attachments form a contiguous block at the end
        val trailingAttachmentIndices = mutableSetOf<Int>()
        if (matches.isNotEmpty()) {
                val contentAfterLast = cleanedContent.substring(matches.last().first.range.last + 1)
                if (contentAfterLast.isBlank()) {
                        trailingAttachmentIndices.add(matches.size - 1)
                        for (i in matches.size - 2 downTo 0) {
                                val textBetween = cleanedContent.substring(matches[i].first.range.last + 1, matches[i + 1].first.range.first)
                                if (textBetween.isBlank()) {
                                        trailingAttachmentIndices.add(i)
                                } else {
                                        break
                                }
                        }
                }
        }

        // Process all attachments
        var lastIndex = 0
        matches.forEachIndexed { index, (matchResult, isPaired) ->
                // Add text before this attachment
                val startIndex = matchResult.range.first

                // Extract attachment data
                val id = matchResult.groupValues[1]
                val filename = matchResult.groupValues[2]
                val type = matchResult.groupValues[3]
                val size = matchResult.groupValues[4].toLongOrNull() ?: 0L
                // For paired tags, content is in group 5; for self-closing, it's also in group 5
                val attachmentContent = matchResult.groupValues[5]

                // Create attachment data object, including content if available
                val attachment =
                        AttachmentData(
                                id = id,
                                filename = filename,
                                type = type,
                                size = size,
                                content = attachmentContent
                        )

                val isTrailingAttachment = trailingAttachmentIndices.contains(index)

                // 特殊处理屏幕内容附件，始终将其作为trailing attachment
                val isScreenContent =
                        (type == "text/json" && filename == "screen_content.json")

                val shouldBeTrailing = isTrailingAttachment || isScreenContent

                // 时间注入胶囊不显示。它是「时间注入」功能把当前时间和应用使用时长
                // 做成一个附件塞进消息结尾，filename 里带着时间串。这里只是不画它，
                // 附件仍在原文里，发给模型的内容一个字不少。
                // 时间改由头部灰字显示，取的是消息自己的时间戳，比这个串更准。
                val isTimeInjectionAttachment =
                        type == "text/plain" && filename.startsWith("Time:")

                if (startIndex > lastIndex) {
                        val textBefore = cleanedContent.substring(lastIndex, startIndex)
                        // Only append text if it's before an inline attachment,
                        // or if it's before the very first trailing attachment.
                        if (!shouldBeTrailing || (trailingAttachmentIndices.isNotEmpty() && index == trailingAttachmentIndices.minOrNull())) {
                                messageText.append(textBefore)
                        }
                }

                if (isTimeInjectionAttachment && shouldBeTrailing) {
                        // 不渲染也不当行内附件处理（否则正文会多出 @Time:…）。
                        // 但内容要留下来：消息头的时间文字点开的就是它。
                        timeInjection = attachment
                        // lastIndex 照常推进，后面的正文拼装不受影响。
                } else if (shouldBeTrailing) {
                        // This is a trailing attachment, extract it
                        trailingAttachments.add(attachment)
                } else {
                        // This is an inline attachment, keep it in the text as @filename
                        messageText.append("@${filename}")
                        // Also add to general attachments list for reference
                        attachments.add(attachment)
                }

                lastIndex = matchResult.range.last + 1
        }

        // Add any remaining text if the last part of the message was not a trailing attachment
        if (lastIndex < cleanedContent.length) {
                messageText.append(cleanedContent.substring(lastIndex))
        }

        trailingAttachments.addAll(0, mediaLinkAttachments)
        trailingAttachments.addAll(0, workspaceAttachments)
        return MessageParseResult(
            messageText.toString(),
            trailingAttachments,
            replyInfo,
            imageLinks,
            proxySenderName,
            timeInjection
        )
    } catch (e: Exception) {
        // 如果解析失败，返回原始内容
        com.ai.assistance.operit.util.AppLogger.e("BubbleUserMessageComposable", "Failed to parse message content", e)
        return MessageParseResult(
            cleanedContent,
            workspaceAttachments,
            replyInfo,
            imageLinks,
            proxySenderName
        )
    }
}

/** Data class for attachment information */
data class AttachmentData(
    val id: String,
    val filename: String,
    val type: String,
    val size: Long = 0,
    val content: String = "" // Added content field
)

/** Compact attachment tag component for displaying in user messages */
@Composable
private fun AttachmentTag(
    attachment: AttachmentData,
    textColor: Color,
    backgroundColor: Color,
    enabled: Boolean = true,
    onClick: (AttachmentData) -> Unit = {}
) {
    val context = LocalContext.current
    // 根据附件类型选择图标
    val icon: ImageVector =
        when {
            attachment.type.startsWith("image/") -> Icons.Default.Image
            attachment.type.startsWith("audio/") -> Icons.Default.VolumeUp
            attachment.type.startsWith("video/") -> Icons.Default.PlayArrow
            attachment.type == "text/json" && attachment.filename == "screen_content.json" ->
                Icons.Default.ScreenshotMonitor
            attachment.type == "application/vnd.workspace-context+xml" -> Icons.Default.Code
            else -> Icons.Default.Description
        }

    // 根据附件类型调整显示标签
    val displayLabel =
        when {
            attachment.type == "text/json" && attachment.filename == "screen_content.json" -> context.getString(R.string.screen_content)
            attachment.type == "application/vnd.workspace-context+xml" -> context.getString(R.string.workspace)
            else -> attachment.filename
        }

    Surface(
        modifier =
            Modifier.height(24.dp)
                .padding(vertical = 2.dp)
                .clickable(
                    enabled =
                        enabled &&
                            (
                                attachment.content.isNotEmpty() ||
                                    attachment.id.startsWith("/") ||
                                    attachment.id.startsWith("content://") ||
                                    attachment.id.startsWith("file://") ||
                                    attachment.id.startsWith("media_pool:") ||
                                    attachment.type.startsWith("image/")
                            ),
                    onClick = { onClick(attachment) }
                ),
        shape = RoundedCornerShape(12.dp),
        color = backgroundColor.copy(alpha = 0.5f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(12.dp),
                tint = textColor.copy(alpha = 0.8f)
            )

            Spacer(modifier = Modifier.width(4.dp))

            Text(
                text = displayLabel,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = textColor,
                modifier = Modifier.widthIn(max = 120.dp)
            )
        }
    }
}

/**
 * 把消息时间戳格式化成年/月/日之外最简的 「MM/dd HH:mm:ss」，例如 11/07 19:46:23。
 *
 * 时间戳为 0 或负数说明这条消息没有有效时间（例如尚未落库的草稿），返回空串，
 * 调用方据此不显示时间，不会画出一个 1970 年。
 */
private fun formatMessageClock(timestamp: Long): String {
    if (timestamp <= 0L) return ""
    return SimpleDateFormat("MM/dd HH:mm:ss", Locale.getDefault()).format(Date(timestamp))
}

/**
 * 这条用户消息要不要画文字气泡。
 *
 * 纯图片消息的正文部分是空的（图片走 image link，被解析到 imageLinks 里），以前照样
 * 画一个最小高度 44dp 的 Surface、把空字符串塞进 Text，图片下面于是挂着一个没有内容
 * 的圆角空块。空就是空，不画。
 *
 * 隐藏占位（五分钟分组里后续那几条）有它自己的内容要显示，照常画。
 */
internal fun shouldRenderTextBubble(textContent: String, isHiddenPlaceholder: Boolean): Boolean =
    textContent.isNotBlank() || isHiddenPlaceholder

/**
 * 用户消息的头像、名字、时间这一行。
 *
 * 画在图片和气泡**之上**：头部回答「谁在说」，内容回答「说了什么」，顺序反了就会
 * 让人以为图片是自己发的言。一组里只有第一条画，后续那几条不画、直接按顺序往下排。
 */
@Composable
private fun UserMessageHeaderRow(
    timestampLabel: String,
    showMessageHeader: Boolean,
    isHiddenPlaceholder: Boolean,
    shouldShowResolvedName: Boolean,
    shouldShowAvatar: Boolean,
    resolvedDisplayName: String?,
    avatarUri: String?,
    avatarShape: androidx.compose.ui.graphics.Shape,
    isProxySender: Boolean,
    timeInjectionAvailable: Boolean,
    onTimeInjectionClick: () -> Unit,
) {
    if (isHiddenPlaceholder || !showMessageHeader) return
    val showName = shouldShowResolvedName && !resolvedDisplayName.isNullOrEmpty()
    if (!shouldShowAvatar && !showName && timestampLabel.isEmpty()) return

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 时间在名字左边，跟 AI 侧反过来，两边合起来才是对称的。
        // 带时间注入附件时这段灰字可点，点开看注入内容；外观不变，只在按下时出水波。
        if (timestampLabel.isNotEmpty()) {
            Text(
                text = timestampLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                maxLines = 1,
                modifier =
                    if (timeInjectionAvailable) {
                        Modifier.clickable(onClick = onTimeInjectionClick)
                    } else {
                        Modifier
                    },
            )
            Spacer(modifier = Modifier.width(8.dp))
        }

        if (showName) {
            // 和左边那行灰字时间同一套字号字重。
            //
            // 头像行原来在窄布局里用 labelSmall，把它抽成公共行时误用了宽布局的
            // titleSmall + SemiBold，名字于是又粗又大。抽公共代码时样式要逐字段
            // 对着原来那一份抄，不能凭「看着差不多」写。
            Text(
                text = resolvedDisplayName.orEmpty(),
                style = MaterialTheme.typography.labelSmall,
                color = if (isProxySender) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (shouldShowAvatar) {
                Spacer(modifier = Modifier.width(8.dp))
            }
        }

        if (shouldShowAvatar) {
            if (!avatarUri.isNullOrEmpty()) {
                Image(
                    painter = rememberAsyncImagePainter(model = Uri.parse(avatarUri)),
                    contentDescription = "User Avatar",
                    modifier = Modifier.size(32.dp).clip(avatarShape),
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                )
            } else {
                Icon(
                    imageVector = if (isProxySender) Icons.Default.Assistant else Icons.Default.Person,
                    contentDescription = "User Avatar",
                    modifier = Modifier.size(32.dp).clip(avatarShape),
                    tint = if (isProxySender) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

/**
 * 这个尾部附件该不该画成标签。
 *
 * 图片不该：它的 `<attachment type="image/...">` 只是给模型的元数据，图片本身已经
 * 由 image link 画出来了；再画一条 `1000141629.jpg` 就成了图片下面挂文件名。
 *
 * 单条消息只有一个图片附件时，它正好落在「尾部附件」的位置，于是显示标签；三条图
 * 时中间隔着 link 和正文，位置判定没命中，反而不显示——同一个东西两种样子。所以
 * 这里按类型排除，跟它落在哪个位置无关。
 */
internal fun AttachmentData.isImageAttachmentData(): Boolean =
    type.startsWith("image/", ignoreCase = true)

/** 语音附件：用户气泡里画成语音条，不再走文件名标签。 */
internal fun AttachmentData.isAudioAttachmentData(): Boolean =
    type.startsWith("audio/", ignoreCase = true)

/**
 * 一条用户消息里各段块的绘制顺序。
 *
 * 头像行必须在最上面：它回答「谁在说」，图片和文字回答「说了什么」。以前头像行
 * 画在文字气泡内部，而图片区在气泡之前，于是图片跑到头像行上面去了。
 *
 * 组内后续消息不画头像行，其余照常按顺序往下排。
 */
internal fun userMessageBlockOrder(
    showHeader: Boolean,
    hasImages: Boolean,
    hasText: Boolean,
): List<String> =
    buildList {
        if (showHeader) add(BLOCK_HEADER)
        if (hasImages) add(BLOCK_IMAGES)
        if (hasText) add(BLOCK_TEXT)
    }

internal const val BLOCK_HEADER = "header"
internal const val BLOCK_IMAGES = "images"
internal const val BLOCK_TEXT = "text"

/**
 * 图片已经被清理掉时，占住它原来的位置。
 *
 * 尺寸和一张图片一样（120dp），不能塌成一条空行或一行文件名：那样整条消息的高度
 * 会突然缩掉，读历史时看起来像少了点什么。用灰底加一句「图片已过期」说清楚这里
 * 本来有图、现在取不到了，比空白诚实，也不假装成文件名附件。
 */
/**
 * 聊天里的一张图片缩略图。
 *
 * 三件事必须一起做到，否则要么卡、要么跳：
 *
 * 1. **按显示尺寸解码**。120dp 方框在 3x 屏上是 360px，就解 360px，不再按池子里
 *    2048 的长边整张解（那是 12MB，浪费约 24 倍）。
 * 2. **在后台线程解**。解码不放进 Composition，主线程不再为此停顿。
 * 3. **解码前先占住位置**。方框是 120dp 固定大小，占位用的就是同一个方框，所以
 *    图片从「还没解出来」到「画上去」不会改变布局，列表不会跳、滚动位置不会动。
 *
 * 同一张图只解一次：produceState 的 key 是 (id, 目标像素)，重组不会重跑；
 * 解出来的结果跟着这一个 composable 的存活期走。
 */
@Composable
private fun ChatImageThumbnail(
        imageLink: ImageLinkData,
        onClick: () -> Unit,
        enabled: Boolean,
        contentDescription: String,
) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    // 方框固定 120dp，换算成该设备上真实的像素边长
    val targetPx = with(density) { 120.dp.roundToPx() }

    val decoded by
            produceState<Bitmap?>(initialValue = null, imageLink.id, targetPx, imageLink.base64) {
                    value =
                            withContext(Dispatchers.IO) {
                                    val base64 = imageLink.base64 ?: return@withContext null
                                    try {
                                            val bytes = android.util.Base64.decode(base64, android.util.Base64.DEFAULT)
                                            com.ai.assistance.operit.util.ImageBitmapLimiter.decodeForDisplay(
                                                    bytes = bytes,
                                                    targetPx = targetPx,
                                            )
                                    } catch (e: Exception) {
                                            AppLogger.e("BubbleUserMessage", "缩略图解码失败: ${imageLink.id}", e)
                                            null
                                    }
                            }
            }

    when {
        // 池子里根本没有这张图：说清楚它没了，而不是留一个空白方框
        imageLink.base64 == null -> ExpiredImagePlaceholder()
        decoded == null -> {
            // 正在解码：用同样大小的方框占住位置
            Surface(
                    modifier = Modifier.size(120.dp),
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    tonalElevation = 0.dp,
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
        else -> {
            Card(
                    modifier = Modifier.size(120.dp).clickable(enabled = enabled) { onClick() },
                    shape = RoundedCornerShape(8.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            ) {
                Image(
                        bitmap = decoded!!.asImageBitmap(),
                        contentDescription = contentDescription,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                )
            }
        }
    }
}

@Composable
private fun ExpiredImagePlaceholder() {
    Surface(
        modifier = Modifier.size(120.dp),
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        tonalElevation = 0.dp,
    ) {
        Box(
            modifier = Modifier.fillMaxSize().padding(8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "图片已过期",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** 没走图片池的照片附件画成什么样：正在解 / 解好了 / 文件没了。 */
private sealed class LovmeAttachmentImageState {
    object Loading : LovmeAttachmentImageState()

    /** 附件上的路径读不到了（文件被清、没权限），退回文件名标签。 */
    object Unavailable : LovmeAttachmentImageState()

    data class Ready(val bitmap: Bitmap) : LovmeAttachmentImageState()
}

/**
 * 附件标签自带的图片：按 id 上的路径/uri 直接解一张缩略图，不进图片池。
 *
 * 开识图的照片有 image link，缩略图从池里的 base64 解（见 ChatImageThumbnail）。
 * 没开识图的那份根本没进池，只能拿附件标签上那个路径直接读。三种状态得分清楚：
 * 正在解占住位置、解好了画图、文件没了退回文件名标签——最怕留一个空白方框，
 * 看着像消息没发出去。
 *
 * 解码放在 IO 上按 120dp 的显示尺寸做，理由和 ChatImageThumbnail 一样：整张解出来
 * 是十几兆，摊到主线程上就是滑动时的卡顿。
 */
@Composable
private fun LovmeAttachmentImageThumbnail(
    attachment: AttachmentData,
    textColor: Color,
    backgroundColor: Color,
    enabled: Boolean,
    contentDescription: String,
    onOpen: (Bitmap) -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val targetPx = with(density) { 120.dp.roundToPx() }
    val uri = remember(attachment.id) { lovmeAttachmentImageUri(attachment.id) }

    val state by
        produceState<LovmeAttachmentImageState>(
            initialValue = LovmeAttachmentImageState.Loading,
            uri,
            targetPx,
        ) {
            value =
                withContext(Dispatchers.IO) {
                    if (uri == null) return@withContext LovmeAttachmentImageState.Unavailable
                    try {
                        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        val bitmap =
                            bytes?.let {
                                ImageBitmapLimiter.decodeForDisplay(
                                    bytes = it,
                                    targetPx = targetPx,
                                )
                            }
                        if (bitmap != null) {
                            LovmeAttachmentImageState.Ready(bitmap)
                        } else {
                            LovmeAttachmentImageState.Unavailable
                        }
                    } catch (e: Exception) {
                        AppLogger.e("BubbleUserMessage", "附件图片解码失败: ${attachment.id}", e)
                        LovmeAttachmentImageState.Unavailable
                    }
                }
        }

    when (val current = state) {
        LovmeAttachmentImageState.Loading ->
            Surface(
                modifier = Modifier.size(120.dp),
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                tonalElevation = 0.dp,
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

        // 图读不出来就别留空白：老老实实画文件名标签，至少看得出发了个东西
        LovmeAttachmentImageState.Unavailable ->
            AttachmentTag(
                attachment = attachment,
                textColor = textColor,
                backgroundColor = backgroundColor,
                enabled = false,
            )

        is LovmeAttachmentImageState.Ready ->
            Card(
                modifier = Modifier.size(120.dp).clickable(enabled = enabled) { onOpen(current.bitmap) },
                shape = RoundedCornerShape(8.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            ) {
                Image(
                    bitmap = current.bitmap.asImageBitmap(),
                    contentDescription = contentDescription,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }
    }
}

/**
 * 附件标签上的 id 是什么就试什么：非识图那条路写的是文件路径，也可能是 content:// 。
 *
 * 认不出来一律返回 null，交给上层退回文件名标签，不去猜也不去拼路径。
 */
private fun lovmeAttachmentImageUri(id: String): Uri? =
    runCatching {
        when {
            id.isBlank() -> null
            id.startsWith("content://") || id.startsWith("file://") -> Uri.parse(id)
            id.startsWith("/") -> Uri.fromFile(java.io.File(id))
            else -> null
        }
    }.getOrNull()
