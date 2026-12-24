package pt.mataventuras.domain.play

import pt.mataventuras.domain.model.LearningModule
import pt.mataventuras.domain.text.Phrase
import pt.mataventuras.domain.text.TextId

/** Words hidden in a square of letters. Each word is there exactly once. */
internal object WordSoups {
    private val EASY = listOf(0 to 1, 1 to 0)
    private val ALL = EASY + listOf(1 to 1, 1 to -1)

    fun make(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val size = 6 + deal.level / 2
        val directions = if (deal.level < 2) EASY else ALL
        val known =
            deal
                .mix(deal.language.words)
                .map { deal.language.capital(it.text) }
                .filter { it.length in 3 until size }
        val grid = Grid(size, directions)
        val words = mutableListOf<String>()
        for (word in known) {
            if (words.size == 2 + deal.level / 2) break
            if (grid.place(word, words, deal)) words += word
        }
        grid.fill(words, deal)
        return Exercise(
            skill = skill,
            game = GameType.WORD_SOUP,
            key = "${words.sorted()}",
            prompt = Phrase(TextId.SOUP_WORDS),
            play = Play.Soup(grid.cells.map { Face.Text("$it") }, size, words.map { grid.find(it).single() }),
            scene = Scene.Grid(words.map { Face.Text(it) }, words.size),
        )
    }

    /** The letters while the soup is being made. */
    private class Grid(
        private val size: Int,
        private val directions: List<Pair<Int, Int>>,
    ) {
        val cells = CharArray(size * size) { HOLE }

        /** Every straight line of [length] cells. */
        private fun lines(length: Int): List<List<Int>> =
            cells.indices.flatMap { start ->
                directions.mapNotNull { (down, right) ->
                    val rows = List(length) { start / size + it * down }
                    val columns = List(length) { start % size + it * right }
                    val inside = rows.last() < size && columns.last() in 0 until size
                    if (inside) rows.zip(columns) { r, c -> r * size + c } else null
                }
            }

        /** Writes [word] unless there is no room, or [others] and it would not each be there once. */
        fun place(
            word: String,
            others: List<String>,
            deal: Deal,
        ): Boolean {
            val free =
                lines(word.length).filter { line ->
                    line.indices.all { cells[line[it]] in listOf(HOLE, word[it]) }
                }
            if (free.isEmpty()) return false
            val before = cells.copyOf()
            deal.pick(free).forEachIndexed { i, cell -> cells[cell] = word[i] }
            val clear = (others + word).all { find(it).size == 1 }
            if (!clear) before.copyInto(cells)
            return clear
        }

        /** Where [word] can be read, in either direction. */
        fun find(word: String): List<List<Int>> =
            lines(word.length).filter { line ->
                val read = line.map { cells[it] }.joinToString("")
                read == word || read.reversed() == word
            }

        /** Fills the holes with letters of the words, so the words do not stand out. */
        fun fill(
            words: List<String>,
            deal: Deal,
        ) {
            val letters = words.joinToString("").toList().distinct()
            val spare = deal.language.capital(deal.language.alphabet).toList()
            for (hole in cells.indices.filter { cells[it] == HOLE }) {
                val fitting = deal.mix(letters) + deal.mix(spare)
                cells[hole] =
                    fitting.first { letter ->
                        cells[hole] = letter
                        words.all { find(it).size == 1 }
                    }
            }
        }
    }

    private const val HOLE = ' '
}
