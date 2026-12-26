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

/** One seat at a pass-and-play board: a typed name, kept on the device for the next game ([MemorySetup.remembered]; null: the platform's "Player N"). */
data class MemoryPlayer(val name: String?)

/**
 * What the two cards of a pair show; the player picks it per game,
 * and each brings the words it suits ([deck]): pictures carry the unknown, words alone test the known.
 */
enum class MemoryFaces {
    /**
     * A learned word and its translation, each card also wearing the word's picture, only for words with one,
     * so every card wears one; the picture needs only to go with the word, not stand in for it as on [Pictures].
     * The game a setup opens on.
     */
    WordsWithPictures,

    /** As [WordsWithPictures] without the pictures: the harder game, matched by the words alone. */
    Words,

    /** A word in a learned language and its picture alone, only for words whose picture depicts the meaning ([Card.depicts]). */
    Pictures,
    ;

    /** Whether an open board can show these faces: two halves sharing one picture would match at sight. */
    val playsOpen: Boolean get() = this != WordsWithPictures

    /** The words picking these faces deals from: every word with pictures, the shaky and new ones by picture, the met ones by word alone. */
    val deck: MemoryDeck
        get() = when (this) {
            WordsWithPictures -> MemoryDeck.Everything
            Pictures -> MemoryDeck.Shaky
            Words -> MemoryDeck.Met
        }
}

/**
 * Which words a board is dealt from; the player picks it per game, and a setup opens on [Shaky].
 * Every deck is shuffled anew each game.
 */
sealed class MemoryDeck {
    /**
     * One area's words, met and unmet alike, so a board mirrors how far the area has come:
     * mostly new words early on, mostly held ones once it is well grown.
     * A board takes an area only where its own words fill more than half of it ([MemoryPool.sizes]);
     * the rest fills from [Mix].
     */
    data class Area(val area: String) : MemoryDeck()

    /** The words the owner has met, shaky, learning and settled in turn. */
    data object Met : MemoryDeck()

    /** The words that need the practice: the ones not yet arrived ([Statistics.hasArrived]), alternating with the next ones the box would introduce. The deck a setup opens on. */
    data object Shaky : MemoryDeck()

    /** Every word of the pair, met or not, from every area the catalog holds. */
    data object Everything : MemoryDeck()

    /** The words the met words lead and the next ones fill: what fills an [Area] the area itself leaves short. */
    internal data object Mix : MemoryDeck()
}

/**
 * How many pairs a board holds; how its grid lies is the window's ([MemoryGrid]).
 * A window offers those whose cards read at a glance, the smallest where none do ([offered]).
 * A board is the largest up to [DEFAULT]; the ones past it are the player's to pick ([MemoryPool.boards]).
 */
enum class MemorySize(val pairs: Int) {
    Small(12),
    Medium(15),
    Large(21),
    Huge(27),
    ;

    val cards: Int get() = pairs * 2

    companion object {
        /** The largest board dealt unasked. */
        val DEFAULT: MemorySize = Medium

        /** What a run's frame and the system's bars take off a window's width and height around an upright board. */
        private const val FRAME_WIDTH: Double = 32.0
        private const val FRAME_HEIGHT: Double = 160.0

        /**
         * The sizes a window of [width] × [height] offers, [gap] between the cards.
         * The window counts whole, its bars and any keyboard included, and is judged standing upright,
         * so a device deals the same board however it is held and whatever is open over the setup.
         */
        fun offered(width: Double, height: Double, gap: Double): List<MemorySize> {
            val across = minOf(width, height) - FRAME_WIDTH
            val down = maxOf(width, height) - FRAME_HEIGHT
            return entries.filter { MemoryGrid.of(it.cards, across, down, gap).upright >= MemoryGrid.READABLE_CARD }
                .ifEmpty { listOf(Small) }
        }
    }
}

/**
 * What the player picks before a game: who sits at the table or whether the cards lie [open], the faces, the board size,
 * and the ONE language every translation on the board is in ([MemoryPool.languages]) —
 * the whole table reads the same two languages, so no card switches language between pairs.
 */
data class MemorySetup(
    val players: List<MemoryPlayer>,
    val translation: Language,
    val faces: MemoryFaces,
    val size: MemorySize,
    val deck: MemoryDeck,
    /** Names of the seats a lower player count took away, kept so raising the count again brings them back. */
    val benched: List<MemoryPlayer> = emptyList(),
    /** Every card dealt face up, for one player to pick the pairs: the game of matching rather than remembering. */
    val open: Boolean = false,
) {
    /** The seat count the setup shows: 0 for the [open] game, else the players at the table. */
    val seats: Int get() = if (open) 0 else players.size

    /** The table resized to [count] seats (0, the [open] game, to [MAX_PLAYERS]): the players standing keep their seat. */
    fun seating(count: Int): MemorySetup {
        val seated = count.coerceIn(1, MAX_PLAYERS)
        val everyone = players + benched
        val padded = everyone + List((seated - everyone.size).coerceAtLeast(0)) { MemoryPlayer(null) }
        return copy(players = padded.take(seated), benched = padded.drop(seated), open = count <= 0)
    }

    /**
     * The table as the device keeps it under [TABLE_KEY] once a board is dealt, for [opening] to seat again:
     * the seat count ([seats]) with the board's pairs, then every name, the seated ones first.
     */
    val remembered: String
        get() = (listOf("$seats ${size.pairs}") + (players + benched).map { it.name.orEmpty().replace('\n', ' ').trim() })
            .joinToString("\n")

    companion object {
        const val MAX_PLAYERS: Int = 4

        /** The settings key the last dealt table is kept under ([remembered]). */
        const val TABLE_KEY: String = "memory.table"

        /**
         * The game Home opens on: the last dealt table ([remembered]; the owner alone before the first),
         * translations in the owner's known language, words with pictures from every word.
         */
        fun opening(pool: MemoryPool, remembered: String? = null): MemorySetup {
            val faces = MemoryFaces.WordsWithPictures
            val solo = MemorySetup(listOf(MemoryPlayer(null)), pool.source, faces, MemorySize.Small, faces.deck)
            val lines = remembered?.split('\n') ?: return solo
            val table = lines.first().split(' ').map { it.toIntOrNull() }
            val count = table.first() ?: return solo
            val size = MemorySize.entries.find { it.pairs == table.getOrNull(1) } ?: solo.size
            val names = lines.drop(1).take(MAX_PLAYERS).map { MemoryPlayer(it.trim().ifEmpty { null }) }
            return pool.seating(solo.copy(players = emptyList(), benched = names, size = size), count)
        }
    }
}

/** What one card shows face up: a word in its language, a picture, or both. */
data class MemoryFace(val text: String?, val lang: Language?, val emoji: String?)

data class MemoryCard(val cardId: String, val face: MemoryFace)

/**
 * The words a memory board can be dealt from: the owner's box, every word met at least once or placed as known
 * (the game grades nothing, so a word needs no second answer to stand on it).
 * What a board draws is its [MemoryDeck]; the met words come in a MIX ([WordStanding]) — shaky, learning and settled words in turn —
 * so a shaky word turns up beside held ones, and a board the met words leave short fills with the words the box would introduce next.
 *
 * Only single words stand on a board, whose faces fit a cell ([MAX_FACE_CHARS]),
 * and no two words on one board share a face's text or picture, so every card has exactly one partner.
 * Every pair shows the owner's learned word, its translation in the table's one language ([MemorySetup.translation]);
 * a translation the box does not hold comes from the catalog, and a word without one there stays off the board.
 */
class MemoryPool internal constructor(
    private val box: BoxState,
    /** The languages a board's translations can be in: the catalog's, less the learned one; the owner's known one first. */
    val languages: List<Language> = listOf(box.joinStamp.source),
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

    private val joins = mutableMapOf<Language, Map<String, Card>>()

    /** The owner's known language, which a setup's translations open on. */
    val source: Language get() = box.joinStamp.source

    private val words: List<Card> = box.cards.values.filter { it.kind in WORD_KINDS }.sortedWith(Inventory.seedOrder)

    /** The areas the owner has started — met or queued a word of — and the next one the box would introduce, in the catalog's order. */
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
     * then the reached areas from the furthest back, each only where its own words fill more than half the smallest board
     * with the setup's faces and translation; a picked area stays listed whatever the faces, so the choice still shows.
     */
    fun decks(setup: MemorySetup): List<MemoryDeck> =
        listOfNotNull(MemoryDeck.Everything, MemoryDeck.Met.takeIf { metReady }, MemoryDeck.Shaky) +
            reached.reversed()
                .filter { area -> area == (setup.deck as? MemoryDeck.Area)?.area || leads(own(area, setup.translation, setup.faces), MemorySize.Small) }
                .map { MemoryDeck.Area(it) }

    /** [setup] showing [faces], dealt from the words they suit ([MemoryFaces.deck]), or every word where those cannot fill a board. */
    fun facing(setup: MemorySetup, faces: MemoryFaces): MemorySetup {
        val deck = faces.deck.takeIf { (it != MemoryDeck.Met || metReady) && MemorySize.Small in sizes(it, setup.translation, faces, MemorySize.entries) }
            ?: MemoryDeck.Everything
        return setup.copy(faces = faces, deck = deck)
    }

    /**
     * The faces [deck] can fill the smallest board with in [translation]; the platform greys the others.
     * An [open] board leaves out [MemoryFaces.WordsWithPictures], whose halves share a picture and match at sight.
     */
    fun faces(deck: MemoryDeck, translation: Language, open: Boolean = false): List<MemoryFaces> =
        MemoryFaces.entries.filter { (!open || it.playsOpen) && MemorySize.Small in sizes(deck, translation, it, MemorySize.entries) }

    /** [setup] with [count] seats ([MemorySetup.seating]); opening the board turns faces it cannot show open to word and picture. */
    fun seating(setup: MemorySetup, count: Int): MemorySetup {
        val seated = setup.seating(count)
        return if (seated.open && !seated.faces.playsOpen) facing(seated, MemoryFaces.Pictures) else seated
    }

    /** [setup] on the largest board among [offered] its words fill, past [MemorySize.DEFAULT] only up to the picked one; null where they fill none. */
    fun fitted(setup: MemorySetup, offered: List<MemorySize>): MemorySetup? =
        sizes(setup.deck, setup.translation, setup.faces, offered)
            .lastOrNull { it <= maxOf(setup.size, MemorySize.DEFAULT) }?.let { setup.copy(size = it) }

    /** The boards among [offered] to pick from: [MemorySize.DEFAULT] and the larger ones [setup]'s words fill; empty where there is no larger one. */
    fun boards(setup: MemorySetup, offered: List<MemorySize>): List<MemorySize> =
        sizes(setup.deck, setup.translation, setup.faces, offered).filter { it >= MemorySize.DEFAULT }.takeIf { it.size > 1 }.orEmpty()

    /** Whether enough words are met for a game of them alone to feel like the owner's own. */
    private val metReady: Boolean get() = met.size >= MET_MINIMUM

    /** Pairs [area]'s own words make showing [faces] in [translation]. */
    private fun own(area: String, translation: Language, faces: MemoryFaces): Int {
        val dealable = met.toSet() + upcoming
        val inArea = words.filter { it.area == area && it.id in dealable }.map { it.id }
        return pick(inArea, translation, faces, Int.MAX_VALUE).size
    }

    /** Whether an area's [own] pairs fill more than half a board of [size]. */
    private fun leads(own: Int, size: MemorySize) = own * 2 > size.pairs

    /**
     * The words [deck] deals from in the order a board showing [faces] in [translation] takes them;
     * [random] shuffles it, null keeps the plain walk.
     */
    private fun order(deck: MemoryDeck, translation: Language, faces: MemoryFaces, random: Random?): List<String> {
        fun List<String>.mixed() = if (random == null) this else shuffled(random)
        return when (deck) {
            is MemoryDeck.Area -> {
                val dealable = met.toSet() + upcoming
                val inArea = words.filter { it.area == deck.area && it.id in dealable }.map { it.id }
                inArea.mixed() + order(MemoryDeck.Mix, translation, faces, random)
            }
            MemoryDeck.Met -> WordStanding.interleaved(box, met.mixed())
            MemoryDeck.Shaky -> {
                val shaky = met.filter { !Statistics.hasArrived(box.scheduling.getValue(it)) }.mixed()
                // why: a word the faces cannot show would lose its turn to a shaky one, and most words have no picture of their own.
                val showable = upcoming.filter { faces(it, known(translation, faces), faces) != null }
                val next = showable.take(UPCOMING_SHUFFLED).mixed() + showable.drop(UPCOMING_SHUFFLED)
                (0 until maxOf(shaky.size, next.size)).flatMap { listOfNotNull(shaky.getOrNull(it), next.getOrNull(it)) }
            }
            MemoryDeck.Everything -> words.map { it.id }.mixed()
            MemoryDeck.Mix -> WordStanding.interleaved(box, met.mixed()) + upcoming
        }
    }

    /** The most pairs one board of [deck] can hold showing [faces], translated into [translation]. */
    fun capacity(deck: MemoryDeck, translation: Language, faces: MemoryFaces): Int =
        pick(order(deck, translation, faces, null), translation, faces, Int.MAX_VALUE).size

    /** The board sizes among [offered] ([MemorySize.offered]) that [deck] can deal showing [faces], translated into [translation]. */
    fun sizes(deck: MemoryDeck, translation: Language, faces: MemoryFaces, offered: List<MemorySize>): List<MemorySize> {
        val capacity = capacity(deck, translation, faces)
        val own = (deck as? MemoryDeck.Area)?.let { own(it.area, translation, faces) }
        return offered.filter { it.pairs <= capacity && (own == null || leads(own, it)) }
    }

    /** A fresh board for [setup], its words and its layout drawn from [seed]; null where the pool cannot fill it. */
    fun deal(setup: MemorySetup, seed: Long): MemoryGame? {
        val random = Random(seed)
        val wanted = setup.size.pairs
        // why: a shuffled walk can lose a word to a shared face that the capacity's walk kept; the plain walk always fills what it counted.
        val pairs = pick(order(setup.deck, setup.translation, setup.faces, random), setup.translation, setup.faces, wanted).takeIf { it.size == wanted }
            ?: pick(order(setup.deck, setup.translation, setup.faces, null), setup.translation, setup.faces, wanted).takeIf { it.size == wanted }
            ?: return null
        val cards = pairs.flatMap { (id, faces) -> faces.map { MemoryCard(id, it) } }.shuffled(random)
        return MemoryGame(cards = cards, setup = setup)
    }

    /**
     * One pair as [faces] would show it, for the setup's preview of each choice:
     * the shortest word whose picture depicts it, else the shortest with any picture,
     * else the shortest; null where none can stand on a board.
     */
    fun preview(translation: Language, faces: MemoryFaces): List<MemoryFace>? {
        val joined = cards(translation)
        val fit = words.mapNotNull { joined[it.id] }
            .filter { fits(it.source) && fits(it.target) }
            .sortedBy { it.source.text.length + it.target.text.length }
        val card = fit.firstOrNull { it.emoji != null && it.depicts }
            ?: fit.firstOrNull { it.emoji != null }
            ?: fit.firstOrNull()
            ?: return null
        return when (faces) {
            MemoryFaces.WordsWithPictures -> listOf(face(card.target, card.emoji), face(card.source, card.emoji))
            MemoryFaces.Words -> listOf(face(card.target, null), face(card.source, null))
            MemoryFaces.Pictures -> listOf(face(card.target, null), MemoryFace(null, null, card.emoji))
        }
    }

    private fun pick(order: List<String>, translation: Language, faces: MemoryFaces, limit: Int): List<Pair<String, List<MemoryFace>>> {
        val known = known(translation, faces)
        if (known == box.joinStamp.target) return emptyList()
        val taken = mutableListOf<Pair<String, List<MemoryFace>>>()
        val shown = mutableSetOf<String>()
        for (id in order) {
            if (taken.size == limit) break
            val faced = faces(id, known, faces) ?: continue
            val marks = faced.flatMap { listOfNotNull(it.text?.let { t -> "t:" + caseFolded(t) }, it.emoji?.let { e -> "e:$e" }) }.toSet()
            if (marks.any { it in shown }) continue
            shown += marks
            taken += id to faced
        }
        return taken
    }

    // why: a picture board shows no translation, so it deals from the box whatever the table reads.
    private fun known(translation: Language, faces: MemoryFaces): Language =
        if (faces == MemoryFaces.Pictures) box.joinStamp.source else translation

    /** The two faces of [id] with its translation in [known], or null where the word cannot stand there. */
    private fun faces(id: String, known: Language, faces: MemoryFaces): List<MemoryFace>? {
        val card = cards(known)[id] ?: return null
        if (!fits(card.target)) return null
        return when (faces) {
            MemoryFaces.Words -> if (fits(card.source)) listOf(face(card.source, null), face(card.target, null)) else null
            MemoryFaces.WordsWithPictures ->
                card.emoji?.takeIf { fits(card.source) }?.let { listOf(face(card.source, it), face(card.target, it)) }
            MemoryFaces.Pictures -> card.emoji?.takeIf { card.depicts }?.let { listOf(face(card.target, null), MemoryFace(null, null, it)) }
        }
    }

    private fun fits(side: Realization) = side.text.length <= MAX_FACE_CHARS

    private fun face(side: Realization, emoji: String?) = MemoryFace(side.text, side.lang, emoji)

    /** The cards translated into [known]; the owner's own known language reads the box (own words included). */
    private fun cards(known: Language): Map<String, Card> =
        if (known == box.joinStamp.source) box.cards else joins.getOrPut(known) { join(known, box.joinStamp.target) }

    companion object {
        /** Letters a face may hold and still read in a cell of a four-column grid. */
        const val MAX_FACE_CHARS: Int = 16

        /** The most areas not yet started the deck choices reach ahead to. */
        private const val NEXT_AREAS: Int = 2

        /** The words up next a shaky board draws from at random, so a replay deals others: two of the largest boards. */
        private const val UPCOMING_SHUFFLED: Int = 30

        /** The met words the met deck waits for before it is offered. */
        const val MET_MINIMUM: Int = 30

        private val WORD_KINDS = setOf(CardKind.Noun, CardKind.Verb, CardKind.Adjective)

        /** The pool over the owner's [box], reaching into [catalog] for translations into another language than the owner's. */
        fun of(catalog: Catalog?, box: BoxState): MemoryPool {
            val own = box.joinStamp
            val catalogued = catalog?.languages?.keys.orEmpty()
            val languages = listOf(own.source) + (catalogued - own.source - own.target).sorted()
            return MemoryPool(box, languages) { source, target ->
                if (catalog == null || source == target || source !in catalogued || target !in catalogued) emptyMap()
                else catalog.join(source, target).associateBy { it.id }
            }
        }
    }
}
