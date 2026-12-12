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
 * The placement a box was given ([BoxEngine.place]): every single word through [throughArea] was seeded
 * (none where it is null), at [at]. The schedules are the truth; this names the choice,
 * so a settings row and a later adjustment read it rather than guessing it back from the seeds.
 */
data class BoxPlacement(val throughArea: String?, val at: Instant)

/**
 * The pair's shelves of single words in seed order, and where each [PlacementLevel]'s floor falls on them.
 *
 * Single words alone: a phrase's lesson is the sentence, so phrases stay unscheduled
 * and unlock from their seeded words through the usual gate. The learner's own words are theirs to start, never placed.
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
     * queued through [BoxBrowser.queueableCardIds]. A placed area has only its phrases left, which unlock on their own.
     */
    fun areasAfter(throughArea: String?): List<String> = areas.drop(areas.indexOf(throughArea) + 1)

    internal fun seededIds(throughArea: String?): List<String> =
        shelves.take(shelfIndex(throughArea) + 1).flatMap { it.words }

    internal fun shelfIndex(area: String?): Int = shelves.indexOfFirst { it.area == area }

    private companion object {
        val WORD_KINDS = setOf(CardKind.Noun, CardKind.Verb, CardKind.Adjective)
    }
}

/**
 * Seeding a placement: a grown orchard rather than a log of answers nobody gave.
 *
 * A seeded word starts in Review at a stability falling linearly in word order,
 * [FIRST_STABILITY] at the pair's first word to [LAST_STABILITY] at the frontier —
 * the back of the orchard fruit ([MATURED_STABILITY]), the frontier settled ([SETTLED_STABILITY]) —
 * so the seeded span comes due spread over months rather than in one wave,
 * and the frontier, where a placement is likeliest wrong, comes first.
 * Its difficulty is a first Good's, neither a word found hard nor one the scheduler would inflate.
 * A wrong placement corrects itself: a miss lapses the word onto the ordinary ladder.
 */
internal object Placing {
    const val FIRST_STABILITY: Double = 150.0
    const val LAST_STABILITY: Double = 45.0

    /**
     * [state] placed through [throughArea]: every single word up to it that the box has not scheduled or queued gains a seed,
     * and every placed word past it nobody has answered or suspended loses its seed, recorded as forgotten
     * so another device's copy of it does not bring it back ([BoxState.forgottenAt]).
     * Reviewed, queued and suspended words and phrases stay as they are.
     */
    fun place(state: BoxState, throughArea: String?, at: Instant): BoxState {
        val ladder = PlacementLadder(state.cards.values)
        val seeded = ladder.seededIds(throughArea)
        val keep = seeded.toSet()
        val words = ladder.shelves.flatMapTo(mutableSetOf()) { it.words }
        val queued = state.queued.toSet()
        val difficulty = rounded(Fsrs(state.config.fsrsParameters()).initialDifficulty(Rating.Good))
        val added = seeded.withIndex()
            .filter { (_, id) -> state.scheduling[id] == null && id !in queued }
            .associate { (index, id) ->
                id to origin(id, CardSeed(at, MemoryState(stability(index, seeded.size), difficulty)))
            }
        val dropped = state.scheduling.values
            .filter { it.seed != null && it.log.isEmpty() && !it.suspended && it.cardId in words && it.cardId !in keep }
            .map { it.cardId }
        return state.copy(
            scheduling = state.scheduling - dropped.toSet() + added,
            forgottenAt = state.forgottenAt + dropped.associateWith { at },
            placement = BoxPlacement(throughArea?.takeIf { ladder.shelfIndex(it) >= 0 }, at),
        )
    }

    private fun stability(index: Int, count: Int): Double {
        if (count < 2) return FIRST_STABILITY
        return rounded(FIRST_STABILITY - (FIRST_STABILITY - LAST_STABILITY) * index / (count - 1))
    }

    /** Hundredths, so the seed the store writes is the seed the box holds. */
    private fun rounded(value: Double): Double = (value * 100).roundToLong() / 100.0
}

