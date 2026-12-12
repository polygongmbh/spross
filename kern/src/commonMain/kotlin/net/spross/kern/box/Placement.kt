package net.spross.kern.box

import kotlin.math.abs
import kotlin.math.roundToLong
import kotlin.time.Instant
import net.spross.kern.fsrs.Fsrs
import net.spross.kern.model.Card
import net.spross.kern.model.CardKind
import net.spross.kern.model.CardSeed
import net.spross.kern.model.MemoryState
import net.spross.kern.model.Rating

/**
 * How much of the target the learner says they already know: a floor in the pair's own word order
 * ([PlacementLadder.floor]), not a CEFR claim — the catalog is curated around situations rather than a syllabus.
 * [share] is the part of the pair's single words the floor lands nearest to.
 */
enum class PlacementLevel(val share: Double) {
    Starting(0.0),
    Basics(0.25),
    GettingBy(0.5),
    Comfortable(0.75),
}

/** One shelf in the pair's word order: an area and its single words, in seed order. */
data class PlacementShelf(val area: String, val words: List<String>)

/**
 * The placement a box was given ([BoxEngine.place]): every area through [throughArea] was seeded
 * (none where it is null), at [at]. The schedules are the truth; this names the choice,
 * so a settings row and a later adjustment read it rather than guessing it back from the seeds.
 */
data class BoxPlacement(val throughArea: String?, val at: Instant)

/**
 * The pair's shelves of single words in seed order, and where each [PlacementLevel]'s floor falls on them.
 *
 * The floors count single words alone; a placement places their areas whole ([Placing]).
 * The learner's own words are theirs to start, never placed.
 * Built from the join, so every pair gets its own figures — coverage is not uniform across pairs.
 */
class PlacementLadder(cards: Collection<Card>) {

    val shelves: List<PlacementShelf> = cards
        .filter { it.kind in WORD_KINDS && it.area != OwnWords.AREA }
        .sortedWith(Inventory.seedOrder)
        .groupBy { it.area }
        .map { (area, words) -> PlacementShelf(area, words.map { it.id }) }

    val wordCount: Int = shelves.sumOf { it.words.size }

    /** Every catalog area of the join in seed order, phrase-only ones included. */
    private val areas: List<String> = cards.filter { it.area != OwnWords.AREA }
        .sortedWith(Inventory.seedOrder).map { it.area }.distinct()

    /**
     * The last shelf a level seeds, or null where it seeds none:
     * every whole shelf before the shelf boundary nearest [PlacementLevel.share] of the pair's words,
     * always leaving the last shelf to learn.
     */
    fun floor(level: PlacementLevel): String? {
        if (shelves.size < 2) return null
        val goal = level.share * wordCount
        var through = 0
        var count = 0
        var bestCount = 0
        for (index in 0 until shelves.size - 1) {
            count += shelves[index].words.size
            if (abs(count - goal) < abs(bestCount - goal)) {
                through = index + 1
                bestCount = count
            }
        }
        return shelves.getOrNull(through - 1)?.area
    }

    /** The level a placement through [throughArea] stands at: the highest whose floor it reaches. */
    fun level(throughArea: String?): PlacementLevel {
        val reached = shelfIndex(throughArea)
        return PlacementLevel.entries.last { shelfIndex(floor(it)) <= reached }
    }

    /** How many single words a placement through [throughArea] seeds. */
    fun wordsThrough(throughArea: String?): Int =
        shelves.take(shelfIndex(throughArea) + 1).sumOf { it.words.size }

    /** The shelf after [throughArea] — where learning starts and a check walks from; null past the last. */
    fun entryShelf(throughArea: String?): PlacementShelf? = shelves.getOrNull(shelfIndex(throughArea) + 1)

    /**
     * The areas a placement through [throughArea] leaves to learn, in seed order — what a learner may pick to start with,
     * queued by [BoxEngine.start].
     */
    fun areasAfter(throughArea: String?): List<String> = areas.drop(areas.indexOf(throughArea) + 1)

    internal fun seededIds(throughArea: String?): List<String> =
        shelves.take(shelfIndex(throughArea) + 1).flatMap { it.words }

    /** The areas a placement through [throughArea] covers whole, phrase-only ones included. */
    internal fun placedAreas(throughArea: String?): Set<String> =
        if (shelfIndex(throughArea) < 0) emptySet() else areas.take(areas.indexOf(throughArea) + 1).toSet()

    /**
     * The highest shelf a check from [floor] may place: the next level's floor above it,
     * or the shelf before the last past the highest floor.
     * A learner who says they know the basics is asked up to "getting by", not the whole ladder.
     */
    internal fun ceiling(floor: String?): Int {
        val from = shelfIndex(floor)
        return PlacementLevel.entries.map { shelfIndex(floor(it)) }.filter { it > from }.minOrNull() ?: (shelves.size - 2)
    }

    internal fun shelfIndex(area: String?): Int = shelves.indexOfFirst { it.area == area }

    private companion object {
        val WORD_KINDS = setOf(CardKind.Noun, CardKind.Verb, CardKind.Adjective)
    }
}

/**
 * Seeding a placement: a grown orchard rather than a log of answers nobody gave.
 *
 * A seeded word starts in Review at a stability falling across its own area, in word order,
 * from [FIRST_STABILITY] at the area's first word toward [LAST_STABILITY] at its last —
 * fruit ([MATURED_STABILITY]) to settled ([SETTLED_STABILITY]) —
 * with each placed area's run offset a fraction of a step from the one before, so the areas interleave.
 * The seeded span comes due spread over months rather than in one wave, each day mixing areas
 * rather than going through one area after another, and within an area the later words, where a placement is likelier wrong, come first.
 * Its difficulty is a first Good's, neither a word found hard nor one the scheduler would inflate.
 * A wrong placement corrects itself: a miss lapses the word onto the ordinary ladder.
 *
 * A placed area is placed whole, its phrases and idioms with its words, so its bar reads as known;
 * a phrase elsewhere is placed once every word it is built from is.
 * Such a card comes due [PHRASE_LAG_DAYS] after the last of the words it leans on — the words it is built from,
 * or the word before it in the order: the learner meets the words again before the sentence nobody has asked yet.
 */
internal object Placing {
    const val FIRST_STABILITY: Double = 150.0
    const val LAST_STABILITY: Double = 45.0
    const val PHRASE_LAG_DAYS: Double = 1.0

    /**
     * [state] placed through [throughArea]: every card of the areas up to it, and every phrase built from their words,
     * that the box has not scheduled or queued gains a seed;
     * every placed card past it nobody has answered or suspended loses its seed, recorded as forgotten
     * so another device's copy of it does not bring it back ([BoxState.forgottenAt]).
     * Reviewed, queued and suspended cards stay as they are.
     */
    fun place(state: BoxState, throughArea: String?, at: Instant): BoxState {
        val ladder = PlacementLadder(state.cards.values)
        val words = ladder.seededIds(throughArea)
        val wordSeeds = wordSeeds(ladder.shelves.take(ladder.shelfIndex(throughArea) + 1))
        val seeds = if (words.isEmpty()) wordSeeds else wordSeeds + phraseSeeds(state, ladder.placedAreas(throughArea), words, wordSeeds)
        val queued = state.queued.toSet()
        val difficulty = rounded(Fsrs(state.config.fsrsParameters()).initialDifficulty(Rating.Good))
        val added = seeds
            .filterKeys { id -> state.scheduling[id] == null && id !in queued }
            .mapValues { (id, stability) -> origin(id, CardSeed(at, MemoryState(stability, difficulty))) }
        val dropped = state.scheduling.values
            .filter { it.seed != null && it.log.isEmpty() && !it.suspended && it.cardId in state.cards && it.cardId !in seeds }
            .map { it.cardId }
        return state.copy(
            scheduling = state.scheduling - dropped.toSet() + added,
            forgottenAt = state.forgottenAt + dropped.associateWith { at },
            placement = BoxPlacement(throughArea?.takeIf { ladder.shelfIndex(it) >= 0 }, at),
        )
    }

    /**
     * Each placed word → its seed: word j of an area's n, in the k-th of K placed areas,
     * at the share (j + k/K) / n of the way from [FIRST_STABILITY] to [LAST_STABILITY].
     */
    private fun wordSeeds(shelves: List<PlacementShelf>): Map<String, Double> =
        shelves.withIndex().flatMap { (k, shelf) ->
            shelf.words.withIndex().map { (j, id) ->
                val share = (j + k.toDouble() / shelves.size) / shelf.words.size
                id to rounded(FIRST_STABILITY - (FIRST_STABILITY - LAST_STABILITY) * share)
            }
        }.toMap()

    /**
     * Each other card placed with [words] → its seed, [PHRASE_LAG_DAYS] past the last-due word it leans on:
     * a phrase built from placed words leans on all of them,
     * any other card of a placed area on the placed word before it in the order.
     */
    private fun phraseSeeds(
        state: BoxState,
        placedAreas: Set<String>,
        words: List<String>,
        wordSeeds: Map<String, Double>,
    ): Map<String, Double> {
        val ordered = words.map { state.cards.getValue(it) }
        return state.cards.values
            .filter { it.id !in wordSeeds && it.area != OwnWords.AREA }
            .mapNotNull { card ->
                val parts = card.components.filter { it in state.cards }
                val leans = when {
                    card.kind == CardKind.Phrase && parts.isNotEmpty() && parts.all { it in wordSeeds } -> parts
                    card.area in placedAreas -> listOf((ordered.lastOrNull { it.seedIndex < card.seedIndex } ?: ordered.first()).id)
                    else -> return@mapNotNull null
                }
                card.id to leans.maxOf { wordSeeds.getValue(it) } + PHRASE_LAG_DAYS
            }
            .toMap()
    }

    /**
     * [place], then every card of [startAreas] still to learn queued in the order given, so they lead the first rounds.
     * An area the placement covers is passed over.
     */
    fun start(state: BoxState, throughArea: String?, startAreas: List<String>, at: Instant): BoxState {
        val placed = place(state, throughArea, at)
        val open = PlacementLadder(placed.cards.values).areasAfter(throughArea).toSet()
        return Curation.queue(placed, startAreas.filter { it in open }.flatMap { BoxBrowser.queueableCardIds(placed, it) })
    }

    /** Hundredths, so the seed the store writes is the seed the box holds. */
    private fun rounded(value: Double): Double = (value * 100).roundToLong() / 100.0
}

