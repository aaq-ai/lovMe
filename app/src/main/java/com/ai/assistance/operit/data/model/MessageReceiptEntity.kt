package com.ai.assistance.operit.data.model

import androidx.room.Entity

/**
 * 一条消息在本机的送达 / 已读状态。
 *
 * 键是 (chatId, messageTimestamp)：消息没有稳定 UUID，`persistedMessageId` 只在写库那一次
 * 有意义，重启就读不到；仓库里跨进程找回一条消息靠的一直是 timestamp，这里跟着同一个口径，
 * 不自造第二套主键。
 *
 * 只记本机观测到的时间，不假装是对端回执：本地客户端对着模型 API，没有任何一端会回来说
 * 「收到」或「看过」。`deliveredAt` 记请求被接受 / 首包到达，`readAt` 记本机判定的已读
 * ——我方消息是对应回复完成，AI 消息是这条在本机真正露过面。
 *
 * 单独一张表、不往 messages 上加列：加列要走 ALTER 迁移，还会把导入导出、备份恢复全卷进来；
 * 状态丢了顶多不显示，消息表结构动了是要丢数据的。`VoiceTranscriptEntity` 已经是同样的做法。
 */
@Entity(
    tableName = "message_receipts",
    primaryKeys = ["chatId", "messageTimestamp"],
)
data class MessageReceiptEntity(
    val chatId: String,
    val messageTimestamp: Long,
    /** "user" 或 "ai"，与 ChatMessage.sender 同一套取值。 */
    val sender: String,
    /** 0 表示还没送达；其余是判定送达的时刻。 */
    val deliveredAt: Long = 0L,
    /** 0 表示还没读；其余是判定已读的时刻。 */
    val readAt: Long = 0L,
)
