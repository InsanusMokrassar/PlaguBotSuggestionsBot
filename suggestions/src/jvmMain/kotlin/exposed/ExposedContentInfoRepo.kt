package dev.inmo.plagubot.suggestionsbot.suggestions.exposed

import dev.inmo.micro_utils.repos.exposed.*
import dev.inmo.plagubot.suggestionsbot.suggestions.models.*
import dev.inmo.tgbotapi.libraries.resender.MessageMetaInfo
import dev.inmo.tgbotapi.types.*
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.ReferenceOption
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.jdbc.Database

/**
 * Exposed table for the Telegram message references belonging to persisted suggestions.
 *
 * @property database Database containing the content table.
 * @param suggestionIdColumnReference ID column in the parent suggestions table.
 */
internal class ExposedContentInfoRepo(
    override val database: Database,
    suggestionIdColumnReference: Column<String>
) : ExposedRepo, Table(name = "suggestions_content") {
    /** Owning suggestion ID, with parent updates and deletions cascading to this row. */
    val suggestionIdColumn = text("suggestion_id").references(suggestionIdColumnReference, ReferenceOption.CASCADE, ReferenceOption.CASCADE)

    /** Numeric ID of the message's chat. */
    val chatIdColumn = long("chat_id")

    /** Optional message thread ID within the chat. */
    val threadIdColumn = long("thread_id").nullable().default(null)

    /** ID of the source message within its chat. */
    val messageIdColumn = long("message_id")

    /** Optional media group ID shared by messages in an album. */
    val groupColumn = text("group").nullable()

    /** Intended position of the message in the submission. */
    val orderColumn = integer("order")

    /** Reads a content row as a Telegram message reference and its position. */
    val ResultRow.asObject
        get() = SuggestionContentInfo(
            MessageMetaInfo(
                IdChatIdentifier(RawChatId(get(chatIdColumn)), get(threadIdColumn) ?.let(::MessageThreadId)),
                MessageId(get(messageIdColumn)),
                get(groupColumn) ?.let(::MediaGroupId)
            ),
            get(orderColumn)
        )

    init {
        initTable()
    }
}
