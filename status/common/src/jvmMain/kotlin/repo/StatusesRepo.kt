package dev.inmo.plagubot.suggestionsbot.status.common.repo

import dev.inmo.micro_utils.repos.KeyValueRepo
import dev.inmo.plagubot.suggestionsbot.common.MessageInfo
import dev.inmo.plagubot.suggestionsbot.status.common.models.StatusMessagesInfo
import dev.inmo.plagubot.suggestionsbot.suggestions.models.SuggestionId
import dev.inmo.tgbotapi.types.IdChatIdentifier
import dev.inmo.tgbotapi.types.MessageId

/** Stores one status panel reference for each suggestion. */
interface StatusesRepo : KeyValueRepo<SuggestionId, MessageInfo> {
    /** Returns the suggestion for the given Telegram panel, or null for an unknown message. */
    suspend fun getSuggestionIdWithMessage(chatId: IdChatIdentifier, messageId: MessageId): SuggestionId?
}
