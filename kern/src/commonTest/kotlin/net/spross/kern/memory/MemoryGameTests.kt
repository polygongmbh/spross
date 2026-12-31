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
import net.spross.kern.design.TypeScale
import net.spross.kern.model.Card
import net.spross.kern.model.Rating
import net.spross.kern.model.MemoryState
import net.spross.kern.model.Realization
import net.spross.kern.model.ReviewLogEntry

/** The memory game: which words a board holds, and how turns, pairs and the end go. */
class MemoryGameTests {
    private val now = Box.day1

    /** A de → sw box of [words] words, the first [met] of them answered once; [shaky] of them low in stability. */
    private fun box(
        words: Int = 20,
        shaky: Set<Int> = emptySet(),
        cards: List<Card> = (1..words).map { Box.word(it) },
        met: Int = cards.size,
    ): BoxState {
        var state = Box.state(cards)
        for (card in cards.take(met)) {
            val n = card.id.drop(1).toInt()
            val sched = Box.sched(card.id, dueMillis = now + 86_400_000L, lastReviewMillis = now - 86_400_000L)
            val memory = MemoryState(stability = if (n in shaky) 2.0 else 12.0, difficulty = 5.0)
            state = Box.inject(state, sched.copy(memory = memory, log = listOf(ReviewLogEntry(Box.instant(now - 86_400_000L), Rating.Good))))
        }
        return state
    }

    private val solo = listOf(MemoryPlayer(null))
    private val pair = solo + MemoryPlayer(null)
    private fun setup(
        players: List<MemoryPlayer> = solo,
        translation: String = "de",
        faces: MemoryFaces = MemoryFaces.Words,
        deck: MemoryDeck = MemoryDeck.Met,
    ) = MemorySetup(players, "sw", translation, faces, MemorySize.Small, deck)

    private fun MemoryGame.words(): Set<String> = cards.map { it.cardId }.toSet()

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
    fun aBoardMixesInTheShakyWords() {
        val game = assertNotNull(MemoryPool.of(null, box(shaky = setOf(17, 19))).deal(setup(), seed = 1))
        val ids = game.cards.map { it.cardId }.toSet()
        assertEquals(MemorySize.Small.pairs, ids.size)
        assertTrue("w17" in ids && "w19" in ids)
    }

    @Test
    fun noTwoWordsOnABoardShareAFace() {
        val twins = (1..15).map { Box.word(it) } + (16..30).map { n ->
            Box.word(n).copy(target = Realization("sw", "t${n - 15}"))
        }
        val game = assertNotNull(MemoryPool.of(null, box(cards = twins)).deal(setup(), seed = 3))
        val texts = game.cards.groupBy { it.face.text }.values
        assertTrue(texts.all { faces -> faces.map { it.cardId }.toSet().size == 1 })
    }

    @Test
    fun pictureFacesTakeOnlyWordsWhosePictureDepictsThem() {
        val cards = (1..24).map { n -> Box.word(n).copy(emoji = "🍎$n", depicts = n <= 12) }
        val pool = MemoryPool.of(null, box(cards = cards))
        val game = assertNotNull(pool.deal(setup(faces = MemoryFaces.Pictures), seed = 2))
        assertEquals((1..12).map { Box.id(it) }.toSet(), game.cards.map { it.cardId }.toSet())
        assertEquals(listOf(MemorySize.Small), pool.sizes(setup(faces = MemoryFaces.Pictures), MemorySize.entries))
    }

    @Test
    fun wordsWithPicturesTakeOnlyWordsThatHaveOne() {
        val cards = (1..24).map { n -> Box.word(n).copy(emoji = if (n <= 12) "🍎$n" else null) }
        val pool = MemoryPool.of(null, box(cards = cards))
        val game = assertNotNull(pool.deal(setup(faces = MemoryFaces.WordsWithPictures), seed = 2))
        assertEquals((1..12).map { Box.id(it) }.toSet(), game.cards.map { it.cardId }.toSet())
    }

    /** A German owner's table reading English: every pair is the Swahili word and its English translation. */
    @Test
    fun everyPairIsTranslatedIntoTheTablesLanguage() {
        val english = (1..20).associate { n -> Box.id(n) to Box.word(n).copy(source = Realization("en", "e$n")) }
        val pool = MemoryPool(box()) { source, target -> if (source == "en" && target == "sw") english else emptyMap() }
        val game = assertNotNull(pool.deal(setup(translation = "en"), seed = 5))
        val pairs = game.cards.groupBy { it.cardId }.values.map { cards -> cards.map { it.face.lang }.toSet() }
        assertTrue(pairs.all { it == setOf("sw", "en") })
    }

    @Test
    fun aLargeWindowOffersLargerBoardsHoweverItIsHeld() {
        val phone = MemorySize.offered(width = 320.0, height = 560.0, gap = 8.0)
        val foldable = MemorySize.offered(width = 669.0, height = 951.0, gap = 8.0)
        assertEquals(listOf(MemorySize.Small), phone)
        assertTrue(MemorySize.Large in foldable)
        assertEquals(foldable, MemorySize.offered(width = 951.0, height = 669.0, gap = 8.0))
    }

    /** 12 cards stand 3 × 4 and lie 4 × 3, each card keeping its neighbors: the last column becomes the first row. */
    @Test
    fun aWideWindowTurnsTheBoardAQuarter() {
        val cards = 12
        val upright = MemoryGrid.of(cards, width = 600.0, height = 900.0, gap = 8.0)
        val turned = MemoryGrid.of(cards, width = 900.0, height = 600.0, gap = 8.0)
        assertEquals(3, upright.columns)
        assertEquals((0 until cards).toList(), upright.slots)
        assertEquals(4, turned.columns)
        assertEquals(listOf(2, 5, 8, 11), turned.slots.take(4))
    }

    /** The same card shows a larger face on a tablet, and a phone's own on a phone. */
    @Test
    fun aTabletsCardsShowLargerFaces() {
        val grid = MemoryGrid.of(MemorySize.Medium.cards, width = 960.0, height = 1160.0, gap = 8.0)
        assertTrue(grid.faceScale(TypeScale(windowWidth = 1024.0, windowHeight = 1366.0)) > 1.0)
        assertEquals(1.0, grid.faceScale(TypeScale(windowWidth = 402.0, windowHeight = 874.0)))
    }

    /** Two areas of ten, the first met through, the second three words in, and a third not yet reached. */
    private val twoAreas = (1..10).map { Box.word(it, area = "home") } + (11..20).map { Box.word(it, area = "food") } +
        (21..30).map { Box.word(it, area = "later") }

    private fun grown(cards: List<Card> = twoAreas): BoxState {
        var state = box(cards = cards, met = 13)
        for (n in 11..13) {
            val sched = state.scheduling.getValue(Box.id(n))
            state = Box.inject(state, sched.copy(log = listOf(ReviewLogEntry(Box.instant(now - 3_600_000L), Rating.Good))))
        }
        return state
    }

    /** The met words are a choice of their own once there are enough of them to make a game feel like the owner's. */
    @Test
    fun theMetWordsAreAChoiceOnceThereAreEnough() {
        val cards = twoAreas + (31..40).map { Box.word(it, area = "far") }
        assertFalse(MemoryDeck.Met in MemoryPool.of(null, grown(cards)).decks(setup()))
        assertTrue(MemoryDeck.Met in MemoryPool.of(null, box(cards = cards, met = 35)).decks(setup()))
    }

    /** An area without pictures is no choice on a picture board, and a picked one leaves only the word faces. */
    @Test
    fun anAreaWithoutPicturesPlaysOnlyWithWords() {
        val pool = MemoryPool.of(null, grown())
        assertTrue(pool.decks(setup(faces = MemoryFaces.WordsWithPictures)).none { it is MemoryDeck.Area })
        assertEquals(listOf(MemoryFaces.Words), pool.faces(setup(deck = MemoryDeck.Area("food"))))
    }

    /** A dealt table opens again with its names, and a seat given up keeps its player for when it opens again. */
    @Test
    fun theLastTableSitsDownAgain() {
        val pool = MemoryPool.of(null, grown())
        val played = MemorySetup.opening(pool).seating(3).let {
            it.copy(players = listOf(MemoryPlayer("Anna"), MemoryPlayer(null), MemoryPlayer("Cleo")))
        }
        val reopened = MemorySetup.opening(pool, played.remembered)
        assertEquals(played.players, reopened.players)
        assertEquals(listOf("Anna", null, "Cleo", null), reopened.seating(1).seating(4).players.map { it.name })
    }

    /** An area's board holds its met and unmet words alike. */
    @Test
    fun anAreaDealsItsOwnWords() {
        val game = assertNotNull(MemoryPool.of(null, grown()).deal(setup(deck = MemoryDeck.Area("food")), seed = 4))
        assertTrue(game.words().containsAll((11..20).map { Box.id(it) }))
    }

    /** An area filling most of the board fills the rest with the met words, then the words the box would introduce next. */
    @Test
    fun aShortAreaFillsFromTheRestOfTheBox() {
        val cards = (1..7).map { Box.word(it, area = "small") } + (8..20).map { Box.word(it) }
        val game = assertNotNull(MemoryPool.of(null, box(cards = cards, met = 9)).deal(setup(deck = MemoryDeck.Area("small")), seed = 3))
        assertEquals((1..MemorySize.Small.pairs).map { Box.id(it) }.toSet(), game.words())
    }

    @Test
    fun anAreaFillingLessThanHalfTheBoardIsNoChoice() {
        val cards = (1..2).map { Box.word(it, area = "tiny") } + (3..20).map { Box.word(it) }
        val pool = MemoryPool.of(null, box(cards = cards))
        assertTrue(MemoryDeck.Area("tiny") !in pool.decks(setup()))
        assertTrue(pool.sizes(setup(deck = MemoryDeck.Area("tiny")), MemorySize.entries).isEmpty())
    }

    @Test
    fun theShakyDeckDealsShakyAndUpcomingWords() {
        val game = assertNotNull(MemoryPool.of(null, box(shaky = setOf(2, 5), met = 10)).deal(setup(deck = MemoryDeck.Shaky), seed = 6))
        val words = game.words()
        assertTrue(Box.id(2) in words && Box.id(5) in words)
        assertTrue((words - setOf(Box.id(2), Box.id(5))).all { it in (11..20).map(Box::id) })
    }

    /** Upcoming words without a picture take no turn from those with one, however far back these stand. */
    @Test
    fun aShakyPictureBoardIsHalfNewWords() {
        val cards = (1..80).map { n -> Box.word(n).copy(emoji = "🍎$n", depicts = n <= 20 || n > 60) }
        val pool = MemoryPool.of(null, box(cards = cards, shaky = (1..20).toSet(), met = 20))
        val game = assertNotNull(pool.deal(setup(faces = MemoryFaces.Pictures, deck = MemoryDeck.Shaky), seed = 6))
        assertEquals(MemorySize.Small.pairs / 2, game.words().count { it.drop(1).toInt() > 60 })
    }

    @Test
    fun theMetDeckLeavesUnmetWordsOut() {
        val pool = MemoryPool.of(null, box(met = 4))
        assertTrue(pool.sizes(setup(), MemorySize.entries).isEmpty())
        assertTrue(MemorySize.DEFAULT in pool.sizes(setup(deck = MemoryDeck.Everything), MemorySize.entries))
    }

    /** A board takes the largest size its words fill: fourteen words fill twelve pairs. */
    @Test
    fun aBoardTakesTheLargestSizeItsWordsFill() {
        val pool = MemoryPool.of(null, box(words = 14))
        assertEquals(MemorySize.Small, pool.fitted(setup(deck = MemoryDeck.Everything), MemorySize.entries)?.size)
    }

    /** A board larger than the default is dealt only once picked, and the next game opens on it. */
    @Test
    fun aLargerBoardIsThePlayersToPick() {
        val pool = MemoryPool.of(null, box(words = 60))
        val all = setup(deck = MemoryDeck.Everything)
        assertEquals(MemorySize.DEFAULT, pool.fitted(all, MemorySize.entries)?.size)
        val larger = pool.boards(all, MemorySize.entries).last()
        val picked = assertNotNull(pool.fitted(all.copy(size = larger), MemorySize.entries))
        assertEquals(larger, picked.size)
        assertEquals(larger, MemorySetup.opening(pool, picked.remembered).size)
        val phone = MemorySize.offered(width = 402.0, height = 874.0, gap = 8.0)
        assertTrue(pool.boards(all, phone).isEmpty())
    }

    /** Laying the board open turns word-with-picture faces, whose halves match at sight, to word and picture. */
    @Test
    fun anOpenBoardShowsWordAndPicture() {
        val pool = MemoryPool.of(null, box())
        val open = pool.seating(setup(faces = MemoryFaces.WordsWithPictures, deck = MemoryDeck.Everything), 0)
        assertTrue(open.open)
        assertEquals(MemoryFaces.Pictures, open.faces)
    }

    /** On an open board every card shows, a second tap lets a picked card go, and a miss is let go sooner. */
    @Test
    fun anOpenBoardIsPlayedByPicking() {
        val open = assertNotNull(MemoryPool.of(null, box()).deal(setup().seating(0), seed = 1))
        assertTrue(open.cards.indices.all { open.faceUp(it) })
        val picked = flip(open, 0).game
        assertEquals(emptyList(), flip(picked, 0).game.up)
        val miss = flip(open, 0, open.strangerOf(0)).effects.filterIsInstance<MemoryEffect.ArmHide>().single()
        assertTrue(miss.delayMs < MemoryGame.MISS_SHOWN_MS)
    }

    /** The finder of a pair goes again, until a miss passes the turn. */
    @Test
    fun aFoundPairKeepsTheTurn() {
        val game = game(pair)
        val played = flip(game, 0, game.partnerOf(0)).game
        assertEquals(0, played.turn)
        assertTrue(played.goesAgain)
        val next = played.cards.indices.first { played.state(it) == MemoryCardState.Down }
        assertFalse(flip(played, next, played.strangerOf(next)).game.goesAgain)
        assertEquals(listOf(1, 0), played.scores)
        assertEquals(MemoryCardState.Found, played.state(0))
    }

    /** With every card showing, pairs in a row are no feat to call out. */
    @Test
    fun anOpenBoardCountsNoRun() {
        val open = assertNotNull(MemoryPool.of(null, box()).deal(setup().seating(0), seed = 1))
        val first = flip(open, 0, open.partnerOf(0)).game
        val next = first.cards.indices.first { first.state(it) == MemoryCardState.Down }
        val second = flip(first, next, first.partnerOf(next))
        assertEquals(0, second.effects.filterIsInstance<MemoryEffect.Matched>().single().run)
    }

    /** Pairs found back to back count as a run, which the next miss ends. */
    @Test
    fun pairsInARowRunUntilAMiss() {
        val first = flip(game(pair), 0, game(pair).partnerOf(0)).game
        val next = first.cards.indices.first { first.state(it) == MemoryCardState.Down }
        val second = flip(first, next, first.partnerOf(next))
        assertTrue(second.effects.any { it is MemoryEffect.Matched && it.run == 2 })

        val open = second.game.cards.indices.first { second.game.state(it) == MemoryCardState.Down }
        assertEquals(0, flip(second.game, open, second.game.strangerOf(open)).game.run)
    }

    /** On a shared board a found pair wears its finder's ink; solo it keeps its usual face. */
    @Test
    fun aFoundPairWearsItsFindersInk() {
        val shared = game(pair)
        val missed = flip(shared, 0, shared.strangerOf(0)).game
        val target = missed.cards.indices.first { missed.state(it) == MemoryCardState.Down }
        val second = flip(missed, target, missed.partnerOf(target)).game
        assertEquals(MemoryGame.ink(1), second.finderInk(target))
        assertTrue(MemoryGame.ink(0) != MemoryGame.ink(1))

        val alone = game()
        assertNull(flip(alone, 0, alone.partnerOf(0)).game.finderInk(0))
    }

    @Test
    fun aMissPassesTheTurnAndTurnsBackOnTheNextFlip() {
        val game = game(pair)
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

    /** Picking the language the other side holds swaps the two, so a board never pairs a language with itself. */
    @Test
    fun pickingTheOtherSidesLanguageSwapsThem() {
        val swapped = setup().learning("de")
        assertEquals("de" to "sw", swapped.learned to swapped.translation)
        assertEquals(setup(), swapped.translating("de"))
    }

    /** A board in two languages the owner does not learn deals from the catalog and leaves the box as it was. */
    @Test
    fun aBoardWithoutTheLearnedLanguageBooksNothing() {
        val french = (1..20).associate { n -> Box.id(n) to Box.word(n).copy(source = Realization("en", "e$n"), target = Realization("fr", "f$n")) }
        val pool = MemoryPool(box()) { source, target -> if (source == "en" && target == "fr") french else emptyMap() }
        var game = assertNotNull(pool.deal(setup(translation = "en").learning("fr"), seed = 5))
        assertEquals(setOf("en", "fr"), game.cards.map { it.face.lang }.toSet())
        var result: MemoryResult? = null
        for (i in game.cards.indices) {
            if (game.state(i) == MemoryCardState.Found) continue
            val reduction = flip(game, i, game.partnerOf(i))
            game = reduction.game
            result = reduction.effects.filterIsInstance<MemoryEffect.Finished>().singleOrNull()?.result ?: result
        }
        assertEquals(box(), MemoryGames.book(box(), assertNotNull(result), now, Box.TZ))
    }

    @Test
    fun aClearedSoloBoardIsTimedAndKeptAsARecordAndReviewsTheWordsFoundFirst() {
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

        val before = box()
        val booked = MemoryGames.book(before, result, now, Box.TZ)
        assertEquals(Rating.Good, booked.scheduling.getValue(result.found.first()).log.last().rating)
        assertEquals(before.scheduling.getValue(result.found.last()), booked.scheduling.getValue(result.found.last()))
        assertEquals(StreakHealth.Earned, BoxEngine.statistics(booked, now, Box.TZ).streakHealth)
    }

    /** Recalled upcoming words on Shaky are introduced; on Everything, unmet words from ahead stay deferred. */
    @Test
    fun shakyIntroducesRecalledUpcomingWordsWhileEverythingDefersThem() {
        fun clear(board: MemoryGame): MemoryResult {
            var reduction = MemoryReduction(board, emptyList())
            for (i in reduction.game.cards.indices) {
                val g = reduction.game
                if (g.state(i) == MemoryCardState.Found) continue
                reduction = MemoryGames.reduce(g, MemoryIntent.Flip(i, now))
                reduction = MemoryGames.reduce(reduction.game, MemoryIntent.Flip(g.partnerOf(i), now))
            }
            return assertNotNull(reduction.effects.filterIsInstance<MemoryEffect.Finished>().singleOrNull()).result
        }

        val state = box(words = 24, met = 0)
        val pool = MemoryPool.of(null, state)

        val shaky = clear(assertNotNull(pool.deal(setup(deck = MemoryDeck.Shaky), seed = 1)))
        val bookedShaky = MemoryGames.book(state, shaky, now, Box.TZ)
        assertTrue(shaky.recalled.all { bookedShaky.scheduling[it]?.log?.last()?.rating == Rating.Easy })
        assertTrue((shaky.found - shaky.recalled.toSet()).none { it in bookedShaky.scheduling })

        val everything = clear(assertNotNull(pool.deal(setup(deck = MemoryDeck.Everything), seed = 1)))
        val bookedEverything = MemoryGames.book(state, everything, now, Box.TZ)
        assertTrue(bookedEverything.scheduling.isEmpty())
    }

    @Test
    fun aSharedBoardKeepsNoRecordAndATieIsShared() {
        var game = game(pair)
        // Player 1 finds half the pairs, misses once, and player 2 finds the other half.
        val half = game.cards.size / 4
        var found = 0
        for (i in game.cards.indices) {
            if (game.state(i) == MemoryCardState.Found) continue
            if (found == half) game = flip(game, i, game.strangerOf(i)).game.let { MemoryGames.reduce(it, MemoryIntent.Hide).game }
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
