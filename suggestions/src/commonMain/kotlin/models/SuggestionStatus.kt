package dev.inmo.plagubot.suggestionsbot.suggestions.models

import dev.inmo.micro_utils.strings.StringResource
import dev.inmo.plagubot.suggestionsbot.common.DateTimeSerializer
import dev.inmo.plagubot.suggestionsbot.common.SuggestionsStrings
import dev.inmo.tgbotapi.types.UserId
import korlibs.time.DateTime
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A timestamped lifecycle entry for a suggestion. */
@Serializable
sealed interface SuggestionStatus {
    /** Timestamp recorded for this status. */
    val dateTime: DateTime

    /** The label displayed for this status in suggestion panels. */
    val titleResource: StringResource

    /** A status for which the registration panel offers a cancellation action. */
    @Serializable
    sealed interface Cancelable : SuggestionStatus {
        /** Provides the category label for cancelable suggestions. */
        companion object {
            /** The shared label for statuses that still allow cancellation. */
            val titleResource: StringResource
                get() = SuggestionsStrings.statusCancelable
        }
    }

    /**
     * Records the creation of a suggestion after submission.
     *
     * @property dateTime Submission timestamp.
     */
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

    /**
     * Marks a suggestion as awaiting a reviewer decision when a workflow panel is created.
     *
     * @property dateTime Timestamp when the suggestion began awaiting review.
     */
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

    /** A status representing completed processing through cancellation or review. */
    @Serializable
    sealed interface Done : SuggestionStatus {
        /** Provides the category label for completed suggestions. */
        companion object {
            /** The shared label for completed suggestions. */
            val titleResource: StringResource
                get() = SuggestionsStrings.statusDone
        }
    }

    /**
     * Records cancellation of a submitted suggestion.
     *
     * @property dateTime Cancellation timestamp.
     */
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

    /** A completed review outcome associated with the reviewer who made the decision. */
    @Serializable
    sealed interface Reviewed : Done {
        /** Telegram ID of the reviewer who made the decision. */
        val reviewerId: UserId

        /** Provides a generic review outcome label for the author's panel. */
        companion object {
            /** The shared label for a suggestion with a completed review. */
            val titleResource: StringResource
                get() = SuggestionsStrings.statusReviewed
        }
    }

    /**
     * Records a review decision approving the suggestion for publication.
     *
     * @property reviewerId Telegram ID of the reviewer who accepted the suggestion.
     * @property dateTime Decision timestamp.
     */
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

    /**
     * Records a review decision that declines the suggestion.
     *
     * @property reviewerId Telegram ID of the reviewer who rejected the suggestion.
     * @property dateTime Decision timestamp.
     */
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

    /**
     * Records a review decision the registrar uses to block new suggestion drafts from the author.
     *
     * @property reviewerId Telegram ID of the reviewer who applied the ban.
     * @property dateTime Decision timestamp.
     */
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
