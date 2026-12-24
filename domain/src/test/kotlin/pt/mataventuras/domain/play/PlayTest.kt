package pt.mataventuras.domain.play

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayTest {
    private fun faces(vararg values: Int): List<Face> = values.map { Face.Number(it) }

    @Test
    fun `a wrong option is a miss once and the question stays`() {
        val play = Play.Choice(faces(1, 2, 3), answer = 2)
        val missed = play.tap(play.start(), 0)
        assertEquals(Tapped(Board(done = setOf(0)), TapResult.MISS), missed)
        assertEquals(TapResult.NONE, play.tap(missed.board, 0).result)
        assertEquals(TapResult.SOLVED, play.tap(missed.board, 2).result)
    }

    @Test
    fun `equal tiles can stand in for each other`() {
        val play = Play.Order(tiles = faces(1, 2, 1), order = faces(1, 1, 2))
        val first = play.tap(play.start(), 2)
        assertEquals(TapResult.STEP, first.result)
        assertEquals(TapResult.MISS, play.tap(first.board, 1).result)
        assertEquals(TapResult.NONE, play.tap(first.board, 2).result)
        assertEquals(TapResult.MISS, play.tap(first.board, 9).result)
        val second = play.tap(first.board, 0)
        assertEquals(TapResult.SOLVED, play.tap(second.board, 1).result)
    }

    @Test
    fun `sorting moves to the next item only when the basket is right`() {
        val play = Play.Sort(baskets = faces(0, 1), items = faces(5, 6), home = listOf(1, 0))
        assertEquals(Tapped(Board(), TapResult.MISS), play.tap(play.start(), 0))
        val first = play.tap(play.start(), 1)
        assertEquals(1, first.board.focus)
        assertEquals(TapResult.SOLVED, play.tap(first.board, 0).result)
        assertEquals(TapResult.MISS, play.tap(Board(focus = 2), 0).result)
    }

    @Test
    fun `a sudoku can be filled in any order`() {
        val play = Play.Sudoku(faces(1, 2), solution = listOf(0, 1, 1, 0), blanks = setOf(1, 2))
        assertEquals(1, play.start().focus)
        val moved = play.focus(play.start(), 2)
        assertEquals(2, moved.focus)
        assertEquals("a given cell cannot be chosen", moved, play.focus(moved, 0))
        assertNull(play.shown(moved, 2))
        assertEquals(Face.Number(1), play.shown(moved, 0))
        assertEquals(Tapped(moved, TapResult.MISS), play.tap(moved, 0))
        val first = play.tap(moved, 1)
        assertEquals(TapResult.STEP, first.result)
        assertEquals(1, first.board.focus)
        assertEquals(Face.Number(2), play.shown(first.board, 2))
        assertEquals(TapResult.SOLVED, play.tap(first.board, 1).result)
    }

    @Test
    fun `a soup accepts a word from either end`() {
        val play = Play.Soup(faces(1, 2, 3, 4), columns = 2, paths = listOf(listOf(0, 1), listOf(2, 3)))
        assertEquals(TapResult.NONE, play.tap(play.start(), 0).result)
        assertEquals(TapResult.NONE, play.trace(play.start(), emptyList()).result)
        assertEquals(TapResult.MISS, play.trace(play.start(), listOf(0, 2)).result)
        val first = play.trace(play.start(), listOf(1, 0))
        assertEquals(TapResult.STEP, first.result)
        assertEquals(setOf(0, 1), play.foundCells(first.board))
        assertEquals(TapResult.NONE, play.trace(first.board, listOf(0, 1)).result)
        assertEquals(TapResult.SOLVED, play.trace(first.board, listOf(2, 3)).result)
    }

    @Test
    fun `a hunt counts a wrong cell`() {
        val play = Play.Soup(faces(1, 2, 1, 4), columns = 2, paths = listOf(listOf(0), listOf(2)))
        assertEquals(TapResult.MISS, play.tap(play.start(), 1).result)
        assertEquals(TapResult.STEP, play.tap(play.start(), 2).result)
    }

    @Test
    fun `a wrong pair stays open and is not a miss`() {
        val play = Play.Pairs(faces(1, 2, 1, 2), keys = listOf(0, 1, 0, 1))
        val one = play.tap(play.start(), 0).board
        assertEquals(TapResult.NONE, play.tap(one, 0).result)
        val wrong = play.tap(one, 1)
        assertEquals(Tapped(Board(open = listOf(0, 1)), TapResult.NONE), wrong)
        val again = play.tap(wrong.board, 0).board
        assertEquals("a third tap closes the wrong pair", listOf(0), again.open)
        val pair = play.tap(again, 2)
        assertEquals(TapResult.STEP, pair.result)
        assertEquals(TapResult.NONE, play.tap(pair.board, 2).result)
        assertEquals(TapResult.SOLVED, play.tap(play.tap(pair.board, 1).board, 3).result)
    }

    @Test
    fun `a board that cannot be solved is refused`() {
        val refused =
            listOf<() -> Play>(
                { Play.Choice(faces(1), answer = 1) },
                { Play.Choice(faces(1, 1), answer = 0) },
                { Play.Order(faces(1), faces(2)) },
                { Play.Sort(faces(1), faces(1), home = emptyList()) },
                { Play.Sort(faces(1), faces(1), home = listOf(1)) },
                { Play.Pairs(faces(1), keys = emptyList()) },
                { Play.Pairs(faces(1, 2, 3), keys = listOf(0, 0, 0)) },
            )
        refused.forEach { make -> assertThrows(IllegalArgumentException::class.java) { make() } }
        assertTrue(refused.isNotEmpty())
    }

    @Test
    fun `a line in a soup is straight or nothing`() {
        val play = Play.Soup(faces(1, 2, 3, 4, 5, 6, 7, 8, 9), columns = 3, paths = listOf(listOf(0, 1, 2)))
        val lines = mapOf((4 to 4) to listOf(4), (0 to 2) to listOf(0, 1, 2), (6 to 0) to listOf(6, 3, 0))
        lines.forEach { (ends, line) -> assertEquals(line, play.line(ends.first, ends.second)) }
        assertEquals(listOf(8, 4, 0), play.line(8, 0))
        assertEquals(listOf(2, 4, 6), play.line(2, 6))
        assertEquals(emptyList<Int>(), play.line(0, 5))
        assertEquals(TapResult.NONE, play.trace(play.start(), emptyList()).result)
        assertEquals(TapResult.NONE, play.trace(play.start(), listOf(5)).result)
        assertEquals(TapResult.MISS, play.trace(play.start(), listOf(3, 4)).result)
        assertEquals(TapResult.SOLVED, play.trace(play.start(), listOf(2, 1, 0)).result)
    }
}
