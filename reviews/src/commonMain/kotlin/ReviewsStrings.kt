package dev.inmo.plagubot.suggestionsbot.reviews

import dev.inmo.micro_utils.language_codes.IetfLang
import dev.inmo.micro_utils.strings.buildStringResource

/** Localized messages and controls displayed to moderators during suggestion review. */
internal object ReviewsStrings {
    /** Label linking to the suggester when the bot cannot retrieve their profile. */
    val defaultUserName = buildStringResource(default = "User") {
        IetfLang.Russian(value = "Пользователь")
    }

    /** Connects the suggester and anonymity labels, including a space on each side. */
    val statusMessageSuggestedPart = buildStringResource(default = " suggested ") {
        IetfLang.Russian(value = " предложил ")
    }

    /** Label indicating that the suggestion was submitted anonymously. */
    val statusMessageAnonymouslyPart = buildStringResource(default = "🦊 anonymously") {
        IetfLang.Russian(value = "🦊 анонимно")
    }

    /** Label indicating that the suggestion was submitted under the user's name. */
    val statusMessageNotAnonymouslyPart = buildStringResource(default = "👨 non anonymously") {
        IetfLang.Russian(value = "👨 не анонимно")
    }

    /** Button label for accepting a suggestion. */
    val buttonTextAccept = buildStringResource(default = "✅ Accept") {
        IetfLang.Russian(value = "✅ Принять")
    }

    /** Button label for banning the author of a suggestion. */
    val buttonTextBan = buildStringResource(default = "🔨 Ban") {
        IetfLang.Russian(value = "🔨 Забанить")
    }

    /** Button label for rejecting a suggestion. */
    val buttonTextReject = buildStringResource(default = "❌ Reject") {
        IetfLang.Russian(value = "❌ Отклонить")
    }

    /** Button label for returning from confirmation to the review controls. */
    val buttonTextCancel = buildStringResource(default = "Cancel") {
        IetfLang.Russian(value = "Отмена")
    }

    /** Prompt shown before confirming acceptance of a suggestion. */
    val approveTextAccept = buildStringResource(default = "Are you sure you want to ✅ Accept this post?") {
        IetfLang.Russian(value = "Вы уверены, что хотите ✅ Принять этот пост?")
    }

    /** Prompt shown before confirming a ban on the suggester. */
    val approveTextBan = buildStringResource(default = "Are you sure you want to 🔨 Ban the user sent this post?") {
        IetfLang.Russian(value = "Вы уверены, что хотите 🔨 Забанить автора этого поста?")
    }

    /** Prompt shown before confirming rejection of a suggestion. */
    val approveTextReject = buildStringResource(default = "Are you sure you want to ❌ Reject this post?") {
        IetfLang.Russian(value = "Вы уверены, что хотите ❌ Отклонить этот пост?")
    }
}
