package dev.inmo.plagubot.suggestionsbot.suggestions.exposed

import dev.inmo.micro_utils.repos.exposed.eqOrIsNull
import dev.inmo.micro_utils.repos.exposed.initTable
import dev.inmo.micro_utils.repos.exposed.keyvalue.AbstractExposedKeyValueRepo
import dev.inmo.plagubot.suggestionsbot.suggestions.models.SuggestionId
import dev.inmo.tgbotapi.libraries.resender.MessageMetaInfo
import dev.inmo.tgbotapi.types.*
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.statements.UpdateBuilder
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

/**
 * Stores Telegram workflow messages by suggestion ID for use by the registration and review panels.
 *
 * @param database Database containing the message mapping table.
 * @param tableName Name of the table used by the calling workflow.
 */
class SuggestionsMessageMetaInfosExposedRepo(
    database: Database,
    tableName: String
) : AbstractExposedKeyValueRepo<SuggestionId, MessageMetaInfo>(database, tableName) {
    /** Stored suggestion ID used as the mapping key. */
    override val keyColumn = text("suggestion_id")

    /** Numeric ID of the workflow message's chat. */
    private val chatIdColumn = long("chat_id")

    /** Optional message thread ID within the chat. */
    private val threadIdColumn = long("thread_id").nullable().default(null)

    /** Telegram ID of the workflow message within its chat. */
    private val messageIdColumn = long("message_id")

    /** Optional media group ID in the stored message metadata. */
    private val groupColumn = text("group").nullable()

    /** Matches mappings by the persisted suggestion ID. */
    override val selectById: (SuggestionId) -> Op<Boolean> = { keyColumn.eq(it.string) }

    /** Matches the chat, thread, message, and media group IDs in the stored metadata. */
    override val selectByValue: (MessageMetaInfo) -> Op<Boolean> = {
        chatIdColumn.eq(it.chatId.chatId.long).and(
            threadIdColumn.eqOrIsNull(it.chatId.threadId ?.long)
        ).and(
            messageIdColumn.eq(it.messageId.long)
        ).and(
            groupColumn.eqOrIsNull(it.group ?.string)
        )
    }

    /** Reads the suggestion ID from the mapping row. */
    override val ResultRow.asKey: SuggestionId
        get() = SuggestionId(get(keyColumn))

    /** Reconstructs the Telegram message metadata for the mapping row. */
    override val ResultRow.asObject: MessageMetaInfo
        get() = MessageMetaInfo(
            IdChatIdentifier(RawChatId(get(chatIdColumn)), get(threadIdColumn) ?.let(::MessageThreadId)),
            MessageId(get(messageIdColumn)),
            get(groupColumn) ?.let(::MediaGroupId)
        )

    init {
        initTable()
    }

    /** Writes the chat, thread, message, and media group IDs from [v] into the row builder. */
    override fun update(k: SuggestionId, v: MessageMetaInfo, it: UpdateBuilder<Int>) {
        it[chatIdColumn] = v.chatId.chatId.long
        it[threadIdColumn] = v.chatId.threadId ?.long
        it[messageIdColumn] = v.messageId.long
        it[groupColumn] = v.group ?.string
    }

    /** Writes [k] into the key column on insert. */
    override fun insertKey(k: SuggestionId, v: MessageMetaInfo, it: UpdateBuilder<Int>) {
        it[keyColumn] = k.string
    }

    /**
     * Resolves a workflow message by its [chatId], including its topic when present, and [messageId].
     *
     * @return A matching suggestion ID, or `null` when the message has no mapping.
     */
    suspend fun getSuggestionId(
        chatId: IdChatIdentifier,
        messageId: MessageId
    ) = transaction(database) {
        selectAll().where {
            chatIdColumn.eq(chatId.chatId.long).and(
                threadIdColumn.eqOrIsNull(chatId.threadId ?.long)
            ).and(
                messageIdColumn.eq(messageId.long)
            )
        }.limit(1).firstOrNull() ?.get(keyColumn) ?.let(::SuggestionId)
    }
}
