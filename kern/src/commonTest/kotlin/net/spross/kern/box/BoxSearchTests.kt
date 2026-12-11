package net.spross.kern.box

import kotlin.test.Test
import kotlin.test.assertEquals
import net.spross.kern.model.Card
import net.spross.kern.model.CardKind
import net.spross.kern.model.Realization

class BoxSearchTests {

    private fun card(id: String, source: String, target: String, seedIndex: Int = 0): Card = Card(
        id = id, kind = CardKind.Noun, area = "kitchen", emoji = null, seedIndex = seedIndex,
        components = emptyList(),
        source = Realization(lang = "de", text = source),
        target = Realization(lang = "sw", text = target),
    )

    private val areas = listOf(SearchableArea("kitchen", "Küche"), SearchableArea("bedroom", "Schlafzimmer"))

    private fun state(vararg cards: Card): BoxState = Box.state(cards.toList())

    @Test
    fun findsOnTheKnownAndTheLearnedSide() {
        val box = state(
            card("fridge", "Kühlschrank", "friji", seedIndex = 1),
            card("spoon", "Löffel", "kijiko", seedIndex = 2),
        )
        assertEquals(listOf("fridge"), BoxSearch.search(box, areas, "Kühl").cards.map { it.id })
        assertEquals(listOf("spoon"), BoxSearch.search(box, areas, "kijiko").cards.map { it.id })
    }

    /** A learner without the accented key on their keyboard still finds the word. */
    @Test
    fun aPlainQueryReachesTheAccentedSpelling() {
        val box = state(card("fridge", "Kühlschrank", "friji"))
        assertEquals(listOf("fridge"), BoxSearch.search(box, areas, "  kuhlschrank ").cards.map { it.id })
    }

    @Test
    fun areasMatchOnTheirHeading() {
        val box = state(card("fridge", "Kühlschrank", "friji"))
        assertEquals(listOf("kitchen"), BoxSearch.search(box, areas, "Küche").areas.map { it.area })
    }
}
