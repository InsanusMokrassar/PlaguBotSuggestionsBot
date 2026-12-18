package dev.inmo.plagubot.suggestionsbot.status.common

import dev.inmo.plagubot.suggestionsbot.status.common.repo.StatusesRepo
import dev.inmo.plagubot.suggestionsbot.suggestions.models.SuggestionId
import dev.inmo.plagubot.suggestionsbot.suggestions.repo.SuggestionsRepo
import dev.inmo.tgbotapi.extensions.behaviour_builder.BehaviourContext
import dev.inmo.tgbotapi.types.ChatId
import dev.inmo.tgbotapi.types.IdChatIdentifier

/**
 * Base for the prototype that associates one status panel with each suggestion.
 *
 * @param statusesRepo Stores the Telegram message reference for each panel.
 * @param suggestionsRepo Supplies the suggestion when its panel reference is missing.
 */
abstract class BaseStatusFeature(
    private val statusesRepo: StatusesRepo,
    private val suggestionsRepo: SuggestionsRepo,
) : StatusFeature {
    /** Resolves the destination chat for the panel for [suggestionId]. */
    protected abstract suspend fun resolveStatusChatId(suggestionId: SuggestionId): IdChatIdentifier

    /** Looks up the panel reference and loads the suggestion when a panel needs to be created. */
    override suspend fun BehaviourContext.refreshStatus(suggestionId: SuggestionId) {
        val messageInfo = statusesRepo.get(suggestionId)

        if (messageInfo == null) {
            val suggestion = suggestionsRepo.getById(suggestionId) ?: return


        }
    }
}
