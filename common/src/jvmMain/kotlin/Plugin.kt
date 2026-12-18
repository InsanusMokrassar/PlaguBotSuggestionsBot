@file:GenerateKoinDefinition(
    "languagesRepo",
    KeyValueRepo::class,
    IdChatIdentifier::class,
    IetfLang::class,
    nullable = false
)
package dev.inmo.plagubot.suggestionsbot.common

import dev.inmo.micro_utils.fsm.common.State
import dev.inmo.micro_utils.fsm.common.StatesManager
import dev.inmo.micro_utils.fsm.common.managers.DefaultStatesManager
import dev.inmo.micro_utils.fsm.common.managers.DefaultStatesManagerRepo
import dev.inmo.micro_utils.fsm.common.managers.InMemoryDefaultStatesManagerRepo
import dev.inmo.micro_utils.koin.annotations.GenerateKoinDefinition
import dev.inmo.micro_utils.koin.getAllDistinct
import dev.inmo.micro_utils.language_codes.IetfLang
import dev.inmo.micro_utils.repos.KeyValueRepo
import dev.inmo.micro_utils.repos.MapKeyValueRepo
import dev.inmo.micro_utils.repos.cache.full.fullyCached
import dev.inmo.micro_utils.repos.exposed.keyvalue.ExposedKeyValueRepo
import dev.inmo.micro_utils.repos.mappers.withMapper
import dev.inmo.plagubot.Plugin
import dev.inmo.plagubot.database
import dev.inmo.tgbotapi.extensions.api.send.reply
import dev.inmo.tgbotapi.extensions.behaviour_builder.BehaviourContextWithFSM
import dev.inmo.tgbotapi.extensions.behaviour_builder.triggers_handling.onCommand
import dev.inmo.tgbotapi.types.ChatId
import dev.inmo.tgbotapi.types.ChatIdentifier
import dev.inmo.tgbotapi.types.FullChatIdentifierSerializer
import dev.inmo.tgbotapi.types.IdChatIdentifier
import dev.inmo.tgbotapi.types.message.MarkdownV2
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.jetbrains.exposed.v1.jdbc.Database
import org.koin.core.Koin
import org.koin.core.module.Module

/** Provides chat configuration, shared bot services, and an optional greeting. */
object Plugin : Plugin {
    /**
     * Configuration for the optional `hello` section.
     *
     * @property m2 MarkdownV2 text for the `/start` reply.
     */
    @Serializable
    private data class HelloConfig(
        val m2: String
    )

    /**
     * Registers the shared coroutine scope, [StatesManager], and [LanguagesRepo].
     * The state manager uses a registered [DefaultStatesManagerRepo] or an in-memory repository.
     * The `languagesRepo` binding caches the `chats_languages` database table in memory.
     *
     * @param params Bot configuration. The `chats` and `hello` sections are bound when present.
     */
    override fun Module.setupDI(params: JsonObject) {
        params["chats"] ?.let {
            single { _ ->
                get<Json>().decodeFromJsonElement(ChatsConfig.serializer(), it)
            }
        }
        params["hello"] ?.let {
            single { _ ->
                get<Json>().decodeFromJsonElement(HelloConfig.serializer(), it)
            }
        }

        single { CoroutineScope(Dispatchers.Default) }
        single<StatesManager<State>> {
            val startChainConflictSolvers = getAllDistinct<StartChainConflictSolver>()
            val updateChainConflictSolver = getAllDistinct<UpdateChainConflictSolver>()
            DefaultStatesManager(
                getOrNull<DefaultStatesManagerRepo<State>>() ?: InMemoryDefaultStatesManagerRepo<State>(),
                { exists, new -> startChainConflictSolvers.firstNotNullOfOrNull { it(exists, new) } ?: true },
                { exists, new, stateOnContext -> updateChainConflictSolver.firstNotNullOfOrNull { it(exists, new, stateOnContext) } ?: true }
            )
        }
        languagesRepoSingle {
            val json = get<Json>()
            ExposedKeyValueRepo(
                database,
                { text("chatId") },
                { text("language") },
                "chats_languages"
            ).withMapper(
                { json.encodeToString(FullChatIdentifierSerializer, this) },
                { code },
                { json.decodeFromString(FullChatIdentifierSerializer, this) as IdChatIdentifier },
                { IetfLang(this) }
            ).fullyCached(MapKeyValueRepo(), get())
        }
    }

    /**
     * Registers a MarkdownV2 `/start` reply outside the configured workflow chats when `hello` is configured.
     *
     * @param koin Supplies the required [ChatsConfig] binding and optional greeting configuration.
     */
    override suspend fun BehaviourContextWithFSM<State>.setupBotPlugin(koin: Koin) {
        val helloConfig = koin.getOrNull<HelloConfig>()
        val chatsConfig = koin.get<ChatsConfig>()
        helloConfig ?.let {
            onCommand("start", initialFilter = { !chatsConfig.checkIsOfWorkChat(it.chat.id) }) {
                reply(it, helloConfig.m2, MarkdownV2)
            }
        }
    }
}
