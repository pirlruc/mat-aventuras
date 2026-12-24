package pt.mataventuras.domain.prize

import kotlin.math.abs
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YoungerGamesTest {
    @Test
    fun balloonsFloatUpInTheirOwnLanes() {
        val rules = BalloonRules(Random(1), calm = false)
        (0..2).forEach { level ->
            var board = rules.deal(level, null)
            repeat(600) {
                val spots =
                    board.round.labels.indices
                        .map(board::spot)
                spots.forEachIndexed { one, a ->
                    assertTrue(a.x in 0f..1f)
                    spots.drop(one + 1).forEach { b -> assertTrue(abs(a.x - b.x) > 0.35f || abs(a.y - b.y) > 0.3f) }
                }
                board = rules.tick(board, 0.05f).board
            }
        }
        val first = rules.deal(0, null)
        assertTrue(
            rules
                .tick(first, 0.5f)
                .board
                .spot(0)
                .y < first.spot(0).y,
        )
    }

    @Test
    fun calmBalloonsHopInPlace() {
        val rules = BalloonRules(Random(1), calm = true)
        val board = rules.deal(2, null)
        val hopped = rules.tick(board, 1.6f).board
        board.round.labels.indices.forEach { index ->
            assertTrue(board.spot(index).y in 0f..1f)
            assertEquals(board.spot(index).x, hopped.spot(index).x)
            assertEquals(board.spot(index).y, hopped.spot(index).y, 0.05f)
            assertNotEquals(board.spot(index).y, hopped.spot(index).y)
        }
    }

    @Test
    fun aPoppedBalloonIsNotAskedAgain() {
        val rules = BalloonRules(Random(4), calm = false)
        val board = rules.deal(1, null)
        val target = board.round.labels.indexOf(board.round.target)
        assertEquals(PrizeAsk.Balloon(board.round.target.toInt()), board.ask)
        val popped = rules.play(board, PrizeMove.Choose(target))
        assertEquals(PrizeOutcome.HIT, popped.outcome)
        assertNotEquals(board.round.target, popped.board.round.target)
        assertEquals(PrizeOutcome.NONE, rules.play(popped.board, PrizeMove.Choose(target)).outcome)
        assertEquals(PrizeOutcome.MISS, rules.play(board, PrizeMove.Choose(-1)).outcome)
        assertEquals(board, rules.play(board, PrizeMove.SlideTo(0f)).board)
        assertEquals(BalloonFace.DOTS, rules.deal(2, board).face)
    }

    @Test
    fun aNewRoundNeverStartsWithTheLastQuestion() {
        (1..60).forEach { seed ->
            val random = Random(seed)
            val balloons = BalloonRules(random, calm = false)
            val balloon = balloons.deal(0, null)
            assertNotEquals(balloon.ask, balloons.deal(1, balloon).ask)
            val pond = FishRules(random, calm = false)
            val fish = pond.deal(1, null)
            assertNotEquals(fish.ask, pond.deal(2, fish).ask)
            val paints = ColourRules(random)
            val picture = paints.deal(0, null)
            assertNotEquals(picture.colour, paints.deal(1, picture).colour)
            val music = BubbleRules(random, calm = false)
            val bubbles = music.deal(0, null)
            assertNotEquals(bubbles.sequence.min(), music.deal(1, bubbles).sequence.min())
        }
    }

    @Test
    fun fishTurnAtTheEndOfTheirPart() {
        (0..2).forEach { level ->
            val rules = FishRules(Random(level), calm = false)
            var board = rules.deal(level, null)
            val seen = HashSet<Boolean>()
            repeat(900) {
                board = rules.tick(board, 0.05f).board
                board.fish.forEachIndexed { index, one ->
                    assertTrue(one.x in one.from..one.to)
                    assertTrue(board.spot(index).y in 0f..1f)
                }
                seen += board.fish.first().facesRight
            }
            assertEquals(setOf(true, false), seen)
        }
        val calm = FishRules(Random(1), calm = true).deal(2, null)
        assertTrue(calm.speed < 0.05f)
    }

    @Test
    fun theHookBringsOnlyTheRightFish() {
        val rules = FishRules(Random(5), calm = false)
        val board = rules.deal(1, null)
        val wrong = (board.target + 1) % board.fish.size
        var miss = rules.play(board, PrizeMove.Choose(wrong)).board
        assertFalse(miss.cast!!.holds)
        val stays = miss.fish[wrong].x
        val told = ArrayList<PrizeOutcome>()
        while (miss.cast != null) {
            val turn = rules.tick(miss, 0.05f)
            if (turn.outcome != PrizeOutcome.NONE) told += turn.outcome
            miss = turn.board
            if (miss.cast != null) assertEquals(stays, miss.fish[wrong].x)
        }
        assertEquals(listOf(PrizeOutcome.MISS), told)
        assertTrue(miss.caught.isEmpty())
        assertEquals(board.target, miss.target)

        var hit = rules.play(board, PrizeMove.Choose(board.target)).board
        assertEquals(hit, rules.play(hit, PrizeMove.Choose(wrong)).board)
        repeat(15) { hit = rules.tick(hit, 0.05f).board }
        assertTrue(hit.cast!!.holds)
        assertTrue(hit.cast.depth in 0f..1f)
        repeat(15) { hit = rules.tick(hit, 0.05f).board }
        assertNull(hit.cast)
        assertEquals(setOf(board.target), hit.caught)
        assertNotEquals(board.target, hit.target)
        assertEquals(hit, rules.play(hit, PrizeMove.Choose(board.target)).board)
        assertEquals(hit, rules.play(hit, PrizeMove.Choose(9)).board)
        assertEquals(hit, rules.play(hit, PrizeMove.Paint(0)).board)
    }

    @Test
    fun aPartNeedsTheAskedColour() {
        val rules = ColourRules(Random(6))
        val board = rules.deal(1, null)
        assertEquals(board, rules.tick(board, 1f).board)
        assertEquals(PrizeOutcome.MISS, rules.play(board, PrizeMove.Paint(board.part)).outcome)
        val wrongPot = board.pots.indexOfFirst { it != board.colour }
        val wrong = rules.play(board, PrizeMove.Choose(wrongPot)).board
        assertEquals(PrizeOutcome.MISS, rules.play(wrong, PrizeMove.Paint(board.part)).outcome)
        val held = rules.play(wrong, PrizeMove.Choose(board.pots.indexOf(board.colour))).board
        assertEquals(board.colour, held.held)
        assertEquals(held, rules.play(held, PrizeMove.Choose(7)).board)
        assertEquals(held, rules.play(held, PrizeMove.Steer(PrizeDirection.UP)).board)
        val otherPart = held.order.first { it != held.part }
        assertEquals(PrizeOutcome.MISS, rules.play(held, PrizeMove.Paint(otherPart)).outcome)
        val done = rules.play(held, PrizeMove.Paint(held.part))
        assertEquals(PrizeOutcome.HIT, done.outcome)
        assertEquals(mapOf(board.part to board.colour), done.board.painted)
        assertNotEquals(board.colour, done.board.colour)
        assertTrue(done.board.colour in done.board.pots)
        assertEquals(
            3,
            done.board.pots
                .distinct()
                .size,
        )
    }

    @Test
    fun picturePartsAreBigAndDoNotOverlap() {
        PaintPicture.entries.forEach { picture ->
            assertEquals(picture.name, picture.round + 3, picture.parts.size)
            picture.parts.forEachIndexed { index, part ->
                val touch = part.touch
                assertTrue("$picture $part", touch.width > 0.29f && touch.height > 0.29f)
                assertTrue(
                    "$picture $part",
                    touch.left >= 0f && touch.top >= 0f && touch.right <= 1f && touch.bottom <= 1f,
                )
                picture.parts.drop(index + 1).map { it.touch }.forEach { other ->
                    val apart =
                        touch.right <= other.left ||
                            other.right <= touch.left ||
                            touch.bottom <= other.top ||
                            other.bottom <= touch.top
                    assertTrue("$picture $part $other", apart)
                }
            }
        }
    }

    @Test
    fun aWrongBubbleDoesNotSendTheCountBack() {
        val rules = BubbleRules(Random(7), calm = false)
        val board = rules.deal(1, null)
        val one = rules.play(board, PrizeMove.Choose(board.next))
        assertEquals(PrizeOutcome.HIT, one.outcome)
        assertEquals(2, one.stars)
        assertTrue(one.board.gone(board.next))
        val wrong = one.board.numbers.indexOf(one.board.sequence.last())
        val miss = rules.play(one.board, PrizeMove.Choose(wrong))
        assertEquals(PrizeOutcome.MISS, miss.outcome)
        assertEquals(1, miss.board.step)
        assertEquals(PrizeOutcome.NONE, rules.play(one.board, PrizeMove.Choose(board.next)).outcome)
        assertEquals(PrizeOutcome.NONE, rules.play(one.board, PrizeMove.Choose(9)).outcome)
        assertEquals(PrizeOutcome.NONE, rules.play(one.board, PrizeMove.Paint(0)).outcome)
        val late = rules.tick(one.board, 0.9f).board
        assertFalse(late.onBeat)
        assertEquals(1, rules.play(late, PrizeMove.Choose(late.next)).stars)
        assertEquals(PrizeAsk.Count(board.sequence, 0), board.ask)
    }

    @Test
    fun theLastRoundOfBubblesCanGoBackwards() {
        val rounds = (1..20).map { BubbleRules(Random(it), calm = true).deal(2, null) }
        assertTrue(rounds.any { it.sequence == it.sequence.sortedDescending() })
        assertTrue(rounds.any { it.sequence == it.sequence.sorted() })
        rounds.forEach { board ->
            assertTrue(board.onBeat)
            board.numbers.indices.forEach { index ->
                assertTrue(board.spot(index).x in 0f..1f)
                assertTrue(board.spot(index).y in 0f..1f)
            }
        }
    }

    @Test
    fun aThingIsRepeatedOnlyWhenThereIsNoOther() {
        assertEquals("a", Random(1).other(listOf("a"), "a"))
        assertTrue((1..20).all { Random(it).other(listOf("a", "b"), "a") == "b" })
    }
}
