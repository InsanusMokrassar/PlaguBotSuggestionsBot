package dev.inmo.plagubot.suggestionsbot.suggestions

import dev.inmo.micro_utils.strings.buildStringResource

/** English and Russian labels for suggestion statuses. */
internal object SuggestionsStrings {
    /** Label shown for a newly created suggestion. */
    val statusCreated = buildStringResource(default = "🆕 Created") {
        "ru" variant "🆕 Создано"
    }

    /** Label shown while a suggestion is awaiting a review. */
    val statusOnReview = buildStringResource(default = "👨‍⚖️ On review") {
        "ru" variant "👨‍⚖ ️На модерации"
    }

    /** Label shown after a suggestion is cancelled. */
    val statusCancelled = buildStringResource(default = "🗙 Cancelled") {
        "ru" variant "🗙 Отменено"
    }

    /** Label shown after a reviewer accepts a suggestion. */
    val statusAccepted = buildStringResource(default = "✅ Accepted") {
        "ru" variant "✅ Принято"
    }

    /** Label shown after a reviewer rejects a suggestion. */
    val statusRejected = buildStringResource(default = "❌ Rejected") {
        "ru" variant "❌ Отклонено"
    }

    /** Label shown when the reviewer bans the author of a suggestion. */
    val statusBanned = buildStringResource(default = "🔨 Banned") {
        "ru" variant "🔨 Забанен"
    }

    /** Shared label for suggestions with a completed review. */
    val statusReviewed = buildStringResource(default = "☑️ Reviewed") {
        "ru" variant "☑️ Промодерировано"
    }

    /** Shared label for suggestions in any completed state. */
    val statusDone = buildStringResource(default = "✔️ Done") {
        "ru" variant "✔️ Рассмотрено"
    }

    /** Shared label for suggestions that can still be cancelled. */
    val statusCancelable = buildStringResource(default = "🔃 Cancelable") {
        "ru" variant "🔃 Отменяемо"
    }
}
