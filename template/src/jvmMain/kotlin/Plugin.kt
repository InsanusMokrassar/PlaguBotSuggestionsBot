package dev.inmo.plagubot.suggestionsbot.template

import dev.inmo.micro_utils.fsm.common.State
import dev.inmo.plagubot.Plugin
import dev.inmo.tgbotapi.extensions.behaviour_builder.BehaviourContextWithFSM
import kotlinx.serialization.json.JsonObject
import org.jetbrains.exposed.sql.Database
import org.koin.core.Koin
import org.koin.core.module.Module

/** PlaguBot plugin scaffold with empty dependency and behavior hooks. */
object Plugin : Plugin {
    /** Provides the template's dependency binding hook. */
    override fun Module.setupDI(database: Database, params: JsonObject) {}

    /** Provides the template's bot behavior registration hook. */
    override suspend fun BehaviourContextWithFSM<State>.setupBotPlugin(koin: Koin) {}
}
