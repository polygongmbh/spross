package net.spross.kern.memory

import net.spross.kern.box.BoxEngine
import net.spross.kern.box.BoxState
import net.spross.kern.design.ConfettiInk
import net.spross.kern.design.TileLook
import net.spross.kern.model.Language
import net.spross.kern.model.Rating
import net.spross.kern.session.AnswerOutcome
import net.spross.kern.session.Cue
import net.spross.kern.session.ToneKind

/**
 * A memory game over the owner's words (`MemoryPool.deal`): the cards lie face down, a turn flips two,
 * and two halves of one word make a pair.
 *
 * A found pair stays face up and keeps the turn, the classic rule; a miss stays shown for a moment
 * ([MISS_SHOWN_MS], or until the next flip) and passes the turn to the next player.
 * Most pairs wins, a tie is shared; solo, the time from the first flip to the last pair is the score,
 * and the best one per board size and faces is a record ([MemoryResult.recordKey]).
 *
 * A cleared board books the pairs found by knowing the word ([MemoryResult.recalled], [MemoryGames.book]):
 * Good for met words — a small push that leaves the word's FSRS difficulty alone — and Easy for unmet ones
 * introduced from an in-reach deck, so a word known on sight leaves shaky right away. The board's later pairs fall by elimination
 * and a picture-matched pair by its shared picture, so they count to the day only.
 */
data class MemoryGame(
    /** Every card, in the upright grid's order; where each lies on screen is [MemoryGrid.slots]. */
    val cards: List<MemoryCard>,
    val setup: MemorySetup,
    /** Whose turn it is, an index into [MemorySetup.players]. */
    val turn: Int = 0,
    /** The cards face up and not yet found: one waiting for its partner, or the two of a miss. */
    val up: List<Int> = emptyList(),
    /** Found pairs: card id → the player who found it. */
    val found: Map<String, Int> = emptyMap(),
    /** Turns taken: each second flip ends one. */
    val turns: Int = 0,
    /** Pairs the player at [turn] has found in a row since their turn began; a miss resets it, and an open board counts none. */
    val run: Int = 0,
    val startedAtMillis: Long? = null,
    val finishedAtMillis: Long? = null,
) {
    val players: List<MemoryPlayer> get() = setup.players
    val finished: Boolean get() = found.size * 2 == cards.size

    /** Whether the turn line says the same player goes again: on a shared board from a found pair until their next miss. */
    val goesAgain: Boolean get() = players.size > 1 && run > 0 && !finished

    /** The ink the face-down cards wear on a shared board, so the board itself shows whose turn it is; null solo. */
    val turnInk: ConfettiInk? get() = if (players.size > 1) ink(turn) else null

    /** The run's progress bar: one clean segment per found pair, the rest of the board still to go. */
    val progress: List<AnswerOutcome> get() = List(found.size) { AnswerOutcome.Right }

    /** Pairs found per player, in [players] order. */
    val scores: List<Int> get() = players.indices.map { p -> found.values.count { it == p } }

    /** The players holding the most pairs once the board is cleared; several on a tie. */
    val winners: List<Int>
        get() {
            if (!finished) return emptyList()
            val top = scores.max()
            return players.indices.filter { scores[it] == top }
        }

    /** Whether the card at [index] shows its face: always on an [MemorySetup.open] board, else once turned. */
    fun faceUp(index: Int): Boolean = setup.open || state(index).shown

    fun state(index: Int): MemoryCardState = when {
        cards[index].cardId in found -> MemoryCardState.Found
        index !in up -> MemoryCardState.Down
        up.size == 2 -> MemoryCardState.Missed
        else -> MemoryCardState.Up
    }

    /**
     * How the face of the card at [index] is drawn.
     * On an open board a tap picks and a miss is wrong, as on a pairs board;
     * a closed board's miss is how its cards are learned, so there the face stays at rest.
     */
    fun look(index: Int): TileLook = when (state(index)) {
        MemoryCardState.Found -> TileLook.Right
        MemoryCardState.Up -> if (setup.open) TileLook.Selected else TileLook.Resting
        MemoryCardState.Missed -> if (setup.open) TileLook.Wrong else TileLook.Resting
        MemoryCardState.Down -> TileLook.Resting
    }

    /** Who found the card at [index]; null while it is not found. */
    fun foundBy(index: Int): Int? = found[cards[index].cardId]

    /**
     * The ink the card at [index] wears once found: its finder's on a shared board, so every pair shows whose it is;
     * null solo or while not found, where [look] alone colors the card.
     */
    fun finderInk(index: Int): ConfettiInk? = foundBy(index)?.takeIf { players.size > 1 }?.let { ink(it) }

    companion object {
        /**
         * One ink per seat, the player's chip and found pairs alike:
         * four hues apart from each other and from the solo game's found green.
         */
        val PLAYER_INKS: List<ConfettiInk> = listOf(ConfettiInk.ACCENT, ConfettiInk.TEAL, ConfettiInk.AMBER, ConfettiInk.DIE)

        /** The ink [player] plays in. */
        fun ink(player: Int): ConfettiInk = PLAYER_INKS[player % PLAYER_INKS.size]

        /** How long a miss stays face up before it turns back where no screen reader runs. */
        const val MISS_SHOWN_MS: Long = 1_500

        /** How long a miss stays shown on an open board, where nothing needs remembering. */
        const val OPEN_MISS_SHOWN_MS: Long = 600
    }
}

/** How one card lies: face down, face up waiting for its partner, half of a shown miss, or found. */
enum class MemoryCardState {
    Down, Up, Missed, Found;

    /** Whether the card shows its face. */
    val shown: Boolean get() = this != Down
}

sealed class MemoryIntent {
    /** A tap on the card at [index]; [atMillis] times the solo score. On an open board it picks the card, and a second tap lets it go. */
    data class Flip(val index: Int, val atMillis: Long) : MemoryIntent()

    /** The miss's moment elapsed: its two cards turn back. */
    data object Hide : MemoryIntent()
}

sealed class MemoryEffect {
    /** A face turned up that says a word: the platform speaks it in its language where it can and no screen reader already does. */
    data class Speak(val text: String, val lang: Language) : MemoryEffect()

    data class Cued(val cue: Cue) : MemoryEffect()

    /** A miss is shown: send [MemoryIntent.Hide] after [delayMs], unless a screen reader runs, where the next flip turns it back. */
    data class ArmHide(val delayMs: Long) : MemoryEffect()

    /**
     * [player] found the pair of [cardId] — what a screen reader announces with both its halves;
     * [run] counts it among the pairs found in a row this turn, and from 2 on the board calls the run out.
     */
    data class Matched(val cardId: String, val player: Int, val run: Int) : MemoryEffect()

    /** The turn passed to [player] — what a screen reader announces. */
    data class Passed(val player: Int) : MemoryEffect()

    /** Terminal: the board is cleared. */
    data class Finished(val result: MemoryResult) : MemoryEffect()
}

data class MemoryReduction(val game: MemoryGame, val effects: List<MemoryEffect>)

/** What a cleared board leaves behind. */
data class MemoryResult(
    val elapsedMs: Long,
    val turns: Int,
    val scores: List<Int>,
    val winners: List<Int>,
    /** The settings key the solo best time of this setup is kept under ([MemoryGames.recordKey]); null for a shared board, which keeps none. */
    val recordKey: String?,
    /** The card id of every pair the board held, in the order found. */
    val found: List<String>,
    /**
     * The pairs found by knowing the word: the first [MemoryGames.RECALLED_SHARE] of [found], before elimination finds the rest;
     * none where both halves wore the picture ([MemoryFaces.playsOpen]), which matches them at sight.
     */
    val recalled: List<String>,
    /** The languages the board showed ([MemorySetup.languages]). */
    val languages: Set<String>,
    /** Whether a recalled unmet word is introduced into the box ([MemoryDeck.introduces]). */
    val introduces: Boolean = false,
) {
    /** Whether [elapsedMs] beats [bestMs], the time kept under [recordKey]; a first solo game always does. */
    fun beats(bestMs: Long?): Boolean = recordKey != null && (bestMs == null || elapsedMs < bestMs)
}

object MemoryGames {

    /** The share of a board's pairs, the first found, that count as knowing the word ([MemoryResult.recalled]). */
    const val RECALLED_SHARE: Double = 0.5

    /**
     * [result] booked to [box]: a Good review per met [MemoryResult.recalled] word,
     * an Easy review per unmet one when [MemoryResult.introduces] (known on sight, so it clears shaky at once),
     * and a day's answer for every other pair;
     * the pairs of a [MemoryDeck.Topic] count to the day only, as its drill's answers do.
     * A board without the learned language practiced none of it and books nothing.
     */
    fun book(box: BoxState, result: MemoryResult, nowEpochMillis: Long, tzId: String): BoxState {
        if (box.joinStamp.target !in result.languages) return box
        val reviewed = result.recalled.filter { it in box.cards && (result.introduces || it in box.scheduling) }
        val booked = reviewed.fold(box) { state, id ->
            val rating = if (id in state.scheduling) Rating.Good else Rating.Easy
            BoxEngine.answer(state, id, rating, nowEpochMillis)
        }
        return BoxEngine.bookDrillAnswers(booked, result.found.size - reviewed.size, nowEpochMillis, tzId)
    }

    /** The settings key the solo best time of [setup] is kept under: one per open or closed board, faces, deck and size. */
    fun recordKey(setup: MemorySetup): String {
        val deck = when (val deck = setup.deck) {
            is MemoryDeck.Topic -> "topic-${deck.topic.name.lowercase()}"
            is MemoryDeck.Area -> "area-${deck.area}"
            MemoryDeck.Met -> "met"
            MemoryDeck.Shaky -> "shaky"
            MemoryDeck.Everything -> "everything"
        }
        val board = if (setup.open) "open" else "closed"
        return "memory.best.$board.${setup.faces.name.lowercase()}.$deck.${setup.size.pairs}"
    }

    fun reduce(game: MemoryGame, intent: MemoryIntent): MemoryReduction = when (intent) {
        is MemoryIntent.Flip -> flip(game, intent.index, intent.atMillis)
        MemoryIntent.Hide -> MemoryReduction(if (game.up.size == 2) game.copy(up = emptyList()) else game, emptyList())
    }

    private fun flip(before: MemoryGame, index: Int, at: Long): MemoryReduction {
        if (before.finished || index !in before.cards.indices) return MemoryReduction(before, emptyList())
        // A flip while a miss is shown turns the miss back first.
        val game = if (before.up.size == 2) before.copy(up = emptyList()) else before
        if (game.setup.open && game.up == listOf(index)) return MemoryReduction(game.copy(up = emptyList()), emptyList())
        if (game.state(index) != MemoryCardState.Down) return MemoryReduction(game, emptyList())

        val card = game.cards[index]
        val speak = listOfNotNull(card.face.text?.let { text -> card.face.lang?.let { MemoryEffect.Speak(text, it) } })
        val up = game.up + index
        val started = game.copy(up = up, startedAtMillis = game.startedAtMillis ?: at)
        if (up.size < 2) return MemoryReduction(started, speak)

        val turns = started.turns + 1
        val first = game.cards[up[0]]
        if (first.cardId != card.cardId) {
            val next = if (game.players.size > 1) (game.turn + 1) % game.players.size else game.turn
            val passed = if (next != game.turn) listOf(MemoryEffect.Passed(next)) else emptyList()
            return MemoryReduction(
                started.copy(turns = turns, turn = next, run = 0),
                speak + MemoryEffect.ArmHide(if (game.setup.open) MemoryGame.OPEN_MISS_SHOWN_MS else MemoryGame.MISS_SHOWN_MS) + passed,
            )
        }
        val run = if (game.setup.open) 0 else game.run + 1
        val found = started.copy(up = emptyList(), turns = turns, run = run, found = game.found + (card.cardId to game.turn))
        val effects = speak + MemoryEffect.Cued(Cue.Tone(ToneKind.Correct)) + MemoryEffect.Matched(card.cardId, game.turn, run)
        if (!found.finished) return MemoryReduction(found, effects)

        val done = found.copy(finishedAtMillis = at)
        val solo = game.players.size == 1
        val result = MemoryResult(
            elapsedMs = at - (done.startedAtMillis ?: at),
            turns = turns,
            scores = done.scores,
            winners = done.winners,
            recordKey = if (solo) recordKey(game.setup) else null,
            found = done.found.keys.toList(),
            recalled = if (game.setup.faces.playsOpen) done.found.keys.take((done.found.size * RECALLED_SHARE).toInt()) else emptyList(),
            languages = game.setup.languages,
            introduces = game.setup.deck.introduces,
        )
        return MemoryReduction(done, effects + MemoryEffect.Finished(result))
    }
}
