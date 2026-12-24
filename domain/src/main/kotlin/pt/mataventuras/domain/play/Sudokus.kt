package pt.mataventuras.domain.play

import pt.mataventuras.domain.model.LearningModule
import pt.mataventuras.domain.text.Phrase
import pt.mataventuras.domain.text.TextId

/** Small sudokus drawn at random. Each one has a single solution. */
internal object Sudokus {
    /** Rows and columns of a box, by grid size. */
    private val BOXES = mapOf(4 to (2 to 2), 6 to (2 to 3))

    fun make(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val size = if (deal.young || deal.level < 2) 4 else 6
        val solution = grid(deal, size)
        val blanks = blanks(deal, solution, size, wanted(deal, size))
        val symbols =
            when (skill) {
                LearningModule.SHAPES -> deal.shapes(size)
                LearningModule.COUNTING -> deal.some(COUNTABLE, size).map { Face.Picture(it) }
                else -> (1..size).map { Face.Number(it) }
            }
        return Exercise(
            skill = skill,
            game = GameType.SUDOKU,
            key = "$solution$blanks",
            prompt = Phrase(if (blanks.size == 1) TextId.SUDOKU_ONE else TextId.SUDOKU_FILL),
            play = Play.Sudoku(symbols, solution, blanks),
        )
    }

    private fun wanted(
        deal: Deal,
        size: Int,
    ): Int =
        when {
            deal.young -> 1 + deal.level.coerceAtMost(2)
            size == 4 -> 4 + deal.level
            else -> 6 + deal.level
        }

    /** A full grid: a known one with its symbols, rows, and columns mixed inside their boxes. */
    private fun grid(
        deal: Deal,
        size: Int,
    ): List<Int> {
        val (boxRows, boxColumns) = BOXES.getValue(size)
        val symbols = deal.mix(0 until size)
        val rows = deal.mix(0 until size / boxRows).flatMap { b -> deal.mix(0 until boxRows).map { b * boxRows + it } }
        val columns =
            deal.mix(0 until size / boxColumns).flatMap { b ->
                deal.mix(0 until boxColumns).map { b * boxColumns + it }
            }
        return rows.flatMap { r ->
            columns.map { c -> symbols[(boxColumns * (r % boxRows) + r / boxRows + c) % size] }
        }
    }

    /** Empties cells while the grid still has one solution. */
    private fun blanks(
        deal: Deal,
        solution: List<Int>,
        size: Int,
        wanted: Int,
    ): Set<Int> {
        val blanks = sortedSetOf<Int>()
        for (cell in deal.mix(solution.indices)) {
            if (blanks.size == wanted) break
            blanks += cell
            if (solutions(solution.mapIndexed { i, s -> if (i in blanks) EMPTY else s }, size) > 1) blanks -= cell
        }
        return blanks
    }

    /** How many ways [cells] can be filled. Stops at two. */
    fun solutions(
        cells: List<Int>,
        size: Int,
    ): Int {
        val cell = cells.indexOf(EMPTY)
        if (cell < 0) return 1
        var found = 0
        for (symbol in free(cells, cell, size)) {
            found += solutions(cells.toMutableList().also { it[cell] = symbol }, size)
            if (found > 1) break
        }
        return found
    }

    private fun free(
        cells: List<Int>,
        cell: Int,
        size: Int,
    ): Set<Int> {
        val used = cells.indices.filter { sees(it, cell, size) }.map { cells[it] }
        return (0 until size).toSet() - used.toSet()
    }

    /** True when two cells share a row, a column, or a box. */
    fun sees(
        a: Int,
        b: Int,
        size: Int,
    ): Boolean {
        val (boxRows, boxColumns) = BOXES.getValue(size)
        val sameBox =
            a / size / boxRows == b / size / boxRows && a % size / boxColumns == b % size / boxColumns
        return a / size == b / size || a % size == b % size || sameBox
    }

    /** Marks an empty cell. */
    const val EMPTY: Int = -1
}
