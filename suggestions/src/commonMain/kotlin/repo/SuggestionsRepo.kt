package dev.inmo.plagubot.suggestionsbot.suggestions.repo

import dev.inmo.micro_utils.repos.ReadCRUDRepo
import dev.inmo.micro_utils.repos.WriteCRUDRepo
import dev.inmo.micro_utils.repos.CRUDRepo
import dev.inmo.plagubot.suggestionsbot.suggestions.models.*
import korlibs.time.DateTime
import dev.inmo.tgbotapi.types.IdChatIdentifier
import dev.inmo.tgbotapi.types.MessageId
import dev.inmo.tgbotapi.types.UserId

import kotlinx.coroutines.flow.Flow


/** Reads registered suggestions, their Telegram message references, and status histories. */
interface ReadSuggestionsRepo : ReadCRUDRepo<RegisteredSuggestion, SuggestionId> {
    /**
     * Finds a suggestion from a source message identified by [chatId] and [messageId]. The chat may include a topic.
     *
     * @return A matching suggestion ID, or `null` if there is no stored match.
     */
    suspend fun getIdByChatAndMessage(chatId: IdChatIdentifier, messageId: MessageId): SuggestionId?

    /**
     * Reads one stored message reference for [suggestionId].
     *
     * @return The first content entry selected by the repository, or `null` if no content is stored.
     */
    suspend fun getFirstMessageInfo(suggestionId: SuggestionId): SuggestionContentInfo?

    /**
     * Reads the recorded lifecycle entries for [suggestionId].
     *
     * @return The stored history, or an empty list when no status is recorded.
     */
    suspend fun getSuggestionStatusesHistory(suggestionId: SuggestionId): List<SuggestionStatus>

    /**
     * Derives the current status of [suggestionId] from its history.
     *
     * @return The entry with the greatest [SuggestionStatus.dateTime], or `null` if the history is empty.
     */
    suspend fun getSuggestionStatus(suggestionId: SuggestionId): SuggestionStatus? = getSuggestionStatusesHistory(suggestionId).maxByOrNull {
        it.dateTime
    }

    /**
     * Looks up when [suggestionId] was created.
     *
     * @return The timestamp of the first [SuggestionStatus.Created] entry in the returned history, or `null` if absent.
     */
    suspend fun getSuggestionCreationTime(suggestionId: SuggestionId): DateTime? = getSuggestionStatusesHistory(suggestionId).firstOrNull {
        it is SuggestionStatus.Created
    } ?.dateTime

    /** Checks whether any stored suggestion by [userid] has a [SuggestionStatus.Banned] entry in its history. */
    suspend fun isUserHaveBannedSuggestions(userid: UserId): Boolean
}

/** Writes suggestions and tracks removals and lifecycle changes. */
interface WriteSuggestionsRepo : WriteCRUDRepo<RegisteredSuggestion, SuggestionId, NewSuggestion> {
    /** Emits snapshots of suggestions removed from the repository. */
    val removedPostsFlow: Flow<RegisteredSuggestion>

    /**
     * Requests that [status] be recorded for [suggestionId].
     *
     * @return The suggestion as read after the write, or `null` when no record is found.
     */
    suspend fun updateStatus(suggestionId: SuggestionId, status: SuggestionStatus): RegisteredSuggestion?
}

/** Combines suggestion CRUD with Telegram message lookups, status history, and status updates. */
interface SuggestionsRepo : CRUDRepo<RegisteredSuggestion, SuggestionId, NewSuggestion>, ReadSuggestionsRepo, WriteSuggestionsRepo {
}

