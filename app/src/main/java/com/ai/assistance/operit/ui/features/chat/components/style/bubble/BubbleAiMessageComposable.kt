package com.ai.assistance.operit.ui.features.chat.components.style.bubble

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assistant
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ai.assistance.operit.data.model.ChatMessage
import com.ai.assistance.operit.ui.common.markdown.StreamMarkdownRenderer
import com.ai.assistance.operit.ui.common.markdown.StreamMarkdownRendererState
import com.ai.assistance.operit.ui.features.chat.components.ChatMessageHeightMemory
import com.ai.assistance.operit.ui.features.chat.components.rememberRevisableTextStream
import com.ai.assistance.operit.ui.features.chat.components.part.CustomXmlRenderer
import com.ai.assistance.operit.ui.features.chat.components.part.ThinkToolsXmlNodeGrouper
import com.ai.assistance.operit.ui.features.chat.components.segment.AiMessageSegment
import com.ai.assistance.operit.ui.features.chat.components.segment.AiMessageSegmenter
import com.ai.assistance.operit.ui.features.chat.components.segment.ProcessStep
import com.ai.assistance.operit.ui.features.chat.components.segment.SegmentedAiMessageLayout
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.ai.assistance.operit.api.chat.SereinConversationStore
import com.ai.assistance.operit.ui.features.chat.components.segment.SereinReplyTagStore
import com.ai.assistance.operit.ui.features.chat.components.segment.SereinTagOutcome
import com.ai.assistance.operit.ui.features.chat.components.segment.SereinTagParser
import com.ai.assistance.operit.ui.features.chat.components.segment.SereinTaskPolling
import com.ai.assistance.operit.ui.features.chat.components.segment.SereinTaskResult
import com.ai.assistance.operit.ui.features.chat.components.segment.SereinTaskResultStore
import com.ai.assistance.operit.ui.features.chat.components.segment.rememberSegmentedStreamText
import com.ai.assistance.operit.ui.features.chat.components.LinkPreviewDialog
import com.ai.assistance.operit.util.markdown.toCharStream
import com.ai.assistance.operit.data.preferences.UserPreferencesManager
import com.ai.assistance.operit.data.preferences.DisplayPreferencesManager
import com.ai.assistance.operit.data.preferences.CharacterCardManager
import com.ai.assistance.operit.data.preferences.ToolCollapseMode
import androidx.compose.foundation.Image
import coil.compose.AsyncImage
import coil.compose.rememberAsyncImagePainter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.ai.assistance.operit.util.markdown.MarkdownProcessorType
import com.ai.assistance.operit.ui.theme.ProvideAiMarkdownTextLayoutSettings
import com.ai.assistance.operit.ui.theme.applyFontFamilyToTypography
import com.ai.assistance.operit.ui.theme.isLiquidGlassSupported
import com.ai.assistance.operit.ui.theme.isWaterGlassSupported
import com.ai.assistance.operit.core.chat.receipt.LovmeReceiptState
import com.ai.assistance.operit.core.chat.receipt.lovmeAvatarReceiptSlot
import com.ai.assistance.operit.ui.theme.LocalThemePreferenceSnapshot
import com.ai.assistance.operit.ui.theme.liquidGlass
import com.ai.assistance.operit.ui.theme.resolveConfiguredFontFamily
import com.ai.assistance.operit.ui.theme.waterGlass
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking

private val ExpandedBubbleLayoutNodeTypes =
    setOf(
        MarkdownProcessorType.CODE_BLOCK,
        MarkdownProcessorType.TABLE,
        MarkdownProcessorType.XML_BLOCK,
        MarkdownProcessorType.IMAGE,
        MarkdownProcessorType.BLOCK_LATEX,
    )

@SuppressLint("UnusedBoxWithConstraintsScope")
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BubbleAiMessageComposable(
    message: ChatMessage,
    backgroundColor: Color,
    textColor: Color,
    enableLiquidGlass: Boolean = false,
    enableWaterGlass: Boolean = false,
    bubbleImageStyle: BubbleImageStyleConfig? = null,
    bubbleRoundedCornersEnabled: Boolean = true,
    bubbleContentPaddingLeft: Float = 12f,
    bubbleContentPaddingRight: Float = 12f,
    initialThinkingExpanded: Boolean = false,
    allowExpandedThinkingFullHeight: Boolean = false,
    expandThinkToolsGroups: Boolean = false,
    forceShowThinkingProcess: Boolean = false,
    onLinkClick: ((String) -> Unit)? = null,
    isHidden: Boolean = false,
    heightMemory: ChatMessageHeightMemory? = null,
    enableDialogs: Boolean = true,
    onAvatarLongPressMention: ((String) -> Unit)? = null,
    /** 长按了某一个正文气泡或表情气泡，参数是那一段看得见的文字。 */
    onSegmentLongPress: ((String) -> Unit)? = null,
    /** 送达 / 已读：这一条 AI 回复的状态（已读 / 已送达）。 */
    aiReceiptState: LovmeReceiptState = LovmeReceiptState.NONE,
) {
    val context = LocalContext.current
    val preferencesManager = remember { UserPreferencesManager.getInstance(context) }
    val displayPreferencesManager = remember { DisplayPreferencesManager.getInstance(context) }
    val characterCardManager = remember { CharacterCardManager.getInstance(context) }
    val themeSnapshot = LocalThemePreferenceSnapshot.current
    val bubbleShowAvatar = themeSnapshot.bubbleShowAvatar
    val bubbleWideLayoutEnabled = themeSnapshot.bubbleWideLayoutEnabled
    val bubbleVerticalPadding = bubbleVerticalPaddingDp(themeSnapshot.bubbleContentPaddingVertical)
    val bubbleMinHeight = bubbleTextMinHeightDp(themeSnapshot.bubbleContentPaddingVertical)
    val showThinkingProcess = themeSnapshot.showThinkingProcess
    val showStatusTags = themeSnapshot.showStatusTags
    val effectiveShowThinkingProcess = if (forceShowThinkingProcess) true else showThinkingProcess
    val avatarShapePref = themeSnapshot.avatarShape
    val avatarCornerRadius = themeSnapshot.avatarCornerRadius
    val bubbleAiUseCustomFont = themeSnapshot.bubbleAiUseCustomFont
    val bubbleAiFontType = themeSnapshot.bubbleAiFontType
    val bubbleAiSystemFontName = themeSnapshot.bubbleAiSystemFontName
    val bubbleAiCustomFontPath = themeSnapshot.bubbleAiCustomFontPath
    
    val showModelProvider = themeSnapshot.showModelProvider
    val showModelName = themeSnapshot.showModelName
    val showRoleName = themeSnapshot.showRoleName
    val showAvatarTimestamp = themeSnapshot.showAvatarTimestamp
    val toolCollapseMode by displayPreferencesManager.toolCollapseMode.collectAsState(initial = ToolCollapseMode.ALL)
    val segmentedBubbleEnabled by
        displayPreferencesManager.segmentedBubbleMode.collectAsState(initial = true)
    
    // 根据角色名获取头像
    val aiAvatarUri by remember(message.roleName, themeSnapshot.customAiAvatarUri) {
        if (message.roleName != null) {
            try {
                runBlocking {
                    val characterCard = characterCardManager.findCharacterCardByName(message.roleName)
                    if (characterCard != null) {
                        preferencesManager.getAiAvatarForCharacterCardFlow(characterCard.id)
                    } else {
                        flowOf(themeSnapshot.customAiAvatarUri)
                    }
                }
            } catch (e: Exception) {
                flowOf(themeSnapshot.customAiAvatarUri)
            }
        } else {
            flowOf(themeSnapshot.customAiAvatarUri)
        }
    }.collectAsState(initial = null)

    val avatarShape = remember(avatarShapePref, avatarCornerRadius) {
        if (avatarShapePref == UserPreferencesManager.AVATAR_SHAPE_SQUARE) {
            RoundedCornerShape(avatarCornerRadius.dp)
        } else {
            CircleShape
        }
    }
    val roleNameText = if (showRoleName && message.roleName.isNotEmpty()) message.roleName else ""
    val metadataText = buildString {
        if (showModelName && message.modelName.isNotEmpty()) {
            append(message.modelName)
        }

        if (showModelProvider && message.provider.isNotEmpty()) {
            if (showModelName && message.modelName.isNotEmpty()) {
                append(" by ")
            } else if (isNotEmpty()) {
                append(" | ")
            }
            append(message.provider)
        }
    }

    // 链接预览弹窗状态
    var showLinkDialog by remember { mutableStateOf(false) }
    var linkToPreview by remember { mutableStateOf("") }
    
    // 创建并保存StreamMarkdownRenderer的状态，使用message.timestamp作为key确保同一条消息共享状态
    //
    // 定型后还要带上 content：切换回答版本、重新生成这类情况 timestamp 不变但正文
    // 换了，只按 timestamp 的话状态不会重置，旧节点会残在新内容上。
    // 流式期间不能带 content —— 正文一直在长，带上的话每一帧都重建状态，
    // 增量渲染就白做了。
    val rendererState =
        remember(
            message.timestamp,
            if (message.contentStream != null) null else message.content,
        ) {
            StreamMarkdownRendererState()
        }

    val xmlRenderer = remember(
        effectiveShowThinkingProcess,
        showStatusTags,
        initialThinkingExpanded,
        allowExpandedThinkingFullHeight,
        enableDialogs
    ) {
        CustomXmlRenderer(
            showThinkingProcess = effectiveShowThinkingProcess,
            showStatusTags = showStatusTags,
            initialThinkingExpanded = initialThinkingExpanded,
            allowExpandedThinkingFullHeight = allowExpandedThinkingFullHeight,
            enableDialogs = enableDialogs
        )
    }

    val nodeGrouper = remember(effectiveShowThinkingProcess, toolCollapseMode, expandThinkToolsGroups) {
        ThinkToolsXmlNodeGrouper(
            showThinkingProcess = effectiveShowThinkingProcess,
            forceExpandGroups = expandThinkToolsGroups,
            toolCollapseMode = toolCollapseMode
        )
    }
    val rememberedOnLinkClick = remember(context, onLinkClick, enableDialogs) {
        if (!enableDialogs) {
            { _: String -> }
        } else {
            onLinkClick ?: { url ->
                linkToPreview = url
                showLinkDialog = true
            }
        }
    }

    val targetAlpha = if (isHidden) 0f else 1f
    val targetOffsetY = if (isHidden) 100f else 0f

    val alpha by animateFloatAsState(
        targetValue = targetAlpha,
        animationSpec = tween(durationMillis = 300)
    )
    val offsetY by animateFloatAsState(
        targetValue = targetOffsetY,
        animationSpec = tween(durationMillis = 300)
    )

    val imageUrl = remember(message.content, message.contentStream) {
        if (message.contentStream == null) {
            val regex = """^\s*!\[[^\]]*\]\(([^)]+)\)\s*$""".toRegex()
            regex.find(message.content)?.groups?.get(1)?.value
        } else {
            null
        }
    }
    val shouldUseExpandedBubbleLayout =
        rendererState.renderNodes.any { node -> node.type in ExpandedBubbleLayoutNodeTypes }
    val sizeTrackingModifier =
        if (isHidden) {
            Modifier
        } else {
            Modifier.onSizeChanged { size ->
                heightMemory?.updateMeasured(message.timestamp, size.height)
            }
        }
    val baseTypography = MaterialTheme.typography
    val bubbleTypography =
        remember(
            context,
            bubbleAiUseCustomFont,
            bubbleAiFontType,
            bubbleAiSystemFontName,
            bubbleAiCustomFontPath,
            baseTypography,
        ) {
            applyFontFamilyToTypography(
                baseTypography = baseTypography,
                fontFamily =
                    resolveConfiguredFontFamily(
                        context = context,
                        useCustomFont = bubbleAiUseCustomFont,
                        fontType = bubbleAiFontType,
                        systemFontName = bubbleAiSystemFontName,
                        customFontPath = bubbleAiCustomFontPath,
                    ),
            )
        }
    val waterGlassEnabled = enableWaterGlass && isWaterGlassSupported()
    val liquidGlassEnabled =
        !waterGlassEnabled && enableLiquidGlass && isLiquidGlassSupported()
    val effectiveBubbleImageStyle =
        if (liquidGlassEnabled || waterGlassEnabled) {
            null
        } else {
            bubbleImageStyle
        }

    val streamedSegmentedText =
        rememberSegmentedStreamText(if (segmentedBubbleEnabled) message.contentStream else null)
    val isStreamingMessage = message.contentStream != null
    val optionDisplayBody =
        com.ai.assistance.operit.ui.features.chat.components.segment.directOptionDisplayBody(
            message,
            isStreamingMessage,
        )
    val segmentedSourceText = if (isStreamingMessage) streamedSegmentedText else optionDisplayBody
    // 标签写没写成，得等流结束才知道。这里只在这条消息完成阅读时查一次：
    // 曾经在流式状态、现在不再流式。打开旧对话、滚动历史时消息一直是完成态，
    // 不会触发，也就不会每画一条消息就发一次请求。
    var tagOutcomes by remember(message.timestamp) {
        mutableStateOf<Map<Int, SereinTagOutcome>>(emptyMap())
    }
    // 是不是「该问的都问完了，网关明确说没有」。只在重试全部结束且结果为空时置真。
    //
    // 三种空结果要分开：网络失败仍显示「正在确认」（还有机会查到）；问到底了确实
    // 没有，显示中性的「服务端没有记录」（再等也不会变）；消息里本来没有标签，
    // 压根不显示状态。
    var serverConfirmedAbsent by remember(message.timestamp) { mutableStateOf(false) }
    // 这条消息自己的标签协议。**从消息上读，不从当前开关读**：
    // 开关回答的是「现在服务器支持什么」，回答不了「这条回复当时是哪个协议」。
    // 拿开关去解释历史消息，开关一翻，旧消息就会被按另一套规则重新编号，
    // 序号错位且不报错——勾会跳到别的卡上。
    //
    // 早期版本写的消息两列都是空串。那不是协议 1，而是「没有记录」：协议记录这个
    // 东西上线之前，编号规则已经是「待办、日记也占 tag_index」。所以旧消息按那个
    // 规则继续解释（见 TagProtocol.tracksTodoDiary），既不按当前开关补写，也不猜成 2。
    val messageProtocol =
        AiMessageSegmenter.TagProtocol(
            requested = message.requestedTagProtocol,
            accepted = message.acceptedTagProtocol,
        )

    // 修改卡片能不能说「已修改」，只看**这条回复**回显的协议。
    //
    // 流式过程中这条消息还没落库，它的两列都是空——这时用本轮内存里的协商结果
    // 做临时判断，等保存之后 message.acceptedTagProtocol 才是最终值。两种来源
    // 都要求「回显明确是 3」，不会因为「没回」就当成协议 3。
    var liveAcceptedProtocol by remember(message.timestamp) { mutableStateOf("") }
    val editTagsSupported =
        if (!isStreamingMessage && message.acceptedTagProtocol.isNotEmpty()) {
            isEditOrNewerProtocol(message.acceptedTagProtocol)
        } else {
            isEditOrNewerProtocol(liveAcceptedProtocol)
        }
    // 编号是否可信：客户端声明 3，网关却没确认 3，两边数数可能就不是一套。
    //
    // 为什么这条比「修改卡片能不能说已修改」更严：协议不一致时，客户端按「修改
    // 标签也占号」编号，网关若按协议 2 编号，**后面所有创建卡片都会前移一位**，
    // 于是待办、日记会拿到别人的回执，把没写成的显示成打勾。所以整段都不给结论。
    //
    // 声明不是 3 的一律可信：那时两边本来就是同一套旧规则。
    val tagIndexTrustworthy =
        if (!isStreamingMessage && message.requestedTagProtocol.isNotEmpty()) {
            val requested = message.requestedTagProtocol
            !numbersWithEditTags(requested) || message.acceptedTagProtocol == requested
        } else {
            // 流式期间还没有最终协议；用本轮临时回显判断，同样要求它明确是 3。
            val requested = messageProtocol.requested
            !numbersWithEditTags(requested) || liveAcceptedProtocol == requested
        }
    // 这条消息里有没有标签卡片。没有标签就没有「写没写成」这回事，不用去查。
    val hasTags =
        remember(message.content, messageProtocol) {
            message.content.isNotBlank() &&
                SereinTagParser.extract(
                    message.content,
                    editTagsEnabled = messageProtocol.tracksEditTags,
                    recognizesTodoDiary = messageProtocol.recognizesTodoDiary,
                    recognizesStoryTags = messageProtocol.recognizesStoryTags,
                    recognizesDesireTags = messageProtocol.recognizesDesireTags,
                    recognizesPoolTags = messageProtocol.recognizesPoolTags,
                ).isNotEmpty()
        }
    LaunchedEffect(message.timestamp, isStreamingMessage) {
        // 查询时机不再依赖「本次运行里经历过流式输出」。
        //
        // 以前只有 `wasStreaming && !isStreamingMessage` 才会查，于是重启之后打开
        // 历史消息永远不查：卡片一直停在「正在确认」，而服务端其实早就写好了。
        // 现在的条件只看消息本身——已经答完、有 reply id、正文里确实有标签、
        // 手上还没有结论，就该去问一次。
        val finishedWithTags = !isStreamingMessage && hasTags && message.sereinReplyId.isNotBlank()
        if (finishedWithTags) {
            // SereinReplyTagStore 里只登记了带网关头的那次请求；不是网关就返回 null，
            // 卡片保持原样。
            // 先取本轮的回复 id，再按它查协商。不读「最近一次协商」：重试、取消、
            // 另一个会话发消息都会改写那个值，拿到的可能是别人的回显。
            //
            // 优先用**这条消息自己**落库的 reply id：它是稳定的，重开应用、
            // 滚回历史都不会变。只有在消息还没落库（刚流完这一瞬）时才退回
            // 本轮的临时 id。内存里那个是覆盖式单槽，另一条回复跑完就会换掉；
            // 拿它当长期身份，等于赌这条消息正好是最近那条。
            //
            // 这条消息是不是协议 3：是的话身份必须严格——两边都要有真 id 且一字
            // 不差，缺一边就不取回执。
            val wantsStrictIdentity =
                numbersWithEditTags(message.requestedTagProtocol) ||
                    numbersWithEditTags(liveAcceptedProtocol)
            val replyId =
                if (wantsStrictIdentity) {
                    // 协议 3 不退回「本轮临时 id」：那是覆盖式单槽，另一条回复跑完
                    // 就换了，拿它当身份等于赌这条正好是最近那条。这条消息自己没用
                    // id 落库，就当作没有身份，什么都不取。
                    message.sereinReplyId
                } else {
                    message.sereinReplyId.ifEmpty {
                        SereinReplyTagStore.currentReplyId().orEmpty()
                    }
                }
            // 先看本地有没有存过结论。
            //
            // 重启之后这段对话不该再依赖网络：结论查到过一次就已经落库，直接显示即可。
            // 服务端那边新增类回执两天后会清掉，本地这份才是能长期拿到的。
            val stored = SereinReplyTagStore.loadStoredOutcomes(replyId)
            if (stored.isNotEmpty()) {
                tagOutcomes = stored
                // 早先存下的结论里没有「写入内容」和「失败报错」——接口是后来才给这两个
                // 字段的，那几行在库里就只有成败和一句话说明。这里补问一次：拿到就把
                // 正文/报错拼上，拿不到就按已有结论显示。
                //
                // 只问一次、不重试：这是历史卡片补信息，不该为了它卡三十秒；而卡片
                // 本来就有成败，不会因为少一段正文变成空白。
                if (needsLongText(stored)) {
                    val refreshed = SereinReplyTagStore.refreshOnce(replyId, wantsStrictIdentity)
                    if (refreshed != null) {
                        tagOutcomes = mergeLongTexts(stored, refreshed)
                    }
                }
                return@LaunchedEffect
            }
            // 只查这一轮自己的回执：reply id 对不上就什么都不拿，卡片保持原样。
            // 不读「最近一次」的回执——那是另一条回复的结论。
            val fetched =
                SereinReplyTagStore.outcomes(replyId, strictIdentity = wantsStrictIdentity)
            if (fetched != null) {
                tagOutcomes = fetched
                serverConfirmedAbsent = false
            } else {
                // 问到底了还是空（重试已由 store 内部跑满约 30 秒），才算「服务端没有记录」。
                // 网络失败、身份对不上返回的也是 null——但那些情况下继续显示「正在确认」
                // 才是诚实的，所以只在这里区分：真跑过网络才置真。
                serverConfirmedAbsent = true
            }
            // 回执拿到了，说明这一轮的网络往返已经完成，协商结果此刻是最终值。
            // 这里记的是本轮的「回显」，供卡片临时判断；消息落库之后以消息那一列为准。
            SereinReplyTagStore.negotiationFor(replyId)?.let {
                liveAcceptedProtocol = it.accepted
            }
        }
    }

    val messageSegments =
        remember(
            segmentedSourceText,
            isStreamingMessage,
            effectiveShowThinkingProcess,
            segmentedBubbleEnabled,
            messageProtocol,
        ) {
            if (!segmentedBubbleEnabled) return@remember emptyList<AiMessageSegment>()
            val parsed =
                AiMessageSegmenter.parse(
                    segmentedSourceText,
                    isStreamingMessage,
                    messageProtocol,
                )
            if (effectiveShowThinkingProcess) {
                parsed
            } else {
                parsed.mapNotNull { segment ->
                    when (segment) {
                        is AiMessageSegment.Body -> segment
                        // 表情跟正文一样该显示，只是把「思考过程」隐藏时不该把它也抹了。
                        is AiMessageSegment.Sticker -> segment
                        is AiMessageSegment.Voice -> segment
                        is AiMessageSegment.Process ->
                            segment.steps
                                .filterNot { it is ProcessStep.Thinking }
                                .takeIf { it.isNotEmpty() }
                                ?.let { steps ->
                                    AiMessageSegment.Process(steps = steps, key = segment.key)
                                }
                    }
                }
            }
        }

    // ---- 后台任务的结果 ----
    //
    // 只在「这条回复里真的有任务」时才查。没有任务的回复一次请求都不发：绝大多数
    // 消息没有任务，逐条去问会把网关打满，而且查了也是空的。
    var taskResults by remember(message.timestamp) {
        mutableStateOf<Map<Int, SereinTaskResult>>(emptyMap())
    }
    // 手动刷新计数。灯不灭、也不自动重发，只是让下面那个 effect 重跑一次。
    var taskRefreshToken by remember(message.timestamp) { mutableStateOf(0) }
    // 这条回复的 id。流刚结束时从登记里取；切回旧会话时取不到，卡片就一直是
    // 「正在确认」，不会误报。**不按完成顺序、也不从正文猜**。
    val replyIdForTasks =
        remember(message.timestamp, isStreamingMessage) {
            if (isStreamingMessage) null else SereinReplyTagStore.latestReplyId()
        }
    val hasTaskTags = messageSegments.any { segment ->
        segment is AiMessageSegment.Body &&
            segment.tags.any { it.kind == SereinTagParser.Kind.TASK }
    }
    LaunchedEffect(message.timestamp, hasTaskTags, isStreamingMessage, taskRefreshToken) {
        if (isStreamingMessage || !hasTaskTags) return@LaunchedEffect
        val replyId = replyIdForTasks ?: return@LaunchedEffect
        if (!SereinTaskResultStore.canQuery(replyId)) return@LaunchedEffect
        // 生命周期：这个 effect 的协程绑定在这条消息的组合上。页面离开、切换聊天、
        // 消息移出组合时，Compose 会取消它，下面的 delay 抛 CancellationException，
        // 循环随之结束——不会再发请求。isActive 显式再挡一层，避免取消信号在两次
        // 查询之间被忽略。轮询本身只读，取消不会丢数据；切回来时 effect 重新启动，
        // 又从头查一次（有新结果就显示，没有就继续等）。
        // isActive 在协程体内取一次上下文，lambda 里直接读那个值。
        val scopeContext = currentCoroutineContext()
        val jobActive = { scopeContext.isActive }
        SereinTaskPolling.run(
            isActive = jobActive,
            poll = { SereinTaskResultStore.fetch(replyId) },
            onResults = { results -> taskResults = results.associateBy { it.taskIndex } },
        )
    }
    // 关闭宽布局时统一走侧排：头像固定在整组内容开头，时间移到首泡右下外侧；
    // 打开宽布局维持 114 的上下排与头部时间位置。
    //
    // 分条开着且解析出段落时走分段布局。关掉分割时上面已经不解析，段数是 0，
    // 这里落到 PlainColumn：仍然是一整条正文，不造假段。
    val messageFrame =
        aiMessageFrame(
            segmentedBubbleEnabled = segmentedBubbleEnabled,
            segmentCount = messageSegments.size,
            wideLayout = bubbleWideLayoutEnabled,
        )
    val segmentedHeaderText =
        buildString {
            if (showRoleName && message.roleName.isNotEmpty()) {
                append(message.roleName)
            }
            if (showModelName && message.modelName.isNotEmpty()) {
                if (isNotEmpty()) append(" | ")
                append(message.modelName)
            }
            if (showModelProvider && message.provider.isNotEmpty()) {
                if (isNotEmpty()) append(" by ")
                append(message.provider)
            }
        }
    // 这条回复自己的时间。取 timestamp，不从消息正文或任何标签里解析。
    // 关闭「显示头像旁的时间」时直接给空串，分条与整条布局共用这个判断，也不再格式化。
    val timestampLabel =
        remember(message.timestamp, showAvatarTimestamp) {
            if (showAvatarTimestamp) formatAiMessageClock(message.timestamp) else ""
        }
    // 关闭宽布局时外侧时间只显示 HH:mm；宽布局头部继续沿用 A03 的完整日期时间。
    val sideTimestampLabel =
        remember(message.timestamp, showAvatarTimestamp) {
            if (showAvatarTimestamp) formatBubbleSideClock(message.timestamp) else ""
        }
    val plainRenderedContent =
        remember(optionDisplayBody) {
            // 关掉分条气泡时直接走原版渲染，这里也得把标签拆了，
            // 否则用户会看到一串没人读的 XML。
            AiMessageSegmenter.stripVoiceTags(
                SereinTagParser.stripTags(
                    AiMessageSegmenter.stripBubbleBreakMarkers(optionDisplayBody)
                )
            )
        }
    // 流式输出时只有最后一个正文段还在长，其余段已经定型，不必跟着重组。
    val streamingBodyKey =
        if (isStreamingMessage) {
            messageSegments.lastOrNull { it is AiMessageSegment.Body }?.key
        } else {
            null
        }

    MaterialTheme(typography = bubbleTypography) {
        ProvideAiMarkdownTextLayoutSettings {
        if (messageFrame == AiMessageFrame.Segmented) {
            SegmentedAiMessageLayout(
                segments = messageSegments,
                isStreaming = isStreamingMessage,
                streamingBodyKey = streamingBodyKey,
                wideLayout = bubbleWideLayoutEnabled,
                imageUrl = imageUrl,
                avatarUri = aiAvatarUri,
                showAvatar = bubbleShowAvatar,
                avatarShape = avatarShape,
                headerText = segmentedHeaderText,
                timestampText = timestampLabel,
                sideTimestampText = sideTimestampLabel,
                textColor = textColor,
                backgroundColor = backgroundColor,
                shape =
                    if (bubbleRoundedCornersEnabled) {
                        RoundedCornerShape(4.dp, 20.dp, 20.dp, 20.dp)
                    } else {
                        RoundedCornerShape(0.dp)
                    },
                contentPaddingStart = bubbleContentPaddingLeft.dp,
                contentPaddingEnd = bubbleContentPaddingRight.dp,
                imageStyle = effectiveBubbleImageStyle,
                waterGlassEnabled = waterGlassEnabled,
                liquidGlassEnabled = liquidGlassEnabled,
                enableDialogs = enableDialogs,
                xmlRenderer = xmlRenderer,
                nodeGrouper = nodeGrouper,
                onLinkClick = rememberedOnLinkClick,
                roleName = message.roleName.trim(),
                tagOutcomes = tagOutcomes,
                serverConfirmedAbsent = serverConfirmedAbsent,
                editTagsSupported = editTagsSupported,
                tagIndexTrustworthy = tagIndexTrustworthy,
                taskResults = taskResults,
                onRefreshTasks = { taskRefreshToken++ },
                modifier =
                    Modifier
                        .then(sizeTrackingModifier)
                        .alpha(alpha)
                        .offset(y = offsetY.dp),
                onAvatarLongPress = {
                    val roleName = message.roleName.trim()
                    if (roleName.isNotEmpty()) {
                        onAvatarLongPressMention?.invoke(roleName)
                    }
                },
                onSegmentLongPress = onSegmentLongPress,
                aiReceiptState = aiReceiptState,
            )
        } else if (messageFrame == AiMessageFrame.Wide) {
        val headerVisible = bubbleShowAvatar || roleNameText.isNotEmpty() || metadataText.isNotEmpty()
        val avatarModifier = Modifier
            .size(32.dp)
            .clip(avatarShape)
            .combinedClickable(
                onClick = {},
                onLongClick = {
                    val roleName = message.roleName.trim()
                    if (roleName.isNotEmpty()) {
                        onAvatarLongPressMention?.invoke(roleName)
                    }
                },
            )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = if (bubbleShowAvatar) 0.dp else 8.dp,
                    top = 4.dp,
                    end = 0.dp,
                    bottom = 4.dp,
                )
                .then(sizeTrackingModifier)
                .alpha(alpha)
                .offset(y = offsetY.dp),
        ) {
            if (headerVisible) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (bubbleShowAvatar) {
                        if (!aiAvatarUri.isNullOrEmpty()) {
                            Image(
                                painter = rememberAsyncImagePainter(model = Uri.parse(aiAvatarUri)),
                                contentDescription = "AI Avatar",
                                modifier = avatarModifier,
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Assistant,
                                contentDescription = "AI Avatar",
                                modifier = avatarModifier,
                                tint = MaterialTheme.colorScheme.secondary,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    }

                    Column(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        if (roleNameText.isNotEmpty()) {
                            Text(
                                text = roleNameText,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        if (metadataText.isNotEmpty()) {
                            Text(
                                text = metadataText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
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
                        modifier = Modifier
                            .widthIn(max = maxBubbleWidth)
                            .heightIn(max = 80.dp)
                            .clip(RoundedCornerShape(16.dp)),
                        contentScale = ContentScale.Fit,
                    )
                } else {
                    val bubbleShape =
                        if (bubbleRoundedCornersEnabled) {
                            RoundedCornerShape(4.dp, 20.dp, 20.dp, 20.dp)
                        } else {
                            RoundedCornerShape(0.dp)
                        }
                    val bubbleModifier =
                        Modifier
                            .widthIn(max = maxBubbleWidth)
                            .defaultMinSize(minHeight = bubbleMinHeight)
                    val renderContent: @Composable () -> Unit = {
                        key(message.timestamp) {
                            val stream = rememberRevisableTextStream(message.contentStream)
                            if (stream != null) {
                                val charStream = remember(stream) { stream.toCharStream() }
                                StreamMarkdownRenderer(
                                    markdownStream = charStream,
                                    textColor = textColor,
                                    backgroundColor = backgroundColor,
                                    onLinkClick = rememberedOnLinkClick,
                                    xmlRenderer = xmlRenderer,
                                    nodeGrouper = nodeGrouper,
                                    enableDialogs = enableDialogs,
                                    modifier =
                                        Modifier.padding(
                                            start = bubbleContentPaddingLeft.dp,
                                            top = bubbleVerticalPadding,
                                            end = bubbleContentPaddingRight.dp,
                                            bottom = bubbleVerticalPadding,
                                    ),
                                    state = rendererState,
                                    fillMaxWidth = shouldUseExpandedBubbleLayout,
                                )
                            } else {
                                StreamMarkdownRenderer(
                                    content = plainRenderedContent,
                                    textColor = textColor,
                                    backgroundColor = backgroundColor,
                                    onLinkClick = rememberedOnLinkClick,
                                    xmlRenderer = xmlRenderer,
                                    nodeGrouper = nodeGrouper,
                                    enableDialogs = enableDialogs,
                                    modifier =
                                        Modifier.padding(
                                            start = bubbleContentPaddingLeft.dp,
                                            top = bubbleVerticalPadding,
                                            end = bubbleContentPaddingRight.dp,
                                            bottom = bubbleVerticalPadding,
                                    ),
                                    state = rendererState,
                                    fillMaxWidth = shouldUseExpandedBubbleLayout,
                                )
                            }
                        }
                    }

                    if (effectiveBubbleImageStyle != null) {
                        BubbleImageBackgroundSurface(
                            imageStyle = effectiveBubbleImageStyle,
                            shape = bubbleShape,
                            modifier = bubbleModifier,
                            contentPadding = PaddingValues(0.dp),
                        ) {
                            renderContent()
                        }
                    } else {
                        Surface(
                            modifier =
                                bubbleModifier
                                    .waterGlass(
                                        enabled = waterGlassEnabled,
                                        shape = bubbleShape,
                                        containerColor = backgroundColor,
                                        shadowElevation = 10.dp,
                                        borderWidth = 0.7.dp,
                                        overlayAlphaBoost = 0.08f,
                                    )
                                    .liquidGlass(
                                        enabled = liquidGlassEnabled,
                                        shape = bubbleShape,
                                        containerColor = backgroundColor,
                                        shadowElevation = 10.dp,
                                        borderWidth = 0.28.dp,
                                        blurRadius = 28.dp,
                                        overlayAlphaBoost = 0.10f,
                                        enableLens = false,
                                    ),
                            shape = bubbleShape,
                            color =
                                if (liquidGlassEnabled || waterGlassEnabled) {
                                    Color.Transparent
                                } else {
                                    backgroundColor
                                },
                            tonalElevation =
                                if (liquidGlassEnabled || waterGlassEnabled) {
                                    0.dp
                                } else {
                                    2.dp
                                },
                        ) {
                            renderContent()
                        }
                    }
                }
            }
        }
    } else {
        // 关闭宽布局时的侧排：头像固定在左侧内容列开头（顶对齐），正文在其右；
        // 时间移到正文（或纯媒体时的首个媒体）右下外侧，不在头部重复显示。
        val avatarModifier = Modifier
            .combinedClickable(
                onClick = {},
                onLongClick = {
                    val roleName = message.roleName.trim()
                    if (roleName.isNotEmpty()) {
                        onAvatarLongPressMention?.invoke(roleName)
                    }
                },
            )
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(
                        start = if (bubbleShowAvatar) 0.dp else 8.dp,
                        top = 4.dp,
                        bottom = 4.dp,
                    )
                    .then(sizeTrackingModifier)
                    .alpha(alpha)
                    .offset(y = offsetY.dp),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(
                            start =
                                if (bubbleShowAvatar) {
                                    (lovmeAvatarColumnWidthDp() + BUBBLE_SIDE_AVATAR_GAP_DP).dp
                                } else {
                                    0.dp
                                },
                        ),
            ) {
                // 有头像时名字归头像列，放在头像正下方居中，不挤进内容列；
                // 隐藏头像时仍按显示开关把名字放在内容列上方。
                if (!bubbleShowAvatar && segmentedHeaderText.isNotEmpty()) {
                    Text(
                        text = segmentedHeaderText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val maxBubbleWidth = plainAiBubbleMaxWidth(maxWidth.value).dp
                    val timestampVisible = sideTimestampLabel.isNotEmpty()
                    if (imageUrl != null) {
                        BubbleSideTimestampRow(
                            timestampLabel = sideTimestampLabel,
                            showTimestamp = timestampVisible,
                            alignEnd = false,
                        ) {
                            AsyncImage(
                                model = Uri.parse(imageUrl),
                                contentDescription = "Image from AI",
                                modifier = Modifier
                                    .widthIn(max = maxBubbleWidth)
                                    .heightIn(max = 80.dp)
                                    .clip(RoundedCornerShape(16.dp)),
                                contentScale = ContentScale.Fit,
                            )
                        }
                    } else {
                        val bubbleShape =
                            if (bubbleRoundedCornersEnabled) {
                                RoundedCornerShape(4.dp, 20.dp, 20.dp, 20.dp)
                            } else {
                                RoundedCornerShape(0.dp)
                            }
                        val bubbleModifier =
                            Modifier
                                .widthIn(max = maxBubbleWidth)
                                .defaultMinSize(minHeight = bubbleMinHeight)
                        val renderContent: @Composable () -> Unit = {
                            // 使用 message.timestamp 作为 key，确保在重组期间，
                            // 只要是同一条消息，StreamMarkdownRenderer就不会被销毁和重建。
                            key(message.timestamp) {
                                val stream = rememberRevisableTextStream(message.contentStream)
                                if (stream != null) {
                                    val charStream = remember(stream) { stream.toCharStream() }
                                    StreamMarkdownRenderer(
                                        markdownStream = charStream,
                                        textColor = textColor,
                                        backgroundColor = backgroundColor,
                                        onLinkClick = rememberedOnLinkClick,
                                        xmlRenderer = xmlRenderer,
                                        nodeGrouper = nodeGrouper,
                                        enableDialogs = enableDialogs,
                                        modifier =
                                            Modifier.padding(
                                                start = bubbleContentPaddingLeft.dp,
                                                top = bubbleVerticalPadding,
                                                end = bubbleContentPaddingRight.dp,
                                                bottom = bubbleVerticalPadding,
                                            ),
                                        state = rendererState,
                                        fillMaxWidth = shouldUseExpandedBubbleLayout,
                                    )
                                } else {
                                    // 对于已完成的静态消息，使用 content 参数的渲染器以支持Markdown
                                    // 共享相同的state，避免重新计算nodes等状态
                                    StreamMarkdownRenderer(
                                        content = plainRenderedContent,
                                        textColor = textColor,
                                        backgroundColor = backgroundColor,
                                        onLinkClick = rememberedOnLinkClick,
                                        xmlRenderer = xmlRenderer,
                                        nodeGrouper = nodeGrouper,
                                        enableDialogs = enableDialogs,
                                        modifier =
                                            Modifier.padding(
                                                start = bubbleContentPaddingLeft.dp,
                                                top = bubbleVerticalPadding,
                                                end = bubbleContentPaddingRight.dp,
                                                bottom = bubbleVerticalPadding,
                                            ),
                                        state = rendererState,
                                        fillMaxWidth = shouldUseExpandedBubbleLayout,
                                    )
                                }
                            }
                        }
                        val bubbleContent: @Composable () -> Unit = {
                            if (effectiveBubbleImageStyle != null) {
                                BubbleImageBackgroundSurface(
                                    imageStyle = effectiveBubbleImageStyle,
                                    shape = bubbleShape,
                                    modifier = bubbleModifier,
                                    contentPadding = PaddingValues(0.dp),
                                ) {
                                    renderContent()
                                }
                            } else {
                                Surface(
                                    modifier =
                                        bubbleModifier
                                            .waterGlass(
                                                enabled = waterGlassEnabled,
                                                shape = bubbleShape,
                                                containerColor = backgroundColor,
                                                shadowElevation = 10.dp,
                                                borderWidth = 0.7.dp,
                                                overlayAlphaBoost = 0.08f,
                                            )
                                            .liquidGlass(
                                                enabled = liquidGlassEnabled,
                                                shape = bubbleShape,
                                                containerColor = backgroundColor,
                                                shadowElevation = 10.dp,
                                                borderWidth = 0.28.dp,
                                                blurRadius = 28.dp,
                                                overlayAlphaBoost = 0.10f,
                                                enableLens = false,
                                            ),
                                    shape = bubbleShape,
                                    color =
                                        if (liquidGlassEnabled || waterGlassEnabled) {
                                            Color.Transparent
                                        } else {
                                            backgroundColor
                                        },
                                    tonalElevation =
                                        if (liquidGlassEnabled || waterGlassEnabled) {
                                            0.dp
                                        } else {
                                            2.dp
                                        },
                                ) {
                                    renderContent()
                                }
                            }
                        }
                        BubbleSideTimestampRow(
                            timestampLabel = sideTimestampLabel,
                            showTimestamp = timestampVisible,
                            alignEnd = false,
                        ) { bubbleContent() }
                    }
                }
            }
            if (bubbleShowAvatar) {
                BubbleSideAvatarColumn(
                    name = segmentedHeaderText,
                    nameColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    timestampLabel = sideTimestampLabel,
                    receiptAbove = lovmeAvatarReceiptSlot(
                        state = aiReceiptState, forAi = true, above = true,
                    ),
                    receiptBelow = lovmeAvatarReceiptSlot(
                        state = aiReceiptState, forAi = true, above = false,
                    ),
                    modifier = Modifier.align(Alignment.TopStart),
                ) {
                    LovmeAvatar(
                        uri = aiAvatarUri,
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
            }
        }
    }
    }
    }

    // 链接预览弹窗
    if (showLinkDialog && linkToPreview.isNotEmpty() && enableDialogs) {
        LinkPreviewDialog(
            url = linkToPreview,
            onDismiss = {
                showLinkDialog = false
                linkToPreview = ""
            }
        )
    }
}

/**
 * 把 AI 消息时间戳格式化成 MM/dd HH:mm:ss，例如 11/07 19:46:23。
 *
 * 时间戳为 0 或负数说明没有有效时间，返回空串让调用方不显示。
 */
private fun formatAiMessageClock(timestamp: Long): String {
    if (timestamp <= 0L) return ""
    return SimpleDateFormat("MM/dd HH:mm:ss", Locale.getDefault()).format(Date(timestamp))
}

/**
 * 这个协议版本是否已经包含三种修改标签（协议 3 起）。
 *
 * 协议 4、5 是超集，照样能修改；写成一个地方，免得以后每升一版就在四个
 * 条件里各补一次字符串。
 */
private fun isEditOrNewerProtocol(protocol: String): Boolean =
    protocol == "3" || protocol == "4" || protocol == "5" || protocol == "6" || protocol == "7"

/**
 * 这个协议版本的编号规则是否把修改标签算进 `tag_index`（协议 3 起）。
 *
 * 客户端声明了这个版本，网关却没回显同一个值，两边的序号就可能差出一位，
 * 这时整段都不给结论。
 */
private fun numbersWithEditTags(protocol: String): Boolean =
    protocol == "3" || protocol == "4" || protocol == "5" || protocol == "6" || protocol == "7"

/**
 * 有「写成了但没正文」的结论，就值得去网关补问一次。
 *
 * 判据只看成功的那些：成功本该带写入后的正文，空着就说明这份结论是旧版本存下来的
 * （那时接口还没这个字段）。失败的那几条正文本来就是空，不能拿它们触发补问——
 * 否则每次打开聊天都会为一条注定没有正文的失败记录多打一次接口。
 */
private fun needsLongText(outcomes: Map<Int, SereinTagOutcome>): Boolean =
    outcomes.values.any { it.written && it.content.isBlank() }

/**
 * 用补问到的结果填已有结论里的正文与报错，其余一律保留本地这份。
 *
 * 为什么不让补问的结果整个覆盖：本地那行是当时落库的结论，成败和原因都是那时
 * 给用户看过的；补问只为拿两段长文本。种类对不上（回执序号错位）时直接放弃这条，
 * 免得把别人的正文贴到这张卡片上。
 */
private fun mergeLongTexts(
    stored: Map<Int, SereinTagOutcome>,
    refreshed: Map<Int, SereinTagOutcome>,
): Map<Int, SereinTagOutcome> =
    stored.mapValues { (index, base) ->
        val fresh = refreshed[index]
        if (fresh == null || fresh.kind != base.kind) {
            base
        } else {
            base.copy(content = fresh.content, error = fresh.error)
        }
    }
