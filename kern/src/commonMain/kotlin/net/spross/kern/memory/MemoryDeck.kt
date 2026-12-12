package net.spross.kern.memory

import kotlin.random.Random
import net.spross.kern.box.BoxState
import net.spross.kern.box.Inventory
import net.spross.kern.box.WordStanding
import net.spross.kern.catalog.Catalog
import net.spross.kern.model.Card
import net.spross.kern.model.CardKind
import net.spross.kern.model.Language
import net.spross.kern.model.Realization
import net.spross.kern.model.caseFolded

/**
 * One player at a pass-and-play board: a name that lasts as long as the screen (null: the platform's "Player N"),
 * the language they know and the one they learn.
 * Players set their own pair, so a German learning Swahili and a Swahili speaker learning German share de ↔ sw faces.
 */
data class MemoryPlayer(val name: String?, val source: Language, val target: Language) {
    val valid: Boolean get() = source != target
}

/** What the two cards of a pair show; the player picks it per game. */
enum class MemoryFaces {
    /** A word in a player's known language and the same word in the language they learn. */
    Words,

    /** As [Words], each card also wearing the word's picture: a help for shakier words. */
    WordsWithPictures,

    /** A word in a learned language and its picture alone, only for words whose picture depicts the meaning ([Card.depicts]). */
    Pictures,
}

/** How many pairs a board holds, and the columns its grid stands in — what a screen reader names a card's place by. */
enum class MemorySize(val pairs: Int, val columns: Int) {
    Small(6, 3),
    Medium(8, 4),
    Large(10, 4),
}

/** What the player picks before a game: who plays in which languages, the faces, the board size. */
data class MemorySetup(val players: List<MemoryPlayer>, val faces: MemoryFaces, val size: MemorySize) {
    /**
     * The table resized to [count] players (1 to [MAX_PLAYERS]): the players standing keep their seat,
     * and a newcomer learns the owner's known language from the owner's learned one — learning each other's languages is the point of a shared board.
     */
    fun seating(count: Int): MemorySetup {
        val owner = players.first()
        val guest = MemoryPlayer(null, owner.target, owner.source)
        val seated = count.coerceIn(1, MAX_PLAYERS)
        return copy(players = players.take(seated) + List((seated - players.size).coerceAtLeast(0)) { guest })
    }

    companion object {
        const val MAX_PLAYERS: Int = 4

        /** The game Home opens on: the owner alone, words on both faces, the smallest board. */
        fun solo(box: BoxState): MemorySetup = MemorySetup(listOf(MemoryPool.owner(box)), MemoryFaces.Words, MemorySize.Small)
    }
}

/** What one card shows face up: a word in its language, a picture, or both. */
data class MemoryFace(val text: String?, val lang: Language?, val emoji: String?)

data class MemoryCard(val cardId: String, val face: MemoryFace)

/**
 * The words a memory board can be dealt from: the owner's box, every word met at least once or placed as known
 * (the game grades nothing, so a word needs no second answer to stand on it).
 * A board draws a MIX ([WordStanding]) — struggling, learning and settled words in turn — so a shaky word turns up beside held ones.
 *
 * Only single words stand on a board, whose faces fit a cell ([MAX_FACE_CHARS]),
 * and no two words on one board share a face's text or picture, so every card has exactly one partner.
 * With several language pairs at the table, the board deals its words to them in turn, each pair's words in that pair's languages.
 */
class MemoryPool internal constructor(
    private val box: BoxState,
    private val join: (source: Language, target: Language) -> Map<String, Card>,
) {
    private val met: List<String> = Inventory.active(box)
        .filter { (it.reviewCount >= 1 || it.seed != null) && box.cards.getValue(it.cardId).kind in WORD_KINDS }
        .map { it.cardId }

    private val joins = mutableMapOf<Pair<Language, Language>, Map<String, Card>>()

    /** The most pairs one board can hold for [players] showing [faces]. */
    fun capacity(players: List<MemoryPlayer>, faces: MemoryFaces): Int =
        pick(WordStanding.interleaved(box, met), players, faces, Int.MAX_VALUE).size

    /** The board sizes [players] showing [faces] can be dealt. */
    fun sizes(players: List<MemoryPlayer>, faces: MemoryFaces): List<MemorySize> {
        val capacity = capacity(players, faces)
        return MemorySize.entries.filter { it.pairs <= capacity }
    }

    /** A fresh board for [setup], its words and its layout drawn from [seed]; null where the pool cannot fill it. */
    fun deal(setup: MemorySetup, seed: Long): MemoryGame? {
        val random = Random(seed)
        val wanted = setup.size.pairs
        // why: a shuffled walk can lose a word to a shared face that the capacity's walk kept; the plain walk always fills what it counted.
        val pairs = pick(WordStanding.interleaved(box, met.shuffled(random)), setup.players, setup.faces, wanted)
            .takeIf { it.size == wanted }
            ?: pick(WordStanding.interleaved(box, met), setup.players, setup.faces, wanted).takeIf { it.size == wanted }
            ?: return null
        val cards = pairs.flatMap { (id, faces) -> faces.map { MemoryCard(id, it) } }.shuffled(random)
        return MemoryGame(cards = cards, setup = setup)
    }

    /** Which languages each slot of the board's rotation deals in: one per language pair at the table, or per learned language for pictures. */
    private fun slots(players: List<MemoryPlayer>, faces: MemoryFaces): List<MemoryPlayer> {
        val valid = players.filter { it.valid }
        if (valid.size != players.size) return emptyList()
        return if (faces == MemoryFaces.Pictures) valid.distinctBy { it.target } else valid.distinctBy { setOf(it.source, it.target) }
    }

    private fun pick(order: List<String>, players: List<MemoryPlayer>, faces: MemoryFaces, limit: Int): List<Pair<String, List<MemoryFace>>> {
        val slots = slots(players, faces)
        if (slots.isEmpty()) return emptyList()
        val taken = mutableListOf<Pair<String, List<MemoryFace>>>()
        val shown = mutableSetOf<String>()
        for (id in order) {
            if (taken.size == limit) break
            for (k in slots.indices) {
                val faced = faces(id, slots[(taken.size + k) % slots.size], faces) ?: continue
                val marks = faced.flatMap { listOfNotNull(it.text?.let { t -> "t:" + caseFolded(t) }, it.emoji?.let { e -> "e:$e" }) }.toSet()
                if (marks.any { it in shown }) continue
                shown += marks
                taken += id to faced
                break
            }
        }
        return taken
    }

    /** The two faces of [id] in [slot]'s languages, or null where the word cannot stand there. */
    private fun faces(id: String, slot: MemoryPlayer, faces: MemoryFaces): List<MemoryFace>? {
        val card = cards(slot.source, slot.target)[id] ?: return null
        val targetLearned = card.target.lang == slot.target
        val learned = if (targetLearned) card.target else card.source
        val known = if (targetLearned) card.source else card.target
        if (!fits(learned)) return null
        return when (faces) {
            MemoryFaces.Words -> if (fits(known)) listOf(face(known, null), face(learned, null)) else null
            MemoryFaces.WordsWithPictures -> if (fits(known)) listOf(face(known, card.emoji), face(learned, card.emoji)) else null
            MemoryFaces.Pictures -> card.emoji?.takeIf { card.depicts }?.let { listOf(face(learned, null), MemoryFace(null, null, it)) }
        }
    }

    private fun fits(side: Realization) = side.text.length <= MAX_FACE_CHARS

    private fun face(side: Realization, emoji: String?) = MemoryFace(side.text, side.lang, emoji)

    /** The cards of the pair [source] → [target]; the owner's own pair, either way round, reads the box (own words included). */
    private fun cards(source: Language, target: Language): Map<String, Card> {
        val own = box.joinStamp
        if (setOf(source, target) == setOf(own.source, own.target)) return box.cards
        return joins.getOrPut(source to target) { join(source, target) }
    }

    companion object {
        /** Letters a face may hold and still read in a cell of a four-column grid. */
        const val MAX_FACE_CHARS: Int = 16

        private val WORD_KINDS = setOf(CardKind.Noun, CardKind.Verb, CardKind.Adjective)

        /** The pool over the owner's [box], reaching into [catalog] for players whose languages are not the box's. */
        fun of(catalog: Catalog?, box: BoxState): MemoryPool = MemoryPool(box) { source, target ->
            val languages = catalog?.languages.orEmpty()
            if (catalog == null || source == target || source !in languages || target !in languages) emptyMap()
            else catalog.join(source, target).associateBy { it.id }
        }

        /** The phone's owner as the first player: the box's own pair. */
        fun owner(box: BoxState): MemoryPlayer = MemoryPlayer(null, box.joinStamp.source, box.joinStamp.target)

        /** Whether Home offers the game: the owner's box can deal the smallest board of words on its own. */
        fun offered(box: BoxState): Boolean =
            MemoryPool(box) { _, _ -> emptyMap() }.capacity(listOf(owner(box)), MemoryFaces.Words) >= MemorySize.Small.pairs
    }
}
