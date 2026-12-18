package dev.inmo.plagubot.suggestionsbot.suggestions.models

import dev.inmo.plagubot.suggestionsbot.common.MessageInfo
import dev.inmo.tgbotapi.extensions.utils.possiblyMediaGroupMessageOrNull
import dev.inmo.tgbotapi.libraries.resender.MessageMetaInfo
import dev.inmo.tgbotapi.libraries.resender.invoke
import dev.inmo.tgbotapi.types.FullChatIdentifierSerializer
import dev.inmo.tgbotapi.types.IdChatIdentifier
import dev.inmo.tgbotapi.types.message.abstracts.ContentMessage
import dev.inmo.tgbotapi.types.message.content.MediaGroupContent
import kotlinx.serialization.Serializable

/**
 * A reference to one Telegram message within a suggestion.
 *
 * @property messageMetaInfo Chat and message identifiers, including the topic and media group when present.
 * @property order Intended position of the message within the suggestion.
 */
@Serializable
data class SuggestionContentInfo(
    val messageMetaInfo: MessageMetaInfo,
    val order: Int
) {
    /** Creates suggestion content references from incoming Telegram messages. */
    companion object {
        /** Records one source [message] at [order]. */
        private fun generateFromMessage(message: ContentMessage<*>, order: Int) = SuggestionContentInfo(
            MessageMetaInfo(message),
            order
        )

        /**
         * Converts [message] into references to the individual messages that make up its content.
         *
         * @param baseOrder Position assigned to the first reference.
         * @return A reference for a standalone message, or one per media group member in group order with consecutive
         * positions starting at [baseOrder].
         */
        fun fromMessage(message: ContentMessage<*>, baseOrder: Int): List<SuggestionContentInfo> {
            val content = message.content

            return if (content is MediaGroupContent<*>) {
                content.group.mapIndexed { i, it ->
                    generateFromMessage(it.sourceMessage, i + baseOrder)
                }
            } else {
                listOf(generateFromMessage(message, baseOrder))
            }
        }
    }
}
