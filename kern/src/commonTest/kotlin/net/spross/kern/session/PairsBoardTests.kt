package net.spross.kern.session

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import net.spross.kern.box.Box
import net.spross.kern.box.BoxState
import net.spross.kern.model.Rating

/** A board of pairs in the round: when it stands, and what each of its cards earns. */
class PairsBoardTests {
    private val now = Box.day1

    /** A box whose due words have all been answered [answers] times, so each may stand on a board. */
    private fun box(due: Int = 20, answers: Int = 3): BoxState {
        var state = Box.state((1..due).map { Box.word(it) })
        for (n in 1..due) {
            state = Box.inject(
                state,
                Box.sched(Box.id(n), dueMillis = now - n * 3_600_000L, lastReviewMillis = Box.plusDays(now, -10.0), logCount = answers),
            )
        }
        return state
    }

    private fun board(vararg ids: String): PairsBoard = PairsBoards.deal(box(), ids.toList(), seed = 1, nowEpochMillis = now)

    private fun tap(board: PairsBoard, cardId: String, side: PairsSide, at: Long = now): PairsReduction {
        val face = (if (side == PairsSide.Word) board.words else board.meanings).first { it.cardId == cardId }
        return PairsBoards.reduce(board, PairsIntent.Tap(face), at)
    }

    private fun match(board: PairsBoard, cardId: String, at: Long = now): PairsBoard =
        tap(tap(board, cardId, PairsSide.Word, at).board, cardId, PairsSide.Meaning, at).board

    /** Matches each card in order, [waitsSec] seconds after the one before it. */
    private fun playPaced(board: PairsBoard, waitsSec: List<Int>): PairsBoard {
        var played = board
        var at = now
        board.cardIds.zip(waitsSec).forEach { (id, wait) ->
            at += wait * 1_000L
            played = match(played, id, at)
        }
        return played
    }

    @Test
    fun aCleanBoardBooksGoodForEveryCardOnceItsBeatIsDone() {
        var played = board("w01", "w02", "w03", "w04")
        played = playPaced(played, listOf(3, 3, 3, 3))
        assertTrue(played.cleared)
        assertEquals(
            listOf(PairsEffect.Answer(List(4) { AnswerGrade.right(Rating.Good) })),
            PairsBoards.reduce(played, PairsIntent.Done, now).effects,
        )
    }

    /** The first tap of a wrong pair names the card that was not known; the face it was wrongly paired with gets Hard. */
    @Test
    fun aWrongPickCostsItsCueAgainAndItsPartnerHard() {
        var played = tap(tap(board("w01", "w02", "w03", "w04"), "w01", PairsSide.Word).board, "w02", PairsSide.Meaning).board
        played = playPaced(played, listOf(3, 3, 3, 3))
        assertEquals(listOf(AnswerGrade.MISSED, AnswerGrade.FLAWED, AnswerGrade.right(Rating.Good), AnswerGrade.right(Rating.Good)), played.grades)
    }

    /** The pairs known on sight go first and fast; a long wait still finds a pair Good. */
    @Test
    fun theClockGradesACleanPairLikeAPick() {
        val played = playPaced(board("w01", "w02", "w03", "w04", "w05"), listOf(8, 1, 3, 20, 1))
        assertEquals(listOf(AnswerGrade.right(Rating.Good), AnswerGrade.right(Rating.Easy), AnswerGrade.right(Rating.Good), AnswerGrade.right(Rating.Good), AnswerGrade.right(Rating.Easy)), played.grades)
    }

    @Test
    fun aMissOutweighsAFastMatch() {
        var played = tap(tap(board("w01", "w02", "w03", "w04"), "w01", PairsSide.Word).board, "w02", PairsSide.Meaning).board
        played = playPaced(played, listOf(1, 1, 1, 1))
        assertEquals(listOf(AnswerGrade.MISSED, AnswerGrade.FLAWED, AnswerGrade.right(Rating.Easy), AnswerGrade.right(Rating.Easy)), played.grades)
    }

    @Test
    fun aChangeOfMindInTheSameColumnCostsNothing() {
        var played = tap(board("w01", "w02", "w03", "w04"), "w01", PairsSide.Word).board
        played = tap(played, "w02", PairsSide.Word).board
        played = playPaced(played, listOf(3, 3, 3, 3))
        assertEquals(List(4) { AnswerGrade.right(Rating.Good) }, played.grades)
    }

    @Test
    fun aBoardStandsInTheRoundOnceEnoughAnswersHavePassed() {
        var run = SessionRun.reduce(SessionRun.idle(box()), SessionIntent.Start, now, Box.TZ).state
        assertNotNull(run.currentCardId, "a round opens on a card")
        while (run.boardCardIds == null && run.currentCardId != null) {
            run = SessionRun.reduce(run, SessionIntent.Answer(AnswerGrade.right(Rating.Good)), now, Box.TZ).state
        }
        val ids = assertNotNull(run.boardCardIds)
        assertTrue(ids.size in PairsPlacement.MIN_PAIRS..PairsPlacement.MAX_PAIRS)

        val before = run.answered
        val after = SessionRun.reduce(run, SessionIntent.AnswerBoard(List(ids.size) { AnswerGrade.right(Rating.Good) }), now, Box.TZ).state
        assertEquals(before + ids.size, after.answered, "one review per card on the board")
        assertTrue(ids.none { it in after.queue })
        assertNull(after.boardCardIds, "boards stand apart")
    }

    /** A word met once has nothing on a board to recognize it by, and its production is still owed. */
    @Test
    fun noBoardStandsOverWordsAnsweredOnlyOnce() {
        var run = SessionRun.reduce(SessionRun.idle(box(answers = 1)), SessionIntent.Start, now, Box.TZ).state
        while (run.currentCardId != null) {
            run = SessionRun.reduce(run, SessionIntent.Answer(AnswerGrade.right(Rating.Good)), now, Box.TZ).state
        }
        assertTrue(run.completed)
    }
}
