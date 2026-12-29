package com.ai.assistance.operit.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ai.assistance.operit.data.model.MessageReceiptEntity
import kotlinx.coroutines.flow.Flow

/**
 * 送达 / 已读状态的存取。
 *
 * 订阅按整个聊天给，不按单条消息给：聊天列表是长列表，逐条订阅会开出一堆 flow，滚动时
 * 每个可见项都来一份自己的流；一次拿全再在内存里按 timestamp 查，跟 VoiceTranscriptStore
 * 按路径批量取是同一个思路。
 */
@Dao
interface MessageReceiptDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: MessageReceiptEntity)

    @Query("SELECT * FROM message_receipts WHERE chatId = :chatId")
    fun observeChat(chatId: String): Flow<List<MessageReceiptEntity>>

    @Query(
        "SELECT * FROM message_receipts " +
            "WHERE chatId = :chatId AND messageTimestamp = :messageTimestamp",
    )
    suspend fun find(chatId: String, messageTimestamp: Long): MessageReceiptEntity?

    /**
     * 已读只写第一次。
     *
     * 重复标记会把首次阅读时间一路往后推，气泡上那个状态还会在滚动时反复闪；判定条件
     * 放进 WHERE 里，命中 0 行就是「早就标过了」，不用先查一遍再决定要不要写。
     */
    @Query(
        "UPDATE message_receipts SET readAt = :at " +
            "WHERE chatId = :chatId AND messageTimestamp = :messageTimestamp AND readAt = 0",
    )
    suspend fun markReadOnce(chatId: String, messageTimestamp: Long, at: Long): Int

    /** 同上，送达也只写第一次：首包之后还有分片，每个分片都写一遍等于一直在刷新送达时间。 */
    @Query(
        "UPDATE message_receipts SET deliveredAt = :at " +
            "WHERE chatId = :chatId AND messageTimestamp = :messageTimestamp AND deliveredAt = 0",
    )
    suspend fun markDeliveredOnce(
        chatId: String,
        messageTimestamp: Long,
        at: Long,
    ): Int

    /** 删聊天时一起清掉：给已经不存在的 timestamp 留着状态，只是攒脏数据。 */
    @Query("DELETE FROM message_receipts WHERE chatId = :chatId")
    suspend fun clearChat(chatId: String)
}
