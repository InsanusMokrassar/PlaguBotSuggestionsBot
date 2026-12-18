package dev.inmo.plagubot.suggestionsbot.status

import dev.inmo.plagubot.suggestionsbot.common.MessageInfo
import dev.inmo.plagubot.suggestionsbot.suggestions.models.SuggestionId
import dev.inmo.tgbotapi.extensions.behaviour_builder.BehaviourContext
import dev.inmo.tgbotapi.types.IdChatIdentifier
import dev.inmo.tgbotapi.types.MessageId
import dev.inmo.tgbotapi.types.buttons.InlineKeyboardButtons.InlineKeyboardButton

/** Refreshes moderator and submitter panels and resolves a panel back to its suggestion. */
interface StatusFeature {
    /** Contributes inline controls for each audience. */
    interface ButtonsBuilder {
        /** Builds moderator controls for [suggestionId], returning an empty list to omit the row. */
        suspend fun BehaviourContext.createButtonsForAdmin(suggestionId: SuggestionId): List<InlineKeyboardButton>

        /** Builds submitter controls for [suggestionId], returning an empty list to omit the row. */
        suspend fun BehaviourContext.createButtonsForUser(suggestionId: SuggestionId): List<InlineKeyboardButton>
    }

    /** Refreshes the panels for [suggestionId] in the current bot context. */
    suspend fun BehaviourContext.refreshStatus(suggestionId: SuggestionId)

    /** Resolves [messageInfo] to its suggestion, returning null for an unknown panel. */
    suspend fun resolveSuggestionId(messageInfo: MessageInfo): SuggestionId?

    /** Resolves either panel from its Telegram chat and message IDs. */
    suspend fun resolveSuggestionId(chatId: IdChatIdentifier, messageId: MessageId): SuggestionId? {
        return resolveSuggestionId(
            MessageInfo(chatId, messageId)
        )
    }

    /** Callback data reserved for refreshing panels for each audience. */
    companion object {
        /** Callback data for refreshing a moderator's panel. */
        const val REFRESH_KEY_ADMINS = "inline_buttons_suggestion_status_update_admin"

        /** Callback data for refreshing a submitter's panel. */
        const val REFRESH_KEY_USERS = "inline_buttons_suggestion_status_update_user"
    }
}
