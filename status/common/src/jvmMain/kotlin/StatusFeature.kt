package dev.inmo.plagubot.suggestionsbot.status.common

import dev.inmo.plagubot.suggestionsbot.common.MessageInfo
import dev.inmo.plagubot.suggestionsbot.suggestions.models.SuggestionId
import dev.inmo.tgbotapi.extensions.behaviour_builder.BehaviourContext
import dev.inmo.tgbotapi.types.IdChatIdentifier
import dev.inmo.tgbotapi.types.MessageId
import dev.inmo.tgbotapi.types.buttons.InlineKeyboardButtons.InlineKeyboardButton

/** Refreshes a suggestion's status panel and resolves panel messages back to suggestions. */
interface StatusFeature {
    /** Contributes inline controls to a status panel. */
    interface ButtonsBuilder {
        /** Builds controls for [suggestionId], returning an empty list when there are none to add. */
        suspend fun BehaviourContext.createButtons(suggestionId: SuggestionId): List<InlineKeyboardButton>
    }

    /** Refreshes the panel for [suggestionId] in the current bot context. */
    suspend fun BehaviourContext.refreshStatus(suggestionId: SuggestionId)

    /** Resolves [messageInfo] to its suggestion, returning null for an unknown panel. */
    suspend fun resolveSuggestionId(messageInfo: MessageInfo): SuggestionId?

    /** Resolves a panel from its Telegram chat and message IDs. */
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
