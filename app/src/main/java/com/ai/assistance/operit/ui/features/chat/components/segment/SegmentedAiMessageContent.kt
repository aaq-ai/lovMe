package com.ai.assistance.operit.ui.features.chat.components.segment

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Assistant
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Web
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.decode.BitmapFactoryDecoder
import coil.request.ImageRequest
import coil.compose.rememberAsyncImagePainter
import com.ai.assistance.operit.R
import com.ai.assistance.operit.data.model.AiStickerMarkup
import com.ai.assistance.operit.data.repository.AiStickerCatalog
import com.ai.assistance.operit.ui.common.markdown.MarkdownNodeGrouper
import com.ai.assistance.operit.ui.common.markdown.StreamMarkdownRenderer
import com.ai.assistance.operit.ui.common.markdown.StreamMarkdownRendererState
import com.ai.assistance.operit.ui.common.markdown.XmlContentRenderer
import com.ai.assistance.operit.ui.features.chat.components.style.bubble.BUBBLE_SIDE_AVATAR_COLUMN_DP
import com.ai.assistance.operit.ui.features.chat.components.style.bubble.BUBBLE_SIDE_AVATAR_GAP_DP
import com.ai.assistance.operit.ui.features.chat.components.style.bubble.lovmeAvatarColumnWidthDp
import com.ai.assistance.operit.ui.features.chat.components.style.bubble.BUBBLE_SIDE_AVATAR_SIZE_DP
import com.ai.assistance.operit.ui.features.chat.components.style.bubble.BubbleImageBackgroundSurface
import com.ai.assistance.operit.ui.features.chat.components.style.bubble.BubbleImageStyleConfig
import com.ai.assistance.operit.ui.features.chat.components.style.bubble.BubbleSideAvatarColumn
import com.ai.assistance.operit.ui.features.chat.components.style.bubble.LovmeAvatar
import com.ai.assistance.operit.ui.features.chat.components.style.bubble.BubbleSideTimestampRow
import com.ai.assistance.operit.ui.features.chat.components.style.bubble.bubbleTextMinHeightDp
import com.ai.assistance.operit.ui.features.chat.components.style.bubble.bubbleVerticalPaddingDp
import com.ai.assistance.operit.ui.theme.LocalThemePreferenceSnapshot
import com.ai.assistance.operit.core.chat.receipt.LovmeReceiptLabel
import com.ai.assistance.operit.core.chat.receipt.LovmeReceiptState
import com.ai.assistance.operit.core.chat.receipt.lovmeAvatarReceiptSlot
import com.ai.assistance.operit.core.chat.receipt.lovmeResolveReceiptPosition

import com.ai.assistance.operit.ui.theme.isLiquidGlassSupported
import com.ai.assistance.operit.ui.theme.isWaterGlassSupported
import com.ai.assistance.operit.ui.theme.liquidGlass
import com.ai.assistance.operit.ui.theme.waterGlass
import com.ai.assistance.operit.util.markdown.MarkdownProcessorType
import com.ai.assistance.operit.util.stream.MutableSharedStream
import com.ai.assistance.operit.util.stream.Stream
import kotlinx.coroutines.launch

/**
 * 让人想把气泡撑满整行的节点类型。
 *
 * 代码块不在里面：它靠原文里的三反引号判断，早就知道，不必等解析。
 * 这几个都只有解析完才知道长什么样（表格可能以空行开头，图片公式同理），
 * 所以看渲染出来的节点。
 */
private val WideBubbleNodeTypes =
    setOf(
        MarkdownProcessorType.TABLE,
        MarkdownProcessorType.IMAGE,
        MarkdownProcessorType.BLOCK_LATEX,
    )

/**
 * 一个正文段的气泡要不要撑满到最大宽度。
 *
 * 代码块看原文：分段时正文已经是完整字符串（不是流式增量），三反引号出现没出现
 * 一望即知，不必等解析。表格、图片、块级公式靠原文猜容易漏（表格可能以空行开头），
 * 所以问已经解析出来的节点类型。
 *
 * 只看本段，不看同一条回复的其它段：一轮回复里某处有表格，不该让旁边的三个字
 * 也跟着撑满。
 */
internal fun shouldFillBubbleWidth(
    text: String,
    nodeTypes: Collection<MarkdownProcessorType>,
): Boolean = text.contains("```") || nodeTypes.any { it in WideBubbleNodeTypes }

/**
 * 分条气泡 + 气泡外折叠行。
 *
 * 正文段各自一个气泡；连续发生的思考与工具调用在它们的真实位置生成一行折叠，
 * 点开后是带竖向时间线的每一步（默认仍折叠，避免长思考撑满页面）。
 */
@Composable
internal fun SegmentedAiMessageContent(
    segments: List<AiMessageSegment>,
    isStreaming: Boolean,
    streamingBodyKey: String?,
    maxBubbleWidth: Dp,
    textColor: Color,
    backgroundColor: Color,
    shape: CornerBasedShape,
    contentPaddingStart: Dp,
    contentPaddingEnd: Dp,
    contentPaddingVertical: Dp = 12.dp,
    minBubbleHeight: Dp,
    /** 关闭宽布局时的侧排：时间和气泡横向排，结构仍按原段顺序。 */
    sideLayout: Boolean = false,
    /** 这条 AI 回复的时间，只跟随首个正文（或纯媒体时的首个媒体）显示一次。 */
    timestampLabel: String = "",
    imageStyle: BubbleImageStyleConfig?,
    enableWaterGlass: Boolean,
    enableLiquidGlass: Boolean,
    enableDialogs: Boolean,
    xmlRenderer: XmlContentRenderer,
    nodeGrouper: MarkdownNodeGrouper,
    onLinkClick: (String) -> Unit,
    roleName: String = "",
    /**
     * 每个标签写成了没有，键是标签在整条回复里的序号。
     *
     * 空 map 表示还没问到或者这次不是网关给的，卡片保持原样。
     */
    tagOutcomes: Map<Int, SereinTagOutcome> = emptyMap(),
    /**
     * 该问的都问完了、网关明确没有这些标签的记录。
     *
     * 只在重试彻底结束且结果为空时为 true。网络失败、还在重试、压根没查过都是
     * false——那几种情况继续显示「正在确认」才是诚实的。
     */
    serverConfirmedAbsent: Boolean = false,
    /**
     * 网关这次是否确认接受协议 3。三种修改卡片据此决定能不能说「已修改」。
     */
    editTagsSupported: Boolean = false,
    /**
     * 这一轮的编号是不是两边同一套规则。
     *
     * 客户端声明了协议 3 而网关没确认时，客户端按「修改标签也占号」编号，
     * 网关可能按协议 2 编号，整段共享计数错位。这时不只是修改卡片不能显示成功，
     * 后面那些创建卡片拿到的回执也可能不是自己的——所以整段都不给结论。
     */
    tagIndexTrustworthy: Boolean = true,
    /**
     * 每个后台任务现在到哪一步了，键是任务自己的 `task_index`（与 `tag_index` 不同）。
     *
     * 空 map 表示还没问到；这时任务卡片画成「正在确认」，**不画失败**。
     */
    taskResults: Map<Int, SereinTaskResult> = emptyMap(),
    /** 点卡片上的刷新键。null 表示这次不能刷新（例如不是网关的回复）。 */
    onRefreshTasks: (() -> Unit)? = null,
    /**
     * 长按了一个正文气泡或表情气泡，参数是这一段**看得见的文字**（表情是
     * `[表情:ID]` 原文）。null 表示这次不能按气泡引用（例如多选模式下）。
     *
     * 为什么长按要在这一层自己接：内层 clickable 会在按下时消费指针事件，
     * 外层消息那层的 combinedClickable 就等不到长按了。和表情图那次的坑同一个，
     * 所以接住之后要原样往上抛。
     */
    onSegmentLongPress: ((String) -> Unit)? = null,
    segmentAvatarColumn: (@Composable () -> Unit)? = null,
    segmentAvatarTopOffset: Dp = 0.dp,
    /** 送达 / 已读：每段正文气泡下方都挂一行状态。 */
    aiReceiptState: LovmeReceiptState = LovmeReceiptState.NONE,
) {
    val waterGlassEnabled = enableWaterGlass && isWaterGlassSupported()
    val liquidGlassEnabled = !waterGlassEnabled && enableLiquidGlass && isLiquidGlassSupported()
    // 侧排时间只跟第一条真正画出来的正文气泡；没有正文时跟首个表情（纯媒体）。
    val timestampSegmentKey =
        remember(segments) {
            val firstTextBody =
                segments.firstOrNull { segment ->
                    segment is AiMessageSegment.Body &&
                        MediaLinkDisplay.hideImageLinkTags(segment.text).isNotBlank()
                }
            val firstSticker = segments.firstOrNull { it is AiMessageSegment.Sticker }
            val firstVoice = segments.firstOrNull { it is AiMessageSegment.Voice }
            (firstTextBody ?: firstSticker ?: firstVoice)?.key
        }

    Column(
        modifier = Modifier.fillMaxWidth(),
        // 同一条回复里分条气泡之间的间距。比消息之间的 4dp 略宽，
        // 让「同一轮被切成几块」读起来是几块，而不是挤成一片。
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        segments.forEachIndexed { index, segment ->
            // 每段一个稳定的 key：流式过程中只有最后一段在变，前面的段不会被销毁重建，
            // 折叠行的展开状态等也不跟着段序号漂移。
            key(segment.key) {
                when (segment) {
                    is AiMessageSegment.Body ->
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            // 整段只有标签时正文是空的，这时不画气泡，只留卡片，
                            // 否则会出现一个里面什么都没有的空气泡。
                            // 图已经在 see_image 那一步下面画过了，这里再出现一个
                            // 「图片已作为多模态附件注入」的卡片就是同一件事说两遍。
                            // 标签本身要留给模型看图，所以只从显示文本里摘掉。
                            val displayText =
                                remember(segment.text) {
                                    MediaLinkDisplay.hideImageLinkTags(segment.text)
                                }
                            if (displayText.isNotBlank()) {
                                val bodyBubble: @Composable () -> Unit = {
                                    BodyBubble(
                                        text = displayText,
                                        onLongClick =
                                            onSegmentLongPress?.let { callback -> { callback(displayText) } },
                                        isStreamingBody = isStreaming && segment.key == streamingBodyKey,
                                        maxBubbleWidth = maxBubbleWidth,
                                        textColor = textColor,
                                        backgroundColor = backgroundColor,
                                        shape = shape,
                                        contentPaddingStart = contentPaddingStart,
                                        contentPaddingEnd = contentPaddingEnd,
                                        contentPaddingVertical = contentPaddingVertical,
                                        minBubbleHeight = minBubbleHeight,
                                        imageStyle = imageStyle,
                                        waterGlassEnabled = waterGlassEnabled,
                                        liquidGlassEnabled = liquidGlassEnabled,
                                        enableDialogs = enableDialogs,
                                        xmlRenderer = xmlRenderer,
                                        nodeGrouper = nodeGrouper,
                                        onLinkClick = onLinkClick,
                                    )
                                }
                                val bodyWithReceipt: @Composable () -> Unit = {
                                    // 只有「气泡归属」的档位（气泡下方 / 气泡旁边）才在段里画；
                                    // 头像上下一档由头像列槽位画、屏幕中间由列表层画，
                                    // 这里再画一次就是一条消息挂两份。
                                    val bodyPosition =
                                        lovmeResolveReceiptPosition(
                                            com.ai.assistance.operit.ui.theme
                                                .LocalThemePreferenceSnapshot.current
                                                .receiptAiPosition
                                        )
                                    val drawInBody =
                                        aiReceiptState != LovmeReceiptState.NONE &&
                                            com.ai.assistance.operit.core.chat.receipt
                                                .LovmeMessageReceiptLogic
                                                .ownerOf(bodyPosition) ==
                                            com.ai.assistance.operit.core.chat.receipt
                                                .LovmeReceiptOwner.BUBBLE
                                    if (bodyPosition ==
                                        com.ai.assistance.operit.core.chat.receipt
                                            .LovmeReceiptPosition.BUBBLE_SIDE
                                    ) {
                                        androidx.compose.foundation.layout.Row(
                                            verticalAlignment = Alignment.Bottom,
                                        ) {
                                            bodyBubble()
                                            if (drawInBody) {
                                                androidx.compose.foundation.layout.Spacer(
                                                    modifier = Modifier.width(4.dp)
                                                )
                                                LovmeReceiptLabel(
                                                    state = aiReceiptState,
                                                    forAi = true,
                                                )
                                            }
                                        }
                                    } else {
                                        Column {
                                            bodyBubble()
                                            if (drawInBody) {
                                                LovmeReceiptLabel(
                                                    state = aiReceiptState,
                                                    forAi = true,
                                                    modifier = Modifier.padding(start = 6.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                                if (sideLayout && segmentAvatarColumn != null) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        segmentAvatarColumn()
                                        Box(
                                            modifier = Modifier
                                                .weight(1f, fill = false)
                                                .padding(top = segmentAvatarTopOffset),
                                        ) { bodyWithReceipt() }
                                    }
                                } else if (
                                    sideLayout &&
                                        timestampLabel.isNotEmpty() &&
                                        segment.key == timestampSegmentKey
                                ) {
                                    BubbleSideTimestampRow(
                                        timestampLabel = timestampLabel,
                                        showTimestamp = true,
                                        alignEnd = false,
                                    ) { bodyWithReceipt() }
                                } else {
                                    bodyWithReceipt()
                                }
                            }
                            // 卡片放在气泡外，跟存图卡片、折叠行同一个位置。
                            segment.tags.forEach { tag ->
                                // 任务不是「写进库里的东西」，而是一件派给后台小模型
                                // 去做的事，结果另有一个接口。所以它单独一种卡片：
                                // 按 task_index 找结论，不占 tag_index 那一套。
                                if (tag.kind == SereinTagParser.Kind.TASK) {
                                    SereinTaskCard(
                                        command = tag.content,
                                        result = taskResults[tag.taskIndex],
                                        waterGlassEnabled = waterGlassEnabled,
                                        liquidGlassEnabled = liquidGlassEnabled,
                                        shape = shape,
                                        containerColor = backgroundColor,
                                        textColor = textColor,
                                        labelColor = textColor,
                                        maxWidth = maxBubbleWidth,
                                        onRefresh = onRefreshTasks,
                                    )
                                } else if (tag.kind.isDesireTag) {
                                    // 协议 5 的欲望三标签不画卡片：它们是模型顺手
                                    // 调自己数值的动作，一行小字就够了，铺成卡片会把
                                    // 真正的回答挤走。
                                    SereinDesireTagRow(
                                        tag = tag,
                                        outcome =
                                            SereinReplyTagStore.outcomeFor(
                                                tagOutcomes,
                                                tag.globalIndex,
                                                tag.kind.protocolName,
                                                indexTrustworthy = tagIndexTrustworthy,
                                            ),
                                        textColor = textColor,
                                    )
                                } else {
                                    SereinTagCard(
                                        tag = tag,
                                        waterGlassEnabled = waterGlassEnabled,
                                        liquidGlassEnabled = liquidGlassEnabled,
                                        shape = shape,
                                        containerColor = backgroundColor,
                                        textColor = textColor,
                                        labelColor = textColor,
                                        maxWidth = maxBubbleWidth,
                                        // 按编号取结论之后还要核对种类：回执按编号排，
                                        // 编号一旦和这边不一致，只按编号取会把 A 的结论
                                        // 画到 B 上。核不上时 outcomeFor 返回「对不上」，
                                        // 既不打勾也不打叉。
                                        outcome =
                                            SereinReplyTagStore.outcomeFor(
                                                tagOutcomes,
                                                tag.globalIndex,
                                                tag.kind.protocolName,
                                                // 修改类还要对载荷指纹：同一编号、同一
                                                // 种类之下也可能先后改过两份不同的内容，
                                                // 只凭前三样，第二份会拿到第一份的 written。
                                                expectedDigest = tag.payloadDigest,
                                                indexTrustworthy = tagIndexTrustworthy,
                                            ),
                                        editTagsSupported = editTagsSupported,
                                        serverConfirmedAbsent = serverConfirmedAbsent,
                                    )
                                }
                            }
                        }
                    is AiMessageSegment.Voice -> {
                        val voiceBubble: @Composable () -> Unit = {
                            AiVoiceSegmentBubble(
                                text = segment.text,
                                textColor = textColor,
                                backgroundColor = backgroundColor,
                                shape = shape,
                                maxBubbleWidth = maxBubbleWidth,
                                imageStyle = imageStyle,
                                waterGlassEnabled = waterGlassEnabled,
                                liquidGlassEnabled = liquidGlassEnabled,
                            )
                        }
                        if (sideLayout && segmentAvatarColumn != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                            ) {
                                segmentAvatarColumn()
                                Box(
                                    modifier = Modifier
                                        .weight(1f, fill = false)
                                        .padding(top = segmentAvatarTopOffset),
                                ) { voiceBubble() }
                            }
                        } else if (
                            sideLayout &&
                                timestampLabel.isNotEmpty() &&
                                segment.key == timestampSegmentKey
                        ) {
                            BubbleSideTimestampRow(
                                timestampLabel = timestampLabel,
                                showTimestamp = true,
                                alignEnd = false,
                            ) { voiceBubble() }
                        } else {
                            voiceBubble()
                        }
                    }
                    is AiMessageSegment.Sticker -> {
                        val stickerBubble: @Composable () -> Unit = {
                            StickerBubble(
                                stickerId = segment.stickerId,
                                maxWidth = maxBubbleWidth,
                                textColor = textColor,
                                onLongClick =
                                    onSegmentLongPress?.let { callback ->
                                        { callback(AiStickerMarkup.line(segment.stickerId)) }
                                    },
                            )
                        }
                        if (sideLayout && segmentAvatarColumn != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                            ) {
                                segmentAvatarColumn()
                                Box(
                                    modifier = Modifier
                                        .weight(1f, fill = false)
                                        .padding(top = segmentAvatarTopOffset),
                                ) { stickerBubble() }
                            }
                        } else if (
                            sideLayout &&
                                timestampLabel.isNotEmpty() &&
                                segment.key == timestampSegmentKey
                        ) {
                            BubbleSideTimestampRow(
                                timestampLabel = timestampLabel,
                                showTimestamp = true,
                                alignEnd = false,
                            ) { stickerBubble() }
                        } else {
                            stickerBubble()
                        }
                    }
                    is AiMessageSegment.Process ->
                        ProcessBlock(
                            segment = segment,
                            isRunning = isStreaming && index == segments.lastIndex,
                            textColor = textColor,
                            backgroundColor = backgroundColor,
                            maxWidth = maxBubbleWidth,
                            roleName = roleName,
                            waterGlassEnabled = waterGlassEnabled,
                            liquidGlassEnabled = liquidGlassEnabled,
                            shape = shape,
                            sideLayout = sideLayout,
                        )
                }
            }
        }
    }
}

/**
 * 一段 AI 语音条的气泡。和正文气泡同一套皮（背景图 / 玻璃 / 圆角），
 * 内容换成可点击播放的语音条。开关关着时语音条自己不画，这里也就只剩空气泡，
 * 所以先在调用前判断，没开就不渲染。
 */
@Composable
private fun AiVoiceSegmentBubble(
    text: String,
    textColor: Color,
    backgroundColor: Color,
    shape: CornerBasedShape,
    maxBubbleWidth: Dp = 280.dp,
    imageStyle: BubbleImageStyleConfig?,
    waterGlassEnabled: Boolean,
    liquidGlassEnabled: Boolean,
) {
    val context = LocalContext.current
    if (!com.ai.assistance.operit.data.preferences.AiVoiceBarPreferences.isEnabled(context)) {
        // 开关没开：不画语音条，也不画空气泡。
        return
    }
    com.ai.assistance.operit.ui.features.chat.components.voice.AiVoiceBar(
            text = text,
            textColor = textColor,
            enabled = true,
            modifier = Modifier.widthIn(max = maxBubbleWidth),
            bubble = { modifier, inner ->
                if (imageStyle != null) {
                    BubbleImageBackgroundSurface(
                        imageStyle = imageStyle,
                        shape = shape,
                        modifier = modifier,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        inner()
                    }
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
                            if (liquidGlassEnabled || waterGlassEnabled) Color.Transparent
                            else backgroundColor,
                        tonalElevation = if (liquidGlassEnabled || waterGlassEnabled) 0.dp else 2.dp,
                    ) {
                        inner()
                    }
                }
            },
        )
}

@Composable
private fun BodyBubble(
    text: String,
    /** 这一段的文字被长按。null 表示不接长按，交给外层消息。 */
    onLongClick: (() -> Unit)? = null,
    isStreamingBody: Boolean,
    maxBubbleWidth: Dp,
    textColor: Color,
    backgroundColor: Color,
    shape: CornerBasedShape,
    contentPaddingStart: Dp,
    contentPaddingEnd: Dp,
    contentPaddingVertical: Dp,
    minBubbleHeight: Dp,
    imageStyle: BubbleImageStyleConfig?,
    waterGlassEnabled: Boolean,
    liquidGlassEnabled: Boolean,
    enableDialogs: Boolean,
    xmlRenderer: XmlContentRenderer,
    nodeGrouper: MarkdownNodeGrouper,
    onLinkClick: (String) -> Unit,
) {
    val bubbleModifier =
        Modifier
            .widthIn(max = maxBubbleWidth)
            .defaultMinSize(minHeight = minBubbleHeight)
            .then(
                if (onLongClick == null) {
                    Modifier
                } else {
                    // 只接长按，单击仍然什么都不做（多选模式下单击要落到外层统一处理，
                    // 所以调用方在多选时不会传这个回调）。
                    Modifier.combinedClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                        onLongClick = onLongClick,
                    )
                }
            )

    // 这一段自己的渲染状态。宽不宽必须按段判断，不能整条消息共用一个结论，
    // 否则同一轮回复里只要有一处表格或代码块，旁边的短句也会被撑满一整行。
    //
    // 定型后带上 text：切变体、重新生成时正文换了，状态得跟着重置。
    // 流式那段不能带 —— text 一直在长，带上的话每一帧都重建。
    val rendererState =
        remember(if (isStreamingBody) null else text) { StreamMarkdownRendererState() }

    val fillOwnWidth =
        shouldFillBubbleWidth(
            text = text,
            nodeTypes = rendererState.renderNodes.map { it.type },
        )

    val body: @Composable () -> Unit = {
        val bodyModifier =
            Modifier.padding(
                start = contentPaddingStart,
                top = contentPaddingVertical,
                end = contentPaddingEnd,
                bottom = contentPaddingVertical,
            )
        if (isStreamingBody) {
            // 正在输出的那一段沿用原版的流式 Markdown 渲染器：按增量往流里推字符，
            // 渲染器自己累积节点，不会因为文本变长而清空重来。
            val charStream = rememberIncrementalBodyCharStream(text)
            StreamMarkdownRenderer(
                markdownStream = charStream,
                textColor = textColor,
                backgroundColor = backgroundColor,
                onLinkClick = onLinkClick,
                xmlRenderer = xmlRenderer,
                nodeGrouper = nodeGrouper,
                enableDialogs = enableDialogs,
                modifier = bodyModifier,
                state = rendererState,
                fillMaxWidth = fillOwnWidth,
            )
        } else {
            StreamMarkdownRenderer(
                content = text,
                textColor = textColor,
                backgroundColor = backgroundColor,
                onLinkClick = onLinkClick,
                xmlRenderer = xmlRenderer,
                nodeGrouper = nodeGrouper,
                enableDialogs = enableDialogs,
                modifier = bodyModifier,
                state = rendererState,
                fillMaxWidth = fillOwnWidth,
            )
        }
    }

    if (imageStyle != null) {
        BubbleImageBackgroundSurface(
            imageStyle = imageStyle,
            shape = shape,
            modifier = bubbleModifier,
            contentPadding = PaddingValues(0.dp),
        ) {
            body()
        }
    } else {
        Surface(
            modifier =
                bubbleModifier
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
            color = if (liquidGlassEnabled || waterGlassEnabled) Color.Transparent else backgroundColor,
            tonalElevation = if (liquidGlassEnabled || waterGlassEnabled) 0.dp else 2.dp,
        ) {
            body()
        }
    }
}

/**
 * 为一个正在流式增长的正文段提供字符流。
 *
 * 文本只会在尾部变长，这里只把新追加的部分推给渲染器：渲染器不会因为整段字符串
 * 换了一个实例就清空重建，也就不会出现“先空一下再出现文字”的闪烁。
 */
@Composable
private fun rememberIncrementalBodyCharStream(text: String): Stream<Char> {
    val charStream = remember { MutableSharedStream<Char>(replay = Int.MAX_VALUE) }
    var pushedLength by remember { mutableStateOf(0) }

    LaunchedEffect(text) {
        // 渲染器被重建或文本被改写（回滚/供应商重写）时，长度可能落回后面，
        // 这种情况只能从头重推，否则会少字。
        if (text.length < pushedLength) {
            pushedLength = 0
        }
        if (text.length > pushedLength) {
            val delta = text.substring(pushedLength)
            pushedLength = text.length
            delta.forEach { char -> charStream.emit(char) }
        }
    }

    return charStream
}

@Composable
private fun ProcessBlock(
    segment: AiMessageSegment.Process,
    isRunning: Boolean,
    textColor: Color,
    backgroundColor: Color,
    maxWidth: Dp,
    roleName: String,
    waterGlassEnabled: Boolean,
    liquidGlassEnabled: Boolean,
    shape: CornerBasedShape,
    sideLayout: Boolean = false,
) {
    var expanded by rememberSaveable(segment.key) { mutableStateOf(false) }
    val steps = segment.steps
    if (steps.isEmpty()) return

    val accentColor = MaterialTheme.colorScheme.primary
    val lineColor = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant

    // 存图成功后要展示的卡片。只认 terminal 调用里 command 命中 serein-album、
    // 且返回里有 `#ID 已存图` 的那一步；拿不到就返回 null，什么都不画。
    //
    // 经 package_proxy 转发时 rawName 恒为 package_proxy，真实工具名在 displayName，
    // 而命令参数被包成 params 里的 JSON。两个名字都交给解析器判断，
    // 命令交给 extractCommand 从参数字典里找。
    //
    // 一次回复里可能存好几张图，每一张都要有自己的卡片和回执。这里收集**所有**
    // 工具步骤里的所有存图回执，按它们在回复里的先后顺序排好；之前取
    // firstOrNull()，只留第一张，后面的图存进去了却没有卡片。
    val albumSaves =
        remember(steps) {
            steps
                .asSequence()
                .filterIsInstance<ProcessStep.Tool>()
                .flatMap { step ->
                    SereinAlbumParser
                        .parseAll(
                            toolNames = listOf(step.rawName, step.displayName),
                            command = SereinAlbumParser.extractCommand(step.params),
                            resultBody = step.resultBody,
                        ).asSequence()
                }
                .toList()
        }

    // 同一段里的相册列表，用来把图片路径换成 #编号。没有列表就留空，卡片退回显示
    // 文件名。
    val albumListing =
        remember(steps) {
            steps
                .asSequence()
                .filterIsInstance<ProcessStep.Tool>()
                .firstOrNull { step ->
                    val name = step.displayName.ifBlank { step.rawName }
                    name.contains("album_list", ignoreCase = true) ||
                        name.contains("album_search", ignoreCase = true)
                }
                ?.resultBody
                .orEmpty()
        }

    // 这一步里读到的图。模型看得见它们，翻记录的人看不见 —— 结果文本只剩一句
    // 「已作为图片内容送入模型」。把路径捞出来摆在折叠行下面，收起也看得见。
    //
    // 认名字要看 displayName：see_image 经 package_proxy 转发时 rawName 是转发器
    // 自己的名字，只有 displayName 被换成了真实工具名。
    val imagePaths =
        remember(steps) {
            steps
                .asSequence()
                .filterIsInstance<ProcessStep.Tool>()
                .filter { step ->
                    val name = step.displayName.ifBlank { step.rawName }
                    name.contains("see_image", ignoreCase = true)
                }
                .flatMap { SeeImagePaths.parse(it.resultBody.orEmpty()).paths.asSequence() }
                .distinct()
                .toList()
        }

    // 图在的时候就把副本存下来。cleanOnExit 里的文件随进程退出消失，等界面来要
    // 往往已经晚了。
    if (imagePaths.isNotEmpty()) {
        val context = LocalContext.current
        LaunchedEffect(imagePaths) { ThumbnailCache.prefetch(context, imagePaths) }
    }

    Column(
        modifier =
            Modifier
                .widthIn(max = maxWidth)
                .fillMaxWidth()
                .padding(start = if (sideLayout) 0.dp else 2.dp, top = 2.dp, bottom = 2.dp),
    ) {
        FoldRow(
            stepCount = steps.size,
            isRunning = isRunning,
            expanded = expanded,
            currentStep = segment.currentStep,
            accentColor = accentColor,
            labelColor = labelColor,
            onToggle = { expanded = !expanded },
        )

        // 卡片放在折叠行下面、展开区上面：收起状态也能看到存图结果，
        // 但又不遮住折叠行本身的状态文字。
        albumSaves.forEach { save ->
            Spacer(modifier = Modifier.height(4.dp))
            SaveToAlbumCard(
                save = save,
                roleName = roleName,
                waterGlassEnabled = waterGlassEnabled,
                liquidGlassEnabled = liquidGlassEnabled,
                shape = shape,
                containerColor = backgroundColor,
                textColor = textColor,
                labelColor = labelColor,
                maxWidth = maxWidth,
            )
        }

        // 读到的图跟存图卡片并排摆，都在折叠行外面。不放时间线里面：那里左侧有竖线
        // 和图标占位，图会被挤窄，而且收起就看不见了。
        if (imagePaths.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            ToolResultImageStrip(
                paths = imagePaths,
                albumListing = albumListing,
                modifier = Modifier.padding(start = 2.dp, bottom = 4.dp),
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.padding(start = 2.dp, top = 4.dp, bottom = 2.dp)) {
                steps.forEachIndexed { index, step ->
                    TimelineStepRow(
                        step = step,
                        isLast = index == steps.lastIndex && !isRunning,
                        lineColor = lineColor,
                        labelColor = labelColor,
                        accentColor = accentColor,
                        backgroundColor = backgroundColor,
                        textColor = textColor,
                    )
                }
                if (!isRunning) {
                    TimelineTailRow(
                        icon = Icons.Default.Check,
                        label = stringResource(R.string.chat_process_done),
                        lineColor = lineColor,
                        accentColor = accentColor,
                        labelColor = labelColor,
                        backgroundColor = backgroundColor,
                    )
                }
            }
        }
    }
}

@Composable
private fun FoldRow(
    stepCount: Int,
    isRunning: Boolean,
    expanded: Boolean,
    currentStep: ProcessStep?,
    accentColor: Color,
    labelColor: Color,
    onToggle: () -> Unit,
) {
    val rotation by
        animateFloatAsState(
            targetValue = if (expanded) 90f else 0f,
            animationSpec = tween(durationMillis = 220),
            label = "processRowArrow",
        )
    val statusText =
        when {
            isRunning && currentStep is ProcessStep.Thinking ->
                stringResource(R.string.chat_process_thinking_running)
            isRunning && currentStep is ProcessStep.Tool ->
                stringResource(R.string.chat_process_tool_running, currentStep.displayName)
            isRunning && currentStep is ProcessStep.Search ->
                stringResource(R.string.chat_process_tool_running, "search")
            isRunning -> stringResource(R.string.chat_process_running)
            else -> stringResource(R.string.chat_process_done)
        }

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(vertical = 3.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = accentColor.copy(alpha = 0.85f),
            modifier = Modifier.size(16.dp).rotate(rotation),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = stringResource(R.string.thinking_process_block),
            style = MaterialTheme.typography.labelMedium,
            color = labelColor,
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = stringResource(R.string.chat_process_steps_count, stepCount),
            style = MaterialTheme.typography.labelSmall,
            color = labelColor.copy(alpha = 0.65f),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = statusText,
            style = MaterialTheme.typography.labelSmall,
            color = if (isRunning) accentColor.copy(alpha = 0.9f) else labelColor.copy(alpha = 0.65f),
        )
    }
}

@Composable
private fun TimelineStepRow(
    step: ProcessStep,
    isLast: Boolean,
    lineColor: Color,
    labelColor: Color,
    accentColor: Color,
    backgroundColor: Color,
    textColor: Color,
) {
    var stepExpanded by rememberSaveable(step.key) { mutableStateOf(false) }
    val icon = iconForStep(step)
    val title =
        when (step) {
            is ProcessStep.Thinking -> stringResource(R.string.chat_process_thinking_running)
            is ProcessStep.Tool -> step.displayName
            is ProcessStep.Search -> "search"
        }
    val running =
        when (step) {
            is ProcessStep.Thinking -> !step.isClosed
            is ProcessStep.Tool -> !step.isClosed
            is ProcessStep.Search -> !step.isClosed
        }

    Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        verticalAlignment = Alignment.Top,
    ) {
        TimelineGutter(
            icon = icon,
            drawLine = !isLast,
            lineColor = lineColor,
            accentColor = accentColor,
            backgroundColor = backgroundColor,
        )
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .padding(bottom = if (isLast) 0.dp else 6.dp),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable { stepExpanded = !stepExpanded }
                        .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (running) accentColor else labelColor,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (running) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.chat_process_running),
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor.copy(alpha = 0.8f),
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                val stepRotation by
                    animateFloatAsState(
                        targetValue = if (stepExpanded) 90f else 0f,
                        animationSpec = tween(durationMillis = 200),
                        label = "processStepArrow",
                    )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = labelColor.copy(alpha = 0.6f),
                    modifier = Modifier.size(14.dp).rotate(stepRotation),
                )
            }

            AnimatedVisibility(visible = stepExpanded) {
                Column(modifier = Modifier.padding(top = 2.dp, bottom = 4.dp)) {
                    when (step) {
                        is ProcessStep.Thinking ->
                            ThinkingStepDetails(
                                text = step.text,
                                textColor = textColor,
                                labelColor = labelColor,
                                accentColor = accentColor,
                            )
                        is ProcessStep.Search -> StepText(step.text, textColor, labelColor)
                        is ProcessStep.Tool -> ToolStepDetails(step, textColor, labelColor)
                    }
                }
            }
        }
    }
}

@Composable
private fun TimelineTailRow(
    icon: ImageVector,
    label: String,
    lineColor: Color,
    accentColor: Color,
    labelColor: Color,
    backgroundColor: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        verticalAlignment = Alignment.Top,
    ) {
        TimelineGutter(
            icon = icon,
            drawLine = false,
            lineColor = lineColor,
            accentColor = accentColor,
            backgroundColor = backgroundColor,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = labelColor.copy(alpha = 0.8f),
            modifier = Modifier.padding(top = 2.dp, bottom = 2.dp),
        )
    }
}

/** 时间线左侧：一条竖线 + 一个步骤图标，图标用气泡底色“挖断”竖线。 */
@Composable
private fun TimelineGutter(
    icon: ImageVector,
    drawLine: Boolean,
    lineColor: Color,
    accentColor: Color,
    backgroundColor: Color,
) {
    Box(modifier = Modifier.width(24.dp).fillMaxHeight()) {
        if (drawLine) {
            Box(
                modifier =
                    Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 18.dp)
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(lineColor.copy(alpha = 0.7f))
            )
        }
        Box(
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 1.dp)
                    .size(18.dp)
                    .background(backgroundColor, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor.copy(alpha = 0.9f),
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
private fun StepText(
    text: String,
    textColor: Color,
    labelColor: Color,
) {
    if (text.isBlank()) {
        Text(
            text = stringResource(R.string.chat_process_running),
            style = MaterialTheme.typography.bodySmall,
            color = labelColor.copy(alpha = 0.7f),
        )
        return
    }
    SelectionContainer {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = textColor.copy(alpha = 0.92f),
        )
    }
}

/**
 * 一段思考的正文 + 可选的译文。
 *
 * 「译」按钮只在展开这段时出现；译文按原文缓存在 [ThinkingTranslationStore]，
 * 同一段不会重复请求。译文默认展开，点小标题可以收起。
 */
@Composable
private fun ThinkingStepDetails(
    text: String,
    textColor: Color,
    labelColor: Color,
    accentColor: Color,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    StepText(text, textColor, labelColor)
    if (text.isBlank()) return

    val translation = ThinkingTranslationStore.translationOf(text)
    val pending = ThinkingTranslationStore.isPending(text)
    val error = ThinkingTranslationStore.errorOf(text)
    var translationVisible by rememberSaveable(text) { mutableStateOf(true) }

    Spacer(modifier = Modifier.height(6.dp))
    if (translation == null) {
        TranslateChip(
            pending = pending,
            hasError = error != null,
            accentColor = accentColor,
            labelColor = labelColor,
            onClick = { scope.launch { ThinkingTranslationStore.translate(context, text) } },
        )
    } else {
        Row(
            modifier =
                Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { translationVisible = !translationVisible }
                    .padding(vertical = 2.dp, horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Default.Translate,
                contentDescription = null,
                tint = accentColor.copy(alpha = 0.85f),
                modifier = Modifier.size(12.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = stringResource(R.string.chat_thinking_translation_label),
                style = MaterialTheme.typography.labelSmall,
                color = accentColor.copy(alpha = 0.85f),
            )
            Spacer(modifier = Modifier.width(4.dp))
            val arrowRotation by
                animateFloatAsState(
                    targetValue = if (translationVisible) 90f else 0f,
                    animationSpec = tween(durationMillis = 180),
                    label = "translationArrow",
                )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = labelColor.copy(alpha = 0.6f),
                modifier = Modifier.size(13.dp).rotate(arrowRotation),
            )
        }
        if (translationVisible) {
            Spacer(modifier = Modifier.height(3.dp))
            SelectionContainer {
                Text(
                    text = translation,
                    style = MaterialTheme.typography.bodySmall,
                    color = textColor.copy(alpha = 0.92f),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(accentColor.copy(alpha = 0.07f))
                            .padding(horizontal = 7.dp, vertical = 5.dp),
                )
            }
        }
    }
}

@Composable
private fun TranslateChip(
    pending: Boolean,
    hasError: Boolean,
    accentColor: Color,
    labelColor: Color,
    onClick: () -> Unit,
) {
    val tint = if (hasError) labelColor else accentColor
    Row(
        modifier =
            Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(tint.copy(alpha = 0.10f))
                .clickable(enabled = !pending, onClick = onClick)
                .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (pending) {
            CircularProgressIndicator(
                modifier = Modifier.size(11.dp),
                strokeWidth = 1.5.dp,
                color = tint.copy(alpha = 0.9f),
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = stringResource(R.string.chat_thinking_translating),
                style = MaterialTheme.typography.labelSmall,
                color = labelColor.copy(alpha = 0.75f),
            )
        } else {
            Icon(
                imageVector = Icons.Default.Translate,
                contentDescription = null,
                tint = tint.copy(alpha = 0.9f),
                modifier = Modifier.size(12.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text =
                    stringResource(
                        if (hasError) R.string.chat_thinking_translate_retry
                        else R.string.chat_thinking_translate
                    ),
                style = MaterialTheme.typography.labelSmall,
                color = tint.copy(alpha = 0.9f),
            )
        }
    }
}

@Composable
private fun ToolStepDetails(
    step: ProcessStep.Tool,
    textColor: Color,
    labelColor: Color,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        val hasParams = step.params.isNotEmpty() || step.rawParams.isNotBlank()
        if (hasParams) {
            Text(
                text = stringResource(R.string.chat_process_params),
                style = MaterialTheme.typography.labelSmall,
                color = labelColor,
            )
            Spacer(modifier = Modifier.height(2.dp))
            SelectionContainer {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (step.params.isNotEmpty()) {
                        step.params.forEach { param ->
                            Text(
                                text = "${param.name} = ${param.value}",
                                style =
                                    MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp,
                                    ),
                                color = textColor.copy(alpha = 0.9f),
                            )
                        }
                    } else {
                        Text(
                            text = step.rawParams,
                            style =
                                MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                ),
                            color = textColor.copy(alpha = 0.9f),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }

        Text(
            text = stringResource(R.string.chat_process_result),
            style = MaterialTheme.typography.labelSmall,
            color = labelColor,
        )
        Spacer(modifier = Modifier.height(2.dp))
        val result = step.resultBody
        if (result.isNullOrBlank()) {
            Text(
                text = stringResource(R.string.chat_process_no_result),
                style = MaterialTheme.typography.bodySmall,
                color = labelColor.copy(alpha = 0.7f),
            )
        } else {
            val scrollState = rememberScrollState()
            SelectionContainer {
                Text(
                    text = result,
                    style =
                        MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                        ),
                    color = textColor.copy(alpha = 0.9f),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                            .verticalScroll(scrollState),
                )
            }

        }
        if (!step.resultStatus.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = step.resultStatus.orEmpty(),
                style = MaterialTheme.typography.labelSmall,
                color = labelColor.copy(alpha = 0.6f),
            )
        }
    }
}

private fun iconForStep(step: ProcessStep): ImageVector =
    when (step) {
        is ProcessStep.Thinking -> Icons.Outlined.Psychology
        is ProcessStep.Search -> Icons.Default.Search
        is ProcessStep.Tool -> {
            val name = "${step.rawName} ${step.displayName}".lowercase()
            when {
                name.contains("file") || name.contains("read") || name.contains("write") ||
                    name.contains("edit") || name.contains("apply") -> Icons.Default.FileOpen
                name.contains("search") || name.contains("find") || name.contains("query") ->
                    Icons.Default.Search
                name.contains("terminal") || name.contains("exec") || name.contains("command") ||
                    name.contains("shell") || name.contains("bash") -> Icons.Default.Terminal
                name.contains("code") || name.contains("ffmpeg") -> Icons.Default.Code
                name.contains("http") || name.contains("web") || name.contains("visit") ||
                    name.contains("fetch") -> Icons.Default.Web
                else -> Icons.AutoMirrored.Filled.ArrowForward
            }
        }
    }

/**
 * 一张表情。
 *
 * 微信那种画法：没有气泡背景、没有边框，直接是图。宽度和高度上限都由表情自己决定：
 * 宽度取自文件名前缀（`小小_` 56dp / `小_` 80dp / 默认 120dp / `大_` 160dp），
 * 高度按原比例，最高给到宽度的两倍，否则一张长图会把整屏顶掉。
 *
 * 用最近邻缩放（`FilterQuality.None`）：像素风的小图放大时不会被双线性插值
 * 抹成一团糊。代价是手绘/照片类的表情边缘会有点锅齿，这是一刀切的开关。
 *
 * 找不到 ID、或者图片解码失败时，原样显示 `[表情:ID]`——既不报错也不留空白，
 * 让人一眼看出是「缺这张图」而不是「消息丢了」。
 *
 * 失败状态按 URI 记，不按 ID：同名的图换了一张之后要重新试，
 * 否则换完图还是显示文字。
 *
 * 动图只在最近几条消息里动（见 [LocalStickerAnimationEnabled]）。更早的画第一帧：
 * 用 `BitmapFactoryDecoder` 强制走静态解码，这样拿到的是一张按显示尺寸缩过的 Bitmap，
 * 会进内存缓存，滑来滑去不再重解码。Coil 的动图通道两样都不占：不缩、也不缓存。
 */
/**
 * 静止帧与动图的内存缓存键。
 *
 * 分开命名不是为了好看：Coil 2.5.0 的默认键只由 URI（加组件 key 和变换）算出，
 * 解码器不参与，所以同一个 URI 的「静态首帧」和「要播的动图」会落进同一条缓存，
 * 先存进去的那个赢。给两边不同前缀就能各走各的缓存，互不覆盖。
 *
 * 键里必须同时有 URI、模式和宽度，三者缺一不可：
 * - URI：不同表情哪怕尺寸完全一样，也是两张完全不同的图，共用键会把别人的图显示出来；
 * - 模式：静止帧和动图是同一张图的两个结果，共用键就是这次要修的缺陷本身；
 * - 宽度：同图不同尺寸本来就是两张不同的位图。
 * 带 `v3` 是刻意的：之前的裸 URI 键、以及漏了 URI 的 v2 键都可能还留在进程里，
 * 换个命名空间才避得开。
 */
internal fun stickerStillCacheKey(uri: String, widthPx: Int): String =
    "sticker:still:v3::${widthPx}::$uri"

internal fun stickerAnimatedCacheKey(uri: String, widthPx: Int): String =
    "sticker:animated:v3::${widthPx}::$uri"

@Composable
private fun StickerBubble(
    stickerId: String,
    maxWidth: Dp,
    textColor: Color,
    onLongClick: (() -> Unit)? = null,
) {
    val catalog by AiStickerCatalog.entries.collectAsState()
    // 目录一变（导入、删除、改名、排序）就重新解析：改过名的旧 ID 靠别名表指回同一张图，
    // 而别名表不是 Compose 状态，只能借 catalog 的变化带动这一次重算。
    val entry = remember(catalog, stickerId) { AiStickerCatalog.resolve(stickerId) }
    var failedPath by remember { mutableStateOf<String?>(null) }
    if (entry == null || failedPath == entry.originalFile.absolutePath) {
        Text(
            text = AiStickerMarkup.line(stickerId),
            style = MaterialTheme.typography.bodyMedium,
            color = textColor.copy(alpha = 0.6f),
        )
        return
    }
    StickerPicture(
        data = entry.originalFile,
        cacheKeySeed = entry.originalFile.absolutePath,
        widthDp = entry.widthDp,
        maxWidth = maxWidth,
        contentDescription = stickerId,
        onError = { failedPath = entry.originalFile.absolutePath },
        onLongClick = onLongClick,
    )
}

/**
 * 一张表情的实际绘制。AI 的表情、用户自己的表情、面板里的放大预览都走这里。
 *
 * 抽出来只为了一件事：AI 表情按 ID 去 `StickerCatalog` 查 URI，用户表情的图来自
 * 用户表情库（或消息引用的池内静态图），两者除了「数据源」和「缓存种子」之外，
 * 播放规则、可见性判断、静态帧与动图两条互不污染的缓存完全一样。所以这里只多了
 * 两个参数，播放逻辑一个字没改——那部分是验收过的。
 *
 * @param data 交给 Coil 的数据源：`Uri`、`File`、`ByteBuffer` 都行。
 * @param cacheKeySeed 缓存键里代表「这是哪张图」的那一段。静态帧与动图由
 *   [stickerStillCacheKey]、[stickerAnimatedCacheKey] 再分；不同来源的图必须给
 *   不同种子，否则会被当成同一张，静态那张会顶掉动图。
 * @param startPlaying 预览用：一出现就播，不必点。
 */
@Composable
internal fun StickerPicture(
    data: Any,
    cacheKeySeed: String,
    widthDp: Int,
    maxWidth: Dp,
    contentDescription: String,
    startPlaying: Boolean = false,
    onError: () -> Unit = {},
    onLongClick: (() -> Unit)? = null,
) {

    val width = minOf(widthDp.dp, maxWidth)
    val pictureModifier =
        Modifier
            .width(width)
            .heightIn(max = (widthDp * 2).dp)

    // 播不播，由三件事决定：这是不是新消息、用户有没有点、自己还在不在可视区里。
    //
    // 可见性不再由表情自己量屏幕位置。上一版用 onGloballyPositioned 判断，
    // 那个回调在布局阶段跑，首次拿到的位置还不可靠，于是把自己判成「已离屏」
    // 直接关掉播放，连新消息都不动；点一下又会立刻被同一个回调关回去。
    // 现在位置信息全部来自列表层（见 [StickerViewportContext]）：消息在内容
    // 坐标里的顶部、聊天可视区高度、当前滚动偏移，三者在同一套坐标系里，
    // 直接算交集就行，不需要换算，也不依赖任何首次测量。
    val viewport = LocalStickerViewport.current
    var playing by remember { mutableStateOf(startPlaying) }
    var playGeneration by remember { mutableIntStateOf(0) }
    // 自动播放的名额只发一次。用完就不再自动开播，避免滚回来时又自己动起来。
    var autoPlaySpent by remember { mutableStateOf(startPlaying) }
    // 表情相对所在消息顶部的偏移（内容坐标）。量出来后才有意义。
    var offsetInMessagePx by remember { mutableStateOf<Float?>(null) }
    var stickerHeightPx by remember { mutableStateOf(0) }

    // 自己这一块的可见性。只在「已量到」的前提下才下判断：
    // 没量到时一律当作「还不知道」，既不播也不停，等下一次测量。
    // 拍照式地把当前值取出来做局部常量：remember 的 lambda 里不能用智能转换。
    val measuredOffset = offsetInMessagePx
    val measuredHeight = stickerHeightPx
    val inViewportState: State<Boolean?> =
        remember(viewport, measuredOffset, measuredHeight) {
            if (viewport == null || measuredOffset == null || measuredHeight <= 0) {
                mutableStateOf<Boolean?>(null)
            } else {
                derivedStateOf {
                    isStickerInViewport(
                        messageTopPx = viewport.messageTopPx(),
                        offsetInMessagePx = measuredOffset,
                        stickerHeightPx = measuredHeight,
                        scrollOffsetPx = viewport.scrollOffsetPx(),
                        viewportHeightPx = viewport.viewportHeightPx(),
                    )
                }
            }
        }

    // 新消息首次真正出现在可视区里才自动播，且只播一次。
    // 「新」看的是列表最后一条，不是「最近三条」——最近三条会把历史消息
    // 冒充成新的，滚动时一批 GIF 同时启动。
    LaunchedEffect(inViewportState.value, viewport?.isLatestMessage) {
        if (viewport?.isLatestMessage == true && inViewportState.value == true && !autoPlaySpent) {
            autoPlaySpent = true
            playing = true
        }
    }

    // 离开可视区就停。回来不自动续播，要再点——autoPlaySpent 已经用掉了。
    LaunchedEffect(inViewportState.value) {
        if (inViewportState.value == false) playing = false
    }

    // 量出自己在消息里的偏移和高度。用 onGloballyPositioned 只是为了取这个数值，
    // 它不参与任何播放决策——决策在 derivedStateOf 里，读的是列表层给的位置。
    val measureSelf =
        Modifier.onGloballyPositioned { coordinates ->
            val top = coordinates.positionInParent().y
            val h = coordinates.size.height
            if (h > 0) {
                stickerHeightPx = h
                // 首次量到就算一次；之后只在明显变化时更新，避免滚动时反复写状态。
                if (offsetInMessagePx == null || kotlin.math.abs(offsetInMessagePx!! - top) > 1f) {
                    offsetInMessagePx = top
                }
            }
        }

    // 点一下播放。换 key 才真的重新解一次动画：已经播着的时候把 playing 再设成
    // true 是同值，Compose 认为没变化，画面不会从头来。点过就算用掉了自动播放的
    // 名额，手动播过之后再滑出去滑回来不该又自己动起来。
    val playNow = {
        playGeneration++
        playing = true
        autoPlaySpent = true
    }

    // 长按必须由这一层自己处理，不能指望冒泡到外层消息那层 combinedClickable。
    //
    // 原来的写法是「只给 clickable、不给 onLongClick，让长按继续冒泡」，实测不成立：
    // clickable 会在按下时消费指针事件，外层 combinedClickable 的 awaitFirstDown 拿不到
    // 未被消费的 down，于是永远等不到长按 —— 表现就是长按表情包图片毫无反应。
    // 所以拿到 onLongClick 时改用 combinedClickable，把长按在这里接住再往上抛。
    val tapToPlay =
        if (onLongClick == null) {
            Modifier.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = playNow,
            )
        } else {
            Modifier.combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = playNow,
                onLongClick = onLongClick,
            )
        }

    // 静止帧和动图必须走两条不相交的内存缓存。
    //
    // Coil 2.5.0 的默认缓存键只看 UriKeyer 给出的 uri.toString()，外加组件 key
    // 和 transformations；decoderFactory 根本不进键（memoryCacheService.newCacheKey）。
    // 于是同一个 data 上，「静态首帧」和「要播的动图」会命中同一条缓存：
    // 静态那张先存进去，之后动图请求的尺寸和配置都兼容，isCacheValueValid 就放过，
    // EngineInterceptor 直接由缓存的 Bitmap 拼一个 BitmapDrawable 返回
    // （memoryCacheService.newResult），根本不再走解码，也就没有 AnimatedImageDrawable。
    // 结果就是点多少次都不会动——这和播放条件无关，改 key(playGeneration) 也绕不过去。
    //
    // 所以给两边各贴一个模式前缀的键。两个都换新命名空间（v2），是为了不沿用
    // 裸 URI 键下已经存在的静态缓存——那是进程里活着的旧数据，改代码不会让它消失。
    // 键里不放 playGeneration：每点一次就多一条缓存，只会把内存越吃越多。
    val context = LocalContext.current
    val density = LocalDensity.current
    val widthPx = with(density) { width.roundToPx() }.coerceAtLeast(1)
    val memoryKey = "$widthPx"

    if (playing) {
        // 动图：不指定 decoderFactory，交给全局 ImageLoader 里注册的
        // ImageDecoderDecoder / GifDecoder，才会解出 AnimatedImageDrawable。
        val request =
            remember(data, memoryKey) {
                ImageRequest.Builder(context)
                    .data(data)
                    .memoryCacheKey(stickerAnimatedCacheKey(cacheKeySeed, widthPx))
                    .size(widthPx, widthPx * 2)
                    .build()
            }
        key(playGeneration) {
            AsyncImage(
                model = request,
                contentDescription = contentDescription,
                modifier = pictureModifier.then(measureSelf).then(tapToPlay),
                contentScale = ContentScale.Fit,
                filterQuality = FilterQuality.None,
                onError = { onError() },
            )
        }
    } else {
        // 静止：只画第一帧。按显示尺寸解码，同一张图只解一次、之后都命中缓存。
        val request =
            remember(data, memoryKey) {
                ImageRequest.Builder(context)
                    .data(data)
                    .decoderFactory(BitmapFactoryDecoder.Factory())
                    .memoryCacheKey(stickerStillCacheKey(cacheKeySeed, widthPx))
                    .size(widthPx, widthPx * 2)
                    .build()
            }
        AsyncImage(
            model = request,
            contentDescription = contentDescription,
            modifier = pictureModifier.then(measureSelf).then(tapToPlay),
            contentScale = ContentScale.Fit,
            filterQuality = FilterQuality.None,
            onError = { onError() },
        )
    }
}


/**
 * 分段版 AI 消息布局：头部（头像/角色名）+ 分条正文气泡与气泡外的折叠行。
 * 与原有单气泡布局互斥，只在消息里出现过程段或多个正文段时启用。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SegmentedAiMessageLayout(
    segments: List<AiMessageSegment>,
    isStreaming: Boolean,
    streamingBodyKey: String?,
    wideLayout: Boolean,
    imageUrl: String?,
    avatarUri: String?,
    showAvatar: Boolean,
    avatarShape: androidx.compose.ui.graphics.Shape,
    headerText: String,
    /** 名字右边的灰字时间，空串表示这条消息没有可用时间。 */
    timestampText: String = "",
    /** 关闭宽布局时外侧时间只显示 HH:mm；与宽布局头部的完整时间分开。 */
    sideTimestampText: String = "",
    textColor: Color,
    backgroundColor: Color,
    shape: CornerBasedShape,
    contentPaddingStart: Dp,
    contentPaddingEnd: Dp,
    imageStyle: BubbleImageStyleConfig?,
    waterGlassEnabled: Boolean,
    liquidGlassEnabled: Boolean,
    enableDialogs: Boolean,
    xmlRenderer: XmlContentRenderer,
    nodeGrouper: MarkdownNodeGrouper,
    onLinkClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    onAvatarLongPress: (() -> Unit)? = null,
    roleName: String = "",
    tagOutcomes: Map<Int, SereinTagOutcome> = emptyMap(),
    /** 该问的都问完了、网关明确没有这些标签的记录。 */
    serverConfirmedAbsent: Boolean = false,
    editTagsSupported: Boolean = false,
    tagIndexTrustworthy: Boolean = true,
    taskResults: Map<Int, SereinTaskResult> = emptyMap(),
    onRefreshTasks: (() -> Unit)? = null,
    onSegmentLongPress: ((String) -> Unit)? = null,
    /** 送达 / 已读：这一条 AI 回复的状态（已读 / 已送达）。 */
    aiReceiptState: LovmeReceiptState = LovmeReceiptState.NONE,
) {
    val sideLayout = !wideLayout
    val themeSnapshot = LocalThemePreferenceSnapshot.current
    val contentPaddingVertical =
        bubbleVerticalPaddingDp(themeSnapshot.bubbleContentPaddingVertical)
    val minBubbleHeight =
        bubbleTextMinHeightDp(themeSnapshot.bubbleContentPaddingVertical)
    val avatarModifier =
        Modifier
            .combinedClickable(
                onClick = {},
                onLongClick = { onAvatarLongPress?.invoke() },
            )
    val avatar: @Composable () -> Unit = {
        LovmeAvatar(
            uri = avatarUri,
            shape = avatarShape,
            contentDescription = "AI Avatar",
            useAiFrame = true,
            modifier = avatarModifier,
            fallback = {
                Icon(
                    imageVector = Icons.Default.Assistant,
                    contentDescription = "AI Avatar",
                    modifier = Modifier.fillMaxSize(),
                    tint = MaterialTheme.colorScheme.secondary,
                )
            },
        )
    }

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(start = if (showAvatar) 0.dp else 8.dp, top = 4.dp, bottom = 4.dp),
    ) {
        if (!sideLayout) {
            // 打开宽布局：维持 114 的上下排和时间位置。
            if (showAvatar || headerText.isNotEmpty() || timestampText.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (showAvatar) {
                        avatar()
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    if (headerText.isNotEmpty()) {
                        Text(
                            text = headerText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    // 时间在名字右边，与用户侧（时间在名字左边）合起来是对称的。
                    // 分条布局整条回复共用这一个头部，所以只画一次。
                    if (timestampText.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = timestampText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            maxLines = 1,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val maxBubbleWidth = maxWidth
                if (imageUrl != null) {
                    AsyncImage(
                        model = Uri.parse(imageUrl),
                        contentDescription = "Image from AI",
                        modifier =
                            Modifier
                                .widthIn(max = maxBubbleWidth)
                                .heightIn(max = 80.dp)
                                .clip(RoundedCornerShape(16.dp)),
                        contentScale = ContentScale.Fit,
                    )
                } else {
                    SegmentedAiMessageContent(
                        segments = segments,
                        isStreaming = isStreaming,
                        streamingBodyKey = streamingBodyKey,
                        maxBubbleWidth = maxBubbleWidth,
                        textColor = textColor,
                        backgroundColor = backgroundColor,
                        shape = shape,
                        contentPaddingStart = contentPaddingStart,
                        contentPaddingEnd = contentPaddingEnd,
                        contentPaddingVertical = contentPaddingVertical,
                        minBubbleHeight = minBubbleHeight,
                        sideLayout = false,
                        timestampLabel = "",
                        imageStyle = imageStyle,
                        enableWaterGlass = waterGlassEnabled,
                        enableLiquidGlass = liquidGlassEnabled,
                        enableDialogs = enableDialogs,
                        xmlRenderer = xmlRenderer,
                        nodeGrouper = nodeGrouper,
                        onLinkClick = onLinkClick,
                        roleName = roleName,
                        tagOutcomes = tagOutcomes,
                        serverConfirmedAbsent = serverConfirmedAbsent,
                        editTagsSupported = editTagsSupported,
                        taskResults = taskResults,
                        onRefreshTasks = onRefreshTasks,
                        onSegmentLongPress = onSegmentLongPress,
                        aiReceiptState = aiReceiptState,
                    )
                }
            }
        } else {
            // lovme 侧排：每段气泡 = 头像列(名字上/头像/时间下) + 气泡；
            // 思考过程单独成行并向内缩进到气泡列对齐。
            val leadingProcessCount = segments.indexOfFirst { it !is AiMessageSegment.Process }
                .let { if (it < 0) segments.size else it }
            val leadingProcess = segments.take(leadingProcessCount)
            val restSegments = segments.drop(leadingProcessCount)
            val avatarSlot: (@Composable () -> Unit)? =
                if (showAvatar) {
                    {
                        BubbleSideAvatarColumn(
                            name = headerText,
                            nameColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            timestampLabel = sideTimestampText,
                            receiptAbove = lovmeAvatarReceiptSlot(
                                state = aiReceiptState, forAi = true, above = true,
                            ),
                            receiptBelow = lovmeAvatarReceiptSlot(
                                state = aiReceiptState, forAi = true, above = false,
                            ),
                        ) { avatar() }
                    }
                } else {
                    null
                }
            val avatarNameTopOffset: Dp =
                if (showAvatar && headerText.isNotEmpty()) {
                    with(LocalDensity.current) {
                        MaterialTheme.typography.labelSmall.lineHeight.toDp()
                    } + 2.dp
                } else {
                    0.dp
                }

            Column(modifier = Modifier.fillMaxWidth()) {
                if (leadingProcess.isNotEmpty()) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = if (showAvatar) (lovmeAvatarColumnWidthDp() + BUBBLE_SIDE_AVATAR_GAP_DP).dp else 0.dp),
                    ) {
                        val processMaxWidth = maxWidth * 0.85f
                        leadingProcess.forEachIndexed { index, segment ->
                            key(segment.key) {
                                ProcessBlock(
                                    segment = segment as AiMessageSegment.Process,
                                    isRunning = isStreaming && index == segments.lastIndex,
                                    textColor = textColor,
                                    backgroundColor = backgroundColor,
                                    maxWidth = processMaxWidth,
                                    roleName = roleName,
                                    waterGlassEnabled = waterGlassEnabled,
                                    liquidGlassEnabled = liquidGlassEnabled,
                                    shape = shape,
                                    sideLayout = true,
                                )
                            }
                        }
                    }
                }
                if (restSegments.isNotEmpty() || imageUrl != null) {
                    if (!showAvatar && headerText.isNotEmpty()) {
                        Text(
                            text = headerText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }
                    if (imageUrl != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                        ) {
                            avatarSlot?.invoke()
                            BoxWithConstraints(modifier = Modifier.weight(1f)) {
                                val maxBubbleWidth = maxWidth * 0.85f
                                BubbleSideTimestampRow(
                                    timestampLabel = sideTimestampText,
                                    showTimestamp = false,
                                    alignEnd = false,
                                ) {
                                    AsyncImage(
                                        model = Uri.parse(imageUrl),
                                        contentDescription = "Image from AI",
                                        modifier =
                                            Modifier
                                                .widthIn(max = maxBubbleWidth)
                                                .heightIn(max = 80.dp)
                                                .clip(RoundedCornerShape(16.dp)),
                                        contentScale = ContentScale.Fit,
                                    )
                                }
                            }
                        }
                    } else {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            BoxWithConstraints(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = if (showAvatar) (lovmeAvatarColumnWidthDp() + BUBBLE_SIDE_AVATAR_GAP_DP).dp else 0.dp),
                            ) {
                                val maxBubbleWidth = maxWidth * 0.92f
                                SegmentedAiMessageContent(
                                    segments = restSegments,
                                    isStreaming = isStreaming,
                                    streamingBodyKey = streamingBodyKey,
                                    maxBubbleWidth = maxBubbleWidth,
                                    textColor = textColor,
                                    backgroundColor = backgroundColor,
                                    shape = shape,
                                    contentPaddingStart = contentPaddingStart,
                                    contentPaddingEnd = contentPaddingEnd,
                                    contentPaddingVertical = contentPaddingVertical,
                                    minBubbleHeight = minBubbleHeight,
                                    sideLayout = true,
                                    timestampLabel = sideTimestampText,
                                    imageStyle = imageStyle,
                                    enableWaterGlass = waterGlassEnabled,
                                    enableLiquidGlass = liquidGlassEnabled,
                                    enableDialogs = enableDialogs,
                                    xmlRenderer = xmlRenderer,
                                    nodeGrouper = nodeGrouper,
                                    onLinkClick = onLinkClick,
                                    roleName = roleName,
                                    tagOutcomes = tagOutcomes,
                                    serverConfirmedAbsent = serverConfirmedAbsent,
                                    editTagsSupported = editTagsSupported,
                                    taskResults = taskResults,
                                    onRefreshTasks = onRefreshTasks,
                                    onSegmentLongPress = onSegmentLongPress,
                                    aiReceiptState = aiReceiptState,
                                )
                            }
                            if (showAvatar) {
                                BubbleSideAvatarColumn(
                                    name = headerText,
                                    nameColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    timestampLabel = sideTimestampText,
                                    modifier = Modifier.align(Alignment.TopStart),
                                    receiptAbove = lovmeAvatarReceiptSlot(
                                        state = aiReceiptState, forAi = true, above = true,
                                    ),
                                    receiptBelow = lovmeAvatarReceiptSlot(
                                        state = aiReceiptState, forAi = true, above = false,
                                    ),
                                ) { avatar() }
                            }
                        }
                    }
                }
            }
        }
    }
}


