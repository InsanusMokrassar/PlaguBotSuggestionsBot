package dev.inmo.plagubot.suggestionsbot.suggestions

import dev.inmo.micro_utils.language_codes.IetfLang
import dev.inmo.micro_utils.strings.buildStringResource

/** English and Russian labels for suggestion statuses. */
internal object SuggestionsStrings {
    /** Label shown for a newly created suggestion. */
    val statusCreated = buildStringResource(default = "🆕 Created") {
        IetfLang.Russian(value = "🆕 Создано")
    }

    /** Label shown while a suggestion is awaiting a review. */
    val statusOnReview = buildStringResource(default = "👨‍⚖️ On review") {
        IetfLang.Russian(value = "👨‍⚖ ️На модерации")
    }

    /** Label shown after a suggestion is cancelled. */
    val statusCancelled = buildStringResource(default = "🗙 Cancelled") {
        IetfLang.Russian(value = "🗙 Отменено")
    }

    /** Label shown after a reviewer accepts a suggestion. */
    val statusAccepted = buildStringResource(default = "✅ Accepted") {
        IetfLang.Russian(value = "✅ Принято")
    }

    /** Label shown after a reviewer rejects a suggestion. */
    val statusRejected = buildStringResource(default = "❌ Rejected") {
        IetfLang.Russian(value = "❌ Отклонено")
    }

    /** Label shown when the reviewer bans the author of a suggestion. */
    val statusBanned = buildStringResource(default = "🔨 Banned") {
        IetfLang.Russian(value = "🔨 Забанен")
    }

    /** Shared label for suggestions with a completed review. */
    val statusReviewed = buildStringResource(default = "☑️ Reviewed") {
        IetfLang.Russian(value = "☑️ Промодерировано")
    }

    /** Shared label for suggestions in any completed state. */
    val statusDone = buildStringResource(default = "✔️ Done") {
        IetfLang.Russian(value = "✔️ Рассмотрено")
    }

    /** Shared label for suggestions that can still be cancelled. */
    val statusCancelable = buildStringResource(default = "🔃 Cancelable") {
        IetfLang.Russian(value = "🔃 Отменяемо")
    }
}
