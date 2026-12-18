package dev.inmo.plagubot.suggestionsbot.common

import dev.inmo.micro_utils.language_codes.IetfLang
import dev.inmo.micro_utils.repos.KeyValueRepo
import dev.inmo.micro_utils.repos.set
import dev.inmo.tgbotapi.types.IdChatIdentifier
import dev.inmo.tgbotapi.types.chat.User
import java.util.*

/** Repository of language codes keyed by Telegram user chat identifiers. */
typealias LanguagesRepo = KeyValueRepo<IdChatIdentifier, IetfLang>

/** Stores [user]'s reported language code, or the JVM default locale's tag when unavailable. */
suspend fun LanguagesRepo.update(user: User) {
    set(user.id, user.ietfLanguageCodeOrDefault)
}

/**
 * Resolves the language for [idChatIdentifier].
 *
 * @return The stored language code, or the JVM default locale's tag when the entry is missing.
 */
suspend fun LanguagesRepo.getOrDefault(idChatIdentifier: IdChatIdentifier) = get(
    idChatIdentifier
) ?: Locale.getDefault().ietfLanguageCode
