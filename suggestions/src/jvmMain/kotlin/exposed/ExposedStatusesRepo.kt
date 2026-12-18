package dev.inmo.plagubot.suggestionsbot.suggestions.exposed

import korlibs.time.DateTime
import dev.inmo.micro_utils.repos.exposed.*
import dev.inmo.plagubot.suggestionsbot.suggestions.exposed.ExposedStatusesRepo.Companion.statusType
import dev.inmo.plagubot.suggestionsbot.suggestions.models.*
import dev.inmo.tgbotapi.types.ChatId
import dev.inmo.tgbotapi.types.RawChatId
import dev.inmo.tgbotapi.types.UserId
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.ReferenceOption
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.jdbc.Database
import kotlin.reflect.KClass

/**
 * Exposed table that stores the recorded lifecycle entries for each suggestion.
 *
 * @property database Database containing the history table.
 * @param suggestionIdColumnReference ID column in the parent suggestions table.
 */
internal class ExposedStatusesRepo(
    override val database: Database,
    suggestionIdColumnReference: Column<String>
) : ExposedRepo, Table(name = "suggestions_statuses") {
    /** Owning suggestion ID, with parent updates and deletions cascading to this row. */
    val suggestionIdColumn = text("suggestion_id").references(suggestionIdColumnReference, ReferenceOption.CASCADE, ReferenceOption.CASCADE)

    /** Persisted numeric code for the [SuggestionStatus] variant. */
    val statusTypeColumn = byte("type")

    /** Telegram reviewer ID for a review outcome, nullable for other statuses. */
    val reviewerIdColumn = long("reviewer_id").nullable().default(null)

    /** Timestamp of the status entry in Unix milliseconds. */
    val dateTimeColumn = double("date_time")

    /**
     * Decodes the stored status code, timestamp, and reviewer ID.
     *
     * @throws IllegalStateException If the code resolves to a review outcome and the row lacks a reviewer ID.
     */
    val ResultRow.asObject
        get() = get(statusTypeColumn).status(
            DateTime(get(dateTimeColumn)),
            get(reviewerIdColumn) ?.let(::RawChatId) ?.let(::ChatId)
        )

    init {
        initTable()
    }

    /** Maps status variants to persisted byte codes and decodes stored codes. */
    companion object {
        /**
         * Encodes a concrete status type as its persisted byte code.
         *
         * @throws IllegalStateException For an unsupported status class.
         */
        fun KClass<out SuggestionStatus>.statusType(): Byte = when (this) {
            SuggestionStatus.Created::class -> 0
            SuggestionStatus.OnReview::class -> 1
            SuggestionStatus.Accepted::class -> 2
            SuggestionStatus.Banned::class -> 3
            SuggestionStatus.Rejected::class -> 4
            SuggestionStatus.Cancelled::class -> 5
            else -> error("Unexpected type of suggestion status")
        }.toByte()

        /** Returns the persisted byte code for the receiver's status variant. */
        fun SuggestionStatus.statusType(): Byte = (this::class).statusType()

        /**
         * Decodes a status code using the stored [dateTime] and [reviewerId].
         *
         * @return The status matching the code. Unknown codes resolve to [SuggestionStatus.Rejected].
         * @throws IllegalStateException If the decoded status requires a reviewer and [reviewerId] is `null`.
         */
        fun Byte.status(
            dateTime: DateTime,
            reviewerId: UserId?
        ) = when (this.toInt()) {
            0 -> SuggestionStatus.Created(dateTime)
            1 -> SuggestionStatus.OnReview(dateTime)
            2 -> SuggestionStatus.Accepted(reviewerId ?: error("Reviewer parameter is required for Accepted status"), dateTime)
            3 -> SuggestionStatus.Banned(reviewerId ?: error("Reviewer parameter is required for Banned status"), dateTime)
            4 -> SuggestionStatus.Rejected(reviewerId ?: error("Reviewer parameter is required for Rejected status"), dateTime)
            5 -> SuggestionStatus.Cancelled(dateTime)
            else -> SuggestionStatus.Rejected(reviewerId ?: error("Reviewer parameter is required for Rejected status"), dateTime)
        }
    }
}
