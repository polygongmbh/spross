package net.spross.kern.memory

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import net.spross.kern.box.Box
import net.spross.kern.box.BoxState
import net.spross.kern.catalog.RealCatalog
import net.spross.kern.trainer.CountryDrill
import net.spross.kern.trainer.Drill
import net.spross.kern.trainer.DrillBookings
import net.spross.kern.trainer.DrillLadders
import net.spross.kern.trainer.NumbersExercise
import net.spross.kern.trainer.NumbersMode

/** The topic boards over the shipping catalog: what each ladder opens, and the step that leads on from a board or a run. */
class MemoryTopicTests {
    private val catalog get() = RealCatalog.catalog

    private class Ladders(private val reached: Map<String, Int> = emptyMap()) : DrillLadders.Store {
        override fun reached(key: String): Int = reached[key] ?: 0
        override fun cleared(key: String): Set<Int> = emptySet()
    }

    private fun box(): BoxState = Box.state(catalog.join("de", "sw"))
    private val countries = CountryDrill.storageKey("de", "sw")
    private val counting = NumbersMode.progressKey(NumbersExercise.Counting, "sw")

    private fun pool(vararg reached: Pair<String, Int>) = MemoryPool.of(catalog, box(), Ladders(reached.toMap()))
    private fun MemoryPool.setup(topic: MemoryTopic) = dealing(MemorySetup.opening(this), MemoryDeck.Topic(topic))

    @Test
    fun aHigherSprosseWidensATopic() {
        val young = pool()
        val climbed = pool(countries to CountryDrill.MAX_SPROSSE)
        assertEquals(MemorySize.DEFAULT, young.sizes(young.setup(MemoryTopic.Countries), MemorySize.entries).last())
        assertEquals(MemorySize.Huge, climbed.sizes(climbed.setup(MemoryTopic.Countries), MemorySize.entries).last())
    }

    @Test
    fun aNumberBoardPairsDigitsWithTheReading() {
        val pool = pool()
        val setup = pool.facing(pool.setup(MemoryTopic.Numbers), MemoryFaces.Pictures)
        assertEquals(MemoryDeck.Topic(MemoryTopic.Numbers), setup.deck)
        val faces = assertNotNull(pool.deal(setup, seed = 1)).cards.map { it.face }
        assertTrue(faces.filter { it.text == null }.all { it.emoji.orEmpty().toInt() in 0..20 })
    }

    @Test
    fun anOppositesPairIsTwoLearnedWords() {
        val pool = pool()
        val setup = pool.setup(MemoryTopic.Opposites).copy(faces = MemoryFaces.Words)
        val game = assertNotNull(pool.deal(setup, seed = 1))
        assertEquals(setOf<String?>("sw"), game.cards.map { it.face.lang }.toSet())
        assertTrue(game.cards.groupBy { it.cardId }.values.all { it[0].face.text != it[1].face.text })
    }

    /** The calendar has no pictures, so picking it turns a picture board to words. */
    @Test
    fun aTopicWithoutPicturesTurnsToWords() {
        assertEquals(MemoryFaces.Words, pool().setup(MemoryTopic.Calendar).faces)
    }

    @Test
    fun aTopicBoardBooksNoReview() {
        val box = box()
        val result = MemoryResult(1, 12, listOf(12), listOf(0), null, listOf("country-kenya"), listOf("country-kenya"), setOf("de", "sw"))
        assertEquals(box.scheduling, MemoryGames.book(box, result, Box.day1, Box.TZ).scheduling)
    }

    @Test
    fun aBoardLeadsToItsDrillWhileThatHasMoreToOpen() {
        val pool = pool()
        val step = assertNotNull(NextStep.afterBoard(pool, pool.setup(MemoryTopic.Countries), Drill.entries))
        assertEquals(Drill.Countries, step.drill)
        assertTrue(step.sprosse > 1)

        val done = pool(countries to CountryDrill.MAX_SPROSSE)
        assertNull(NextStep.afterBoard(done, done.setup(MemoryTopic.Countries), Drill.entries))
        assertNull(NextStep.afterBoard(pool, MemorySetup.opening(pool), Drill.entries))
    }

    /** The clock opens with counting, so until then a board of times leads there. */
    @Test
    fun aClockBoardLeadsToCountingFirst() {
        val pool = pool()
        assertEquals(0, NextStep.afterBoard(pool, pool.setup(MemoryTopic.Clock), Drill.entries)?.opens)
    }

    @Test
    fun aRunLeadsToTheTopicItWidened() {
        fun after(sprosse: Int, standing: Int) = NextStep.afterRun(
            catalog, box(), Ladders(mapOf(counting to standing)), Drill.Numbers,
            DrillBookings(mapOf(counting to sprosse), emptyMap(), emptyMap(), emptyMap(), "Numbers.sw", 9),
        )
        assertEquals(MemoryTopic.Numbers, after(sprosse = 2, standing = 1)?.topic)
        assertNull(after(sprosse = 2, standing = 5))
    }

    /** Readings too long for a card drop out, so what is left has to fill a board in every pair. */
    @Test
    fun everyTopicFillsABoardInEveryPair() {
        val pool = pool()
        val opening = MemorySetup.opening(pool)
        val short = pool.languages.flatMap { learned -> (pool.languages - learned).map { learned to it } }.flatMap { (learned, other) ->
            MemoryTopic.entries.mapNotNull { topic ->
                val setup = pool.dealing(opening.copy(learned = learned, translation = other), MemoryDeck.Topic(topic))
                "$topic $learned-$other".takeIf { pool.deal(setup, seed = 1) == null }
            }
        }
        assertEquals(emptyList(), short)
    }
}
