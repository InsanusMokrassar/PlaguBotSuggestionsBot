package dev.inmo.plagubot.suggestionsbot.reviews.models

import dev.inmo.plagubot.suggestionsbot.suggestions.models.SuggestionContentInfo
import dev.inmo.tgbotapi.types.FullChatIdentifierSerializer
import dev.inmo.tgbotapi.types.IdChatIdentifier
import dev.inmo.tgbotapi.types.MessageId
import kotlinx.serialization.Serializable

/**
 * Telegram message references for a review message and its associated suggestion message.
 *
 * @property chatId Chat and optional topic of the review message.
 * @property messageId Identifier of the review message in its chat.
 * @property suggestionChatId Chat and optional topic of the suggestion message.
 * @property suggestionMessageId Identifier of the suggestion message in its chat.
 */
@Serializable
data class ReviewContentInfo(
    @Serializable(FullChatIdentifierSerializer::class)
    val chatId: IdChatIdentifier,
    val messageId: MessageId,
    @Serializable(FullChatIdentifierSerializer::class)
    val suggestionChatId: IdChatIdentifier,
    val suggestionMessageId: MessageId,
)
