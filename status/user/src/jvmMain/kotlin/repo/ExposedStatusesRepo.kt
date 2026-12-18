package dev.inmo.plagubot.suggestionsbot.status.user.repo

import dev.inmo.micro_utils.repos.exposed.keyvalue.AbstractExposedKeyValueRepo
import dev.inmo.plagubot.suggestionsbot.common.MessageInfo
import dev.inmo.plagubot.suggestionsbot.status.user.models.StatusMessagesInfo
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
import org.jetbrains.exposed.sql.or
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.statements.InsertStatement
import org.jetbrains.exposed.sql.statements.UpdateBuilder
import org.jetbrains.exposed.sql.transactions.transaction

/**
 * Exposed mapping from a suggestion ID to its two panel messages in the status prototype.
 *
 * @param database Database containing the panel mappings.
 */
class ExposedStatusesRepo(
    database: Database
) : StatusesRepo,
    AbstractExposedKeyValueRepo<SuggestionId, StatusMessagesInfo>(
        database,
        "status_messages"
) {
    /** Column holding the string form of the suggestion ID. */
    override val keyColumn: Column<String> = text("suggestion_id")

    /** Numeric Telegram chat containing the moderator panel. */
    private val adminChatId = long("admin_chat_id")

    /** Topic of the moderator panel when the chat uses threads. */
    private val adminThreadId = long("admin_thread_id").nullable()

    /** Column intended to hold the moderator panel's message ID. */
    private val adminMessageId = long("admin_chat_id")

    /** Numeric Telegram chat containing the submitter panel. */
    private val userChatId = long("user_chat_id")

    /** Topic of the submitter panel when the chat uses threads. */
    private val userThreadId = long("user_thread_id").nullable()

    /** Column intended to hold the submitter panel's message ID. */
    private val userMessageId = long("user_chat_id")

    /** Matches a specific thread ID or a SQL null for a message outside a thread. */
    private fun Column<Long?>.eqOrNull(long: Long?) = long ?.let { eq(long) } ?: isNull()

    /** Matches rows by the string form of the suggestion ID. */
    override val selectById: ISqlExpressionBuilder.(SuggestionId) -> Op<Boolean> = { keyColumn.eq(it.string) }

    /** Matches the chat, optional topic, and message ID of both panels. */
    override val selectByValue: ISqlExpressionBuilder.(StatusMessagesInfo) -> Op<Boolean> = {
        adminChatId.eq(it.admin.chatId.chatId).and(
            adminThreadId.eqOrNull(it.admin.chatId.threadId)
        ).and(
            adminMessageId.eq(it.admin.messageId)
        ).and(
            userChatId.eq(it.user.chatId.chatId).and(
                userThreadId.eqOrNull(it.user.chatId.threadId)
            ).and(
                userMessageId.eq(it.user.messageId)
            )
        )
    }

    /** Restores the suggestion ID from its stored string. */
    override val ResultRow.asKey: SuggestionId
        get() = SuggestionId(get(keyColumn))

    /** Reassembles the two Telegram message references from the stored panel columns. */
    override val ResultRow.asObject: StatusMessagesInfo
        get() = StatusMessagesInfo(
            admin = MessageInfo(
                chatId = IdChatIdentifier(get(adminChatId), get(adminThreadId)),
                messageId = get(adminMessageId)
            ),
            user = MessageInfo(
                chatId = IdChatIdentifier(get(userChatId), get(userThreadId)),
                messageId = get(userMessageId)
            )
        )

    /** Copies the identifiers for both panels from [v] into the write statement. */
    override fun update(k: SuggestionId, v: StatusMessagesInfo, it: UpdateBuilder<Int>) {
        it[adminChatId] = v.admin.chatId.chatId
        it[adminThreadId] = v.admin.chatId.threadId
        it[adminMessageId] = v.admin.messageId

        it[userChatId] = v.user.chatId.chatId
        it[userThreadId] = v.user.chatId.threadId
        it[userMessageId] = v.user.messageId
    }

    /** Adds the suggestion key [k] to a new mapping row. */
    override fun insertKey(k: SuggestionId, v: StatusMessagesInfo, it: InsertStatement<Number>) {
        it[keyColumn] = k.string
    }

    /** Queries either panel by Telegram chat, optional topic, and message ID in one transaction. */
    override suspend fun getSuggestionIdWithMessage(chatId: IdChatIdentifier, messageId: MessageId): SuggestionId? {
        return transaction(database) {
            select {
                adminChatId.eq(chatId.chatId).and(
                    adminThreadId.eqOrNull(chatId.threadId)
                ).and(
                    adminMessageId.eq(messageId)
                ).or(
                    userChatId.eq(chatId.chatId).and(
                        userThreadId.eqOrNull(chatId.threadId)
                    ).and(
                        userMessageId.eq(messageId)
                    )
                )
            }.limit(1).firstOrNull() ?.get(keyColumn) ?.let(::SuggestionId)
        }
    }
}
