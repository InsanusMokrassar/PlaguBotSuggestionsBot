package dev.inmo.plagubot.suggestionsbot.status.common.repo

import dev.inmo.micro_utils.repos.exposed.keyvalue.AbstractExposedKeyValueRepo
import dev.inmo.plagubot.suggestionsbot.common.MessageInfo
import dev.inmo.plagubot.suggestionsbot.suggestions.models.SuggestionId
import dev.inmo.tgbotapi.types.IdChatIdentifier
import dev.inmo.tgbotapi.types.MessageId
import org.jetbrains.exposed.sql.Column
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.ISqlExpressionBuilder
import org.jetbrains.exposed.sql.Op
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.isNull
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.statements.InsertStatement
import org.jetbrains.exposed.sql.statements.UpdateBuilder
import org.jetbrains.exposed.sql.transactions.transaction

/**
 * Exposed mapping from a suggestion ID to one panel message in the status prototype.
 *
 * @param database Database containing the panel mapping.
 * @param tableName Table assigned to this instance.
 */
class ExposedStatusesRepo(
    database: Database,
    tableName: String
) : StatusesRepo,
    AbstractExposedKeyValueRepo<SuggestionId, MessageInfo>(
        database,
        tableName
) {
    /** Column holding the string form of the suggestion ID. */
    override val keyColumn: Column<String> = text("suggestion_id")

    /** Numeric Telegram chat containing the panel. */
    private val chatIdColumn = long("chat_id")

    /** Topic of the panel when the chat uses threads. */
    private val threadIdColumn = long("thread_id").nullable()

    /** Column intended to hold the panel's message ID within its chat. */
    private val messageIdColumn = long("chat_id")

    /** Matches a specific thread ID or a SQL null for a message outside a thread. */
    private fun Column<Long?>.eqOrNull(long: Long?) = long ?.let { eq(long) } ?: isNull()

    /** Matches rows by the string form of the suggestion ID. */
    override val selectById: ISqlExpressionBuilder.(SuggestionId) -> Op<Boolean> = { keyColumn.eq(it.string) }

    /** Matches the chat, optional topic, and message ID of the stored panel. */
    override val selectByValue: ISqlExpressionBuilder.(MessageInfo) -> Op<Boolean> = {
        chatIdColumn.eq(it.chatId.chatId).and(
            threadIdColumn.eqOrNull(it.chatId.threadId)
        ).and(
            messageIdColumn.eq(it.messageId)
        )
    }

    /** Restores the suggestion ID from its stored string. */
    override val ResultRow.asKey: SuggestionId
        get() = SuggestionId(get(keyColumn))

    /** Reassembles the Telegram message reference from the panel columns. */
    override val ResultRow.asObject: MessageInfo
        get() = MessageInfo(
            chatId = IdChatIdentifier(get(chatIdColumn), get(threadIdColumn)),
            messageId = get(messageIdColumn)
        )

    /** Copies the identifiers from [v] into the write statement. */
    override fun update(k: SuggestionId, v: MessageInfo, it: UpdateBuilder<Int>) {
        it[chatIdColumn] = v.chatId.chatId
        it[threadIdColumn] = v.chatId.threadId
        it[messageIdColumn] = v.messageId
    }

    /** Adds the suggestion key [k] to a new mapping row. */
    override fun insertKey(k: SuggestionId, v: MessageInfo, it: InsertStatement<Number>) {
        it[keyColumn] = k.string
    }

    /** Queries the mapping by Telegram chat, optional topic, and message ID in one transaction. */
    override suspend fun getSuggestionIdWithMessage(chatId: IdChatIdentifier, messageId: MessageId): SuggestionId? {
        return transaction(database) {
            select {
                chatIdColumn.eq(chatId.chatId).and(
                    threadIdColumn.eqOrNull(chatId.threadId)
                ).and(
                    this@ExposedStatusesRepo.messageIdColumn.eq(messageId)
                )
            }.limit(1).firstOrNull() ?.get(keyColumn) ?.let(::SuggestionId)
        }
    }
}
