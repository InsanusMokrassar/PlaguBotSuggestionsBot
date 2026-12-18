package dev.inmo.plagubot.suggestionsbot.common

import dev.inmo.micro_utils.language_codes.IetfLang
import dev.inmo.tgbotapi.types.ChatIdentifier
import dev.inmo.tgbotapi.types.FullChatIdentifierSerializer
import dev.inmo.tgbotapi.types.IdChatIdentifier
import kotlinx.serialization.Serializable
import java.util.*

/**
 * Telegram chats and moderation language configured under `chats`.
 *
 * @property suggestionsChat Chat where moderators review incoming suggestions.
 * @property targetChat Chat where the bot publishes accepted suggestions.
 * @property cacheChat Chat used for intermediate copies of suggestion messages.
 * @property language Language for the moderation interface, defaulting to English.
 */
@Serializable
data class ChatsConfig(
    @Serializable(FullChatIdentifierSerializer::class)
    val suggestionsChat: IdChatIdentifier,
    @Serializable(FullChatIdentifierSerializer::class)
    val targetChat: IdChatIdentifier,
    @Serializable(FullChatIdentifierSerializer::class)
    val cacheChat: IdChatIdentifier,
    val language: IetfLang = IetfLang.English
) {
    /** JVM locale derived from the configured [language]. */
    val locale: Locale
        get() = language.locale

    /** Checks whether [chatId] equals [suggestionsChat], [targetChat], or [cacheChat]. */
    fun checkIsOfWorkChat(chatId: ChatIdentifier): Boolean {
        return chatId == suggestionsChat || chatId == targetChat || chatId == cacheChat
    }
}
