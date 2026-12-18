package dev.inmo.plagubot.suggestionsbot.registrar

import korlibs.time.DateTime
import dev.inmo.micro_utils.coroutines.firstOf
import dev.inmo.micro_utils.coroutines.runCatchingSafely
import dev.inmo.micro_utils.coroutines.subscribeSafelyWithoutExceptions
import dev.inmo.micro_utils.fsm.common.State
import dev.inmo.micro_utils.koin.singleWithRandomQualifierAndBinds
import dev.inmo.micro_utils.repos.create
import dev.inmo.micro_utils.repos.set
import dev.inmo.plagubot.Plugin
import dev.inmo.plagubot.plugins.inline.queries.models.Format
import dev.inmo.plagubot.plugins.inline.queries.models.OfferTemplate
import dev.inmo.plagubot.plugins.inline.queries.repos.InlineTemplatesRepo
import dev.inmo.plagubot.suggestionsbot.suggestions.models.NewSuggestion
import dev.inmo.plagubot.suggestionsbot.suggestions.models.SuggestionContentInfo
import dev.inmo.plagubot.suggestionsbot.suggestions.models.SuggestionStatus
import dev.inmo.plagubot.suggestionsbot.suggestions.repo.SuggestionsRepo
import dev.inmo.tgbotapi.extensions.api.answers.answer
import dev.inmo.tgbotapi.extensions.api.delete
import dev.inmo.tgbotapi.extensions.api.edit.edit
import dev.inmo.tgbotapi.extensions.api.send.send
import dev.inmo.tgbotapi.extensions.behaviour_builder.BehaviourContextWithFSM
import dev.inmo.tgbotapi.extensions.behaviour_builder.expectations.waitMessageDataCallbackQuery
import dev.inmo.tgbotapi.extensions.behaviour_builder.expectations.waitTextMessage
import dev.inmo.tgbotapi.extensions.behaviour_builder.strictlyOn
import dev.inmo.tgbotapi.extensions.behaviour_builder.triggers_handling.CommonMessageFilter
import dev.inmo.tgbotapi.extensions.behaviour_builder.triggers_handling.onCommand
import dev.inmo.tgbotapi.extensions.behaviour_builder.triggers_handling.onContentMessage
import dev.inmo.tgbotapi.extensions.behaviour_builder.utils.not
import dev.inmo.tgbotapi.extensions.behaviour_builder.utils.times
import dev.inmo.tgbotapi.extensions.utils.extensions.sameChat
import dev.inmo.tgbotapi.extensions.utils.extensions.sameMessage
import dev.inmo.tgbotapi.extensions.utils.textContentOrNull
import dev.inmo.tgbotapi.extensions.utils.types.buttons.dataButton
import dev.inmo.tgbotapi.extensions.utils.types.buttons.flatInlineKeyboard
import dev.inmo.tgbotapi.extensions.utils.withContentOrNull
import dev.inmo.tgbotapi.types.chat.PrivateChat
import dev.inmo.tgbotapi.types.message.abstracts.ContentMessage
import dev.inmo.tgbotapi.types.message.content.MessageContent
import dev.inmo.tgbotapi.types.message.content.TextContent
import dev.inmo.tgbotapi.types.message.textsources.BotCommandTextSource
import dev.inmo.tgbotapi.types.toChatId
import dev.inmo.tgbotapi.utils.buildEntities
import dev.inmo.tgbotapi.utils.regular
import dev.inmo.plagubot.suggestionsbot.common.ChatsConfig
import dev.inmo.plagubot.suggestionsbot.common.RegistrarStrings
import dev.inmo.plagubot.suggestionsbot.common.StartChainConflictSolver
import dev.inmo.plagubot.suggestionsbot.common.getOrDefault
import dev.inmo.plagubot.suggestionsbot.common.ietfLanguageCodeOrDefault
import dev.inmo.plagubot.suggestionsbot.common.languagesRepo
import dev.inmo.plagubot.suggestionsbot.common.locale
import dev.inmo.plagubot.suggestionsbot.common.localized
import dev.inmo.plagubot.suggestionsbot.common.update
import dev.inmo.plagubot.suggestionsbot.suggestions.exposed.SuggestionsMessageMetaInfosExposedRepo
import dev.inmo.plagubot.suggestionsbot.suggestions.models.RegisteredSuggestion
import dev.inmo.tgbotapi.extensions.api.chat.get.getChat
import dev.inmo.tgbotapi.extensions.api.send.reply
import dev.inmo.tgbotapi.extensions.behaviour_builder.BehaviourContext
import dev.inmo.tgbotapi.extensions.behaviour_builder.expectations.waitAnyContentMessage
import dev.inmo.tgbotapi.extensions.behaviour_builder.triggers_handling.onMessageDataCallbackQuery
import dev.inmo.tgbotapi.extensions.utils.privateChatOrNull
import dev.inmo.tgbotapi.extensions.utils.userOrNull
import dev.inmo.tgbotapi.extensions.utils.whenFromUser
import dev.inmo.tgbotapi.libraries.resender.MessageMetaInfo
import dev.inmo.tgbotapi.libraries.resender.invoke
import dev.inmo.tgbotapi.types.ReplyParameters
import dev.inmo.tgbotapi.utils.bold
import dev.inmo.tgbotapi.utils.underline
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.serialization.json.JsonObject
import org.koin.core.Koin
import org.koin.core.module.Module
import org.koin.core.qualifier.named

/** Collects suggestions from users and maintains their localized status panels. */
object Plugin : Plugin {
    /** Qualifies the repository that stores submitters' status panel references. */
    private val RegistrarSuggestionsMessageMetaInfosExposedRepoQualifier = named("RegistrarSuggestionsMessageMetaInfosExposedRepoQualifier")

    /** Registers status panel storage and keeps a new registration from replacing an active draft. */
    override fun Module.setupDI(params: JsonObject) {
        single(RegistrarSuggestionsMessageMetaInfosExposedRepoQualifier) {
            SuggestionsMessageMetaInfosExposedRepo(get(), "registrar_suggestions_messages")
        }
        singleWithRandomQualifierAndBinds {
            StartChainConflictSolver { old, new ->
                if (old is RegistrationState.InProcess && new is RegistrationState.InProcess) {
                    false
                } else {
                    null
                }
            }
        }
    }

    /**
     * Starts drafts from `/start_suggestion` or content messages in private chats. Work chats and users
     * with banned suggestions are excluded. Submitters can finish or cancel drafts via the prompt or
     * commands. The bot uses their stored language and updates status panels as suggestions change.
     *
     * @param koin Supplies the suggestion and language repositories.
     */
    override suspend fun BehaviourContextWithFSM<State>.setupBotPlugin(koin: Koin) {
        val chatsConfig = koin.get<ChatsConfig>()
        val suggestionsRepo = koin.get<SuggestionsRepo>()
        val suggestionsMessagesRepo = koin.get<SuggestionsMessageMetaInfosExposedRepo>(RegistrarSuggestionsMessageMetaInfosExposedRepoQualifier)
        val languagesRepo = koin.languagesRepo

        val cancelButtonData = "cancel"

        /**
         * Updates the localized panel or creates it as a reply to the first submission message.
         * Creating a panel records its message reference and requests [SuggestionStatus.OnReview].
         *
         * @param firstMetaInfo Identifies the message to reply to when creating a panel.
         * @return Metadata for the panel, or null when the panel has no message to update or reply to.
         */
        suspend fun BehaviourContext.updateSuggestionPanel(
            suggestion: RegisteredSuggestion,
            firstMetaInfo: MessageMetaInfo?,
        ): MessageMetaInfo? {
            val managementMessage: MessageMetaInfo? = suggestionsMessagesRepo.get(suggestion.id)
            val locale = languagesRepo.getOrDefault(suggestion.user).locale
            val statusString = when (suggestion.status) {
                is SuggestionStatus.Created,
                is SuggestionStatus.OnReview,
                is SuggestionStatus.Cancelled -> suggestion.status.titleResource.localized(locale = locale)
                is SuggestionStatus.Reviewed -> SuggestionStatus.Reviewed.titleResource.localized(locale = locale)
            }

            val entities = buildEntities {
                underline(statusString) + "\n\n"
                regular(text = RegistrarStrings.youSuggestedText.localized(locale = locale))
                if (suggestion.isAnonymous) {
                    underline(text = RegistrarStrings.anonymouslyText.localized(locale = locale))
                } else {
                    underline(text = RegistrarStrings.nonAnonymouslyText.localized(locale = locale))
                }
            }

            val replyMarkup = when (suggestion.status) {
                is SuggestionStatus.Created,
                is SuggestionStatus.OnReview -> flatInlineKeyboard {
                    dataButton(
                        text = RegistrarStrings.cancelButtonText.localized(locale = locale),
                        data = cancelButtonData,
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

        /** Uses the message with the lowest content order as the reply target for the submitter's panel. */
        suspend fun initSuggestionMessage(suggestion: RegisteredSuggestion) {
            updateSuggestionPanel(
                suggestion = suggestion,
                firstMetaInfo = suggestion.content.minBy { it.order }.messageMetaInfo
            )
        }

        suggestionsRepo.newObjectsFlow.subscribeSafelyWithoutExceptions(koin.get()) {
            initSuggestionMessage(it)
        }
        suggestionsRepo.updatedObjectsFlow.subscribeSafelyWithoutExceptions(koin.get()) {
            updateSuggestionPanel(it, null)
        }
        suggestionsRepo.deletedObjectsIdsFlow.subscribeSafelyWithoutExceptions(koin.get()) {
            suggestionsMessagesRepo.get(it) ?.let {
                edit(
                    chatId = it.chatId,
                    messageId = it.messageId,
                    text = RegistrarStrings.suggestionRemoved.localized(),
                )
            }
        }

        onMessageDataCallbackQuery(cancelButtonData) {
            languagesRepo.update(it.user)
            val suggestionId = suggestionsMessagesRepo.getSuggestionId(it.message.chat.id, it.message.messageId) ?: let { _ ->
                return@onMessageDataCallbackQuery
            }

            suggestionsRepo.updateStatus(suggestionId, SuggestionStatus.Cancelled(DateTime.now()))
        }

        strictlyOn { state: RegistrationState.InProcess ->
            var state = state.copy()
            val buttonUuid = "finish"
            val cancelUuid = "cancel"
            val toggleAnonymousUuid = "toggleAnon"

            /** Builds localized cancel and attribution controls, with a finish button once the draft has content. */
            fun buildKeyboard() = flatInlineKeyboard {
                if (state.messages.isNotEmpty()) {
                    dataButton(
                        text = RegistrarStrings.finishPostCreatingButtonText.localized(locale = state.locale),
                        data = buttonUuid,
                    )
                }
                dataButton(
                    text = RegistrarStrings.cancelButtonText.localized(locale = state.locale),
                    data = cancelUuid,
                )
                dataButton(
                    text = if (state.isAnonymous) {
                        RegistrarStrings.anonymousPostCreatingButtonText.localized(locale = state.locale)
                    } else {
                        RegistrarStrings.notAnonymousPostCreatingButtonText.localized(locale = state.locale)
                    },
                    data = toggleAnonymousUuid,
                )
            }

            val messageToDelete = send(
                chatId = state.context,
                entities = buildEntities {
                    regular(
                        text = if (state.messages.isNotEmpty()) {
                            RegistrarStrings.partRegisteredText.localized(locale = state.locale)
                        } else {
                            RegistrarStrings.startPostRegistrationText.localized(locale = state.locale)
                        },
                    )
                },
                replyMarkup = buildKeyboard(),
                replyParameters = state.messages.lastOrNull() ?.messageMetaInfo ?.let {
                    ReplyParameters(it.chatId, it.messageId)
                }
            )

            waitMessageDataCallbackQuery().filter {
                it.message.sameMessage(messageToDelete) && it.data == toggleAnonymousUuid
            }.subscribeSafelyWithoutExceptions(this) {
                state = state.copy(isAnonymous = !state.isAnonymous)
                answer(it)
                edit(messageToDelete, replyMarkup = buildKeyboard())
            }

            val newMessagesInfo = firstOf<List<ContentMessage<*>>?> {
                add {
                    val result = mutableListOf<ContentMessage<MessageContent>>()
                    waitAnyContentMessage().filter {
                        it.chat.id == state.context && it.content.textContentOrNull() ?.text != "/finish" && it.content.textContentOrNull() ?.text != "/cancel"
                    }.onEach { result.add(it) }.debounce(1000L).first()
                    result
                }
                add {
                    waitMessageDataCallbackQuery().filter {
                        it.message.sameMessage(messageToDelete) && it.data == cancelUuid
                    }.first()
                    null
                }
                add {
                    waitTextMessage ().filter {
                        it.sameChat(messageToDelete) && it.content.text == "/cancel"
                    }.first()
                    null
                }
                add {
                    waitMessageDataCallbackQuery().filter {
                        it.message.sameMessage(messageToDelete) && it.data == buttonUuid
                    }.first()
                    emptyList<ContentMessage<MessageContent>>()
                }
                add {
                    waitTextMessage ().filter {
                        it.sameChat(messageToDelete) && it.content.text == "/finish"
                    }.first()
                    emptyList<ContentMessage<MessageContent>>()
                }
            } ?.ifEmpty {
                edit(
                    message = messageToDelete,
                    text = RegistrarStrings.finishPostRegistrationText.localized(locale = state.locale),
                )
                return@strictlyOn RegistrationState.Finish(
                    state.context,
                    state.messages,
                    state.isAnonymous,
                    state.languageCode
                )
            } ?.flatMapIndexed { i, it ->
                SuggestionContentInfo.fromMessage(it, state.messages.size + i)
            } ?: return@strictlyOn RegistrationState.Finish(
                state.context,
                emptyList(),
                state.isAnonymous,
                state.languageCode
            ).also {
                runCatchingSafely {
                    delete(messageToDelete)
                }
            }

            RegistrationState.InProcess(
                state.context,
                state.messages + newMessagesInfo,
                state.isAnonymous,
                state.languageCode
            ).also {
                delete(messageToDelete)
            }
        }

        strictlyOn { state: RegistrationState.Finish ->
            when {
                state.messages.isEmpty() -> {
                    send(
                        chatId = state.context,
                        text = RegistrarStrings.cancelPostRegistrationText.localized(locale = state.locale),
                    )
                }
                else -> suggestionsRepo.create(
                    NewSuggestion(SuggestionStatus.Created(DateTime.now()), state.context, state.isAnonymous, state.messages)
                )
            }
            null
        }

        val registrarCommandsFilter: CommonMessageFilter<*> = CommonMessageFilter {
            !chatsConfig.checkIsOfWorkChat(it.chat.id) && it.chat is PrivateChat && !suggestionsRepo.isUserHaveBannedSuggestions(it.chat.id.toChatId())
        }
        val firstMessageNotCommandFilter: CommonMessageFilter<*> = CommonMessageFilter {
            it.withContentOrNull<TextContent>() ?.let { it.content.textSources.firstOrNull() is BotCommandTextSource } == true
        }

        onCommand("start_suggestion", initialFilter = registrarCommandsFilter) {
            it.whenFromUser {
                languagesRepo.update(it.user)
            }
            startChain(
                RegistrationState.InProcess(
                    it.chat.id.toChatId(),
                    emptyList(),
                    languageCode = languagesRepo.getOrDefault(it.chat.id)
                )
            )
        }

        onContentMessage (
            initialFilter = registrarCommandsFilter * !firstMessageNotCommandFilter
        ) {
            it.whenFromUser {
                languagesRepo.update(it.user)
            }
            startChain(
                RegistrationState.InProcess(
                    it.chat.id.toChatId(),
                    SuggestionContentInfo.fromMessage(it, 0),
                    languageCode = languagesRepo.getOrDefault(it.chat.id)
                )
            )
        }
        koin.getOrNull<InlineTemplatesRepo>() ?.apply {
            addTemplate(
                OfferTemplate(
                    "Start suggestion creating",
                    listOf(Format("/start_suggestion")),
                    "Use this command to start creating of complex suggestion with several messages"
                )
            )
            addTemplate(
                OfferTemplate(
                    "Finish suggestion creating",
                    listOf(Format("/finish")),
                    "Finish creating of complex suggestion"
                )
            )
            addTemplate(
                OfferTemplate(
                    "Cancel suggestion creating",
                    listOf(Format("/cancel")),
                    "Cancel creating of complex suggestion"
                )
            )
        }
    }
}
