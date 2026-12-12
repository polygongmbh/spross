package net.spross.kern.memory

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import net.spross.kern.box.Box
import net.spross.kern.box.BoxEngine
import net.spross.kern.box.BoxState
import net.spross.kern.box.StreakHealth
import net.spross.kern.model.Card
import net.spross.kern.model.Rating
import net.spross.kern.model.Realization
import net.spross.kern.model.ReviewLogEntry

/** The memory game: which words a board holds, and how turns, pairs and the end go. */
class MemoryGameTests {
    private val now = Box.day1

    /** A de → sw box of [words] words, each answered once; [struggling] of them last answered Again. */
    private fun box(words: Int = 20, struggling: Set<Int> = emptySet(), cards: List<Card> = (1..words).map { Box.word(it) }): BoxState {
        var state = Box.state(cards)
        for (card in cards) {
            val n = card.id.drop(1).toInt()
            val sched = Box.sched(card.id, dueMillis = now + 86_400_000L, lastReviewMillis = now - 86_400_000L)
            val rating = if (n in struggling) Rating.Again else Rating.Good
            state = Box.inject(state, sched.copy(log = listOf(ReviewLogEntry(Box.instant(now - 86_400_000L), rating))))
        }
        return state
    }

    private val solo = listOf(MemoryPlayer(null, "de", "sw"))
    private fun setup(players: List<MemoryPlayer> = solo, faces: MemoryFaces = MemoryFaces.Words) =
        MemorySetup(players, faces, MemorySize.Small)

    private fun game(players: List<MemoryPlayer> = solo): MemoryGame =
        assertNotNull(MemoryPool.of(null, box()).deal(setup(players), seed = 7))

    private fun MemoryGame.partnerOf(index: Int): Int =
        cards.indices.first { it != index && cards[it].cardId == cards[index].cardId }

    private fun MemoryGame.strangerOf(index: Int): Int =
        cards.indices.first { cards[it].cardId != cards[index].cardId && state(it) == MemoryCardState.Down }

    private fun flip(game: MemoryGame, vararg indices: Int): MemoryReduction {
        var reduction = MemoryReduction(game, emptyList())
        for (i in indices) reduction = MemoryGames.reduce(reduction.game, MemoryIntent.Flip(i, now))
        return reduction
    }

    @Test
    fun aBoardMixesInTheStrugglingWords() {
        val game = assertNotNull(MemoryPool.of(null, box(struggling = setOf(17, 19))).deal(setup(), seed = 1))
        val ids = game.cards.map { it.cardId }.toSet()
        assertEquals(MemorySize.Small.pairs, ids.size)
        assertTrue("w17" in ids && "w19" in ids)
    }

    @Test
    fun noTwoWordsOnABoardShareAFace() {
        val twins = (1..10).map { Box.word(it) } + (11..20).map { n ->
            Box.word(n).copy(target = Realization("sw", "t${n - 10}"))
        }
        val game = assertNotNull(MemoryPool.of(null, box(cards = twins)).deal(setup(), seed = 3))
        val texts = game.cards.groupBy { it.face.text }.values
        assertTrue(texts.all { faces -> faces.map { it.cardId }.toSet().size == 1 })
    }

    @Test
    fun pictureFacesTakeOnlyWordsWhosePictureDepictsThem() {
        val cards = (1..12).map { n -> Box.word(n).copy(emoji = "🍎$n", depicts = n <= 6) }
        val pool = MemoryPool.of(null, box(cards = cards))
        val game = assertNotNull(pool.deal(setup(faces = MemoryFaces.Pictures), seed = 2))
        assertEquals((1..6).map { Box.id(it) }.toSet(), game.cards.map { it.cardId }.toSet())
        assertEquals(listOf(MemorySize.Small), pool.sizes(solo, MemoryFaces.Pictures))
    }

    /** A German learning Swahili and a Swahili speaker learning German play one board in de and sw. */
    @Test
    fun playersLearningEachOthersLanguagesShareTheirPair() {
        val mirrored = listOf(MemoryPlayer("Anna", "de", "sw"), MemoryPlayer("Baraka", "sw", "de"))
        val game = assertNotNull(MemoryPool.of(null, box()).deal(setup(mirrored), seed = 4))
        assertEquals(setOf("de", "sw"), game.cards.map { it.face.lang }.toSet())
    }

    /** A player whose languages the box does not hold draws from the catalog's pair for them. */
    @Test
    fun aPlayerWithOtherLanguagesGetsWordsInThem() {
        val english = (1..20).associate { n -> Box.id(n) to Box.word(n).copy(source = Realization("en", "e$n")) }
        val pool = MemoryPool(box()) { source, target -> if (source == "en" && target == "sw") english else emptyMap() }
        val game = assertNotNull(pool.deal(setup(solo + MemoryPlayer(null, "en", "sw")), seed = 5))
        assertEquals(setOf("de", "en", "sw"), game.cards.map { it.face.lang }.toSet())
    }

    @Test
    fun aBoxWithTooFewMetWordsOffersNoGame() {
        assertFalse(MemoryPool.offered(box(words = MemorySize.Small.pairs - 1)))
        assertTrue(MemoryPool.offered(box(words = MemorySize.Small.pairs)))
    }

    @Test
    fun aFoundPairKeepsTheTurn() {
        val game = game(listOf(MemoryPlayer(null, "de", "sw"), MemoryPlayer(null, "sw", "de")))
        val played = flip(game, 0, game.partnerOf(0)).game
        assertEquals(0, played.turn)
        assertEquals(listOf(1, 0), played.scores)
        assertEquals(MemoryCardState.Found, played.state(0))
    }

    @Test
    fun aMissPassesTheTurnAndTurnsBackOnTheNextFlip() {
        val game = game(listOf(MemoryPlayer(null, "de", "sw"), MemoryPlayer(null, "sw", "de")))
        val stranger = game.strangerOf(0)
        val missed = flip(game, 0, stranger)
        assertEquals(1, missed.game.turn)
        assertTrue(MemoryEffect.Passed(1) in missed.effects)
        assertEquals(MemoryCardState.Missed, missed.game.state(0))

        val third = game.cards.indices.first { it != 0 && it != stranger }
        val next = flip(missed.game, third).game
        assertEquals(MemoryCardState.Down, next.state(0))
        assertEquals(MemoryCardState.Up, next.state(third))
    }

    @Test
    fun aClearedSoloBoardIsTimedAndKeptAsARecordAndRenewsTheStreak() {
        var reduction = MemoryReduction(game(), emptyList())
        val start = now
        for (i in reduction.game.cards.indices) {
            val game = reduction.game
            if (game.state(i) == MemoryCardState.Found) continue
            reduction = MemoryGames.reduce(game, MemoryIntent.Flip(i, start + i * 1_000L))
            reduction = MemoryGames.reduce(reduction.game, MemoryIntent.Flip(game.partnerOf(i), start + i * 1_000L + 500))
        }
        val result = assertNotNull(reduction.effects.filterIsInstance<MemoryEffect.Finished>().singleOrNull()).result
        assertTrue(result.elapsedMs > 0)
        assertTrue(result.beats(null))
        assertFalse(result.beats(result.elapsedMs))

        val booked = BoxEngine.bookDrillAnswers(box(words = 0), result.dayAnswers, now, Box.TZ)
        assertEquals(StreakHealth.Earned, BoxEngine.statistics(booked, now, Box.TZ).streakHealth)
    }

    @Test
    fun aSharedBoardKeepsNoRecordAndATieIsShared() {
        var game = game(listOf(MemoryPlayer(null, "de", "sw"), MemoryPlayer(null, "sw", "de")))
        // Player 1 finds three pairs, misses once, and player 2 finds the other three.
        var found = 0
        for (i in game.cards.indices) {
            if (game.state(i) == MemoryCardState.Found) continue
            if (found == 3) game = flip(game, i, game.strangerOf(i)).game.let { MemoryGames.reduce(it, MemoryIntent.Hide).game }
            val reduction = flip(game, i, game.partnerOf(i))
            game = reduction.game
            found++
            reduction.effects.filterIsInstance<MemoryEffect.Finished>().singleOrNull()?.let {
                assertNull(it.result.recordKey)
                assertEquals(listOf(0, 1), it.result.winners)
            }
        }
        assertTrue(game.finished)
    }
}
