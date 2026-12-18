package dev.inmo.plagubot.suggestionsbot.publisher

import dev.inmo.micro_utils.coroutines.runCatchingSafely
import dev.inmo.micro_utils.coroutines.subscribeSafelyWithoutExceptions
import dev.inmo.micro_utils.fsm.common.State
import dev.inmo.plagubot.Plugin
import dev.inmo.plagubot.suggestionsbot.common.ChatsConfig
import dev.inmo.plagubot.suggestionsbot.suggestions.models.RegisteredSuggestion
import dev.inmo.plagubot.suggestionsbot.suggestions.models.SuggestionContentInfo
import dev.inmo.plagubot.suggestionsbot.suggestions.models.SuggestionStatus
import dev.inmo.plagubot.suggestionsbot.suggestions.repo.SuggestionsRepo
import dev.inmo.tgbotapi.abstracts.Texted
import dev.inmo.tgbotapi.abstracts.TextedWithTextSources
import dev.inmo.tgbotapi.extensions.api.bot.getMe
import dev.inmo.tgbotapi.extensions.api.chat.get.getChat
import dev.inmo.tgbotapi.extensions.api.edit.caption.editMessageCaption
import dev.inmo.tgbotapi.extensions.api.edit.edit
import dev.inmo.tgbotapi.extensions.api.forwardMessage
import dev.inmo.tgbotapi.extensions.api.send.copyMessage
import dev.inmo.tgbotapi.extensions.api.send.reply
import dev.inmo.tgbotapi.extensions.api.send.send
import dev.inmo.tgbotapi.extensions.behaviour_builder.BehaviourContextWithFSM
import dev.inmo.tgbotapi.extensions.utils.contentMessageOrNull
import dev.inmo.tgbotapi.extensions.utils.extendedPrivateChatOrNull
import dev.inmo.tgbotapi.extensions.utils.formatting.makeChatLink
import dev.inmo.tgbotapi.extensions.utils.withContentOrNull
import dev.inmo.tgbotapi.libraries.resender.MessageMetaInfo
import dev.inmo.tgbotapi.libraries.resender.MessagesResender
import dev.inmo.tgbotapi.libraries.resender.invoke
import dev.inmo.tgbotapi.requests.send.SendTextMessage
import dev.inmo.tgbotapi.types.chat.BotFullInfo
import dev.inmo.tgbotapi.types.chat.ExtendedPrivateChat
import dev.inmo.tgbotapi.types.chat.PrivateChat
import dev.inmo.tgbotapi.types.message.abstracts.AccessibleMessage
import dev.inmo.tgbotapi.types.message.abstracts.ContentMessage
import dev.inmo.tgbotapi.types.message.content.MediaContent
import dev.inmo.tgbotapi.types.message.content.TextContent
import dev.inmo.tgbotapi.types.message.content.TextedMediaContent
import dev.inmo.tgbotapi.types.message.textsources.RegularTextSource
import dev.inmo.tgbotapi.types.message.textsources.TextSourcesList
import dev.inmo.tgbotapi.types.message.textsources.hashtagTextSource
import dev.inmo.tgbotapi.types.message.textsources.linkTextSource
import dev.inmo.tgbotapi.types.message.textsources.mentionTextSource
import dev.inmo.tgbotapi.types.message.textsources.regularTextSource
import dev.inmo.tgbotapi.types.userLink
import dev.inmo.tgbotapi.utils.buildEntities
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.jetbrains.exposed.v1.jdbc.Database
import org.koin.core.Koin
import org.koin.core.module.Module

/** Resends accepted suggestions to the configured target chat. */
object Plugin : Plugin {

    /**
     * Optional messages and attribution for published suggestions.
     *
     * @property beforeMessage Text to send before resending the suggestion.
     * @property afterMessage Text to send after the resend returns.
     * @property template Attribution text with space-delimited `$user` and `$bot` placeholders. Null omits the note.
     * @property anonText Hashtag text substituted for `$user` when the suggestion is marked anonymous.
     * @property defaultUserText Label for the submitter's profile link when the Telegram profile is unavailable.
     */
    @Serializable
    private data class BoundsConfig(
        val beforeMessage: String? = null,
        val afterMessage: String? = null,
        val template: String? = null,
        val anonText: String = "anonymous",
        val defaultUserText: String = "user",

    ) {
        /** Display name with the last name first when available. */
        private val PrivateChat.name
            get() = "${lastName.takeIf { it.isNotEmpty() } ?.let { "$it " } ?: ""}${firstName}"

        /**
         * Builds the attribution note. `$user` renders a hashtag for an anonymous suggestion or the
         * submitter's mention, profile link or name. `$bot` mentions this bot as the source.
         *
         * @param suggestion Supplies the submitter ID and attribution choice.
         * @param suggester Submitter's current Telegram profile, when available.
         * @param bot Bot identity used in the attribution.
         * @return Text entities for the note, or an empty list when no template is configured.
         */
        fun suggestionNoteTextSources(suggestion: RegisteredSuggestion, suggester: ExtendedPrivateChat?, bot: BotFullInfo): TextSourcesList {
            template ?: return emptyList()

            val userMention by lazy {
                when {
                    suggestion.isAnonymous -> hashtagTextSource(anonText)
                    suggester == null -> linkTextSource(defaultUserText, suggestion.user.chatId.userLink)
                    suggester.username == null && suggester.allowCreateUserIdLink -> linkTextSource(suggester.name, suggester.id.userLink)
                    else -> suggester.username ?.let {
                        mentionTextSource(it)
                    } ?: regularTextSource(suggester.name)
                }
            }
            val parts = template.split("$")
            return buildEntities {
                parts.forEachIndexed { i, s ->
                    when {
                        s.isEmpty() -> return@forEachIndexed
                        parts.getOrNull(i - 1) ?.lastOrNull() != '\\' -> {
                            val sWithoutCommand = s.dropWhile { it != ' ' && it != '\\' }
                            val firstPartOfS = s.removeSuffix(sWithoutCommand)
                            when {
                                firstPartOfS == "user" -> +userMention
                                firstPartOfS == "bot" -> +mentionTextSource(bot.firstName, bot.id)
                                else -> +firstPartOfS
                            }
                            +(sWithoutCommand.removeSuffix("\\").takeIf {
                                it.isNotEmpty()
                            } ?: return@forEachIndexed)
                        }
                        else -> +"$$s"
                    }
                }
            }
        }
    }

    /** Registers publishing settings when the runner configuration includes a `publisher` section. */
    override fun Module.setupDI(params: JsonObject) {
        params["publisher"] ?.let { json ->
            single { get<Json>().decodeFromJsonElement(BoundsConfig.serializer(), json) }
        }
    }

    /**
     * Subscribes to accepted suggestion updates. Checks source messages through the cache chat and
     * attempts to resend the available content to the target chat in suggestion order. When configured,
     * adds attribution to the first message's text or caption, or tries to send it as a reply.
     *
     * @param koin Supplies the suggestion repository, chat configuration, resender and optional publishing settings.
     */
    override suspend fun BehaviourContextWithFSM<State>.setupBotPlugin(koin: Koin) {
        val suggestionsRepo = koin.get<SuggestionsRepo>()
        val chatsConfig = koin.get<ChatsConfig>()
        val publisher = koin.get<MessagesResender>()
        val config = koin.getOrNull<BoundsConfig>()
        val bot = koin.getOrNull<BotFullInfo>() ?: getMe()

        suggestionsRepo.updatedObjectsFlow.filter {
            it.status is SuggestionStatus.Accepted
        }.subscribeSafelyWithoutExceptions(koin.get()) {
            val sourceSortedContentToActualState: List<Pair<SuggestionContentInfo, AccessibleMessage>> = it.content.sortedBy { it.order }.mapNotNull {
                it to (runCatchingSafely {
                    forwardMessage(it.messageMetaInfo.chatId, toChatId = chatsConfig.cacheChat, it.messageMetaInfo.messageId)
                }.getOrNull() as? AccessibleMessage ?: return@mapNotNull null)
            }
            val sourceSortedContent = sourceSortedContentToActualState.map { it.first }
            val firstAvailableMessageInfoToMessage = sourceSortedContentToActualState.firstOrNull() ?: return@subscribeSafelyWithoutExceptions
            val (firstAvailableMessageInfo, message) = firstAvailableMessageInfoToMessage
            config ?.beforeMessage ?.let {
                send(
                    chatsConfig.targetChat,
                    it
                )
            }
            val suggestionTextSources = config ?.suggestionNoteTextSources(
                it,
                runCatchingSafely {
                    getChat(it.user).extendedPrivateChatOrNull()
                }.getOrNull(),
                bot
            ) ?.takeIf {
                it.isNotEmpty()
            }
            delay(1100L)
            var resultMessageChanged = false
            val resultMessage = suggestionTextSources ?.let { textSources ->
                runCatchingSafely {
                    message.contentMessageOrNull() ?.let {
                        val resend = it.content.createResend(
                            chatsConfig.cacheChat,
                        )
                        execute(resend).contentMessageOrNull() ?.also {
                            (it.withContentOrNull<TextedMediaContent>() ?.let {
                                editMessageCaption(it, (it.content as? TextedMediaContent) ?.textSources ?.let { it + RegularTextSource("\n\n") + textSources } ?: return@let )
                            } ?: it.withContentOrNull<TextContent>() ?.let {
                                edit(it, it.content.textSources + RegularTextSource("\n\n") + textSources)
                            }) ?.also {
                                resultMessageChanged = true
                            }
                        }
                    }
                }
            } ?.getOrNull() ?: message
            val unchangedMessages = sourceSortedContentToActualState.drop(1).map { it.first.messageMetaInfo }
            val sentInfos = publisher.resend(
                chatsConfig.targetChat,
                listOf(MessageMetaInfo(resultMessage).copy(group = firstAvailableMessageInfo.messageMetaInfo.group)) + unchangedMessages
            )
            sentInfos.firstOrNull() ?.second ?.also {
                suggestionTextSources ?.also { textSources ->
                    if (!resultMessageChanged) {
                        runCatchingSafely {
                            reply(
                                it.chatId,
                                it.messageId,
                                textSources
                            )
                        }
                    }
                }
            }
            delay(2000L)
            config ?.afterMessage ?.let {
                send(
                    chatsConfig.targetChat,
                    it
                )
            }
        }
    }
}
