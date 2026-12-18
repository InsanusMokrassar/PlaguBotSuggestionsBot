package dev.inmo.plagubot.suggestionsbot.suggestions.models

import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline

/**
 * Identifies a registered suggestion across bot modules.
 *
 * @property string Identifier text used in storage.
 */
@Serializable
@JvmInline
value class SuggestionId(
    val string: String
) {
    /** Returns the identifier text. */
    override fun toString(): String = string
}
