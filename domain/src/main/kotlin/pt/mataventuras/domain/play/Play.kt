package pt.mataventuras.domain.play

import kotlin.math.abs

/** Where the child is on a board. What each part means depends on the [Play]. */
data class Board(
    val done: Set<Int> = emptySet(),
    val open: List<Int> = emptyList(),
    val focus: Int = 0,
)

/** What one tap did. */
enum class TapResult {
    /** Nothing to score. */
    NONE,

    /** Right, and the board goes on. */
    STEP,

    /** Wrong. The board stays so the child can try again. */
    MISS,

    /** Right, and the board is finished. */
    SOLVED,
}

/** The board after a tap and what the tap did. */
data class Tapped(
    val board: Board,
    val result: TapResult,
)

/**
 * How the child answers. Every kind is played by tapping an index, so touch,
 * TalkBack, and tests all use the same path.
 */
sealed interface Play {
    /** The board before the first tap. */
    fun start(): Board = Board()

    /** The board after the child taps [index]. */
    fun tap(
        board: Board,
        index: Int,
    ): Tapped

    /** A tap that is right on [board]. The hint and the tests use it. */
    fun nextTap(board: Board): Int

    /** One right answer. Wrong ones that were tried are in [Board.done]. */
    data class Choice(
        val options: List<Face>,
        val answer: Int,
    ) : Play {
        init {
            require(answer in options.indices) { "The answer is not an option." }
            require(options.count { it == options[answer] } == 1) { "Two options are right." }
        }

        override fun tap(
            board: Board,
            index: Int,
        ): Tapped =
            when (index) {
                answer -> Tapped(board, TapResult.SOLVED)
                in board.done -> Tapped(board, TapResult.NONE)
                else -> Tapped(board.copy(done = board.done + index), TapResult.MISS)
            }

        override fun nextTap(board: Board): Int = answer
    }

    /** Tiles to tap in order. Two equal tiles can stand in for each other. */
    data class Order(
        val tiles: List<Face>,
        val order: List<Face>,
    ) : Play {
        init {
            require(tiles.sortedBy { it.toString() } == order.sortedBy { it.toString() }) { "Tiles and order differ." }
        }

        override fun tap(
            board: Board,
            index: Int,
        ): Tapped {
            if (index in board.done) return Tapped(board, TapResult.NONE)
            if (tiles.getOrNull(index) != order[board.done.size]) return Tapped(board, TapResult.MISS)
            return board.copy(done = board.done + index).stepOrSolved(tiles.size)
        }

        override fun nextTap(board: Board): Int =
            tiles.indices.first { it !in board.done && tiles[it] == order[board.done.size] }
    }

    /** Items that each belong in one basket. [Board.focus] is the item in hand; a tap picks its basket. */
    data class Sort(
        val baskets: List<Face>,
        val items: List<Face>,
        val home: List<Int>,
    ) : Play {
        init {
            require(items.size == home.size) { "Every item needs a basket." }
            require(home.all { it in baskets.indices }) { "A basket is missing." }
        }

        override fun tap(
            board: Board,
            index: Int,
        ): Tapped {
            if (home.getOrNull(board.focus) != index) return Tapped(board, TapResult.MISS)
            return Board(done = board.done + board.focus, focus = board.focus + 1).stepOrSolved(items.size)
        }

        override fun nextTap(board: Board): Int = home[board.focus]
    }

    /** A small sudoku. [Board.focus] is the empty cell being filled; a tap picks one of [symbols]. */
    data class Sudoku(
        val symbols: List<Face>,
        val solution: List<Int>,
        val blanks: Set<Int>,
    ) : Play {
        /** Cells in a row, a column, and a box. */
        val size: Int get() = symbols.size

        override fun start(): Board = Board(focus = blanks.min())

        override fun tap(
            board: Board,
            index: Int,
        ): Tapped {
            if (solution[board.focus] != index) return Tapped(board, TapResult.MISS)
            val done = board.done + board.focus
            val next = (blanks - done).minOrNull() ?: board.focus
            return Board(done = done, focus = next).stepOrSolved(blanks.size)
        }

        override fun nextTap(board: Board): Int = solution[board.focus]

        /** Moves to an empty cell. A filled or given cell changes nothing. */
        fun focus(
            board: Board,
            cell: Int,
        ): Board = if (cell in blanks - board.done) board.copy(focus = cell) else board

        /** The symbol in [cell], or null while it is empty. */
        fun shown(
            board: Board,
            cell: Int,
        ): Face? = if (cell in blanks - board.done) null else symbols[solution[cell]]
    }

    /** Words or single cells hidden in a grid. [Board.done] holds the found paths. */
    data class Soup(
        val cells: List<Face>,
        val columns: Int,
        val paths: List<List<Int>>,
    ) : Play {
        override fun tap(
            board: Board,
            index: Int,
        ): Tapped = trace(board, listOf(index))

        /** First cell of the next hidden path. */
        override fun nextTap(board: Board): Int = nextPath(board).first()

        /** A path the child has not found yet. */
        fun nextPath(board: Board): List<Int> = paths[paths.indices.first { it !in board.done }]

        /** Scores the cells a finger went over, in either direction. */
        fun trace(
            board: Board,
            path: List<Int>,
        ): Tapped {
            val found = paths.indexOfFirst { it == path || it == path.asReversed() }
            return when {
                path.isEmpty() || found in board.done -> Tapped(board, TapResult.NONE)
                found >= 0 -> board.copy(done = board.done + found).stepOrSolved(paths.size)
                path.size == 1 && paths.any { it.size > 1 } -> Tapped(board, TapResult.NONE)
                else -> Tapped(board, TapResult.MISS)
            }
        }

        /** The straight line of cells between two cells, or nothing when they are not in line. */
        fun line(
            from: Int,
            to: Int,
        ): List<Int> {
            val down = to / columns - from / columns
            val right = to % columns - from % columns
            val steps = maxOf(abs(down), abs(right))
            if (steps == 0) return listOf(from)
            if (down * right != 0 && abs(down) != abs(right)) return emptyList()
            return List(steps + 1) { from + it * (down / steps * columns + right / steps) }
        }

        /** Cells of every path found so far. */
        fun foundCells(board: Board): Set<Int> = board.done.flatMap { paths[it] }.toSet()
    }

    /** Cards that pair up when their [keys] match. A wrong pair is not a mistake: it stays open to be seen. */
    data class Pairs(
        val cards: List<Face>,
        val keys: List<Int>,
    ) : Play {
        init {
            require(cards.size == keys.size) { "Every card needs a key." }
            require(keys.groupBy { it }.all { it.value.size == 2 }) { "Every key needs two cards." }
        }

        override fun tap(
            board: Board,
            index: Int,
        ): Tapped {
            val first = board.open.singleOrNull()
            return when {
                index in board.done || index == first -> Tapped(board, TapResult.NONE)
                first == null -> Tapped(board.copy(open = listOf(index)), TapResult.NONE)
                keys[first] == keys[index] ->
                    Board(done = board.done + first + index).stepOrSolved(cards.size)
                else -> Tapped(board.copy(open = listOf(first, index)), TapResult.NONE)
            }
        }

        override fun nextTap(board: Board): Int {
            val open = board.open.singleOrNull()
            val left = keys.indices - board.done
            return if (open == null) left.first() else left.first { it != open && keys[it] == keys[open] }
        }
    }
}

private fun Board.stepOrSolved(goal: Int): Tapped =
    Tapped(this, if (done.size == goal) TapResult.SOLVED else TapResult.STEP)
