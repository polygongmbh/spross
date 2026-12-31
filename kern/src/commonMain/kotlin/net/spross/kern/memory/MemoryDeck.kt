package net.spross.kern.memory

import net.spross.kern.box.Statistics
import net.spross.kern.model.Card
import net.spross.kern.model.Language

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
 * Which words a board is dealt from; the player picks it per game.
 * Every deck is shuffled anew each game.
 */
sealed class MemoryDeck {
    /**
     * A drill's content, as far as the owner's ladder in it has opened it ([MemoryTopic]);
     * a small one is filled from what the next Sprossen open, so every topic plays from the first day.
     */
    data class Topic(val topic: MemoryTopic) : MemoryDeck()

    /**
     * One area's words, met and unmet alike, so a board mirrors how far the area has come:
     * mostly new words early on, mostly held ones once it is well grown.
     * A board takes an area only where its own words fill more than half of it ([MemoryPool.sizes]);
     * the rest fills with the met words, then the next ones.
     */
    data class Area(val area: String) : MemoryDeck()

    /** The words the owner has met, shaky, learning and settled in turn. */
    data object Met : MemoryDeck()

    /** The words that need the practice: the ones not yet arrived ([Statistics.hasArrived]), alternating with the next ones the box would introduce. */
    data object Shaky : MemoryDeck()

    /** Every word of the pair, met or not, from every area the catalog holds. */
    data object Everything : MemoryDeck()

    /**
     * Whether a recalled unmet word on this deck is introduced into the box rather than deferred:
     * upcoming words and reached areas are already in reach, while [Everything] pulls words from far ahead.
     */
    val introduces: Boolean get() = this is Shaky || this is Area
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
 * and the board's two languages, any two of [MemoryPool.languages]: one for its words, one for their translations —
 * the whole table reads the same two, so no card switches language between pairs.
 */
data class MemorySetup(
    val players: List<MemoryPlayer>,
    val learned: Language,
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

    /** The board's words in [language]; the language its translations are in trades places. */
    fun learning(language: Language): MemorySetup =
        copy(learned = language, translation = if (language == translation) learned else translation)

    /** The board's translations in [language]; the language its words are in trades places. */
    fun translating(language: Language): MemorySetup =
        copy(translation = language, learned = if (language == learned) translation else learned)

    /** Whether the board shows its [translation]: a picture board and one of opposites have none. */
    val translated: Boolean get() = faces != MemoryFaces.Pictures && deck != MemoryDeck.Topic(MemoryTopic.Opposites)

    /** The languages a face on the board shows. */
    val languages: Set<Language> get() = if (translated) setOf(learned, translation) else setOf(learned)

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
         * in the owner's two languages, words with pictures from every word.
         */
        fun opening(pool: MemoryPool, remembered: String? = null): MemorySetup {
            val faces = MemoryFaces.WordsWithPictures
            val solo = MemorySetup(listOf(MemoryPlayer(null)), pool.target, pool.source, faces, MemorySize.Small, faces.deck)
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
