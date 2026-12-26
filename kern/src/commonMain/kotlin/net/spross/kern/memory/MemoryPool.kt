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
import net.spross.kern.trainer.DrillLadders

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
 * A [MemoryDeck.Topic] deals a drill's content instead ([MemoryTopics]), as far as the owner's ladder has opened it.
 */
class MemoryPool internal constructor(
    private val box: BoxState,
    /** The languages a board can be in: the owner's known and learned ones, then the catalog's others. */
    val languages: List<Language> = listOf(box.joinStamp.source, box.joinStamp.target),
    internal val topics: MemoryTopics = MemoryTopics(null, box, null),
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

    /** The box's words in the owner's two languages, by id. */
    internal val ownCards: Map<String, Card> get() = box.cards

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
     * The deck choices for [setup], in the order the picker lists them: the topics some faces can show, every word, the met ones once there are [MET_MINIMUM], the shaky ones,
     * then the reached areas from the furthest back that fill a board with the setup's faces and translation;
     * a picked area stays listed whatever the faces, so the choice still shows.
     */
    fun decks(setup: MemorySetup): List<MemoryDeck> =
        MemoryTopic.entries.map { MemoryDeck.Topic(it) }.filter { it == setup.deck || faces(setup.copy(deck = it)).isNotEmpty() } +
            listOfNotNull(MemoryDeck.Everything, MemoryDeck.Met.takeIf { metReady }, MemoryDeck.Shaky) +
            reached.reversed().map { MemoryDeck.Area(it) }.filter { it == setup.deck || fills(setup.copy(deck = it)) }

    /** [setup] dealt from [deck]; a topic its faces cannot show turns to the first ones that can. */
    fun dealing(setup: MemorySetup, deck: MemoryDeck): MemorySetup {
        val dealt = setup.copy(deck = deck)
        if (deck !is MemoryDeck.Topic || fills(dealt)) return dealt
        return faces(dealt).firstOrNull()?.let { dealt.copy(faces = it) } ?: dealt
    }

    /**
     * [setup] showing [faces], dealt from the words they suit ([MemoryFaces.deck]), or every word where those cannot fill a board.
     * A picked topic stays wherever the faces can show it.
     */
    fun facing(setup: MemorySetup, faces: MemoryFaces): MemorySetup {
        val shown = setup.copy(faces = faces)
        if (setup.deck is MemoryDeck.Topic && fills(shown)) return shown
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
        val all = walk(setup, null).size
        (setup.deck as? MemoryDeck.Topic)?.let { return minOf(all, maxOf(topic(it.topic, setup).open(setup.faces), MemorySize.DEFAULT.pairs)) }
        val area = setup.deck as? MemoryDeck.Area ?: return all
        return minOf(all, pick(inArea(area), setup).size * 2 - 1)
    }

    /** The words of [area] that are met or up next. */
    private fun inArea(area: MemoryDeck.Area): List<String> {
        val dealable = met.toSet() + upcoming
        return words.filter { it.area == area.area && it.id in dealable }.map { it.id }
    }

    /** The pairs of [setup]'s deck in the order its board takes them, no face twice. */
    private fun walk(setup: MemorySetup, random: Random?): List<Pair<String, List<MemoryFace>>> = when (val deck = setup.deck) {
        is MemoryDeck.Topic -> topic(deck.topic, setup).walk(random).unique { faced(it, setup.faces) }
        else -> pick(order(setup, random), setup)
    }

    private val opened = mutableMapOf<Triple<MemoryTopic, Language, Language>, OpenTopic>()

    private fun topic(topic: MemoryTopic, setup: MemorySetup): OpenTopic = opened.getOrPut(Triple(topic, setup.learned, setup.translation)) {
        val pairs = topics.pairs(topic, setup.learned, setup.translation, cards(setup))
        OpenTopic(pairs, topics.level(topic, setup.learned, setup.translation))
    }

    /** A topic's [pairs] with the owner's ladder standing at [level]. */
    private inner class OpenTopic(val pairs: List<TopicPair>, val level: Int) {
        private val open = pairs.filter { it.level <= level }

        /** How many open pairs [faces] can show side by side. */
        fun open(faces: MemoryFaces): Int = open.unique { faced(it, faces) }.size

        /**
         * The open pairs shuffled, those the ladder added last in turn with the rest so a fresh one turns up at once,
         * and pairs with a word not yet met after them; then the ones the next Sprossen open, which fill a short board.
         */
        fun walk(random: Random?): List<TopicPair> {
            fun List<TopicPair>.mixed() = if (random == null) this else shuffled(random)
            val newest = open.maxOfOrNull { it.level }
            val (held, unmet) = open.partition { it.met }
            val (added, rest) = held.partition { it.level == newest }
            val turns = added.mixed().zipLongest(rest.mixed())
            return turns + unmet.mixed() + pairs.filter { it.level > level }
        }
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
                shaky.zipLongest(next)
            }
            MemoryDeck.Everything, is MemoryDeck.Topic -> words.map { it.id }.mixed()
        }
    }

    /** A fresh board for [setup], its words and its layout drawn from [seed]; null where the pool cannot fill it. */
    fun deal(setup: MemorySetup, seed: Long): MemoryGame? {
        val random = Random(seed)
        // why: a shuffled walk can lose a word to a shared face that the capacity's walk kept; the plain walk always fills what it counted.
        val pairs = listOf(random, null).firstNotNullOfOrNull { walk ->
            walk(setup, walk).take(setup.size.pairs).takeIf { it.size == setup.size.pairs }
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
        (setup.deck as? MemoryDeck.Topic)?.let { deck ->
            topic(deck.topic, setup).walk(null).firstNotNullOfOrNull { faced(it, faces) }?.let { return it }
        }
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
        return ids.unique({ it }) { id -> cards[id]?.let { faced(it, setup.faces) } }
    }

    private fun List<TopicPair>.unique(faces: (TopicPair) -> List<MemoryFace>?) = unique({ it.id }, faces)

    /** Each entry [faces] can show whose text and picture no earlier one shows, under its [id]. */
    private fun <T> List<T>.unique(id: (T) -> String, faces: (T) -> List<MemoryFace>?): List<Pair<String, List<MemoryFace>>> {
        val shown = mutableSetOf<String>()
        return mapNotNull { entry ->
            val pair = faces(entry) ?: return@mapNotNull null
            val marks = pair.flatMap { listOfNotNull(it.text?.let(::caseFolded), it.emoji) }
            if (marks.any { it in shown }) return@mapNotNull null
            shown += marks
            id(entry) to pair
        }
    }

    /** The two cards of a topic's [pair], or null where [faces] cannot show it. */
    private fun faced(pair: TopicPair, faces: MemoryFaces): List<MemoryFace>? {
        val halves = listOf(pair.learned, pair.other)
        return when (faces) {
            MemoryFaces.Words -> halves.map { it.copy(emoji = null) }
            MemoryFaces.WordsWithPictures -> halves.takeIf { sides -> sides.all { it.emoji != null } }
            MemoryFaces.Pictures -> if (pair.pictured) listOf(pair.learned.copy(emoji = null), MemoryFace(null, null, pair.learned.emoji)) else null
        }?.takeIf(::fits)
    }

    private fun fits(faces: List<MemoryFace>): Boolean = faces.all { it.text.orEmpty().length <= MAX_FACE_CHARS }

    /** The two cards of [card]'s pair, or null where [faces] cannot show it. */
    private fun faced(card: Card, faces: MemoryFaces): List<MemoryFace>? {
        val picture = card.emoji
        val pair = when (faces) {
            MemoryFaces.Words -> listOf(face(card.target), face(card.source))
            MemoryFaces.WordsWithPictures -> picture?.let { listOf(face(card.target, it), face(card.source, it)) }
            MemoryFaces.Pictures -> picture?.takeIf { card.depicts }?.let { listOf(face(card.target), MemoryFace(null, null, it)) }
        }
        return pair?.takeIf(::fits)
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

        /** This list and [other] in turn, the longer one's rest at the end. */
        private fun <T : Any> List<T>.zipLongest(other: List<T>): List<T> =
            (0 until maxOf(size, other.size)).flatMap { listOfNotNull(getOrNull(it), other.getOrNull(it)) }

        /** The pool over the owner's [box], reaching into [catalog] for every other pair of languages, and into [store] for how far each topic is open. */
        fun of(catalog: Catalog?, box: BoxState, store: DrillLadders.Store? = null): MemoryPool {
            val catalogued = catalog?.languages?.keys.orEmpty()
            val own = listOf(box.joinStamp.source, box.joinStamp.target)
            return MemoryPool(box, own + (catalogued - own.toSet()).sorted(), MemoryTopics(catalog, box, store)) { source, target ->
                catalog?.takeIf { source in catalogued && target in catalogued }?.join(source, target).orEmpty().associateBy { it.id }
            }
        }
    }
}
