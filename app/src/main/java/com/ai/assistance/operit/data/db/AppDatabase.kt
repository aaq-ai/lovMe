package com.ai.assistance.operit.data.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.ai.assistance.operit.data.dao.ChatContentDao
import com.ai.assistance.operit.data.dao.ChatDao
import com.ai.assistance.operit.data.dao.MessageDao
import com.ai.assistance.operit.data.dao.SereinTagOutcomeDao
import com.ai.assistance.operit.data.dao.VoiceTranscriptDao
import com.ai.assistance.operit.data.dao.MessageReceiptDao
import com.ai.assistance.operit.data.dao.MessageVariantDao
import com.ai.assistance.operit.data.dao.TokenUsageDao
import com.ai.assistance.operit.data.model.ChatEntity
import com.ai.assistance.operit.data.model.MessageEntity
import com.ai.assistance.operit.data.model.SereinTagOutcomeEntity
import com.ai.assistance.operit.data.model.StagedBatchDeclarationEntity
import com.ai.assistance.operit.data.model.StagedBatchMetaEntity
import com.ai.assistance.operit.data.model.VoiceTranscriptEntity
import com.ai.assistance.operit.data.model.MessageReceiptEntity
import com.ai.assistance.operit.data.model.MessageVariantEntity
import com.ai.assistance.operit.data.model.TokenStatsModelEntity
import com.ai.assistance.operit.data.model.TokenUsageRecordEntity
import com.ai.assistance.operit.util.AppLogger
import java.io.File
import java.util.UUID

private const val APP_DATABASE_VERSION = 29

private data class MessageColumn(val name: String, val defaultValue: String?)

private val LEGACY_MESSAGE_COLUMNS =
    setOf(
        "messageId",
        "chatId",
        "sender",
        "content",
        "timestamp",
        "orderIndex",
        "roleName",
        "selectedVariantIndex",
        "provider",
        "modelName",
        "inputTokens",
        "outputTokens",
        "cachedInputTokens",
        "sentAt",
        "outputDurationMs",
        "waitDurationMs",
        "completedAt",
        "displayMode",
        "isFavorite"
    )

private val REQUIRED_MESSAGE_DEFAULTS =
    mapOf(
        "selectedVariantIndex" to "0",
        "inputTokens" to "0",
        "outputTokens" to "0",
        "cachedInputTokens" to "0",
        "sentAt" to "0",
        "outputDurationMs" to "0",
        "waitDurationMs" to "0",
        "completedAt" to "0",
        "displayMode" to "'NORMAL'",
        "isFavorite" to "0"
    )

private val PRESERVABLE_LEGACY_DEFAULTS = setOf("roleName", "provider", "modelName")

/** 应用数据库，包含聊天表和消息表 */
@Database(
    entities = [
        ChatEntity::class,
        MessageEntity::class,
        MessageVariantEntity::class,
        TokenUsageRecordEntity::class,
        TokenStatsModelEntity::class,
        SereinTagOutcomeEntity::class,
        VoiceTranscriptEntity::class,
        StagedBatchDeclarationEntity::class,
        StagedBatchMetaEntity::class,
        MessageReceiptEntity::class,
    ],
    version = APP_DATABASE_VERSION,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    /** 获取聊天DAO */
    abstract fun chatDao(): ChatDao

    /** 获取消息DAO */
    abstract fun messageDao(): MessageDao
    abstract fun messageVariantDao(): MessageVariantDao
    abstract fun chatContentDao(): ChatContentDao
    abstract fun tokenUsageDao(): TokenUsageDao

    /** 标签回执：网关对「标签写没写成」的结论，落库后才能跨重启显示。 */
    abstract fun sereinTagOutcomeDao(): SereinTagOutcomeDao

    /** 语音转写记录：键是音频文件路径，与消息解耦，暂存之前就要能写。 */
    abstract fun voiceTranscriptDao(): VoiceTranscriptDao

    /** 送达 / 已读：键是 (chatId, timestamp)，与消息解耦，消息表结构一个字不动。 */
    abstract fun messageReceiptDao(): MessageReceiptDao

    companion object {
        const val DATABASE_VERSION = APP_DATABASE_VERSION

        @Volatile
        private var INSTANCE: AppDatabase? = null

        // 定义从版本1到2的迁移
        private val MIGRATION_1_2 =
            object : Migration(1, 2) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    // 创建chats表
                    db.execSQL(
                        """
                            CREATE TABLE IF NOT EXISTS `chats` (
                                `id` TEXT NOT NULL,
                                `title` TEXT NOT NULL,
                                `createdAt` INTEGER NOT NULL,
                                `updatedAt` INTEGER NOT NULL,
                                `inputTokens` INTEGER NOT NULL DEFAULT 0,
                                `outputTokens` INTEGER NOT NULL DEFAULT 0,
                                PRIMARY KEY(`id`)
                            )
                        """.trimIndent()
                    )

                    // 创建messages表
                    db.execSQL(
                        """
                            CREATE TABLE IF NOT EXISTS `messages` (
                                `messageId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `chatId` TEXT NOT NULL,
                                `sender` TEXT NOT NULL,
                                `content` TEXT NOT NULL,
                                `timestamp` INTEGER NOT NULL,
                                `orderIndex` INTEGER NOT NULL,
                                FOREIGN KEY(`chatId`) REFERENCES `chats`(`id`) ON DELETE CASCADE
                            )
                        """.trimIndent()
                    )

                    // 为messages表创建索引
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_messages_chatId` ON `messages` (`chatId`)")
                }

            }

        // 定义从版本10到11的迁移
        private val MIGRATION_10_11 =
            object : Migration(10, 11) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    // 向chats表添加workspaceEnv列
                    try {
                        db.execSQL("ALTER TABLE chats ADD COLUMN `workspaceEnv` TEXT")
                    } catch (_: Exception) {

                    }
                }
            }

        // 定义从版本11到12的迁移
        private val MIGRATION_11_12 =
            object : Migration(11, 12) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    // 向chats表添加characterGroupId列（用于绑定群组角色卡）
                    try {
                        db.execSQL("ALTER TABLE chats ADD COLUMN `characterGroupId` TEXT")
                    } catch (_: Exception) {

                    }
                }
            }

        private val MIGRATION_12_13 =
            object : Migration(12, 13) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    try {
                        db.execSQL("ALTER TABLE messages ADD COLUMN `inputTokens` INTEGER NOT NULL DEFAULT 0")
                    } catch (_: Exception) {
                    }
                    try {
                        db.execSQL("ALTER TABLE messages ADD COLUMN `outputTokens` INTEGER NOT NULL DEFAULT 0")
                    } catch (_: Exception) {
                    }
                    try {
                        db.execSQL("ALTER TABLE messages ADD COLUMN `cachedInputTokens` INTEGER NOT NULL DEFAULT 0")
                    } catch (_: Exception) {
                    }
                    try {
                        db.execSQL("ALTER TABLE messages ADD COLUMN `sentAt` INTEGER NOT NULL DEFAULT 0")
                    } catch (_: Exception) {
                    }
                    try {
                        db.execSQL("ALTER TABLE messages ADD COLUMN `outputDurationMs` INTEGER NOT NULL DEFAULT 0")
                    } catch (_: Exception) {
                    }
                    try {
                        db.execSQL("ALTER TABLE messages ADD COLUMN `waitDurationMs` INTEGER NOT NULL DEFAULT 0")
                    } catch (_: Exception) {
                    }
                }
            }

        private val MIGRATION_13_14 =
            object : Migration(13, 14) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("DROP TABLE IF EXISTS `problem_records`")
                }
            }

        private val MIGRATION_14_15 =
            object : Migration(14, 15) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "ALTER TABLE messages ADD COLUMN `selectedVariantIndex` INTEGER NOT NULL DEFAULT 0"
                    )
                    db.execSQL(
                        """
                            CREATE TABLE IF NOT EXISTS `message_variants` (
                                `variantId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `chatId` TEXT NOT NULL,
                                `messageTimestamp` INTEGER NOT NULL,
                                `variantIndex` INTEGER NOT NULL,
                                `content` TEXT NOT NULL,
                                `roleName` TEXT NOT NULL DEFAULT '',
                                `provider` TEXT NOT NULL DEFAULT '',
                                `modelName` TEXT NOT NULL DEFAULT '',
                                `inputTokens` INTEGER NOT NULL DEFAULT 0,
                                `outputTokens` INTEGER NOT NULL DEFAULT 0,
                                `cachedInputTokens` INTEGER NOT NULL DEFAULT 0,
                                `sentAt` INTEGER NOT NULL DEFAULT 0,
                                `outputDurationMs` INTEGER NOT NULL DEFAULT 0,
                                `waitDurationMs` INTEGER NOT NULL DEFAULT 0,
                                FOREIGN KEY(`chatId`) REFERENCES `chats`(`id`) ON DELETE CASCADE
                            )
                        """.trimIndent()
                    )
                    db.execSQL(
                        "CREATE INDEX IF NOT EXISTS `index_message_variants_chatId_messageTimestamp` ON `message_variants` (`chatId`, `messageTimestamp`)"
                    )
                    db.execSQL(
                        "CREATE UNIQUE INDEX IF NOT EXISTS `index_message_variants_chatId_messageTimestamp_variantIndex` ON `message_variants` (`chatId`, `messageTimestamp`, `variantIndex`)"
                    )
                }
            }

        private val MIGRATION_15_16 =
            object : Migration(15, 16) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "ALTER TABLE messages ADD COLUMN `displayMode` TEXT NOT NULL DEFAULT 'NORMAL'"
                    )
                }
            }

        private val MIGRATION_16_17 =
            object : Migration(16, 17) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE INDEX IF NOT EXISTS `index_messages_chatId_timestamp` ON `messages` (`chatId`, `timestamp`)"
                    )
                }
            }

        private val MIGRATION_17_18 =
            object : Migration(17, 18) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "ALTER TABLE messages ADD COLUMN `isFavorite` INTEGER NOT NULL DEFAULT 0"
                    )
                }
            }

        private val MIGRATION_18_19 =
            object : Migration(18, 19) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "ALTER TABLE messages ADD COLUMN `completedAt` INTEGER NOT NULL DEFAULT 0"
                    )
                    db.execSQL(
                        "ALTER TABLE message_variants ADD COLUMN `completedAt` INTEGER NOT NULL DEFAULT 0"
                    )
                }
            }

        private val MIGRATION_19_20 =
            object : Migration(19, 20) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE chats ADD COLUMN `pinned` INTEGER NOT NULL DEFAULT 0")
                }
            }

        /** v20 -> v21: token statistics schema and Room-declared message indexes. */
        internal val MIGRATION_20_21 =
            object : Migration(20, 21) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    runSql { db.execSQL(it) }
                }

                override fun migrate(connection: androidx.sqlite.SQLiteConnection) {
                    runSql { sql ->
                        val stmt = connection.prepare(sql)
                        try {
                            stmt.step()
                        } finally {
                            stmt.close()
                        }
                    }
                }

                private fun runSql(exec: (String) -> Unit) {
                    // Released v20 databases created before MessageEntity declared indexes still need
                    // these exact indexes before Room validates the migrated schema.
                    exec(
                        "CREATE INDEX IF NOT EXISTS `index_messages_chatId` " +
                            "ON `messages` (`chatId`)"
                    )
                    exec(
                        "CREATE INDEX IF NOT EXISTS `index_messages_chatId_timestamp` " +
                            "ON `messages` (`chatId`, `timestamp`)"
                    )
                    exec(
                        """
                        CREATE TABLE IF NOT EXISTS `token_usage_records` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `importKey` TEXT,
                            `occurredAtMs` INTEGER,
                            `configId` TEXT NOT NULL,
                            `provider` TEXT NOT NULL,
                            `model` TEXT NOT NULL,
                            `requestCount` INTEGER NOT NULL DEFAULT 1,
                            `uncachedInputTokens` INTEGER,
                            `cachedInputTokens` INTEGER,
                            `cacheWriteTokens` INTEGER,
                            `totalInputTokens` INTEGER,
                            `outputTokens` INTEGER
                        )
                        """.trimIndent()
                    )
                    exec(
                        "CREATE INDEX IF NOT EXISTS `index_token_usage_records_occurredAtMs` " +
                            "ON `token_usage_records` (`occurredAtMs`)"
                    )
                    exec(
                        "CREATE INDEX IF NOT EXISTS " +
                            "`index_token_usage_records_provider_model_configId_occurredAtMs` " +
                            "ON `token_usage_records` " +
                            "(`provider`, `model`, `configId`, `occurredAtMs`)"
                    )
                    exec(
                        """
                        CREATE TABLE IF NOT EXISTS `token_stats_models` (
                            `configId` TEXT NOT NULL,
                            `provider` TEXT NOT NULL,
                            `model` TEXT NOT NULL,
                            `billingMode` TEXT,
                            `currency` TEXT,
                            `inputPricePerMillion` REAL,
                            `cachedInputPricePerMillion` REAL,
                            `cacheWritePricePerMillion` REAL,
                            `outputPricePerMillion` REAL,
                            `pricePerRequest` REAL,
                            PRIMARY KEY(`configId`, `provider`, `model`)
                        )
                        """.trimIndent()
                    )
                    exec(
                        "CREATE UNIQUE INDEX IF NOT EXISTS `index_token_usage_records_importKey` " +
                            "ON `token_usage_records` (`importKey`)"
                    )
                    // Preserve token-bearing history before the new ledger starts recording requests.
                    exec(
                        """
                        INSERT INTO `token_usage_records` (
                            `occurredAtMs`, `configId`, `provider`, `model`,
                            `requestCount`, `uncachedInputTokens`, `cachedInputTokens`, `totalInputTokens`, `outputTokens`
                        )
                        SELECT
                            `timestamp`, '', `provider`, `modelName`, 1,
                            MAX(`inputTokens` - `cachedInputTokens`, 0), `cachedInputTokens`,
                            `inputTokens`, `outputTokens`
                        FROM `messages`
                        WHERE `sender` = 'ai'
                            AND TRIM(`provider`) <> ''
                            AND TRIM(`modelName`) <> ''
                            AND (`inputTokens` > 0 OR `cachedInputTokens` > 0 OR `outputTokens` > 0)
                        """.trimIndent()
                    )
                    exec(
                        """
                        INSERT INTO `token_usage_records` (
                            `occurredAtMs`, `configId`, `provider`, `model`,
                            `requestCount`, `uncachedInputTokens`, `cachedInputTokens`, `totalInputTokens`, `outputTokens`
                        )
                        SELECT
                            `messageTimestamp`, '', `provider`, `modelName`, 1,
                            MAX(`inputTokens` - `cachedInputTokens`, 0), `cachedInputTokens`,
                            `inputTokens`, `outputTokens`
                        FROM `message_variants`
                        WHERE TRIM(`provider`) <> ''
                            AND TRIM(`modelName`) <> ''
                            AND (`inputTokens` > 0 OR `cachedInputTokens` > 0 OR `outputTokens` > 0)
                        """.trimIndent()
                    )
                }
            }

        // 定义从版本2到3的迁移
        /**
         * v21 -> v22: 给 messages 加三列，记录每条 AI 回复当时的标签协议与回执标识。
         *
         * 每一列都默认空串，**不猜测历史消息属于哪个协议**。旧消息没有这一信息，
         * 空串就表示「不知道」——渲染时保持未确认，不按当前开关补写，也不当协议 3。
         * 用空串而不是 NULL 是为了让 Room 的实体类型保持非空 String，少一层判空。
         */
        internal val MIGRATION_21_22 =
            object : Migration(21, 22) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    repairLegacyMessageDefaults(db)
                    db.execSQL(
                        "ALTER TABLE `messages` ADD COLUMN `requestedTagProtocol` " +
                            "TEXT NOT NULL DEFAULT ''"
                    )
                    db.execSQL(
                        "ALTER TABLE `messages` ADD COLUMN `acceptedTagProtocol` " +
                            "TEXT NOT NULL DEFAULT ''"
                    )
                    db.execSQL(
                        "ALTER TABLE `messages` ADD COLUMN `sereinReplyId` " +
                            "TEXT NOT NULL DEFAULT ''"
                    )
                }

                /**
                 * 原版 fresh-like v21 的 messages 由旧实体直接建出，十列没有 DEFAULT；
                 * 112 的 v28 实体要求这些默认值。SQLite 不能给既有列补 DEFAULT，因此只在
                 * 本次 Room 迁移事务内重建确实受影响的旧表：结构必须是已知的 v21 十九列，
                 * 缺失项之外不得有结构未知、外部外键或触发器，避免静默丢列、丢数据或丢依赖。
                 */
                private fun repairLegacyMessageDefaults(db: SupportSQLiteDatabase) {
                    val columns = messageColumns(db)
                    if (columns.map { it.name }.toSet() != LEGACY_MESSAGE_COLUMNS) return

                    val defaults = columns.associate { it.name to it.defaultValue }
                    val missingDefaults =
                        REQUIRED_MESSAGE_DEFAULTS.any { (column, _) -> defaults[column] == null }
                    if (!missingDefaults) return

                    val unexpectedDefaults =
                        defaults.any { (column, actual) ->
                            if (actual == null) {
                                false
                            } else {
                                val expected = REQUIRED_MESSAGE_DEFAULTS[column]
                                when {
                                    expected != null -> actual.trim() != expected
                                    column in PRESERVABLE_LEGACY_DEFAULTS -> actual.trim() != "''"
                                    else -> true
                                }
                            }
                        }
                    if (unexpectedDefaults) return
                    if (hasInboundMessageForeignKeys(db) || hasMessageTriggers(db)) return

                    rebuildMessagesWithDefaults(db, defaults)
                }

                private fun messageColumns(db: SupportSQLiteDatabase): List<MessageColumn> {
                    val columns = mutableListOf<MessageColumn>()
                    db.query("PRAGMA table_info(`messages`)").use { cursor ->
                        val nameIndex = cursor.getColumnIndex("name")
                        val defaultIndex = cursor.getColumnIndex("dflt_value")
                        while (cursor.moveToNext()) {
                            val defaultValue =
                                if (cursor.isNull(defaultIndex)) null else cursor.getString(defaultIndex)
                            columns.add(MessageColumn(cursor.getString(nameIndex), defaultValue))
                        }
                    }
                    return columns
                }

                private fun hasInboundMessageForeignKeys(db: SupportSQLiteDatabase): Boolean {
                    val tables = mutableListOf<String>()
                    db.query(
                        "SELECT name FROM sqlite_master WHERE type = 'table' " +
                            "AND name NOT LIKE 'sqlite_%' AND name <> 'messages'"
                    ).use { cursor ->
                        while (cursor.moveToNext()) {
                            val table = cursor.getString(0)
                            if (table != "android_metadata") tables.add(table)
                        }
                    }
                    for (table in tables) {
                        val quoted = table.replace("`", "``")
                        db.query("PRAGMA foreign_key_list(`$quoted`)").use { cursor ->
                            val referencedTableIndex = cursor.getColumnIndex("table")
                            while (cursor.moveToNext()) {
                                if (
                                    cursor
                                        .getString(referencedTableIndex)
                                        .equals("messages", ignoreCase = true)
                                ) {
                                    return true
                                }
                            }
                        }
                    }
                    return false
                }

                private fun hasMessageTriggers(db: SupportSQLiteDatabase): Boolean {
                    db.query(
                        "SELECT 1 FROM sqlite_master WHERE type = 'trigger' " +
                            "AND tbl_name = 'messages' LIMIT 1"
                    ).use { cursor ->
                        return cursor.moveToFirst()
                    }
                }

                private fun rebuildMessagesWithDefaults(
                    db: SupportSQLiteDatabase,
                    existingDefaults: Map<String, String?>,
                ) {
                    val oldSequence = messageSequence(db)
                    val roleNameDefault = if (existingDefaults["roleName"] != null) " DEFAULT ''" else ""
                    val providerDefault = if (existingDefaults["provider"] != null) " DEFAULT ''" else ""
                    val modelNameDefault = if (existingDefaults["modelName"] != null) " DEFAULT ''" else ""
                    val columns =
                        listOf(
                            "`messageId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL",
                            "`chatId` TEXT NOT NULL",
                            "`sender` TEXT NOT NULL",
                            "`content` TEXT NOT NULL",
                            "`timestamp` INTEGER NOT NULL",
                            "`orderIndex` INTEGER NOT NULL",
                            "`roleName` TEXT NOT NULL$roleNameDefault",
                            "`selectedVariantIndex` INTEGER NOT NULL DEFAULT 0",
                            "`provider` TEXT NOT NULL$providerDefault",
                            "`modelName` TEXT NOT NULL$modelNameDefault",
                            "`inputTokens` INTEGER NOT NULL DEFAULT 0",
                            "`outputTokens` INTEGER NOT NULL DEFAULT 0",
                            "`cachedInputTokens` INTEGER NOT NULL DEFAULT 0",
                            "`sentAt` INTEGER NOT NULL DEFAULT 0",
                            "`outputDurationMs` INTEGER NOT NULL DEFAULT 0",
                            "`waitDurationMs` INTEGER NOT NULL DEFAULT 0",
                            "`completedAt` INTEGER NOT NULL DEFAULT 0",
                            "`displayMode` TEXT NOT NULL DEFAULT 'NORMAL'",
                            "`isFavorite` INTEGER NOT NULL DEFAULT 0",
                            "FOREIGN KEY(`chatId`) REFERENCES `chats`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE"
                        )
                    db.execSQL(
                        "CREATE TABLE `messages_rebuild_v22` (\n" +
                            columns.joinToString(",\n") +
                            "\n)"
                    )
                    db.execSQL(
                        "INSERT INTO `messages_rebuild_v22` (" +
                            "`messageId`, `chatId`, `sender`, `content`, `timestamp`, `orderIndex`, " +
                            "`roleName`, `selectedVariantIndex`, `provider`, `modelName`, " +
                            "`inputTokens`, `outputTokens`, `cachedInputTokens`, `sentAt`, " +
                            "`outputDurationMs`, `waitDurationMs`, `completedAt`, `displayMode`, `isFavorite`" +
                            ") SELECT " +
                            "`messageId`, `chatId`, `sender`, `content`, `timestamp`, `orderIndex`, " +
                            "`roleName`, `selectedVariantIndex`, `provider`, `modelName`, " +
                            "`inputTokens`, `outputTokens`, `cachedInputTokens`, `sentAt`, " +
                            "`outputDurationMs`, `waitDurationMs`, `completedAt`, `displayMode`, `isFavorite` " +
                            "FROM `messages`"
                    )
                    db.execSQL("DROP TABLE `messages`")
                    db.execSQL("ALTER TABLE `messages_rebuild_v22` RENAME TO `messages`")
                    db.execSQL(
                        "CREATE INDEX IF NOT EXISTS `index_messages_chatId` ON `messages` (`chatId`)"
                    )
                    db.execSQL(
                        "CREATE INDEX IF NOT EXISTS `index_messages_chatId_timestamp` " +
                            "ON `messages` (`chatId`, `timestamp`)"
                    )
                    val rebuiltSequence = messageSequence(db)
                    val sequence = maxOf(oldSequence, rebuiltSequence)
                    if (sequence > 0L) {
                        db.execSQL("DELETE FROM sqlite_sequence WHERE `name` = 'messages'")
                        db.execSQL(
                            "INSERT INTO sqlite_sequence (`name`, `seq`) VALUES ('messages', ?)",
                            arrayOf<Any>(sequence)
                        )
                    }
                }

                private fun messageSequence(db: SupportSQLiteDatabase): Long {
                    db.query("SELECT `seq` FROM sqlite_sequence WHERE `name` = 'messages'")
                        .use { cursor ->
                            return if (cursor.moveToFirst()) cursor.getLong(0) else 0L
                        }
                }

            }

        /**
         * v22 -> v23：给 messages 加待回复批次四列。
         *
         * 全部默认值都是「不属于任何批次」：旧消息不存在待回复概念，默认成 STAGED
         * 会让全库历史消息一夜之间变成待发送；默认批次号非空更是无从谈起。
         * 索引是为了「按会话取某个批次的全部成员」这条查询，它每次都发生在点小飞机时。
         */
        internal val MIGRATION_22_23 =
            object : Migration(22, 23) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "ALTER TABLE `messages` ADD COLUMN `stagedBatchId` " +
                            "TEXT NOT NULL DEFAULT ''"
                    )
                    db.execSQL(
                        "ALTER TABLE `messages` ADD COLUMN `stagedState` " +
                            "TEXT NOT NULL DEFAULT ''"
                    )
                    db.execSQL(
                        "ALTER TABLE `messages` ADD COLUMN `stagedAt` " +
                            "INTEGER NOT NULL DEFAULT 0"
                    )
                    db.execSQL(
                        "ALTER TABLE `messages` ADD COLUMN `stagedContextSnapshot` " +
                            "TEXT NOT NULL DEFAULT ''"
                    )
                    db.execSQL(
                        "CREATE INDEX IF NOT EXISTS `index_messages_chatId_stagedBatchId` " +
                            "ON `messages` (`chatId`, `stagedBatchId`)"
                    )
                }
            }

        /**
         * 新增「标签回执」表。
         *
         * 只建新表，不碰 messages 和其它任何已有表：这一段升级不能改动用户已有的
         * 聊天记录。回执以前只活在内存里，装包重启就没了——手机端于是永远停在
         * 「正在确认」，而服务端其实早就写好了。
         */
        internal val MIGRATION_23_24 =
            object : Migration(23, 24) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `serein_tag_outcomes` (" +
                            "`id` TEXT NOT NULL, " +
                            "`replyId` TEXT NOT NULL, " +
                            "`tagIndex` INTEGER NOT NULL, " +
                            "`kind` TEXT NOT NULL, " +
                            "`written` INTEGER NOT NULL, " +
                            "`reason` TEXT NOT NULL, " +
                            "`unconfirmed` INTEGER NOT NULL, " +
                            "`payloadDigest` TEXT, " +
                            "`storedAt` INTEGER NOT NULL, " +
                            "PRIMARY KEY(`id`))"
                    )
                    db.execSQL(
                        "CREATE INDEX IF NOT EXISTS `index_serein_tag_outcomes_replyId` " +
                            "ON `serein_tag_outcomes` (`replyId`)"
                    )
                }
            }

        /**
         * v26 -> v27：标签回执多存协议 5 的五个字段。
         *
         * `dim` 是欲望维度，`requested` / `applied` / `clipped` / `valueAfter`
         * 都是 0–1 的数值。旧行和旧协议的回执保持 NULL，界面不显示这几项；
         * 不能给默认 0——0 是合法值（比如没被截掉），会跟「没有这个字段」混淆。
         */
        /**
         * v28：批次成员声明。
         *
         * 只建表、不回填旧批次：旧批次的成员数无法可靠推断，回填等于给可能被截断的
         * 批次作证。同时写入 `declaration_enabled_at`，之后创建的批次必须带声明——
         * 有了这个时刻，「有行无声明」才能区分成「升级前的旧批次（交用户确认）」和
         * 「启用后却没写声明的损坏批次（剔除）」两种。
         *
         * 迁移是纯建表 + 插一行标记，可重入：两张表都用 `IF NOT EXISTS`，标记用
         * `INSERT OR IGNORE`，重复执行不会改出第二行、也不会覆盖已有时刻。
         */
        /**
         * v28 -> v29: 送达 / 已读旁挂表。
         *
         * 这段 SQL 必须和 Room 由 MessageReceiptEntity 生成的建表语句逐字一致——列的顺序、
         * 类型、NOT NULL、复合主键，差一点 Room 开库时都会判定「迁移没正确处理这张表」而拒绝
         * 打开。列不写 DEFAULT：实体上没有 @ColumnInfo(defaultValue)，Kotlin 的默认参数只影响
         * 构造，不进 schema，写了反而对不上。
         */
        internal val MIGRATION_28_29 =
            object : Migration(28, 29) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `message_receipts` (" +
                            "`chatId` TEXT NOT NULL, " +
                            "`messageTimestamp` INTEGER NOT NULL, " +
                            "`sender` TEXT NOT NULL, " +
                            "`deliveredAt` INTEGER NOT NULL, " +
                            "`readAt` INTEGER NOT NULL, " +
                            "PRIMARY KEY(`chatId`, `messageTimestamp`))"
                    )
                }
            }

        internal val MIGRATION_27_28 =
            object : Migration(27, 28) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `staged_batch_declarations` (" +
                            "`chatId` TEXT NOT NULL, " +
                            "`batchId` TEXT NOT NULL, " +
                            "`declaredUserMembers` INTEGER NOT NULL, " +
                            "`memberIdsDigest` TEXT NOT NULL, " +
                            "`contentDigest` TEXT NOT NULL, " +
                            "`declaredMemberIds` TEXT NOT NULL DEFAULT '', " +
                            "`createdAt` INTEGER NOT NULL DEFAULT 0, " +
                            "PRIMARY KEY(`chatId`, `batchId`))"
                    )
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `staged_batch_meta` (" +
                            "`id` INTEGER NOT NULL, " +
                            "`declarationEnabledAt` INTEGER NOT NULL, " +
                            "PRIMARY KEY(`id`))"
                    )
                    db.execSQL(
                        "INSERT OR IGNORE INTO `staged_batch_meta` (`id`, `declarationEnabledAt`) " +
                            "VALUES (1, ?)",
                        arrayOf<Any>(System.currentTimeMillis()),
                    )
                }
            }

        internal val MIGRATION_26_27 =
            object : Migration(26, 27) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE `serein_tag_outcomes` ADD COLUMN `dim` TEXT")
                    db.execSQL("ALTER TABLE `serein_tag_outcomes` ADD COLUMN `requested` REAL")
                    db.execSQL("ALTER TABLE `serein_tag_outcomes` ADD COLUMN `applied` REAL")
                    db.execSQL("ALTER TABLE `serein_tag_outcomes` ADD COLUMN `clipped` REAL")
                    db.execSQL("ALTER TABLE `serein_tag_outcomes` ADD COLUMN `valueAfter` REAL")
                }
            }

        /** v25：语音转写记录。主键是音频路径，所以它在消息落库之前就能写。 */
        internal val MIGRATION_24_25 =
            object : Migration(24, 25) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `voice_transcriptions` (" +
                            "`path` TEXT NOT NULL, " +
                            "`status` TEXT NOT NULL, " +
                            "`transcript` TEXT NOT NULL, " +
                            "`tone` TEXT NOT NULL, " +
                            "`error` TEXT NOT NULL, " +
                            "`model` TEXT NOT NULL, " +
                            "`createdAt` INTEGER NOT NULL DEFAULT 0, " +
                            "`updatedAt` INTEGER NOT NULL DEFAULT 0, " +
                            "PRIMARY KEY(`path`))"
                    )
                }
            }

        /**
         * v25 -> v26：标签回执多存一个 `result_id`。
         *
         * 三种正文标签（随笔 / 经历 / 总结）的卡片展开时要显示 `#ID`，
         * 这个 id 只有回执接口给，必须在查到时就落库；不存的话重启后就没了。
         * 旧行是 null，卡片不显示这一行。
         */
        internal val MIGRATION_25_26 =
            object : Migration(25, 26) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "ALTER TABLE `serein_tag_outcomes` ADD COLUMN `resultId` TEXT"
                    )
                }
            }

        private val MIGRATION_2_3 =
            object : Migration(2, 3) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    // 向chats表添加group列
                    db.execSQL("ALTER TABLE chats ADD COLUMN `group` TEXT")
                }
            }

        // 定义从版本3到4的迁移
        private val MIGRATION_3_4 =
            object : Migration(3, 4) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    // 向chats表添加displayOrder列，并用updatedAt填充现有数据
                    db.execSQL(
                        "ALTER TABLE chats ADD COLUMN `displayOrder` INTEGER NOT NULL DEFAULT 0"
                    )
                    db.execSQL("UPDATE chats SET displayOrder = updatedAt")
                }
            }

        // 定义从版本4到5的迁移
        private val MIGRATION_4_5 =
            object : Migration(4, 5) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    // 向chats表添加workspace列
                    db.execSQL("ALTER TABLE chats ADD COLUMN `workspace` TEXT")
                }
            }

        // 定义从版本5到6的迁移
        private val MIGRATION_5_6 =
            object : Migration(5, 6) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    // 检查currentWindowSize列是否已存在，如果不存在则添加
                    try {
                        db.execSQL("ALTER TABLE chats ADD COLUMN `currentWindowSize` INTEGER NOT NULL DEFAULT 0")
                    } catch (_: Exception) {

                    }
                }
            }

        // 定义从版本6到7的迁移
        private val MIGRATION_6_7 =
            object : Migration(6, 7) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    // 向messages表添加roleName列
                    db.execSQL("ALTER TABLE messages ADD COLUMN `roleName` TEXT NOT NULL DEFAULT ''")
                }
            }

        // 定义从版本7到8的迁移
        private val MIGRATION_7_8 =
            object : Migration(7, 8) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    // 向chats表添加parentChatId列
                    db.execSQL("ALTER TABLE chats ADD COLUMN `parentChatId` TEXT")
                    // 向chats表添加characterCardName列（用于绑定角色卡）
                    db.execSQL("ALTER TABLE chats ADD COLUMN `characterCardName` TEXT")
                }
            }

        // 定义从版本8到9的迁移
        private val MIGRATION_8_9 =
            object : Migration(8, 9) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    // 向messages表添加provider列（供应商）
                    db.execSQL("ALTER TABLE messages ADD COLUMN `provider` TEXT NOT NULL DEFAULT ''")
                    // 向messages表添加modelName列（模型名称）
                    db.execSQL("ALTER TABLE messages ADD COLUMN `modelName` TEXT NOT NULL DEFAULT ''")
                }
            }

        // 定义从版本9到10的迁移
        private val MIGRATION_9_10 =
            object : Migration(9, 10) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    // 向chats表添加locked列（锁定聊天，禁止删除）
                    try {
                        db.execSQL("ALTER TABLE chats ADD COLUMN `locked` INTEGER NOT NULL DEFAULT 0")
                    } catch (_: Exception) {

                    }
                }
            }

        /** 获取数据库实例，单例模式 */
        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE
                ?: synchronized(this) {
                    val instance = buildDatabase(context.applicationContext, "app_database")
                    INSTANCE = instance
                    instance
                }
        }

        /**
         * Opens a private copy through Room so the recovery UI can validate the complete schema
         * and migration chain without modifying the live database.
         */
        internal fun validateRecoveryCopy(context: Context, sourceDatabase: File): Boolean {
            if (!sourceDatabase.isFile) return false
            val appContext = context.applicationContext
            val validationName =
                "room_health_validation_${UUID.randomUUID().toString().replace("-", "")}"
            val validationDatabase = appContext.getDatabasePath(validationName)
            validationDatabase.parentFile?.mkdirs()

            return try {
                sourceDatabase.copyTo(validationDatabase, overwrite = false)
                databaseFiles(sourceDatabase).drop(1).forEach { sourceSidecar ->
                    if (sourceSidecar.exists()) {
                        check(sourceSidecar.isFile) {
                            "Room validation sidecar is not a file: ${sourceSidecar.name}"
                        }
                        val suffix = sourceSidecar.name.removePrefix(sourceDatabase.name)
                        sourceSidecar.copyTo(
                            File(validationDatabase.absolutePath + suffix),
                            overwrite = false
                        )
                    }
                }

                // Removing the identity table from the isolated copy forces Room to compare the
                // actual tables, columns, foreign keys, and indexes instead of trusting one hash.
                SQLiteDatabase.openDatabase(
                    validationDatabase.absolutePath,
                    null,
                    SQLiteDatabase.OPEN_READWRITE
                ).use { database ->
                    database.execSQL("DROP TABLE IF EXISTS `room_master_table`")
                }

                val database = buildDatabase(appContext, validationName)
                try {
                    database.openHelper.writableDatabase
                    true
                } finally {
                    database.close()
                }
            } catch (e: Exception) {
                AppLogger.e("AppDatabase", "Room recovery copy validation failed", e)
                false
            } finally {
                databaseFiles(validationDatabase).forEach { file ->
                    if (file.exists() && !file.deleteRecursively()) {
                        AppLogger.w(
                            "AppDatabase",
                            "Failed to delete Room validation file: ${file.name}"
                        )
                    }
                }
            }
        }

        private fun buildDatabase(context: Context, databaseName: String): AppDatabase =
            Room.databaseBuilder(
                context,
                AppDatabase::class.java,
                databaseName
            )
                .addMigrations(
                    MIGRATION_1_2,
                    MIGRATION_2_3,
                    MIGRATION_3_4,
                    MIGRATION_4_5,
                    MIGRATION_5_6,
                    MIGRATION_6_7,
                    MIGRATION_7_8,
                    MIGRATION_8_9,
                    MIGRATION_9_10,
                    MIGRATION_10_11,
                    MIGRATION_11_12,
                    MIGRATION_12_13,
                    MIGRATION_13_14,
                    MIGRATION_14_15,
                    MIGRATION_15_16,
                    MIGRATION_16_17,
                    MIGRATION_17_18,
                    MIGRATION_18_19,
                    MIGRATION_19_20,
                    MIGRATION_20_21,
                    MIGRATION_21_22,
                    MIGRATION_22_23,
                    MIGRATION_23_24,
                    MIGRATION_24_25,
                    MIGRATION_25_26,
                    MIGRATION_26_27,
                    MIGRATION_27_28,
                    MIGRATION_28_29
                )
                .build()

        /**
         * 按版本区间依次执行迁移，只给测试用。
         *
         * 存在的理由：真实迁移是注入 Room 的 Migration 对象，而 Room 需要 Android
         * 框架才能建库，JVM 单测跑不了。测试要验证「迁移后的表结构是否和实体一致」
         * 就必须能直接驱动这些同一个对象——复制一份 SQL 到测试里会让两边各走各的，
         * 那份测试也就失去意义了。
         */
        internal fun migrateForTest(
            database: androidx.sqlite.db.SupportSQLiteDatabase,
            from: Int,
            to: Int
        ) {
            val ordered =
                listOf(
                    MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5,
                    MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9,
                    MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13,
                    MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16, MIGRATION_16_17,
                    MIGRATION_17_18, MIGRATION_18_19, MIGRATION_19_20, MIGRATION_20_21,
                    MIGRATION_21_22, MIGRATION_22_23, MIGRATION_23_24, MIGRATION_24_25,
                    MIGRATION_25_26, MIGRATION_26_27, MIGRATION_27_28,
                    MIGRATION_28_29
                )
            ordered
                .filter { it.startVersion >= from && it.endVersion <= to }
                .sortedBy { it.startVersion }
                .forEach { it.migrate(database) }
        }

        private fun databaseFiles(databaseFile: File): List<File> =
            listOf(
                databaseFile,
                File(databaseFile.absolutePath + "-wal"),
                File(databaseFile.absolutePath + "-shm"),
                File(databaseFile.absolutePath + "-journal")
            )

        fun closeDatabase() {
            synchronized(this) {
                try {
                    INSTANCE?.close()
                } finally {
                    INSTANCE = null
                }
            }
        }
    }
}
