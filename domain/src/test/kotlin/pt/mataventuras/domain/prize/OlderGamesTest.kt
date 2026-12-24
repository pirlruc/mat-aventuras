package pt.mataventuras.domain.prize

import kotlin.math.abs
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OlderGamesTest {
    @Test
    fun sumsStayInTheirLevelAndNeverRepeatAResult() {
        (0..2).forEach { level ->
            val random = Random(level + 10)
            var last: PrizeSum? = null
            repeat(500) {
                val sum = PrizeSums.next(random, level, last)
                assertNotEquals(last?.result, sum.result)
                assertTrue("$sum", sum.result in 0..90)
                if (level == 0) assertTrue("$sum", sum.sign == SumSign.PLUS && sum.result <= 10)
                if (level == 1) assertTrue("$sum", sum.sign != SumSign.TIMES && sum.result <= 20)
                listOf(2, 3, 4).forEach { count ->
                    val options = PrizeSums.options(random, sum, count)
                    assertEquals(count, options.distinct().size)
                    assertTrue(sum.result in options && options.all { it >= 0 })
                }
                last = sum
            }
        }
    }

    @Test
    fun theSnakeWaitsAtTheHedgeAndNeverLoses() {
        val rules = SnakeRules(Random(1), calm = false)
        var board = rules.deal(0, null).copy(apples = emptyMap())
        repeat(400) { board = rules.tick(board, 0.05f).board }
        assertTrue(board.resting)
        assertEquals(SnakeBoard.COLUMNS - 1, board.body.first().column)
        val back = rules.play(board, PrizeMove.Steer(PrizeDirection.LEFT)).board
        assertEquals(PrizeDirection.RIGHT, back.heading)
        val up = rules.play(board, PrizeMove.Steer(PrizeDirection.UP)).board
        assertFalse(up.resting)
        val moved = rules.tick(up, 1f).board
        assertEquals(board.body.first().row - 1, moved.body.first().row)
        assertEquals(board, rules.play(board, PrizeMove.Choose(1)).board)
    }

    @Test
    fun applesNeverWallInTheRightOne() {
        (1..300).forEach { seed ->
            val places =
                SnakeRules(Random(seed), calm = false)
                    .deal(0, null)
                    .apples.values
                    .toList()
            assertEquals(3, places.size)
            places.forEachIndexed { at, one ->
                places.drop(at + 1).forEach { other ->
                    assertTrue("seed=$seed", abs(one.column - other.column) > 1 || abs(one.row - other.row) > 1)
                }
            }
        }
    }

    @Test
    fun aWrongAppleGoesAwayAndTheSnakeKeepsItsSize() {
        val rules = SnakeRules(Random(2), calm = true)
        val dealt = rules.deal(0, null)
        assertEquals(dealt, rules.tick(dealt, 5f).board)
        val wrong = dealt.apples.keys.first { it != dealt.round.correct }
        val ready = dealt.copy(apples = dealt.apples + (wrong to dealt.ahead))
        val turn = rules.play(ready, PrizeMove.Steer(PrizeDirection.RIGHT))
        assertEquals(PrizeOutcome.MISS, turn.outcome)
        assertEquals(ready.body.size, turn.board.body.size)
        assertFalse(wrong in turn.board.apples)
        val right = dealt.copy(apples = dealt.apples + (dealt.round.correct to dealt.ahead))
        val eaten = rules.play(right, PrizeMove.Steer(PrizeDirection.RIGHT))
        assertEquals(PrizeOutcome.HIT, eaten.outcome)
        assertEquals(ready.body.size + 1, eaten.board.body.size)
        assertNotEquals(dealt.ask, eaten.board.ask)
        val head = eaten.board.body.first()
        eaten.board.apples.values.forEach { apple ->
            assertFalse(apple in eaten.board.body)
            assertTrue(apple.column != head.column && apple.row != head.row)
        }
    }

    @Test
    fun everyBlockRuleKnowsItsNumbers() {
        assertTrue(BlockRule.Even.wants(4) && !BlockRule.Even.wants(5))
        assertTrue(BlockRule.Odd.wants(5) && !BlockRule.Odd.wants(4))
        assertTrue(BlockRule.MoreThan(7).wants(8) && !BlockRule.MoreThan(7).wants(7))
        assertTrue(BlockRule.LessThan(7).wants(6) && !BlockRule.LessThan(7).wants(7))
        assertTrue(BlockRule.Makes(7).wants(7) && !BlockRule.Makes(7).wants(6))
    }

    @Test
    fun theWallHasEnoughAskedBlocks() {
        (1..60).forEach { seed ->
            val rules = BreakoutRules(Random(seed), calm = false)
            var last: BreakoutBoard? = null
            listOf(6 to 3, 9 to 4, 12 to 5).forEachIndexed { round, (blocks, asked) ->
                val board = rules.deal(round, last)
                assertEquals(blocks, board.blocks.size)
                assertEquals(asked, board.left)
                assertNotEquals(last?.ask, board.ask)
                assertTrue(board.blocks.all { it.place.left >= 0f && it.place.right <= 1.001f })
                assertTrue(board.blocks.all { (it.sum != null) == (round == 2) })
                last = board
            }
        }
    }

    @Test
    fun theBallBouncesWaitsAndComesBack() {
        val rules = BreakoutRules(Random(3), calm = false)
        val board = rules.deal(0, null)
        val moved = rules.play(board, PrizeMove.Steer(PrizeDirection.LEFT)).board
        assertTrue(moved.paddle < board.paddle)
        assertEquals(board, rules.play(board, PrizeMove.Choose(1)).board)
        assertEquals(0.85f, rules.play(board, PrizeMove.SlideTo(9f)).board.paddle, 0.001f)
        val waits = rules.tick(moved, 0.05f).board
        assertEquals(moved.paddle, waits.ball.x)
        val thrown = rules.tick(waits, 1f).board
        assertTrue(thrown.ball.vy < 0f)

        fun fly(ball: PrizeBall) =
            rules.tick(board.copy(blocks = board.blocks, ball = ball, paddle = 0.15f), 0.05f).board
        assertTrue(fly(PrizeBall(0.02f, 0.6f, -0.4f, 0.1f)).ball.vx > 0f)
        assertTrue(fly(PrizeBall(0.98f, 0.6f, 0.4f, 0.1f)).ball.vx < 0f)
        val open = board.copy(blocks = board.blocks.map { it.copy(broken = true) })
        val sky = rules.tick(open.copy(ball = PrizeBall(0.5f, 0.01f, 0f, -0.4f)), 0.05f).board
        assertTrue(sky.ball.vy > 0f)
        assertTrue(fly(PrizeBall(0.15f, 0.9f, 0f, 0.4f)).ball.vy < 0f)
        assertTrue(fly(PrizeBall(0.8f, 0.9f, 0f, 0.4f)).ball.vy > 0f)
        assertTrue(fly(PrizeBall(0.8f, 0.99f, 0f, 0.4f)).ball.rest > 0f)
        val calm = BreakoutRules(Random(3), calm = true)
        val far = calm.deal(0, null).copy(ball = PrizeBall(0.95f, 0.9f, 0f, 0.4f), paddle = 0.25f)
        assertTrue(
            calm
                .tick(far, 0.05f)
                .board.ball.vy < 0f,
        )
    }

    @Test
    fun onlyAnAskedBlockBreaks() {
        val rules = BreakoutRules(Random(4), calm = false)
        val board = rules.deal(0, null)
        val other = board.blocks.indexOfFirst { !it.asked }
        val asked = board.blocks.indexOfFirst { it.asked }

        fun under(index: Int): PrizeBall {
            val place = board.blocks[index].place
            return PrizeBall((place.left + place.right) / 2, place.bottom + 0.03f, 0f, -0.4f)
        }
        val bounced = rules.tick(board.copy(ball = under(other)), 0.05f)
        assertEquals(PrizeOutcome.NONE, bounced.outcome)
        assertEquals(other, bounced.board.bumped)
        assertTrue(bounced.board.ball.vy > 0f)
        assertEquals(board.blocks, bounced.board.blocks)
        assertTrue(
            rules
                .tick(bounced.board, 0.01f)
                .board.ball.vy > 0f,
        )
        val helped = rules.tick(board.copy(ball = under(other).copy(aimed = true)), 0.05f)
        assertTrue(helped.board.ball.vy < 0f)
        val broken = rules.tick(board.copy(ball = under(asked)), 0.05f)
        assertEquals(PrizeOutcome.HIT, broken.outcome)
        assertTrue(broken.board.blocks[asked].broken)
        assertEquals(board.left - 1, broken.board.left)
    }

    @Test
    fun aVisitorOnlyTicklesTheTower() {
        val rules = TowerRules(Random(5), calm = false)
        var board = rules.deal(0, null)
        assertEquals(3, board.visitors.size)
        assertEquals(0, board.front)
        repeat(420) { board = rules.tick(board, 0.05f).board }
        assertTrue(board.tickles > 0)
        assertTrue(board.visitors.all { it.y < 1f })
        assertTrue(TowerRules(Random(5), calm = true).deal(0, null).speed < board.speed)
    }

    @Test
    fun aRightAnswerSendsTheNearestVisitorHome() {
        val rules = TowerRules(Random(6), calm = false)
        val board = rules.deal(2, null)
        val right = board.answers.indexOf(board.visitors[board.front].sum.result)
        assertEquals(PrizeOutcome.MISS, rules.play(board, PrizeMove.Choose((right + 1) % 4)).outcome)
        assertEquals(PrizeOutcome.NONE, rules.play(board, PrizeMove.Choose(8)).outcome)
        assertEquals(PrizeOutcome.NONE, rules.play(board, PrizeMove.SlideTo(0f)).outcome)
        val next = rules.play(board, PrizeMove.Choose(right))
        assertEquals(PrizeOutcome.HIT, next.outcome)
        assertTrue(next.board.visitors[board.front].gone)
        assertNotEquals(board.ask, next.board.ask)
        assertTrue(next.board.visitors[next.board.front].y >= 0f)
        board.visitors.zipWithNext { a, b -> assertNotEquals(a.lane, b.lane) }
        val still = rules.tick(next.board, 0.05f).board
        assertEquals(next.board.visitors[0].y, still.visitors[0].y)
    }

    @Test
    fun theRunnerTakesTheGateOfItsLane() {
        val rules = RunnerRules(Random(7), calm = false)
        val board = rules.deal(1, null)
        val wrong = (board.right + 1) % board.gates.size
        val there = rules.play(board, PrizeMove.Choose(wrong)).board
        assertEquals(wrong, there.lane)
        val miss = rules.tick(there.copy(near = 0.999f), 0.05f)
        assertEquals(PrizeOutcome.MISS, miss.outcome)
        assertEquals(0f, miss.board.near)
        assertEquals(0, miss.board.passed)
        assertNotEquals(board.ask, miss.board.ask)
        val hit = rules.tick(board.copy(near = 0.999f, lane = board.right), 0.05f)
        assertEquals(PrizeOutcome.HIT, hit.outcome)
        assertEquals(1, hit.board.passed)
        assertEquals(board, rules.play(board, PrizeMove.Choose(5)).board)
        assertEquals(board, rules.play(board, PrizeMove.Paint(0)).board)
        assertEquals(1, rules.play(board, PrizeMove.Steer(PrizeDirection.RIGHT)).board.lane)
        assertEquals(0, rules.play(board, PrizeMove.Steer(PrizeDirection.LEFT)).board.lane)
    }

    @Test
    fun aSecondTapOnTheSameGateSprints() {
        val rules = RunnerRules(Random(8), calm = false)
        val board = rules.deal(0, null)
        val fast = rules.play(board, PrizeMove.Choose(board.lane)).board
        assertTrue(fast.sprint)
        val slow = rules.tick(board, 0.5f).board
        assertTrue(rules.tick(fast, 0.5f).board.near > slow.near)
        val calm = RunnerRules(Random(8), calm = true)
        val waits = calm.deal(0, null)
        assertEquals(waits, calm.tick(waits, 5f).board)
        assertEquals(PrizeOutcome.HIT, calm.play(waits, PrizeMove.Choose(waits.right)).outcome)
        assertTrue(abs(slow.near - 0.5f / 7f) < 0.001f)
    }
}
