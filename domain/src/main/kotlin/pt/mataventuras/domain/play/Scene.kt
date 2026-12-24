package pt.mataventuras.domain.play

/**
 * The picture above the answers. [None] when the prompt says it all.
 */
sealed interface Scene {
    /** No picture. */
    data object None : Scene

    /** One large face. */
    data class Big(
        val face: Face,
    ) : Scene

    /** Rows of pictures, one list for each group. A crossed picture has left. */
    data class Groups(
        val groups: List<Group>,
    ) : Scene

    /** [count] copies of [face], the last [crossed] of them crossed out. */
    data class Group(
        val face: Face,
        val count: Int,
        val crossed: Int = 0,
    )

    /** A grid or a line. A null cell is the hole the question asks about. */
    data class Grid(
        val cells: List<Face?>,
        val columns: Int,
    ) : Scene

    /** A crowd to search. [model] is the one to count. */
    data class Search(
        val model: Face,
        val cells: List<Face>,
        val columns: Int,
    ) : Scene

    /** A picture over its word. A null letter is missing. */
    data class Word(
        val picture: String,
        val letters: List<String?>,
    ) : Scene

    /** A legend of symbols and the code written with them. */
    data class Cipher(
        val legend: List<Pair<Face, Face>>,
        val code: List<Face>,
    ) : Scene

    /** Coins, in cents. */
    data class Coins(
        val cents: List<Int>,
    ) : Scene
}
