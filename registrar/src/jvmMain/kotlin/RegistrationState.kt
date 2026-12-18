package dev.inmo.plagubot.suggestionsbot.registrar

import dev.inmo.micro_utils.fsm.common.State
import dev.inmo.micro_utils.language_codes.IetfLang
import dev.inmo.micro_utils.language_codes.IetfLanguageCode
import dev.inmo.plagubot.suggestionsbot.common.ietfLanguageCode
import dev.inmo.plagubot.suggestionsbot.common.locale
import dev.inmo.plagubot.suggestionsbot.suggestions.models.SuggestionContentInfo
import dev.inmo.tgbotapi.types.IdChatIdentifier
import dev.inmo.tgbotapi.types.UserId
import kotlinx.serialization.Serializable
import java.util.Locale

/** State carried between steps of suggestion registration in a private chat. */
interface RegistrationState : State {
    /** Chat that owns the registration chain. */
    override val context: IdChatIdentifier

    /** Whether the submitter selected anonymous attribution. */
    val isAnonymous: Boolean

    /** Language code used for registration prompts. */
    val languageCode: IetfLang

    /** Locale derived from [languageCode] for localizing prompts. */
    val locale: Locale
        get() = languageCode.locale

    /**
     * Draft that collects references to Telegram messages until the submitter finishes or cancels.
     *
     * @property context Submitter's private chat ID.
     * @property messages Content collected so far.
     * @property isAnonymous Current attribution choice.
     * @property languageCode Language captured at the start of registration.
     */
    @Serializable
    data class InProcess(
        override val context: UserId,
        val messages: List<SuggestionContentInfo>,
        override val isAnonymous: Boolean = false,
        override val languageCode: IetfLang = Locale.getDefault().ietfLanguageCode
    ) : RegistrationState

    /**
     * Final registration step. A draft with content is saved and an empty draft is treated as cancelled.
     *
     * @property context Submitter's private chat ID.
     * @property messages Content references to save, or an empty list to cancel registration.
     * @property isAnonymous Attribution choice to record with the suggestion.
     * @property languageCode Language for the cancellation message.
     */
    @Serializable
    data class Finish(
        override val context: UserId,
        val messages: List<SuggestionContentInfo>,
        override val isAnonymous: Boolean,
        override val languageCode: IetfLang = Locale.getDefault().ietfLanguageCode,
    ) : RegistrationState
}
