package dev.inmo.plagubot.suggestionsbot.status

import dev.inmo.micro_utils.coroutines.subscribeSafelyWithoutExceptions
import dev.inmo.micro_utils.fsm.common.State
import dev.inmo.micro_utils.koin.getAllDistinct
import dev.inmo.micro_utils.koin.singleWithBinds
import dev.inmo.plagubot.Plugin
import dev.inmo.plagubot.suggestionsbot.common.ChatsConfig
import dev.inmo.plagubot.suggestionsbot.status.user.repo.ExposedStatusesRepo
import dev.inmo.plagubot.suggestionsbot.status.user.repo.StatusesRepo
import dev.inmo.plagubot.suggestionsbot.suggestions.models.RegisteredSuggestion
import dev.inmo.plagubot.suggestionsbot.suggestions.repo.SuggestionsRepo
import dev.inmo.tgbotapi.extensions.behaviour_builder.BehaviourContextWithFSM
import kotlinx.serialization.json.JsonObject
import org.jetbrains.exposed.sql.Database
import org.koin.core.Koin
import org.koin.core.module.Module

/** Plugin scaffold for the paired moderator and submitter status panels. */
object Plugin : Plugin {
    /** Declares the panel repository and feature bindings. */
    override fun Module.setupDI(database: Database, params: JsonObject) {
        single<StatusesRepo> {
            ExposedStatusesRepo(
                get()
            )
        }
        singleWithBinds {
            StatusFeatureImpl(
                get(),
                getAllDistinct()
            )
        }
    }

    /** Attaches the prototype's empty handler for new suggestions. */
    override suspend fun BehaviourContextWithFSM<State>.setupBotPlugin(koin: Koin) {
        val suggestionsRepo = koin.get<SuggestionsRepo>()
        val chatsConfigs = koin.get<ChatsConfig>()

        suggestionsRepo.newObjectsFlow.subscribeSafelyWithoutExceptions(this) {

        }
    }
}
