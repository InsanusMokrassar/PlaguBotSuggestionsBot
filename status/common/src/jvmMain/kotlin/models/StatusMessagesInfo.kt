package dev.inmo.plagubot.suggestionsbot.status.common.models

import dev.inmo.plagubot.suggestionsbot.common.MessageInfo
import kotlinx.serialization.Serializable

/**
 * Identifies the two Telegram status messages associated with a suggestion.
 *
 * @property admin Message displayed to moderators.
 * @property user Message displayed to the submitter.
 */
@Serializable
data class StatusMessagesInfo(
    val admin: MessageInfo,
    val user: MessageInfo
)
