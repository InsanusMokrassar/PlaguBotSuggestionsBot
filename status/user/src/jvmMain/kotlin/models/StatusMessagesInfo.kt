package dev.inmo.plagubot.suggestionsbot.status.user.models

import dev.inmo.plagubot.suggestionsbot.common.MessageInfo
import kotlinx.serialization.Serializable

/**
 * Identifies the moderator and submitter status panels for one suggestion.
 *
 * @property admin Telegram message displayed to moderators.
 * @property user Telegram message displayed to the submitter.
 */
@Serializable
data class StatusMessagesInfo(
    val admin: MessageInfo,
    val user: MessageInfo
)
