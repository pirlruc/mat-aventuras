package pt.mataventuras.domain.text

/**
 * A line of copy as an id and its values. The app resolves it through the
 * active language pack, so the domain holds no sentence in any language.
 */
data class Phrase(
    val id: TextId,
    val args: List<String> = emptyList(),
) {
    /** Builds a phrase from plain values, usually numbers. */
    constructor(id: TextId, vararg values: Any) : this(id, values.map { it.toString() })
}
