package com.ai.assistance.operit.core.chat.receipt

import com.ai.assistance.operit.data.model.ChatMessage
import com.ai.assistance.operit.data.model.MessageReceiptEntity

/**
 * 一条消息在本机的状态档位。
 *
 * 只有这几档，没有「对方已收到服务器确认」那种一档：本地客户端对着模型 API，不存在能回执
 * 的对端。TYPING 只在 AI 正在出字这一段时间里成立；PENDING 是「本机有了这条、请求还没发出」。
 */
enum class LovmeReceiptState {
    NONE,
    PENDING,
    DELIVERED,
    READ,
    TYPING,
}

/** 状态文字能放的六个位置，键值同时是偏好里存的字符串。 */
enum class LovmeReceiptPosition(val key: String) {
    /** 跟着自定义文字走：设了自定义文字就挂它后面同一行，没设就退回气泡下方。 */
    FOLLOW_CUSTOM_TEXT("follow_custom_text"),

    AVATAR_ABOVE("avatar_above"),
    AVATAR_BELOW("avatar_below"),
    BUBBLE_BELOW("bubble_below"),
    BUBBLE_SIDE("bubble_side"),

    /** 上一条气泡下方、本条头像上方：属于列表层，不属于任何一条气泡内部。 */
    SCREEN_MIDDLE("screen_middle");

    companion object {
        /** 认不出来的键一律退回气泡下方：偏好里出现陌生值通常是版本来回倒腾，不该因此白屏。 */
        fun fromKey(key: String?): LovmeReceiptPosition =
            values().firstOrNull { it.key == key } ?: BUBBLE_BELOW
    }
}

/** 谁来画这一档：气泡内部、头像列，还是列表层。分段规则按归属分，不按六个档位枚举分。 */
enum class LovmeReceiptOwner {
    BUBBLE,
    AVATAR_COLUMN,
    CHAT_LIST,
}

object LovmeMessageReceiptLogic {

    const val MODE_SYNC = "sync"
    const val MODE_USER = "user"
    const val MODE_AI = "ai"

    /** 位置微调范围：±120dp，右 / 下为正。超出这个范围已经能飘出屏幕，没有调的意义。 */
    const val MAX_OFFSET_DP = 120f

    /** 判定已读前要在屏上稳定待够的时间，跟手滑动时不该一路标记过去。 */
    const val READ_SETTLE_MS = 500L

    fun clampOffset(value: Float): Float = value.coerceIn(-MAX_OFFSET_DP, MAX_OFFSET_DP)

    fun ownerOf(position: LovmeReceiptPosition): LovmeReceiptOwner =
        when (position) {
            LovmeReceiptPosition.AVATAR_ABOVE, LovmeReceiptPosition.AVATAR_BELOW ->
                LovmeReceiptOwner.AVATAR_COLUMN

            LovmeReceiptPosition.SCREEN_MIDDLE -> LovmeReceiptOwner.CHAT_LIST

            else -> LovmeReceiptOwner.BUBBLE
        }

    /**
     * 我方消息的状态：从它后面那条 AI 回复推，不再另存一份状态。
     *
     * AI 回复那条消息上本来就带着 `sentAt`（请求真正发出）和 `completedAt`（本轮完成），
     * 「发出去了没有」「它答完了没有」是同一个事实的两种说法。再往旁挂表写一遍就是两处真相，
     * 两边一打架就会出现「气泡上永远挂着未送达」。顺带的好处是所有历史消息立刻就有状态，
     * 不需要回填。
     *
     * 连续发两条、AI 只回一次时，两条都会被判成已读：这本来就没有更准的口径可用。
     */
    fun userStateAt(messages: List<ChatMessage>, index: Int): LovmeReceiptState {
        var i = index + 1
        while (i < messages.size) {
            val next = messages[i]
            if (next.sender == MessageReceiptStore.SENDER_AI) {
                return when {
                    next.completedAt > 0L && next.content.isNotBlank() -> LovmeReceiptState.READ
                    next.sentAt > 0L -> LovmeReceiptState.DELIVERED
                    else -> LovmeReceiptState.PENDING
                }
            }
            i++
        }
        return LovmeReceiptState.PENDING
    }

    /**
     * AI 消息的状态。
     *
     * 出字过程中是「输入中」，一旦本轮完成就交给本机可见性：没标过已读算已送达，标过算已读。
     * `isStreaming` 由界面给（界面才知道这一条还在不在长），存储里没有这个事实。
     */
    fun aiStateOf(
        message: ChatMessage,
        receipt: MessageReceiptEntity?,
        isStreaming: Boolean,
    ): LovmeReceiptState =
        when {
            isStreaming && message.completedAt == 0L -> LovmeReceiptState.TYPING
            receipt?.readAt != null && receipt.readAt > 0L -> LovmeReceiptState.READ
            else -> LovmeReceiptState.DELIVERED
        }

    /**
     * 多段气泡里这一该不该画。
     *
     * 一次 AI 回复会被拆成思考、工具、若干正文气泡，状态讲的是「这条回复」，画六遍就成了刷屏。
     * 归属决定规则：气泡内的看开关（默认只在末段），头像列和屏幕中间始终在首段原位画一次。
     */
    fun shouldDrawForSegment(
        position: LovmeReceiptPosition,
        segmentIndex: Int,
        segmentCount: Int,
        lastSegmentOnly: Boolean,
    ): Boolean {
        if (segmentCount <= 1) return true
        return when (ownerOf(position)) {
            LovmeReceiptOwner.BUBBLE -> !lastSegmentOnly || segmentIndex == segmentCount - 1
            else -> segmentIndex == 0
        }
    }

    /**
     * 列表层「屏幕中间」那一档只在本组首段前画一次。
     *
     * 判据沿用头像行的那一个：上一条不是同一个发送者，就是这一组的第一段。两处用两套判据的话，
     * 头像和状态会错开半组。
     */
    fun isGroupHead(messages: List<ChatMessage>, index: Int): Boolean {
        if (index <= 0) return true
        return messages[index - 1].sender != messages[index].sender
    }

    /** 状态文字。口径只到「本机判定」，文案不许写「对方已收到」这种没有依据的话。 */
    fun labelOf(state: LovmeReceiptState): String =
        when (state) {
            LovmeReceiptState.TYPING -> "输入中"
            LovmeReceiptState.DELIVERED -> "已送达"
            LovmeReceiptState.READ -> "已读"
            LovmeReceiptState.PENDING -> "未送达"
            LovmeReceiptState.NONE -> ""
        }

    /** 微调对象三档：双方同步／只调我方／只调AI方。 */
    fun modeOf(key: String?): String =
        when (key) {
            MODE_USER -> MODE_USER
            MODE_AI -> MODE_AI
            else -> MODE_SYNC
        }
}
