package com.ai.assistance.operit.core.chat.receipt

import android.content.Context
import com.ai.assistance.operit.data.db.AppDatabase
import com.ai.assistance.operit.data.model.MessageReceiptEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * 送达 / 已读状态的读写门面。
 *
 * 状态是**本机推定**，不是对端回执：本地客户端对着模型 API，没有任何一端会回来说「收到」
 * 或「看过」。这里只记本机自己观测到的时刻——请求被接受 / 首包到达算送达，我方消息的已读
 * 是它对应的回复完成，AI 消息的已读是这条在本机真正露过面。界面文案不许超出这个口径。
 *
 * 热路径（首包、每条消息可见）都先走一条只改单列的 UPDATE：既省一次读，也天然幂等——
 * 只有「还没标过」才会命中。UPDATE 命中 0 行时才回查一次，判断是「早就标过了」还是
 * 「这一行根本还没建」，后者才补建行。整条 REPLACE 直接写会把另一列（比如先写到的已读）
 * 抹回 0，所以只有确认要建行或要合并时才用 upsert。
 */
object MessageReceiptStore {

    const val SENDER_USER = "user"
    const val SENDER_AI = "ai"

    /** 未送达 / 未读的哨兵值：用 0，不用 NULL，省掉一整套可空处理。 */
    const val NOT_MARKED = 0L

    private fun dao(context: Context) =
        AppDatabase.getDatabase(context.applicationContext).messageReceiptDao()

    /** 聊天页订阅：timestamp → 状态。整个聊天一次订阅，不在长列表里逐条开流。 */
    fun observeChat(context: Context, chatId: String): Flow<Map<Long, MessageReceiptEntity>> =
        dao(context).observeChat(chatId).map { list -> list.associateBy { it.messageTimestamp } }

    /** 消息刚落库时建行：此时只算「本机有了这条」，既没送达也没读。 */
    suspend fun registerMessage(
        context: Context,
        chatId: String,
        messageTimestamp: Long,
        sender: String,
    ) {
        val dao = dao(context)
        if (dao.find(chatId, messageTimestamp) == null) {
            dao.upsert(MessageReceiptEntity(chatId, messageTimestamp, sender))
        }
    }

    suspend fun markDelivered(
        context: Context,
        chatId: String,
        messageTimestamp: Long,
        sender: String,
        at: Long = System.currentTimeMillis(),
    ) {
        val dao = dao(context)
        if (dao.markDeliveredOnce(chatId, messageTimestamp, at) > 0) return
        // 命中 0 行只有两种可能：已经标过（什么都不做），或者这行还没建（补建）。
        if (dao.find(chatId, messageTimestamp) != null) return
        dao.upsert(
            MessageReceiptEntity(
                chatId = chatId,
                messageTimestamp = messageTimestamp,
                sender = sender,
                deliveredAt = at,
                readAt = NOT_MARKED,
            ),
        )
    }

    suspend fun markRead(
        context: Context,
        chatId: String,
        messageTimestamp: Long,
        sender: String,
        at: Long = System.currentTimeMillis(),
    ) {
        val dao = dao(context)
        if (dao.markReadOnce(chatId, messageTimestamp, at) > 0) return
        val existing = dao.find(chatId, messageTimestamp)
            ?: run {
                // 没行也要把已读记下来：能判定已读说明它早就送达了，两列一起给。
                dao.upsert(
                    MessageReceiptEntity(
                        chatId = chatId,
                        messageTimestamp = messageTimestamp,
                        sender = sender,
                        deliveredAt = at,
                        readAt = at,
                    ),
                )
                return
            }
        if (existing.readAt != NOT_MARKED) return
        dao.upsert(
            existing.copy(
                readAt = at,
                deliveredAt =
                    if (existing.deliveredAt == NOT_MARKED) at else existing.deliveredAt,
            ),
        )
    }

    /** 聊天被删时一起清掉，别给已经不存在的 timestamp 留状态。 */
    suspend fun clearChat(context: Context, chatId: String) {
        dao(context).clearChat(chatId)
    }

    /** 状态文字：还没送达 / 已送达 / 已读。调用方只负责画，判定都收在这里。 */
    fun labelKeyFor(receipt: MessageReceiptEntity?): String =
        when {
            receipt == null -> STATE_PENDING
            receipt.readAt != NOT_MARKED -> STATE_READ
            receipt.deliveredAt != NOT_MARKED -> STATE_DELIVERED
            else -> STATE_PENDING
        }

    const val STATE_PENDING = "pending"
    const val STATE_DELIVERED = "delivered"
    const val STATE_READ = "read"
}
