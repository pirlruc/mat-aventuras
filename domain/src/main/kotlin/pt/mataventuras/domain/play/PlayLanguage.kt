package pt.mataventuras.domain.play

import java.util.Locale

/** A language pack the lessons can be played in. [tag] is its BCP-47 tag. */
enum class PlayLanguage(
    val tag: String,
) {
    PT_PT("pt-PT"),
    PT_BR("pt-BR"),
    EN("en"),
    ES("es"),
    FR("fr"),
    ;

    /** Words with a picture and their syllables. */
    val words: List<PlayWord> get() = WordPacks.of(this)

    /** The letters children learn first, in order. */
    val alphabet: String get() = if (this == ES) "abcdefghijklmnñopqrstuvwxyz" else "abcdefghijklmnopqrstuvwxyz"

    /** Coins in use, in cents. */
    val coins: List<Int> get() = if (this == PT_BR) listOf(5, 10, 25, 50, 100) else listOf(5, 10, 20, 50, 100, 200)

    /** [cents] written as a price. */
    fun price(cents: Int): String {
        val whole = cents / 100
        val rest = (cents % 100).toString().padStart(2, '0')
        return when (this) {
            EN -> "€$whole.$rest"
            PT_BR -> "R$ $whole,$rest"
            else -> "$whole,$rest €"
        }
    }

    /** [cents] as it is written on a coin. */
    fun coin(cents: Int): String =
        when {
            cents < 100 -> "$cents c"
            this == PT_BR -> "R$ ${cents / 100}"
            else -> "${cents / 100} €"
        }

    /** [minutes] after twelve written as a time from 1:00 to 12:59. */
    fun time(minutes: Int): String {
        val hour = (minutes / 60 + 11) % 12 + 1
        val rest = (minutes % 60).toString().padStart(2, '0')
        return if (this == FR) "$hour h $rest" else "$hour:$rest"
    }

    /** Capital form of [text] in this language. */
    fun capital(text: String): String = text.uppercase(Locale.forLanguageTag(tag))

    /** Finds packs by tag. */
    companion object {
        /** The pack for [tag], or Portuguese from Portugal when it is unknown. */
        fun of(tag: String): PlayLanguage = entries.firstOrNull { it.tag.equals(tag, ignoreCase = true) } ?: PT_PT
    }
}

/** A word a child can say, with its picture. [syllables] join to the word. */
data class PlayWord(
    val picture: String,
    val syllables: List<String>,
) {
    /** The whole word. */
    val text: String = syllables.joinToString("")
}
