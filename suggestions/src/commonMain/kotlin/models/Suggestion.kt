package dev.inmo.plagubot.suggestionsbot.suggestions.models

import korlibs.time.DateTime
import dev.inmo.tgbotapi.types.UserId
import kotlinx.serialization.Serializable

/** A Telegram user's submission shared by repository inputs and stored records. */
@Serializable
sealed interface Suggestion {
    /** Telegram ID of the submitting user. */
    val user: UserId

    /** Whether the author requested anonymous attribution for publication. */
    val isAnonymous: Boolean

    /** Lifecycle status carried by this suggestion. */
    val status: SuggestionStatus

    /** References to the Telegram messages that make up the suggestion. */
    val content: List<SuggestionContentInfo>
}

/**
 * Submission data accepted when creating or updating a suggestion.
 *
 * @property status Initial lifecycle status when registering the suggestion.
 * @property user Telegram ID of the author.
 * @property isAnonymous Whether the author requested anonymous attribution for publication.
 * @property content Message references with their intended order.
 */
@Serializable
data class NewSuggestion(
    override val status: SuggestionStatus,
    override val user: UserId,
    override val isAnonymous: Boolean,
    override val content: List<SuggestionContentInfo>
) : Suggestion

/**
 * A stored suggestion with its assigned identifier.
 *
 * @property id Identifier used to retrieve the suggestion and associate workflow messages with it.
 * @property status Lifecycle status loaded for this record.
 * @property user Telegram ID of the author.
 * @property isAnonymous Whether the author requested anonymous attribution for publication.
 * @property content Message references with their intended order.
 */
@Serializable
data class RegisteredSuggestion(
    val id: SuggestionId,
    override val status: SuggestionStatus,
    override val user: UserId,
    override val isAnonymous: Boolean,
    override val content: List<SuggestionContentInfo>
) : Suggestion
