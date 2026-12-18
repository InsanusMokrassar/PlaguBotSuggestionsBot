package dev.inmo.plagubot.suggestionsbot.status.user.repo

import dev.inmo.micro_utils.repos.KeyValueRepo
import dev.inmo.plagubot.suggestionsbot.status.user.models.StatusMessagesInfo
import dev.inmo.plagubot.suggestionsbot.suggestions.models.SuggestionId
import dev.inmo.tgbotapi.types.IdChatIdentifier
import dev.inmo.tgbotapi.types.MessageId

/** Stores the moderator and submitter status panel references for each suggestion. */
internal interface StatusesRepo : KeyValueRepo<SuggestionId, StatusMessagesInfo> {
    /** Returns the suggestion for either matching panel, or null for an unknown message. */
    suspend fun getSuggestionIdWithMessage(chatId: IdChatIdentifier, messageId: MessageId): SuggestionId?
}
