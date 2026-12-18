package dev.inmo.plagubot.suggestionsbot.reviews

import korlibs.time.DateTime
import dev.inmo.micro_utils.coroutines.launchSafelyWithoutExceptions
import dev.inmo.micro_utils.coroutines.runCatchingSafely
import dev.inmo.micro_utils.coroutines.subscribeSafelyWithoutExceptions
import dev.inmo.micro_utils.fsm.common.State
import dev.inmo.micro_utils.koin.singleWithBinds
import dev.inmo.micro_utils.pagination.utils.doForAllWithNextPaging
import dev.inmo.micro_utils.repos.set
import dev.inmo.micro_utils.repos.unset
import dev.inmo.plagubot.Plugin
import dev.inmo.plagubot.suggestionsbot.common.ChatsConfig
import dev.inmo.plagubot.suggestionsbot.common.ReviewsStrings
import dev.inmo.plagubot.suggestionsbot.common.localized
import dev.inmo.plagubot.suggestionsbot.reviews.repo.ExposedReviewMessagesInfo
import dev.inmo.plagubot.suggestionsbot.suggestions.exposed.SuggestionsMessageMetaInfosExposedRepo
import dev.inmo.plagubot.suggestionsbot.suggestions.models.RegisteredSuggestion
import dev.inmo.plagubot.suggestionsbot.suggestions.models.SuggestionStatus
import dev.inmo.plagubot.suggestionsbot.suggestions.repo.SuggestionsRepo
import dev.inmo.tgbotapi.extensions.api.chat.get.getChat
import dev.inmo.tgbotapi.extensions.api.delete
import dev.inmo.tgbotapi.extensions.api.edit.edit
import dev.inmo.tgbotapi.extensions.api.send.reply
import dev.inmo.tgbotapi.extensions.behaviour_builder.BehaviourContext
import dev.inmo.tgbotapi.extensions.behaviour_builder.BehaviourContextWithFSM
import dev.inmo.tgbotapi.extensions.behaviour_builder.triggers_handling.onMessageDataCallbackQuery
import dev.inmo.tgbotapi.extensions.utils.privateChatOrNull
import dev.inmo.tgbotapi.extensions.utils.types.buttons.dataButton
import dev.inmo.tgbotapi.extensions.utils.types.buttons.flatInlineKeyboard
import dev.inmo.tgbotapi.libraries.resender.MessageMetaInfo
import dev.inmo.tgbotapi.libraries.resender.MessagesResender
import dev.inmo.tgbotapi.libraries.resender.invoke
import dev.inmo.tgbotapi.types.chat.PrivateChat
import dev.inmo.tgbotapi.types.message.textsources.linkTextSource
import dev.inmo.tgbotapi.types.message.textsources.mentionTextSource
import dev.inmo.tgbotapi.utils.buildEntities
import dev.inmo.tgbotapi.types.queries.callback.MessageCallbackQuery
import dev.inmo.tgbotapi.types.userLink
import dev.inmo.tgbotapi.utils.underline
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.koin.core.Koin
import org.koin.core.module.Module
import org.koin.core.qualifier.named

/** Presents suggestions for moderation and handles review actions. */
object Plugin : Plugin {
    /** Qualifies the repository that links review panels to suggestions. */
    private val ReviewsSuggestionsMessageMetaInfosExposedRepoQualifier = named("ReviewsSuggestionsMessageMetaInfosExposedRepoQualifier")

    /**
     * Controls which review actions ask for confirmation. The plugin requires a `reviews` object
     * and uses the defaults for any omitted fields.
     *
     * @property acceptRequireApprove Whether accepting a suggestion requires confirmation.
     * @property banRequireApprove Whether banning the submitter requires confirmation.
     * @property rejectRequireApprove Whether rejecting a suggestion requires confirmation.
     */
    @Serializable
    private data class Config(
        val acceptRequireApprove: Boolean = false,
        val banRequireApprove: Boolean = true,
        val rejectRequireApprove: Boolean = true,
    )

    /** Display name with the last name first when available. */
    private val PrivateChat.name
        get() = "${lastName.takeIf { it.isNotEmpty() } ?.let { "$it " } ?: ""}${firstName}"

    /** Registers review message repositories and binds the settings from the `reviews` object. */
    override fun Module.setupDI(params: JsonObject) {
        singleWithBinds {
            ExposedReviewMessagesInfo(get())
        }
        single(ReviewsSuggestionsMessageMetaInfosExposedRepoQualifier) {
            SuggestionsMessageMetaInfosExposedRepo(get(), "reviews_suggestions_messages")
        }
        single {
            params["reviews"] ?.let {
                get<Json>().decodeFromJsonElement(Config.serializer(), it)
            } ?: Config()
        }
    }

    /**
     * Registers accept, ban and reject callbacks in the configured review chat and records the callback
     * sender as the reviewer. Renders localized panels and attempts to resend stored suggestions that
     * lack a recorded panel at startup.
     *
     * @param koin Supplies the chat configuration, review settings, resender and repositories.
     */
    override suspend fun BehaviourContextWithFSM<State>.setupBotPlugin(koin: Koin) {
        val suggestionsRepo = koin.get<SuggestionsRepo>()
        val publisher = koin.get<MessagesResender>()
        val chatsConfig = koin.get<ChatsConfig>()
        val suggestionsMessagesRepo = koin.get<SuggestionsMessageMetaInfosExposedRepo>(ReviewsSuggestionsMessageMetaInfosExposedRepoQualifier)
        val config = koin.get<Config>()

        val acceptButtonData = "review_accept"
        val rejectButtonData = "review_reject"
        val banButtonData = "review_ban"
        val cancelButtonData = "cancel"

        /**
         * Shows the submitter, attribution choice and current status in the saved review panel.
         * Creating a panel replies to a resent message, records the new panel's message reference,
         * and requests [SuggestionStatus.OnReview].
         *
         * @param firstMetaInfo Message to reply to when creating a new panel.
         * @return Panel metadata, or null when both the saved panel and reply target are missing.
         */
        suspend fun BehaviourContext.updateSuggestionPanel(
            suggestion: RegisteredSuggestion,
            firstMetaInfo: MessageMetaInfo?
        ): MessageMetaInfo? {
            val managementMessage: MessageMetaInfo? = suggestionsMessagesRepo.get(suggestion.id)
            val user = runCatchingSafely {
                getChat(suggestion.user).privateChatOrNull()
            }.getOrNull()
            val statusString = suggestion.status.titleResource.localized(locale = chatsConfig.locale)

            val entities = buildEntities {
                underline(statusString) + "\n\n"

                when {
                    user == null -> {
                        +linkTextSource(
                            text = ReviewsStrings.defaultUserName.localized(locale = chatsConfig.locale),
                            url = suggestion.user.userLink,
                        )
                    }
                    user.username == null -> {
                        +linkTextSource(user.name, suggestion.user.chatId.userLink)
                    }
                    else -> {
                        user.username ?.let {
                            +mentionTextSource(it)
                        } ?: +linkTextSource(user.name, suggestion.user.chatId.userLink)
                    }
                }

                +ReviewsStrings.statusMessageSuggestedPart.localized(locale = chatsConfig.locale)
                if (suggestion.isAnonymous) {
                    underline(text = ReviewsStrings.statusMessageAnonymouslyPart.localized(locale = chatsConfig.locale))
                } else {
                    underline(text = ReviewsStrings.statusMessageNotAnonymouslyPart.localized(locale = chatsConfig.locale))
                }
            }

            val replyMarkup = when (suggestion.status) {
                is SuggestionStatus.Created,
                is SuggestionStatus.OnReview -> flatInlineKeyboard {
                    dataButton(
                        text = ReviewsStrings.buttonTextAccept.localized(locale = chatsConfig.locale),
                        data = acceptButtonData,
                    )
                    dataButton(
                        text = ReviewsStrings.buttonTextBan.localized(locale = chatsConfig.locale),
                        data = banButtonData,
                    )
                    dataButton(
                        text = ReviewsStrings.buttonTextReject.localized(locale = chatsConfig.locale),
                        data = rejectButtonData,
                    )
                }
                is SuggestionStatus.Done -> null
            }

            return when {
                managementMessage != null -> {
                    edit(
                        managementMessage.chatId,
                        managementMessage.messageId,
                        entities = entities,
                        replyMarkup = replyMarkup
                    )
                    managementMessage
                }
                firstMetaInfo != null -> {
                    reply(
                        firstMetaInfo.chatId,
                        firstMetaInfo.messageId,
                        entities = entities,
                        replyMarkup = replyMarkup
                    ).let {
                        MessageMetaInfo(it).also {
                            suggestionsMessagesRepo.set(suggestion.id, it)
                            suggestionsRepo.updateStatus(suggestion.id, SuggestionStatus.OnReview(DateTime.now()))
                        }
                    }
                }
                else -> null
            }
        }

        /**
         * Resends the suggestion to the review chat and uses the first returned message as the panel's reply target.
         *
         * @throws NoSuchElementException If the resender returns no messages.
         */
        suspend fun initSuggestionMessage(suggestion: RegisteredSuggestion) {
            val sent = publisher.resend(
                chatsConfig.suggestionsChat,
                suggestion.content.map { it.messageMetaInfo }
            )
            updateSuggestionPanel(
                suggestion = suggestion,
                firstMetaInfo = sent.first().second
            )
        }

        suggestionsRepo.newObjectsFlow.subscribeSafelyWithoutExceptions(this) { suggestion ->
            initSuggestionMessage(suggestion)
        }

        suggestionsRepo.updatedObjectsFlow.subscribeSafelyWithoutExceptions(this) {
            updateSuggestionPanel(it, null)
        }

        launchSafelyWithoutExceptions {
            doForAllWithNextPaging {
                suggestionsRepo.getByPagination(it).also {
                    it.results.forEach {
                        if (suggestionsMessagesRepo.contains(it.id)) {
                            return@forEach
                        }

                        launchSafelyWithoutExceptions {
                            initSuggestionMessage(it)
                        }
                    }
                }
            }
        }

        /** Displays the confirmation prompt with controls to confirm the action or return to review. */
        suspend fun BehaviourContext.approveSuggestionPanel(
            approveText: String,
            approveButtonText: String,
            approveButtonData: String,
            managementMessageMetaInfo: MessageMetaInfo
        ) {
            edit(
                managementMessageMetaInfo.chatId,
                managementMessageMetaInfo.messageId,
                approveText,
                replyMarkup = flatInlineKeyboard {
                    dataButton(approveButtonText, approveButtonData)
                    dataButton(
                        text = ReviewsStrings.buttonTextCancel.localized(locale = chatsConfig.locale),
                        data = cancelButtonData,
                    )
                }
            )
        }

        /**
         * Registers a review action in the configured review chat. Looks up the suggestion from the panel
         * message before applying the action and attempts to remove panels for missing suggestions.
         *
         * @param data Callback data for the action button.
         * @param approveTextAndButton Prompt and confirmation button label, or null to run the action directly.
         * @param block Action to apply to the resolved suggestion with the callback as receiver.
         */
        suspend fun registerCompleteMessageDataCallbackQueryTrigger(
            data: String,
            approveTextAndButton: Pair<String, String>?,
            block: suspend MessageCallbackQuery.(RegisteredSuggestion) -> Unit
        ) {
            val approveData = "${data}_approve"
            onMessageDataCallbackQuery(
                approveTextAndButton ?.let {
                    Regex(approveData)
                } ?: Regex("($data)|($approveData)"),
                initialFilter = { it.message.chat.id == chatsConfig.suggestionsChat }
            ) {
                val suggestionId = suggestionsMessagesRepo.getSuggestionId(
                    it.message.chat.id,
                    it.message.messageId
                ) ?: return@onMessageDataCallbackQuery

                val suggestion = suggestionsRepo.getById(suggestionId)

                if (suggestion == null) {
                    runCatchingSafely {
                        delete(it.message)
                    }
                    suggestionsMessagesRepo.unset(suggestionId)
                } else {
                    it.block(suggestion)
                }
            }

            approveTextAndButton ?.let {
                onMessageDataCallbackQuery(
                    data,
                    initialFilter = { it.message.chat.id == chatsConfig.suggestionsChat }
                ) {
                    approveSuggestionPanel(
                        approveTextAndButton.first,
                        approveTextAndButton.second,
                        approveData,
                        MessageMetaInfo(it.message)
                    )
                }
            }
        }
        onMessageDataCallbackQuery(
            cancelButtonData,
            initialFilter = { it.message.chat.id == chatsConfig.suggestionsChat }
        ) {
            val suggestionId = suggestionsMessagesRepo.getSuggestionId(
                it.message.chat.id,
                it.message.messageId
            ) ?: return@onMessageDataCallbackQuery

            updateSuggestionPanel(
                suggestionsRepo.getById(suggestionId) ?: return@onMessageDataCallbackQuery,
                null
            )
        }

        registerCompleteMessageDataCallbackQueryTrigger(
            data = acceptButtonData,
            approveTextAndButton = Pair(
                first = ReviewsStrings.approveTextAccept.localized(locale = chatsConfig.locale),
                second = ReviewsStrings.buttonTextAccept.localized(locale = chatsConfig.locale),
            ).takeIf {
                config.acceptRequireApprove
            },
        ) {
            suggestionsRepo.updateStatus(
                it.id,
                SuggestionStatus.Accepted(
                    user.id,
                    DateTime.now()
                )
            )
        }

        registerCompleteMessageDataCallbackQueryTrigger(
            data = banButtonData,
            approveTextAndButton = Pair(
                first = ReviewsStrings.approveTextBan.localized(locale = chatsConfig.locale),
                second = ReviewsStrings.buttonTextBan.localized(locale = chatsConfig.locale),
            ).takeIf {
                config.banRequireApprove
            },
        ) {
            suggestionsRepo.updateStatus(
                it.id,
                SuggestionStatus.Banned(
                    user.id,
                    DateTime.now()
                )
            )
        }

        registerCompleteMessageDataCallbackQueryTrigger(
            data = rejectButtonData,
            approveTextAndButton = Pair(
                first = ReviewsStrings.approveTextReject.localized(locale = chatsConfig.locale),
                second = ReviewsStrings.buttonTextReject.localized(locale = chatsConfig.locale),
            ).takeIf {
                config.rejectRequireApprove
            },
        ) {
            suggestionsRepo.updateStatus(
                it.id,
                SuggestionStatus.Rejected(
                    user.id,
                    DateTime.now()
                )
            )
        }
    }
}
