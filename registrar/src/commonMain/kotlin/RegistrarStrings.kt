package dev.inmo.plagubot.suggestionsbot.registrar

import dev.inmo.micro_utils.strings.buildStringResource

/** Messages and button labels shown to users who submit suggestions. */
internal object RegistrarStrings {
    /** Replaces the suggestion panel when its suggestion is deleted. */
    val suggestionRemoved = buildStringResource(default = "Suggestion has been removed") {
        "ru" variant "Предложение было удалено"
    }

    /** Explains that there is no active suggestion to cancel. */
    val nothingToCancel = buildStringResource(default = "Nothing to cancel here") {
        "ru" variant "Нечего отменять"
    }

    /** Labels the button that submits the messages collected so far. */
    val finishPostCreatingButtonText = buildStringResource(default = "Finish") {
        "ru" variant "Завершить"
    }

    /** Labels the cancellation button during registration and review. */
    val cancelButtonText = buildStringResource(default = "Cancel") {
        "ru" variant "Отменить"
    }

    /** Labels the anonymity toggle while the suggestion is anonymous. */
    val anonymousPostCreatingButtonText = buildStringResource(default = "Anonymous ✅") {
        "ru" variant "Анонимно"
    }

    /** Labels the anonymity toggle while the author is identified. */
    val notAnonymousPostCreatingButtonText = buildStringResource(default = "Anonymous ❌") {
        "ru" variant "НЕ анонимно"
    }

    /** Confirms that the latest messages were added and presents the next options. */
    val partRegisteredText = buildStringResource(
        default = "Your message(s) has been registered. You may send new ones or push \"Finish\" to finalize your suggestion"
    ) {
        "ru" variant "Ваше сообщение(я) было зарегистрировано. Отправьте мне сообщение для добавления в предложение или нажмите \"Завершить\" чтобы зафиксировать пост"
    }

    /** Prompts the author to send the first message for the new suggestion. */
    val startPostRegistrationText = buildStringResource(default = "Ok, send me your messages for new suggestion") {
        "ru" variant "Понял, отправьте мне сообщения вашего поста"
    }

    /** Acknowledges that the author has finished submitting messages. */
    val finishPostRegistrationText = buildStringResource(default = "Ok, finishing your request") {
        "ru" variant "Понял, фиксирую ваш пост"
    }

    /** Confirms that the author cancelled registration. */
    val cancelPostRegistrationText = buildStringResource(default = "Suggestion has been cancelled") {
        "ru" variant "Предложение было отменено"
    }

    /** Introduces the anonymity label in the suggestion panel, including a trailing space. */
    val youSuggestedText = buildStringResource(default = "You suggested ") {
        "ru" variant "Вы предложили "
    }

    /** Describes a suggestion submitted anonymously. */
    val anonymouslyText = buildStringResource(default = "🦊 anonymously") {
        "ru" variant "🦊 анонимно"
    }

    /** Describes a suggestion submitted with the author visible. */
    val nonAnonymouslyText = buildStringResource(default = "👨 not anonymously") {
        "ru" variant "👨 не анонимно"
    }
}
