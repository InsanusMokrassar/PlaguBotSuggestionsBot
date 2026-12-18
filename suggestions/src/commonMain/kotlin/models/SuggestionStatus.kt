package dev.inmo.plagubot.suggestionsbot.suggestions.models

import dev.inmo.micro_utils.strings.StringResource
import dev.inmo.plagubot.suggestionsbot.common.DateTimeSerializer
import dev.inmo.plagubot.suggestionsbot.suggestions.SuggestionsStrings
import dev.inmo.tgbotapi.types.UserId
import korlibs.time.DateTime
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
sealed interface SuggestionStatus {
    val dateTime: DateTime

    /** The label displayed for this status in suggestion panels. */
    val titleResource: StringResource

    @Serializable
    sealed interface Cancelable : SuggestionStatus {
        companion object {
            /** The shared label for statuses that still allow cancellation. */
            val titleResource: StringResource
                get() = SuggestionsStrings.statusCancelable
        }
    }
    @Serializable
    @SerialName("C")
    data class Created(
        @Serializable(DateTimeSerializer::class)
        override val dateTime: DateTime
    ) : Cancelable {
        /** The label for a newly created suggestion. */
        override val titleResource: StringResource
            get() = SuggestionsStrings.statusCreated
    }
    @Serializable
    @SerialName("OR")
    data class OnReview(
        @Serializable(DateTimeSerializer::class)
        override val dateTime: DateTime
    ) : Cancelable {
        /** The label for a suggestion waiting for a review decision. */
        override val titleResource: StringResource
            get() = SuggestionsStrings.statusOnReview
    }

    @Serializable
    sealed interface Done : SuggestionStatus {
        companion object {
            /** The shared label for completed suggestions. */
            val titleResource: StringResource
                get() = SuggestionsStrings.statusDone
        }
    }
    @Serializable
    @SerialName("Ca")
    data class Cancelled(
        @Serializable(DateTimeSerializer::class)
        override val dateTime: DateTime
    ) : Done {
        /** The label for a cancelled suggestion. */
        override val titleResource: StringResource
            get() = SuggestionsStrings.statusCancelled
    }

    @Serializable
    sealed interface Reviewed : Done {
        val reviewerId: UserId

        companion object {
            /** The shared label for a suggestion with a completed review. */
            val titleResource: StringResource
                get() = SuggestionsStrings.statusReviewed
        }
    }

    @Serializable
    @SerialName("A")
    data class Accepted(
        override val reviewerId: UserId,
        @Serializable(DateTimeSerializer::class)
        override val dateTime: DateTime
    ) : Reviewed {
        /** The label for a suggestion accepted by a reviewer. */
        override val titleResource: StringResource
            get() = SuggestionsStrings.statusAccepted
    }

    @Serializable
    @SerialName("R")
    data class Rejected(
        override val reviewerId: UserId,
        @Serializable(DateTimeSerializer::class)
        override val dateTime: DateTime
    ) : Reviewed {
        /** The label for a suggestion rejected by a reviewer. */
        override val titleResource: StringResource
            get() = SuggestionsStrings.statusRejected
    }

    @Serializable
    @SerialName("B")
    data class Banned(
        override val reviewerId: UserId,
        @Serializable(DateTimeSerializer::class)
        override val dateTime: DateTime
    ) : Reviewed {
        /** The label for a suggestion whose author was banned. */
        override val titleResource: StringResource
            get() = SuggestionsStrings.statusBanned
    }
}
