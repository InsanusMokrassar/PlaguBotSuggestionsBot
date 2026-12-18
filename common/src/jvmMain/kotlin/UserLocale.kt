package dev.inmo.plagubot.suggestionsbot.common

import dev.inmo.micro_utils.language_codes.IetfLang
import dev.inmo.micro_utils.strings.StringResource
import dev.inmo.tgbotapi.extensions.utils.commonUserOrNull
import dev.inmo.tgbotapi.extensions.utils.userOrNull
import dev.inmo.tgbotapi.types.chat.PrivateChat
import dev.inmo.tgbotapi.types.chat.User
import dev.inmo.tgbotapi.types.javaLocale
import java.util.*

/** Language code reported by the Telegram user, or the JVM default locale's tag when unavailable. */
val User?.ietfLanguageCodeOrDefault: IetfLang
    get() = this?.commonUserOrNull()?.ietfLanguageCode ?: IetfLang(Locale.getDefault().toLanguageTag())

/** Language code of the private chat's user, or the JVM default locale's tag when unavailable. */
val PrivateChat?.ietfLanguageCodeOrDefault: IetfLang
    get() = this?.userOrNull().ietfLanguageCodeOrDefault

/** JVM locale derived from the user's language code, with the JVM default language as a fallback. */
val User?.locale: Locale
    get() = ietfLanguageCodeOrDefault.javaLocale() ?: Locale.getDefault()

/** JVM locale of the private chat's user, with the JVM default language as a fallback. */
val PrivateChat?.locale: Locale
    get() = this?.userOrNull().locale

/** JVM locale created from this IETF language tag. */
val IetfLang.locale: Locale
    get() = Locale.forLanguageTag(code)

/** IETF language code obtained from this locale's language tag. */
val Locale.ietfLanguageCode: IetfLang
    get() = IetfLang(toLanguageTag())

/**
 * Resolves a bot string by language, including locales with a region or script.
 * An unsupported language uses the default text. Omitting [locale] uses the JVM default locale.
 */
fun StringResource.localized(locale: Locale = Locale.getDefault()): String =
    translation(languageCode = IetfLang(code = locale.language))
