package pt.mataventuras.domain.play

import pt.mataventuras.domain.model.GeometricShape
import pt.mataventuras.domain.text.TextId

/** Colours a child can name. The app gives each one its own value and mark. */
enum class Paint {
    RED,
    BLUE,
    YELLOW,
    GREEN,
    ORANGE,
    PURPLE,
    PINK,
    BROWN,
}

/**
 * What an answer, a card, or a board cell shows. The app draws it; the domain
 * only compares it.
 */
sealed interface Face {
    /** A numeral. */
    data class Number(
        val value: Int,
    ) : Face

    /** A letter, a syllable, a word, a sum, or a price. */
    data class Text(
        val value: String,
    ) : Face

    /** A translated label. */
    data class Label(
        val id: TextId,
    ) : Face

    /** One emoji picture. [size] is a share of the space, from 0 to 1. */
    data class Picture(
        val emoji: String,
        val size: Float = 1f,
    ) : Face

    /** A quantity drawn as dots. */
    data class Dots(
        val count: Int,
    ) : Face

    /** A drawn shape. A shadow has no colour. [turn] is in degrees. */
    data class Shape(
        val shape: GeometricShape,
        val paint: Paint = Paint.BLUE,
        val shadow: Boolean = false,
        val size: Float = 1f,
        val turn: Int = 0,
    ) : Face

    /** A patch of colour. */
    data class Swatch(
        val paint: Paint,
    ) : Face

    /** An analogue clock at [minutes] after twelve. */
    data class Clock(
        val minutes: Int,
    ) : Face

    /** A round cut in [parts] equal parts with [filled] of them coloured. */
    data class Pie(
        val parts: Int,
        val filled: Int,
    ) : Face
}
