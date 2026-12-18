package dev.inmo.plagubot.suggestionsbot.suggestions.models

import dev.inmo.plagubot.suggestionsbot.common.MessageInfo

/** Builds a [MessageInfo] from the chat, message ID, and optional media group ID in [suggestionContentInfo]. */
operator fun MessageInfo.Companion.invoke(
    suggestionContentInfo: SuggestionContentInfo
) = MessageInfo(
    suggestionContentInfo.messageMetaInfo.chatId,
    suggestionContentInfo.messageMetaInfo.messageId,
    suggestionContentInfo.messageMetaInfo.group
)
