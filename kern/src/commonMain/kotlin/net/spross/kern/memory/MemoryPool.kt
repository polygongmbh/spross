package net.spross.kern.memory

import kotlin.random.Random
import net.spross.kern.box.BoxState
import net.spross.kern.box.Inventory
import net.spross.kern.box.Statistics
import net.spross.kern.box.WordStanding
import net.spross.kern.catalog.Catalog
import net.spross.kern.model.Card
import net.spross.kern.model.CardKind
import net.spross.kern.model.Language
import net.spross.kern.model.Realization
import net.spross.kern.model.caseFolded

/**
 * The words a memory board can be dealt from: the owner's box, every word met at least once or placed as known
 * (the game grades nothing, so a word needs no second answer to stand on it).
 * What a board draws is its [MemoryDeck]; the met words come in a MIX ([WordStanding]) — shaky, learning and settled words in turn —
 * so a shaky word turns up beside held ones, and a board the met words leave short fills with the words the box would introduce next.
 *
 * Only single words stand on a board, whose faces fit a cell ([MAX_FACE_CHARS]),
 * and no two words on one board share a face's text or picture, so every card has exactly one partner.
 * Every pair is in the board's two languages ([MemorySetup.learned], [MemorySetup.translation]):
 * the owner's own two read the box, any others the catalog, and a word missing there stays off the board.
 */
class MemoryPool internal constructor(
    private val box: BoxState,
    /** The languages a board can be in: the owner's known and learned ones, then the catalog's others. */
    val languages: List<Language> = listOf(box.joinStamp.source, box.joinStamp.target),
    private val join: (source: Language, target: Language) -> Map<String, Card>,
) {
    private val met: List<String> = Inventory.active(box)
        .filter { (it.reviewCount >= 1 || it.seed != null) && box.cards.getValue(it.cardId).kind in WORD_KINDS }
        .map { it.cardId }

    /**
     * The words the box would introduce next, queued ones first, then in seed order:
     * what fills a board the met words leave short, so a young box still gets a game.
     */
    private val upcoming: List<String> = run {
        val unseen = { id: String -> id !in box.scheduling && box.cards[id]?.kind in WORD_KINDS }
        (box.queued + box.cards.values.sortedWith(Inventory.seedOrder).map { it.id }).filter(unseen).distinct()
    }

    private val joins = mutableMapOf<Pair<Language, Language>, Map<String, Card>>()

    /** The owner's known and learned languages, which a setup opens on. */
    val source: Language get() = box.joinStamp.source
    val target: Language get() = box.joinStamp.target

    private val words: List<Card> = box.cards.values.filter { it.kind in WORD_KINDS }.sortedWith(Inventory.seedOrder)

    /**
     * The areas a deck can be picked from, in the catalog's order: the started ones — met or queued a word of —
     * and up to two the box would open next, fewer the more started areas are still in progress.
     */
    private val reached: List<String> = run {
        val inOrder = words.map { it.area }.distinct()
        val touched = (met + box.queued).mapNotNull { box.cards[it]?.area }.toSet()
        val started = inOrder.filter { it in touched }
        val metSet = met.toSet()
        val inProgress = started.count { area -> words.any { it.area == area && it.id !in metSet } }
        val ahead = upcoming.mapNotNull { box.cards[it]?.area }.distinct().filter { it !in touched }
        started + ahead.take((NEXT_AREAS + 1 - inProgress).coerceIn(0, NEXT_AREAS))
    }

    /**
     * The deck choices for [setup], in the order the picker lists them: every word, the met ones once there are [MET_MINIMUM], the shaky ones,
     * then the reached areas from the furthest back that fill a board with the setup's faces and translation;
     * a picked area stays listed whatever the faces, so the choice still shows.
     */
    fun decks(setup: MemorySetup): List<MemoryDeck> =
        listOfNotNull(MemoryDeck.Everything, MemoryDeck.Met.takeIf { metReady }, MemoryDeck.Shaky) +
            reached.reversed().map { MemoryDeck.Area(it) }.filter { it == setup.deck || fills(setup.copy(deck = it)) }

    /** [setup] showing [faces], dealt from the words they suit ([MemoryFaces.deck]), or every word where those cannot fill a board. */
    fun facing(setup: MemorySetup, faces: MemoryFaces): MemorySetup {
        val suited = setup.copy(faces = faces, deck = faces.deck)
        val ready = suited.deck != MemoryDeck.Met || metReady
        return if (ready && fills(suited)) suited else suited.copy(deck = MemoryDeck.Everything)
    }

    /** The faces [setup]'s words can fill a board with, an open one only with those that [MemoryFaces.playsOpen]; the platform greys the others. */
    fun faces(setup: MemorySetup): List<MemoryFaces> =
        MemoryFaces.entries.filter { (!setup.open || it.playsOpen) && fills(setup.copy(faces = it)) }

    /** [setup] with [count] seats ([MemorySetup.seating]); opening the board turns faces it cannot show open to word and picture. */
    fun seating(setup: MemorySetup, count: Int): MemorySetup {
        val seated = setup.seating(count)
        return if (seated.open && !seated.faces.playsOpen) facing(seated, MemoryFaces.Pictures) else seated
    }

    /** The boards among [offered] ([MemorySize.offered]) that [setup]'s words fill. */
    fun sizes(setup: MemorySetup, offered: List<MemorySize>): List<MemorySize> {
        val capacity = capacity(setup)
        return offered.filter { it.pairs <= capacity }
    }

    /** [setup] on the largest of its [sizes], past [MemorySize.DEFAULT] only up to the picked one; null where its words fill none. */
    fun fitted(setup: MemorySetup, offered: List<MemorySize>): MemorySetup? =
        sizes(setup, offered).lastOrNull { it <= maxOf(setup.size, MemorySize.DEFAULT) }?.let { setup.copy(size = it) }

    /** The [sizes] to pick from, [MemorySize.DEFAULT] and up; empty where there is no larger one. */
    fun boards(setup: MemorySetup, offered: List<MemorySize>): List<MemorySize> =
        sizes(setup, offered).filter { it >= MemorySize.DEFAULT }.takeIf { it.size > 1 }.orEmpty()

    /** Whether enough words are met for a game of them alone to feel like the owner's own. */
    private val metReady: Boolean get() = met.size >= MET_MINIMUM

    private fun fills(setup: MemorySetup): Boolean = capacity(setup) >= MemorySize.Small.pairs

    /** The most pairs a board of [setup] can hold; an area's own words fill more than half of it. */
    private fun capacity(setup: MemorySetup): Int {
        val all = pick(order(setup, null), setup).size
        val area = setup.deck as? MemoryDeck.Area ?: return all
        return minOf(all, pick(inArea(area), setup).size * 2 - 1)
    }

    /** The words of [area] that are met or up next. */
    private fun inArea(area: MemoryDeck.Area): List<String> {
        val dealable = met.toSet() + upcoming
        return words.filter { it.area == area.area && it.id in dealable }.map { it.id }
    }

    /** The words of [setup]'s deck in the order its board takes them; [random] shuffles it, null keeps the plain walk. */
    private fun order(setup: MemorySetup, random: Random?): List<String> {
        fun List<String>.mixed() = if (random == null) this else shuffled(random)
        return when (val deck = setup.deck) {
            is MemoryDeck.Area -> inArea(deck).mixed() + WordStanding.interleaved(box, met.mixed()) + upcoming
            MemoryDeck.Met -> WordStanding.interleaved(box, met.mixed())
            MemoryDeck.Shaky -> {
                val shaky = met.filter { !Statistics.hasArrived(box.scheduling.getValue(it)) }.mixed()
                // why: a word the faces cannot show would lose its turn to a shaky one, and most words have no picture of their own.
                val cards = cards(setup)
                val showable = upcoming.filter { id -> cards[id]?.let { faced(it, setup.faces) } != null }
                val next = showable.take(UPCOMING_SHUFFLED).mixed() + showable.drop(UPCOMING_SHUFFLED)
                (0 until maxOf(shaky.size, next.size)).flatMap { listOfNotNull(shaky.getOrNull(it), next.getOrNull(it)) }
            }
            MemoryDeck.Everything -> words.map { it.id }.mixed()
        }
    }

    /** A fresh board for [setup], its words and its layout drawn from [seed]; null where the pool cannot fill it. */
    fun deal(setup: MemorySetup, seed: Long): MemoryGame? {
        val random = Random(seed)
        // why: a shuffled walk can lose a word to a shared face that the capacity's walk kept; the plain walk always fills what it counted.
        val pairs = listOf(random, null).firstNotNullOfOrNull { walk ->
            pick(order(setup, walk), setup).take(setup.size.pairs).takeIf { it.size == setup.size.pairs }
        } ?: return null
        val cards = pairs.flatMap { (id, faces) -> faces.map { MemoryCard(id, it) } }.shuffled(random)
        return MemoryGame(cards = cards, setup = setup)
    }

    /**
     * One pair as [setup] would show it with [faces], for the setup's preview of each choice:
     * the shortest word whose picture depicts it, else the shortest with any picture,
     * else the shortest; null where these faces can show none.
     */
    fun preview(setup: MemorySetup, faces: MemoryFaces): List<MemoryFace>? {
        val joined = cards(setup.copy(faces = faces))
        return words.mapNotNull { joined[it.id] }
            .sortedWith(
                compareByDescending<Card> { it.emoji != null && it.depicts }
                    .thenByDescending { it.emoji != null }
                    .thenBy { it.source.text.length + it.target.text.length },
            )
            .firstNotNullOfOrNull { faced(it, faces) }
    }

    /** The pairs [ids] make on a board of [setup], each word whose faces no earlier one shows. */
    private fun pick(ids: List<String>, setup: MemorySetup): List<Pair<String, List<MemoryFace>>> {
        val cards = cards(setup)
        val shown = mutableSetOf<String>()
        return ids.mapNotNull { id ->
            val pair = cards[id]?.let { faced(it, setup.faces) } ?: return@mapNotNull null
            val marks = pair.flatMap { listOfNotNull(it.text?.let(::caseFolded), it.emoji) }
            if (marks.any { it in shown }) return@mapNotNull null
            shown += marks
            id to pair
        }
    }

    /** The two cards of [card]'s pair, or null where [faces] cannot show it. */
    private fun faced(card: Card, faces: MemoryFaces): List<MemoryFace>? {
        val picture = card.emoji
        val pair = when (faces) {
            MemoryFaces.Words -> listOf(face(card.target), face(card.source))
            MemoryFaces.WordsWithPictures -> picture?.let { listOf(face(card.target, it), face(card.source, it)) }
            MemoryFaces.Pictures -> picture?.takeIf { card.depicts }?.let { listOf(face(card.target), MemoryFace(null, null, it)) }
        }
        return pair?.takeIf { cards -> cards.all { it.text.orEmpty().length <= MAX_FACE_CHARS } }
    }

    private fun face(side: Realization, emoji: String? = null) = MemoryFace(side.text, side.lang, emoji)

    /** The words in [setup]'s two languages; the owner's own two read the box (own words included). */
    private fun cards(setup: MemorySetup): Map<String, Card> {
        // why: a picture board shows no translation, so the learned language deals from the box whatever the table reads.
        val known = if (setup.faces == MemoryFaces.Pictures && setup.learned == target) source else setup.translation
        return if (known == source && setup.learned == target) box.cards
        else joins.getOrPut(known to setup.learned) { join(known, setup.learned) }
    }

    companion object {
        /** Letters a face may hold and still read in a cell of a four-column grid. */
        const val MAX_FACE_CHARS: Int = 16

        /** The most areas not yet started the deck choices reach ahead to. */
        private const val NEXT_AREAS: Int = 2

        /** The words up next a shaky board draws from at random, so a replay deals others. */
        private const val UPCOMING_SHUFFLED: Int = 30

        /** The met words the met deck waits for before it is offered. */
        const val MET_MINIMUM: Int = 30

        private val WORD_KINDS = setOf(CardKind.Noun, CardKind.Verb, CardKind.Adjective)

        /** The pool over the owner's [box], reaching into [catalog] for every other pair of languages. */
        fun of(catalog: Catalog?, box: BoxState): MemoryPool {
            val catalogued = catalog?.languages?.keys.orEmpty()
            val own = listOf(box.joinStamp.source, box.joinStamp.target)
            return MemoryPool(box, own + (catalogued - own.toSet()).sorted()) { source, target ->
                catalog?.takeIf { source in catalogued && target in catalogued }?.join(source, target).orEmpty().associateBy { it.id }
            }
        }
    }
}
