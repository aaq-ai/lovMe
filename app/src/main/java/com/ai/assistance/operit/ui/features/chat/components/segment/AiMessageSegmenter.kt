package com.ai.assistance.operit.ui.features.chat.components.segment

import com.ai.assistance.operit.data.model.AiStickerMarkup
import com.ai.assistance.operit.util.ChatMarkupRegex

/**
 * AI 一条回复在时间顺序上的分段结果。
 *
 * 只做展示层解析，消息内容与数据库格式完全不变：正文按时间顺序切成若干气泡，
 * 连续的思考/工具调用合并成一个可折叠的过程段，插在它实际发生的位置。
 */
sealed interface AiMessageSegment {
    val key: String

    /** 一个正文气泡。 */
    data class Body(
        val text: String,
        override val key: String,
        /** 这段正文里带的标签（记忆/注释/待办/日记/任务），按出现顺序。空表示没有。 */
        val tags: List<SereinTagParser.Tag> = emptyList(),
    ) : AiMessageSegment

    /**
     * 独占一行的一个表情。
     *
     * 跟 [Body] 并列而不是包在正文里：它没有气泡背景和边框，直接是一张图，
     * 所以必须是一个独立的块（同一轮回复里的分条之间还有间距）。
     * 注意这只影响显示——消息正文里的 `[表情:ID]` 原文一个字节也不改，
     * 下一轮发给模型的历史仍是那串文字。
     */
    data class Sticker(
        val stickerId: String,
        override val key: String,
    ) : AiMessageSegment

    /**
     * 一段 AI 语音条：`<xw-voice>朗读文字</xw-voice>` 单独成段，标签本身不显示。
     * 只影响显示层：消息正文里的标签原样保留，下一轮历史仍是原标签。
     */
    data class Voice(
        val text: String,
        override val key: String,
    ) : AiMessageSegment

    /** 一段连续发生的思考与工具调用，对应气泡外的一行折叠。 */
    data class Process(
        val steps: List<ProcessStep>,
        override val key: String,
    ) : AiMessageSegment {
        val toolStepCount: Int
            get() = steps.count { it is ProcessStep.Tool }

        /** 过程段里最后一个步骤，用于“运行中显示当前步骤”。 */
        val currentStep: ProcessStep?
            get() = steps.lastOrNull()
    }
}

sealed interface ProcessStep {
    val key: String

    data class Thinking(
        val text: String,
        val isClosed: Boolean,
        override val key: String,
    ) : ProcessStep

    data class Tool(
        /** XML 里的原始工具名，例如 package_proxy。 */
        val rawName: String,
        /** 展示用名字，package_proxy 会取出参数 tool_name。 */
        val displayName: String,
        val params: List<ToolParam>,
        val rawParams: String,
        val resultBody: String?,
        val resultStatus: String?,
        /** 这一步只是孤立的 tool_result，没有对应的请求。 */
        val isResultOnly: Boolean = false,
        val isClosed: Boolean,
        override val key: String,
        /** 标签上的调用 id（id / call_id / uuid），只有供应商真的写进 XML 时才有值。 */
        val callId: String? = null,
    ) : ProcessStep

    data class Search(
        val text: String,
        val isClosed: Boolean,
        override val key: String,
    ) : ProcessStep
}

data class ToolParam(
    val name: String,
    val value: String,
)

/** 解析入口：整条消息内容 -> 有序分段。 */
object AiMessageSegmenter {

    private const val BODY_BREAK_MARKER = "<|br|>"

    /** 表情行的开头。先做一次包含判断，整条回复没有这三个字就直接跳过切分。 */
    private const val STICKER_OPEN = "[表情"

    /** 流式输出时结尾可能是这么长的半截表情，例如 `[表`。@see dropTrailingPartialSticker */
    private const val STICKER_PREFIX = "[表情:"
    /** AI 语音条标签：<xw-voice>文字</xw-voice>。 */
    private const val VOICE_OPEN = "<xw-voice>"
    private val VOICE_TAG_REGEX =
        Regex("<xw-voice>(.*?)</xw-voice>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))

    private enum class BlockKind { THINKING, TOOL, TOOL_RESULT }

    private data class RawBlock(
        val kind: BlockKind,
        val start: Int,
        val endExclusive: Int,
        val raw: String,
    )

    /** 正文切开之后能出现的两种东西：普通文字，或者一个独占一行的表情。 */
    private sealed interface BodyPart {
        data class Text(val text: String) : BodyPart

        data class Sticker(val id: String) : BodyPart
        data class Voice(val text: String) : BodyPart
    }

    // search 块刻意留在正文里，继续由原有搜索卡片渲染，避免退化。
    private val blockRegexes =
        listOf(
            BlockKind.THINKING to ChatMarkupRegex.thinkTag,
            BlockKind.TOOL to ChatMarkupRegex.toolTag,
            BlockKind.TOOL_RESULT to ChatMarkupRegex.toolResultTag,
        )

    /** 未闭合的过程标签，用于流式过程中的“正在思考/正在调用”。 */
    private val openBlockRegex =
        Regex(
            "<(think|thinking|tool(?:_[A-Za-z0-9_]+)?|tool_result(?:_[A-Za-z0-9_]+)?)\\b",
            RegexOption.IGNORE_CASE
        )

    private val fenceLineRegex = Regex("^\\s*(```|~~~).*$")

    /**
     * 工具标签上的调用 id。Operit 自己拼的 XML 只有 name，但部分供应商/模型会带上
     * id、call_id 或 uuid，有 id 时配对可以比名字更准。
     */
    private val callIdAttrRegex =
        Regex(
            "\\b(?:tool_call_id|call_id|id|uuid)\\s*=\\s*[\"']([^\"']+)[\"']",
            RegexOption.IGNORE_CASE
        )

    /**
     * 一条消息在渲染时应该采用哪套标签协议。
     *
     * 这是「这条消息自己的协议」，不是「服务器现在支持什么」。两者被刻意分开：
     * 编号规则随协议变，拿当前开关去解释历史消息，开关一翻，旧消息就会被按
     * 另一套规则重新编号，序号整体错位、勾跳到别的卡上，而且不报错。
     *
     * [declared] 是发出时声明的协议（来自消息那一列）。**采纳的是它，不是回显**：
     * 网关回显只说明它认不认，而这条回复当时是按声明的协议写出来的。回显丢了
     * 也不该让编号跳变。
     *
     * [accepted] 是网关回显，单独保留在消息上供卡片判断「能不能说已修改」，
     * 不参与编号。空串一律是「不知道」。
     *
     * 历史消息没有元数据（早期版本写的，两列都是空串）时一律按协议 1：
     * 那时确实还没有协议 2/3 的编号规则。**不按当前开关补写**，也不假定为 3。
     */
    /**
     * 一条回复自己记录的协议。
     *
     * 关键区分：**没有记录**和**明确是协议 1** 不是一回事。
     *
     * 这个仓库在协议 2 之前就已经上线，那段时间的回复没有协议记录（三列为空），
     * 而当时的编号规则是「待办、日记也占 tag_index」（`GATEWAY_TRACKS_TODO_DIARY`
     * 早在协议 2 之前就是 true）。所以旧消息必须按那个规则继续解释，不能因为
     * 「三列为空」就当作协议 1——那样老聊天的待办、日记会突然不占号，后面所有
     * 卡片的勾一起前移，而且不报错。
     *
     * 反过来也不能当作协议 2：协议 2 的会话有明确的记录，空串不是它。这里靠
     * [LEGACY_UNKNOWN] 把「不知道」单独拿出来，按历史既有行为解释，而不是猜一个
     * 版本号。
     */
    data class TagProtocol(
        val requested: String,
        val accepted: String,
    ) {
        /**
         * 这条回复属于哪一种协议状态。
         *
         * 四种，**名字不能合并**，因为它们对「认哪些标签」的答案各不相同：
         *
         * - [State.V1]：明确协议 1。网关的服务端契约写得很清楚——请求头里
         *   写明 `X-Serein-Tag-Protocol: 1` 时它令 `tags_v2=false`、`tags_v3=false`，
         *   按协议 1 只解析 `memory`/`annotate`；`todo`/`diary`/`edit_*` 一律当示例
         *   文本，不占号、不执行、**也不回执**。所以这类回复里出现 `<todo>` 时，
         *   那是模型写了段示例，不是一张待办卡。
         * - [State.V2]：明确协议 2。四类创建标签都认，修改标签不认。
         * - [State.V3]：明确协议 3。七类全认，修改标签占号并且可以显示「已修改」。
         * - [State.LEGACY_UNKNOWN]：三列为空，来自协议记录存在之前的历史。
         *   这段历史里编号规则已经是「待办、日记也占号」，所以按那个规则继续解释。
         *   它**不是协议 1**，也不该被说成「服务端确认接受协议 1」——那时既没有
         *   请求头也没有回显，我们只是不知道。
         */
        enum class State { V1, V2, V3, V4, V5, V6, V7, LEGACY_UNKNOWN }

        /** 这条回复没有协议记录，来自协议记录存在之前的历史。 */
        val isLegacyUnknown: Boolean get() = requested == LEGACY_UNKNOWN

        /**
         * 四种状态里的哪一种。
         *
         * 「明确协议 1」与「没有记录」分开，是本类最要紧的一处：前者服务端明确
         * 只认 memory/annotate，后者服务端当时其实认 todo/diary（只是没记协议版本）。
         * 把两者合成「旧协议」会让其中一边的编号错位。
         */
        val state: State
            get() =
                when (requested) {
                    "1" -> State.V1
                    "2" -> State.V2
                    "3" -> State.V3
                    "4" -> State.V4
                    "5" -> State.V5
                    "6" -> State.V6
                    "7" -> State.V7
                    else -> State.LEGACY_UNKNOWN
                }

        private fun requestedAtLeast(min: Int): Boolean {
            val version = requested.toIntOrNull() ?: return false
            return version in min..7
        }

        private fun acceptedAtLeast(min: Int): Boolean {
            val version = accepted.toIntOrNull() ?: return false
            return version in min..7
        }

        /**
         * 这条回复要不要把 `<todo>` / `<diary>` 当作标签解析出来。
         *
         * 网关的契约（`reply-tag-protocol-3.md`）：协议 1 早于 todo/diary，只解析
         * `memory`/`annotate`；协议 2 解析四类创建标签；协议 3 再加三类修改。
         * 没有记录的历史消息按当时的行为认这四类。
         *
         * 与 [tracksTodoDiary] 的区别：那个问「占不占号」，这个问「认不认成卡片」。
         * 协议 1 下两者都是 false；但一个标签如果根本不认，它连卡片都不该有——
         * 服务端不处理、不回执，画一张永远是「待写入」的卡片只是噪音。
         */
        val recognizesTodoDiary: Boolean get() = state != State.V1

        /** 协议 3 起才认三种修改标签并让它们占号。协议 7 仍是超集。旧消息一律不认。 */
        val tracksEditTags: Boolean
            get() = requestedAtLeast(3)

        /**
         * 协议 4 / 5 / 6 才认 `essay` / `wake` / `summary`。
         *
         * 网关的契约：没声明 4 时这三种标签整段当示例文本，不占号也不回执。
         * 所以旧消息里就算出现它们，也只能原样显示，不能画卡片。
         */
        val recognizesStoryTags: Boolean
            get() = requestedAtLeast(4)

        /** 三种新标签在协议 4 起与 memory/annotate/todo/diary/edit 共用 tag_index。 */
        val tracksStoryTags: Boolean
            get() = requestedAtLeast(4)

        /**
         * 协议 5 / 6 才认 `feel` / `pace` / `let_go`。
         *
         * 没声明时网关把它们当示例文本，不占号、不回执；客户端也不该画折叠行。
         * 协议 6 是协议 5 的超集，所以 6 下这三种照旧识别。
         */
        val recognizesDesireTags: Boolean
            get() = requestedAtLeast(5)

        /** 三种欲望标签在协议 5 起与其它标签共用 tag_index。 */
        val tracksDesireTags: Boolean
            get() = requestedAtLeast(5)

        /**
         * 协议 6 才认 `pin` / `pin_mention` / `pin_done` / `pin_tear`。
         *
         * 没声明 6 时它们整段当示例文本：不占号、不回执、不画卡片。
         */
        val recognizesPoolTags: Boolean get() = requestedAtLeast(6)

        /** 四种念头池标签在协议 6 起与其它标签共用 tag_index。协议 7 照旧。 */
        val tracksPoolTags: Boolean get() = requestedAtLeast(6)

        /**
         * 待办、日记要不要算进 tag_index。
         *
         * 四种状态各给一个答案：
         * - 明确协议 2 / 3：要算
         * - 明确协议 1：不算（协议 1 早于 todo/diary，它们连标签都不是）
         * - 没有记录：按历史既有行为算——那段时间的编号规则就是这样
         */
        val tracksTodoDiary: Boolean get() = state != State.V1

        /** 网关是否确认过协议 3 / 4 / 5 / 6——决定修改卡片能不能显示「已修改」。 */
        val editTagsAccepted: Boolean
            get() = acceptedAtLeast(3)

        companion object {
            /** 三列为空时的标记：没有记录，不是协议 1，也不是协议 2。 */
            const val LEGACY_UNKNOWN = ""

            val legacy: TagProtocol get() = TagProtocol(LEGACY_UNKNOWN, LEGACY_UNKNOWN)
        }
    }

    fun parse(
        content: String,
        isStreaming: Boolean,
        protocol: TagProtocol = TagProtocol.legacy,
    ): List<AiMessageSegment> {
        // 选项卡标签不进正文分段。藏掉之后如果字符串没变，hide 会交回原对象，缓存字节不受影响。
        return parseBody(
            com.ai.assistance.operit.api.chat.serein.SereinOptionMarkup.hide(content),
            isStreaming,
            protocol,
        )
    }

    private fun parseBody(
        content: String,
        isStreaming: Boolean,
        protocol: TagProtocol,
    ): List<AiMessageSegment> {
        if (content.isBlank()) return emptyList()

        // 标签的成败结果在整条回复里按顺序编号，不分段。切段后按“下一个还没
        // 用过的”依次分配，所以全文根本不需要预先解析一遍。
        //
        // 不用偏移去对齐：splitBody 会 trim 每段，子串在原文里的起点不好算，
        // 而算错一位就会把所有序号都取成 -1，表现成“什么都不显示”。
        // 顺序是稳的——全文解析和逐段解析都是文档顺序，所以只用一个游标分配就够了。
        var nextTagIndex = 0
        var nextTaskIndex = 0

        val blocks = collectBlocks(content)
        val segments = ArrayList<AiMessageSegment>()
        var cursor = 0
        var pendingSteps = ArrayList<ProcessStep>()
        var processIndex = 0
        var bodyIndex = 0
        var stickerIndex = 0
        var voiceIndex = 0

        fun flushProcess() {
            if (pendingSteps.isEmpty()) return
            segments.add(
                AiMessageSegment.Process(
                    steps = mergeToolResults(pendingSteps),
                    key = "process-$processIndex",
                )
            )
            processIndex++
            pendingSteps = ArrayList()
        }

        fun appendBodyText(token: String) {
            // 记忆标签只能出现在正文里，所以在这里剥最合适：段已经切好，
            // 复制也是从这里取文本，剥完的地方不会再把 XML 带进剪贴板。
            val tags =
                SereinTagParser.extract(
                    token,
                    editTagsEnabled = protocol.tracksEditTags,
                    recognizesTodoDiary = protocol.recognizesTodoDiary,
                    recognizesStoryTags = protocol.recognizesStoryTags,
                    recognizesDesireTags = protocol.recognizesDesireTags,
                    recognizesPoolTags = protocol.recognizesPoolTags,
                )
            // 每段只能看到自己的标签，全局序号靠游标按顺序分配。
            // 只有网关认的种类才占序号：网关不认识的不在 `memory-tags` 里回报，
            // 给它们排号会把网关回的成败错位到别的卡片上。
            // 没闭合的也算一个位置（网关同样算），但它只占号、不画卡片。
            val numbered =
                if (tags.isEmpty()) {
                    tags
                } else {
                    // 两套编号一起走：tag_index（记忆/注释，协议 2 下加待办/日记）
                    // 和 task_index（只数任务）。交给解析器的纯函数算，好让协议 2
                    // 能在不翻正式开关的情况下验证。
                    val numberedInSegment =
                        SereinTagParser.numberTags(
                            tags = tags,
                            startTagIndex = nextTagIndex,
                            startTaskIndex = nextTaskIndex,
                            trackTodoDiary = protocol.tracksTodoDiary,
                            trackEditTags = protocol.tracksEditTags,
                            trackStoryTags = protocol.tracksStoryTags,
                            trackDesireTags = protocol.tracksDesireTags,
                            trackPoolTags = protocol.tracksPoolTags,
                        )
                    nextTagIndex += numberedInSegment.count { it.globalIndex >= 0 }
                    nextTaskIndex += numberedInSegment.count { it.taskIndex >= 0 }
                    numberedInSegment
                }
            val visible = if (numbered.isEmpty()) token else SereinTagParser.stripTags(token, numbered)
            // 一整个气泡就是一串标签时，剥完什么都不剩。正文空了但卡片还得显示，
            // 所以这条段仍然保留（text 为空），后面的过滤条件会放过它。
            segments.add(
                AiMessageSegment.Body(
                    text = visible,
                    key = "body-${bodyIndex++}",
                    // 没闭合的只占序号，卡片列表里不出现。
                    tags = numbered.filter { it.isClosed },
                )
            )
        }

        fun appendBody(text: String) {
            splitBody(text).forEach { token ->
                splitBodyBySticker(token, dropPartial = isStreaming).forEach { part ->
                    when (part) {
                        is BodyPart.Sticker ->
                            segments.add(
                                AiMessageSegment.Sticker(
                                    stickerId = part.id,
                                    key = "sticker-${stickerIndex++}",
                                )
                            )

                        is BodyPart.Voice ->
                            segments.add(
                                AiMessageSegment.Voice(
                                    text = part.text,
                                    key = "voice-${voiceIndex++}",
                                )
                            )
                        is BodyPart.Text -> appendBodyText(part.text)
                    }
                }
            }
        }

        for (block in blocks) {
            if (block.start > cursor) {
                val between = content.substring(cursor, block.start)
                if (hasVisibleText(between)) {
                    flushProcess()
                }
                appendBody(between)
            }
            when (block.kind) {
                BlockKind.THINKING -> pendingSteps.add(buildThinkingStep(block))
                BlockKind.TOOL -> pendingSteps.add(buildToolStep(block))
                BlockKind.TOOL_RESULT -> pendingSteps.add(buildToolResultStep(block))
            }
            cursor = maxOf(cursor, block.endExclusive)
        }

        var tail = content.substring(cursor.coerceAtMost(content.length))
        if (isStreaming) {
            val openStep = buildOpenTailStep(tail)
            if (openStep != null) {
                val openIndex = tail.lastIndexOf(openStep.second)
                if (openIndex >= 0) {
                    val before = tail.substring(0, openIndex)
                    if (before.isNotBlank()) {
                        flushProcess()
                    }
                    appendBody(before)
                    pendingSteps.add(openStep.first)
                    tail = ""
                }
            }
        }
        if (tail.isNotBlank()) {
            if (hasVisibleText(tail)) {
                flushProcess()
                appendBody(tail)
            }
        }
        flushProcess()

        return segments.filterNot { it is AiMessageSegment.Body && it.text.isBlank() && it.tags.isEmpty() }
    }

    /**
     * 这条回复里能被引用的正文：所有正文气泡的文字，不含思考、工具、搜索、表情行和
     * 记忆/注解这类标签，段与段之间用一个空行隔开。
     *
     * 只在「没能指定某个气泡」时用（例如整块布局、长按在名字行或折叠行上）。
     * 指定了某个气泡的场景直接取那一段的显示文本，不经这里。
     */
    fun quotedText(
        content: String,
        protocol: TagProtocol = TagProtocol.legacy,
    ): String =
        parse(content, isStreaming = false, protocol = protocol)
            .mapNotNull { segment ->
                when (segment) {
                    is AiMessageSegment.Body -> visibleBubbleText(segment.text)
                    is AiMessageSegment.Voice -> segment.text
                    else -> null
                }
            }
            .filter { it.isNotBlank() }
            .joinToString("\n\n")

    /**
     * 气泡里真正看得见的字。图片 link、搜索块、供应商 meta 在界面上都不画文字。
     *
     * 公开出来给通知复用，保证通知正文和气泡正文是同一份清洗规则，
     * 不在通知侧再抄一套会逐渐漂移的过滤。
     */
    fun bubblePlainText(text: String): String = visibleBubbleText(text)

    private fun visibleBubbleText(text: String): String =
        MediaLinkDisplay.hideImageLinkTags(text)
            .replace(ChatMarkupRegex.metaTag, "")
            .replace(ChatMarkupRegex.searchTag, "")
            .replace(ChatMarkupRegex.searchSelfClosingTag, "")
            .trim()

    /** 供应商元数据（meta）在界面上本来就隐藏，不应因此产生空气泡。 */
    private fun hasVisibleText(text: String): Boolean =
        text.replace(ChatMarkupRegex.metaTag, "").isNotBlank()

    private fun collectBlocks(content: String): List<RawBlock> {
        val collected = ArrayList<RawBlock>()
        blockRegexes.forEach { (kind, regex) ->
            regex.findAll(content).forEach { match ->
                collected.add(
                    RawBlock(
                        kind = kind,
                        start = match.range.first,
                        endExclusive = match.range.last + 1,
                        raw = match.value,
                    )
                )
            }
        }
        collected.sortWith(compareBy({ it.start }, { it.endExclusive }))
        val result = ArrayList<RawBlock>(collected.size)
        var lastEnd = -1
        collected.forEach { block ->
            if (block.start >= lastEnd) {
                result.add(block)
                lastEnd = block.endExclusive
            }
        }
        return result
    }

    /**
     * 把 tool 请求与它的 tool_result 合并成一步。
     *
     * 并行调用时结果不会紧跟在请求后面，而是等所有请求都发完才成批返回，
     * 所以这里做跨位置的配对：同一个请求只认领一个结果，先到先得。
     *
     * 优先按调用 id 配对：同一个工具并行调用两次时名字完全相同，只有 id 能区分
     * 哪份结果属于哪次调用。标签上没有 id 时退回按名字配对，同名多步按出现顺序
     * 一一对应。
     */
    private fun mergeToolResults(steps: List<ProcessStep>): List<ProcessStep> {
        val consumed = BooleanArray(steps.size)
        val merged = ArrayList<ProcessStep>(steps.size)
        for (index in steps.indices) {
            if (consumed[index]) continue
            val step = steps[index]
            if (step is ProcessStep.Tool && !step.isResultOnly && step.resultBody == null) {
                val resultIndex = findResultIndex(steps, consumed, index, step)
                if (resultIndex != null) {
                    val result = steps[resultIndex] as ProcessStep.Tool
                    consumed[resultIndex] = true
                    merged.add(
                        step.copy(
                            resultBody = result.resultBody,
                            resultStatus = result.resultStatus,
                            isClosed = step.isClosed && result.isClosed,
                        )
                    )
                    continue
                }
            }
            merged.add(step)
        }
        return merged
    }

    /** 先按 id 找同名结果，找不到再按工具名找；都没有就返回 null 让这一步单独显示。 */
    private fun findResultIndex(
        steps: List<ProcessStep>,
        consumed: BooleanArray,
        requestIndex: Int,
        request: ProcessStep.Tool,
    ): Int? {
        val candidates = ArrayList<Int>()
        for (index in requestIndex + 1 until steps.size) {
            if (consumed[index]) continue
            val candidate = steps[index] as? ProcessStep.Tool ?: continue
            if (candidate.isResultOnly) candidates.add(index)
        }
        if (candidates.isEmpty()) return null

        val requestId = request.callId?.takeIf { it.isNotBlank() }
        if (requestId != null) {
            candidates.firstOrNull { index ->
                (steps[index] as ProcessStep.Tool).callId?.takeIf { it.isNotBlank() } == requestId
            }?.let {
                return it
            }
        }
        return candidates.firstOrNull { index ->
            (steps[index] as ProcessStep.Tool).let { pairingNameOf(it) } == pairingNameOf(request)
        }
    }

    /**
     * 参与名字配对的名字。
     *
     * `package_proxy` 这类转发器的外层名和真实工具名不一致：调用是
     * `<tool name="package_proxy"><param name="tool_name">serien:fridge_list</param></tool>`，
     * 结果是 `<tool_result name="serien:fridge_list">`。直接用参数里的 tool_name
     * 作为配对名（也就是展示名），两边才能对上。内置工具的展示名就是原名，
     * 行为不变；同名多次并发调用依旧先到先得。
     */
    private fun pairingNameOf(step: ProcessStep.Tool): String =
        step.displayName.ifBlank { step.rawName }

    private fun buildThinkingStep(block: RawBlock): ProcessStep {
        val text =
            block.raw
                .replace(Regex("^<think(?:ing)?\\b[^>]*>", RegexOption.IGNORE_CASE), "")
                .replace(Regex("</think(?:ing)?\\s*>$", RegexOption.IGNORE_CASE), "")
                .trim()
        return ProcessStep.Thinking(
            text = text,
            isClosed = true,
            key = "think-${block.start}",
        )
    }

    private fun buildToolStep(block: RawBlock): ProcessStep {
        val openingTag = block.raw.substringBefore('>')
        val rawName = ChatMarkupRegex.nameAttr.find(openingTag)?.groupValues?.getOrNull(1) ?: "tool"
        val params = parseToolParams(block.raw)
        return ProcessStep.Tool(
            rawName = rawName,
            displayName = resolveToolDisplayName(rawName, params),
            params = params,
            rawParams = extractToolParamsText(block.raw),
            resultBody = null,
            resultStatus = null,
            isResultOnly = false,
            isClosed = true,
            key = "tool-${block.start}",
            callId = callIdAttrRegex.find(openingTag)?.groupValues?.getOrNull(1),
        )
    }

    private fun buildToolResultStep(block: RawBlock): ProcessStep {
        val openingTag = block.raw.substringBefore('>')
        val rawName = ChatMarkupRegex.nameAttr.find(openingTag)?.groupValues?.getOrNull(1) ?: "tool_result"
        val status = ChatMarkupRegex.statusAttr.find(openingTag)?.groupValues?.getOrNull(1)
        val callId = callIdAttrRegex.find(openingTag)?.groupValues?.getOrNull(1)
        val body =
            ChatMarkupRegex.contentTag.find(block.raw)?.groupValues?.getOrNull(1)
                ?: block.raw
                    .replace(Regex("^<tool_result(?:_[A-Za-z0-9_]+)?\\b[^>]*>", RegexOption.IGNORE_CASE), "")
                    .replace(Regex("</tool_result(?:_[A-Za-z0-9_]+)?\\s*>$", RegexOption.IGNORE_CASE), "")
        return ProcessStep.Tool(
            rawName = rawName,
            displayName = rawName,
            params = emptyList(),
            rawParams = "",
            resultBody = MediaLinkDisplay.hideImageLinkTags(body.trim()),
            resultStatus = status,
            isResultOnly = true,
            isClosed = true,
            key = "tool-result-${block.start}",
            callId = callId,
        )
    }

    /**
     * 流式尾部尚未闭合的标签，解析成“进行中”的步骤。
     * 返回步骤本身与它的起始标记，便于把前面的正文切出来。
     */
    private fun buildOpenTailStep(tail: String): Pair<ProcessStep, String>? {
        val matches = openBlockRegex.findAll(tail).toList()
        val last = matches.lastOrNull() ?: return null
        val startIndex = last.range.first
        val fragment = tail.substring(startIndex)
        val tagName = last.groupValues[1].lowercase()
        val step: ProcessStep =
            when {
                tagName == "think" || tagName == "thinking" ->
                    ProcessStep.Thinking(
                        text = stripOpenTags(fragment, "think(?:ing)?"),
                        isClosed = false,
                        key = "open-think-$startIndex",
                    )
                tagName.startsWith("tool_result") -> {
                    val openingTag = fragment.substringBefore('>')
                    val rawName =
                        ChatMarkupRegex.nameAttr.find(openingTag)?.groupValues?.getOrNull(1)
                            ?: "tool_result"
                    ProcessStep.Tool(
                        rawName = rawName,
                        displayName = rawName,
                        params = emptyList(),
                        rawParams = "",
                        resultBody = MediaLinkDisplay.hideImageLinkTags(stripOpenTags(fragment, "tool_result(?:_[A-Za-z0-9_]+)?")),
                        resultStatus = ChatMarkupRegex.statusAttr.find(openingTag)?.groupValues?.getOrNull(1),
                        isResultOnly = true,
                        isClosed = false,
                        key = "open-result-$startIndex",
                        callId = callIdAttrRegex.find(openingTag)?.groupValues?.getOrNull(1),
                    )
                }
                else -> {
                    val openingTag = fragment.substringBefore('>')
                    val rawName = ChatMarkupRegex.nameAttr.find(openingTag)?.groupValues?.getOrNull(1) ?: "tool"
                    val params = parseToolParams(fragment)
                    ProcessStep.Tool(
                        rawName = rawName,
                        displayName = resolveToolDisplayName(rawName, params),
                        params = params,
                        rawParams = extractToolParamsText(fragment),
                        resultBody = null,
                        resultStatus = null,
                        isResultOnly = false,
                        isClosed = false,
                        key = "open-tool-$startIndex",
                        callId = callIdAttrRegex.find(openingTag)?.groupValues?.getOrNull(1),
                    )
                }
            }
        return step to fragment
    }

    private fun stripOpenTags(fragment: String, tagPattern: String): String {
        return fragment
            .replace(Regex("^<$tagPattern\\b[^>]*>", RegexOption.IGNORE_CASE), "")
            .replace(Regex("</$tagPattern(?:_[A-Za-z0-9_]+)?\\s*>$", RegexOption.IGNORE_CASE), "")
            .trim()
    }

    internal fun parseToolParams(toolXml: String): List<ToolParam> {
        return ChatMarkupRegex.toolParamPattern.findAll(toolXml).map { match ->
            ToolParam(
                name = match.groupValues[1],
                value = match.groupValues[2].trim(),
            )
        }.toList()
    }

    private fun extractToolParamsText(toolXml: String): String {
        val body =
            toolXml
                .replace(Regex("^<tool(?:_[A-Za-z0-9_]+)?\\b[^>]*>", RegexOption.IGNORE_CASE), "")
                .replace(Regex("</tool(?:_[A-Za-z0-9_]+)?\\s*>$", RegexOption.IGNORE_CASE), "")
        return body.trim()
    }

    /**
     * package_proxy / proxy 只是转发器，真实工具名在参数 tool_name 里，
     * 例如 serien:write_scene。展示时用真实名字。
     */
    internal fun resolveToolDisplayName(rawName: String, params: List<ToolParam>): String {
        if (rawName != "package_proxy" && rawName != "proxy") return rawName
        val target =
            params.firstOrNull { it.name == "tool_name" }
                ?.value
                ?.replace("&quot;", "\"")
                ?.replace("&amp;", "&")
                ?.trim()
                .orEmpty()
        return target.ifBlank { rawName }
    }

    /**
     * 关掉气泡分割时仍要把分条标记本身藏起来，
     * 否则原版布局正文里会直接看到一行 &lt;|br|&gt;。
     */
    fun stripBubbleBreakMarkers(text: String): String {
        if (!text.contains(BODY_BREAK_MARKER)) return text
        val kept = ArrayList<String>()
        var inFence = false
        text.lines().forEach { line ->
            if (fenceLineRegex.matches(line)) {
                inFence = !inFence
                kept.add(line)
                return@forEach
            }
            if (!inFence && line.trim() == BODY_BREAK_MARKER) return@forEach
            kept.add(line)
        }
        return kept.joinToString("\n")
    }

    /**
     * 复制用的正文：单独一行的 &lt;|br|&gt; 换成一个空行。
     *
     * 代码块（``` / ~~~ 围起来的部分）和行内代码里的标记原样保留，
     * 否则用户复制走的代码会被改坏。跟 [splitBody] 共用同一套围栏判断。
     */
    /** 非分段渲染（关掉分条气泡）时，把 <xw-voice> 标签换成里面的朗读文字。 */
    fun stripVoiceTags(text: String): String {
        if (!text.contains(VOICE_OPEN, ignoreCase = true)) return text
        return VOICE_TAG_REGEX.replace(text) { match ->
            match.groupValues.getOrNull(1).orEmpty().trim()
        }
    }

    fun blankLineBubbleBreaks(text: String): String {
        if (!text.contains(BODY_BREAK_MARKER)) return text
        val lines = ArrayList<String>()
        var inFence = false
        text.lines().forEach { line ->
            if (fenceLineRegex.matches(line)) {
                inFence = !inFence
                lines.add(line)
                return@forEach
            }
            if (!inFence && isBreakMarkerLine(line)) {
                lines.add("")
            } else {
                lines.add(line)
            }
        }
        return lines.joinToString("\n")
    }

    /** 整行只有标记（允许前后空白）才算分条标记，行内代码包着的标记不算。 */
    private fun isBreakMarkerLine(line: String): Boolean = line.trim() == BODY_BREAK_MARKER

    /**
     * 把一整段正文再按「独占一行的表情」切开。
     *
     * 单独一层而不是塞进 [splitBody]：分条那套（首尾贴着标记、去掉半截标记、
     * 过滤空段）已经被真机验证过，不重写它只在这里补一层，风险最小。
     *
     * 围栏状态必须自己再跟一遍——代码块里长得像表情的行不算表情，
     * 否则一段贴了表情语法的示例代码会变成一张图。
     */
    private fun splitBodyBySticker(text: String, dropPartial: Boolean): List<BodyPart> {
        if (text.isBlank()) return emptyList()
        if (text.contains(VOICE_OPEN)) return splitBodyByVoice(text)
        if (!text.contains(STICKER_OPEN)) return listOf(BodyPart.Text(text))

        val parts = ArrayList<BodyPart>()
        val current = StringBuilder()
        var inFence = false

        fun flushText() {
            if (current.isEmpty()) return
            val chunk = current.toString().trim('\n', '\r')
            current.clear()
            if (chunk.isNotBlank()) parts.add(BodyPart.Text(chunk))
        }

        text.lines().forEach { line ->
            if (fenceLineRegex.matches(line)) {
                inFence = !inFence
                current.append(line).append('\n')
                return@forEach
            }
            val id = if (inFence) null else AiStickerMarkup.parseLine(line)
            if (id != null) {
                flushText()
                parts.add(BodyPart.Sticker(id))
            } else {
                current.append(line).append('\n')
            }
        }
        flushText()

        // 结尾可能是半截表情（模型还没写完 `]`）。流式中途先别把它当文字画出来，
        // 写完了就变成图——否则每张表情都会先闪一下几个字。
        // 回复已经结束就不动了：写一半的 `[表情:螃蟹` 说明模型本来就没发成，
        // 这时候必须把看得见的东西原样还给用户，不能默默吞掉。
        if (dropPartial) {
            val last = parts.lastOrNull()
            if (last is BodyPart.Text) {
                val trimmed = dropTrailingPartialSticker(last.text)
                if (trimmed.isBlank()) {
                    parts.removeAt(parts.lastIndex)
                } else if (trimmed != last.text) {
                    parts[parts.lastIndex] = BodyPart.Text(trimmed)
                }
            }
        }
        return parts
    }

    /** 把一段正文按 <xw-voice>…</xw-voice> 切成 文字 / 语音 两种片。 */
    private fun splitBodyByVoice(text: String): List<BodyPart> {
        val parts = ArrayList<BodyPart>()
        var cursor = 0
        VOICE_TAG_REGEX.findAll(text).forEach { match ->
            if (match.range.first > cursor) {
                val chunk = text.substring(cursor, match.range.first).trim()
                if (chunk.isNotBlank()) parts.add(BodyPart.Text(chunk))
            }
            val spoken = match.groupValues.getOrNull(1).orEmpty().trim()
            if (spoken.isNotBlank()) parts.add(BodyPart.Voice(spoken))
            cursor = match.range.last + 1
        }
        if (cursor < text.length) {
            var tail = text.substring(cursor).trim()
            // 流式中末尾只有开标签、还没闭合：不要把半截标签闪成千文字
            val openIdx = tail.indexOf(VOICE_OPEN, ignoreCase = true)
            if (openIdx >= 0) tail = tail.substring(0, openIdx).trim()
            if (tail.isNotBlank()) parts.add(BodyPart.Text(tail))
        }
        return parts
    }

    /**
     * 去掉正文结尾那一行半截表情。
     *
     * 两种半截都算：还没写到冒号（`[表`、`[表情`），和已经写了 ID 但还没打上收尾方括号
     * （`[表情:螃蟹`）。写完的不动（`[表情:螃蟹]` 根本不会走到这里——它已经被切成
     * 表情段了）。
     *
     * 单独一个 `[` 不当半截：正文里打一个方括号很正常，为了一个流式闪烁去吃掉它不值得。
     */
    private fun dropTrailingPartialSticker(text: String): String {
        val lastLineStart = text.lastIndexOf('\n') + 1
        val tail = text.substring(lastLineStart).trim()
        if (tail.length < 2) return text
        if (tail.endsWith("]")) return text
        val headingTowardsSticker =
            STICKER_PREFIX.startsWith(tail) || tail.startsWith(STICKER_PREFIX)
        if (!headingTowardsSticker) return text
        return text.substring(0, lastLineStart).trimEnd()
    }

    /** 正文按单独一行的 &lt;|br|&gt; 切分；代码块内部的标记不切。 */
    internal fun splitBody(text: String): List<String> {
        if (text.isBlank()) return emptyList()
        if (!text.contains(BODY_BREAK_MARKER)) return listOf(text.trim())

        val parts = ArrayList<String>()
        val current = StringBuilder()
        var inFence = false
        text.lines().forEach { line ->
            if (fenceLineRegex.matches(line)) {
                inFence = !inFence
                current.append(line).append('\n')
                return@forEach
            }
            if (!inFence && isBreakMarkerLine(line)) {
                parts.add(current.toString())
                current.clear()
                return@forEach
            }
            current.append(line).append('\n')
        }
        parts.add(current.toString())

        val bodies =
            parts
                .map { part -> part.trim { ch -> ch == '\n' || ch == '\r' } }
                .filter { it.isNotBlank() }
                .toMutableList()
        if (bodies.isEmpty()) return bodies

        // 文本首尾直接贴着标记时（例如“<|br|>第一段”或“最后一段<|br|>”），
        // 标记不在单独一行也把它去掉，避免它以字面量显示在气泡里。
        // 只有真的以标记开头/结尾才动，不碰正常缩进。
        val first = bodies[0].trimStart()
        if (first.startsWith(BODY_BREAK_MARKER)) {
            bodies[0] = first.removePrefix(BODY_BREAK_MARKER).trimStart()
        }
        val lastIndex = bodies.lastIndex
        val last = bodies[lastIndex].trimEnd()
        if (last.endsWith(BODY_BREAK_MARKER)) {
            bodies[lastIndex] = last.removeSuffix(BODY_BREAK_MARKER).trimEnd()
        }

        return bodies
            // 去掉首尾标记后可能变空，别切出空气泡；连续多个标记原本就会落在
            // 同一个空段里，在这里一并被过滤。
            .filter { it.isNotBlank() }
            .map { body -> dropTrailingPartialMarker(body) }
            .filter { it.isNotBlank() }
    }

    /**
     * 流式输出未完成时，结尾可能是半截标记（如“<|br”），
     * 等到标记写完就会被当成分隔符，不必在气泡里先显示一次。
     */
    private fun dropTrailingPartialMarker(text: String): String {
        val lastLineStart = text.lastIndexOf('\n') + 1
        if (lastLineStart >= text.length) return text
        val tail = text.substring(lastLineStart).trim()
        if (tail.isEmpty() || tail.length >= BODY_BREAK_MARKER.length) return text
        if (!BODY_BREAK_MARKER.startsWith(tail)) return text
        return text.substring(0, lastLineStart).trimEnd()
    }
}
