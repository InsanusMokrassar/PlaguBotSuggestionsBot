package dev.inmo.plagubot.suggestionsbot.common

import dev.inmo.tgbotapi.extensions.utils.possiblyMediaGroupMessageOrNull
import dev.inmo.tgbotapi.types.IdChatIdentifier
import dev.inmo.tgbotapi.types.MediaGroupId
import dev.inmo.tgbotapi.types.MessageId
import dev.inmo.tgbotapi.types.message.abstracts.Message
import kotlinx.serialization.Serializable

/**
 * Serializable reference to a Telegram message.
 *
 * @property chatId Identifier of the chat containing the message.
 * @property messageId Message identifier within [chatId].
 * @property group Optional identifier of the message's media group.
 */
@Serializable
data class MessageInfo(
    val chatId: IdChatIdentifier,
    val messageId: MessageId,
    val group: MediaGroupId? = null
)

/** Builds a reference to [message], including its media group identifier when available. */
operator fun MessageInfo.Companion.invoke(
    message: Message
) = MessageInfo(message.chat.id, message.messageId, message.possiblyMediaGroupMessageOrNull() ?.mediaGroupId)
