package net.spross.kern.box

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import net.spross.kern.catalog.Catalog
import net.spross.kern.catalog.MapCatalogSource

/** Browsing the box: which shelves are listed, what queuing a shelf would take in, and what a row offers. */
class BoxBrowserTest {
    private val now = Box.day1
    private val future = Box.plusDays(now, 5.0)

    /** The concepts are empty because the browser reads the BOX's cards, never the catalog's. */
    private val catalog: Catalog = Catalog.load(
        MapCatalogSource(
            mapOf(
                "areas.json" to """
                    [
                     { "group": "home", "emoji": "📦", "titles": { "de": "Zuhause", "en": "Home" },
                       "areas": [{ "area": "kitchen", "emoji": "🍳" }, { "area": "bath", "emoji": "🛁" }] },
                     { "group": "work", "emoji": "📦", "titles": { "en": "Work" },
                       "areas": [{ "area": "office", "emoji": "🏢" }] }
                    ]
                """.trimIndent(),
                "languages.json" to """
                    {
                     "de": { "name": "Deutsch", "englishName": "German", "flag": "🇩🇪" },
                     "en": { "name": "English", "englishName": "English", "flag": "🇬🇧" },
                     "sw": { "name": "Kiswahili", "englishName": "Swahili", "flag": "🇹🇿" }
                    }
                """.trimIndent(),
                "areas/kitchen/concepts.json" to "[]",
                "areas/bath/concepts.json" to "[]",
                "areas/office/concepts.json" to "[]",
            ),
        ),
    )

    private fun stats(state: BoxState): BoxStatistics = BoxEngine.statistics(state, now, Box.TZ)

    @Test
    fun aShelfHoldingWordsIsListedAndAnEmptyOneDropsOut() {
        val state = Box.state(listOf(Box.word(1, area = "office"), Box.word(2, area = "kitchen")))

        assertEquals(
            setOf(
                AreaGroupSection("home", "Zuhause", listOf("kitchen")),
                AreaGroupSection("work", "Work", listOf("office")),
            ),
            BoxBrowser.sections(catalog, stats(state), "de").toSet(),
        )
    }

    @Test
    fun ownWordsAreListedOutsideAnyGroup() {
        val state = Box.state(listOf(Box.word(1, area = "kitchen"), Box.word(2, area = OwnWords.AREA)))
        assertTrue(OwnWords.AREA in BoxBrowser.areaNames(catalog, stats(state)))
    }

    @Test
    fun queuingOffersOnlyWhatTheEngineWouldTakeIn() {
        var state = Box.state((1..3).map { Box.word(it, area = "kitchen") })
        state = Box.inject(state, Box.sched("w01", dueMillis = future, lastReviewMillis = now))
        state = BoxEngine.queue(state, listOf("w03"), now)

        // w01 is already scheduled, w03 already queued — only w02 is left to add.
        assertEquals(listOf("w02"), BoxBrowser.queueableCardIds(state, "kitchen"))

        val queued = BoxEngine.queue(state, BoxBrowser.queueableCardIds(state, "kitchen"), now)
        assertEquals(emptyList(), BoxBrowser.queueableCardIds(queued, "kitchen"))
    }

    @Test
    fun unqueueableCardsAreTheAreasQueuedCards() {
        var state = Box.state((1..3).map { Box.word(it, area = "kitchen") } + Box.word(4, area = "office"))
        state = BoxEngine.queue(state, listOf("w01", "w03", "w04"), now)

        assertEquals(setOf("w01", "w03"), BoxBrowser.unqueueableCardIds(state, "kitchen").toSet())
    }

    @Test
    fun aSuspendedCardOffersUnsuspending() {
        var state = Box.state(listOf(Box.word(1)))
        state = Box.inject(state, Box.sched("w01", dueMillis = future, lastReviewMillis = now, suspended = true))

        assertEquals(CardRowState.Suspended, BoxBrowser.cardRowState(state, "w01", queueOffered = true))
    }

    /** A search result queues or unqueues its one word ([queueOffered] true). */
    @Test
    fun aSearchedWordOffersQueuingAndUnqueuing() {
        var state = Box.state(listOf(Box.word(1), Box.word(2)))
        state = BoxEngine.queue(state, listOf("w02"), now)

        assertEquals(CardRowState.QueueOffered, BoxBrowser.cardRowState(state, "w01", queueOffered = true))
        assertEquals(
            CardRowState.Queued(removalOffered = true),
            BoxBrowser.cardRowState(state, "w02", queueOffered = true),
        )
    }
}
