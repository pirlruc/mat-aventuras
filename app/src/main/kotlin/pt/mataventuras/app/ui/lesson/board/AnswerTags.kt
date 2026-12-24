package pt.mataventuras.app.ui.lesson.board

/** True in unit tests and debug builds. A release install leaves this false. */
internal var debugAnswerTags: Boolean = false

/** Test tag of an answer. A release build gives every answer the same one. */
internal fun answerTag(
    right: Boolean,
    debug: Boolean = debugAnswerTags,
): String =
    when {
        !debug -> "option"
        right -> "correct-answer"
        else -> "distractor"
    }
