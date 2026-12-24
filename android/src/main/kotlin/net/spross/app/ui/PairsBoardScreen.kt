package net.spross.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.delay
import net.spross.app.AppModel
import net.spross.app.answerBoard
import net.spross.kern.session.AdvanceBeat
import net.spross.kern.session.Cue
import net.spross.kern.session.PairsBoard
import net.spross.kern.session.PairsBoards
import net.spross.kern.session.PairsEffect
import net.spross.kern.session.PairsFace
import net.spross.kern.session.PairsFaceState
import net.spross.kern.session.PairsIntent

/**
 * A board of pairs standing in the round (`SessionStep.Board`): each word in one column, its meaning in the other,
 * matched by tapping one and then its partner. Which cards stand here, what a tap does and what each card earns are
 * kern's ([net.spross.kern.session.PairsPlacement], [PairsBoards]); this draws the two columns and hands each tap over.
 * Every face is a button TalkBack reads in its own language, so a board can be cleared without sight.
 */
@Composable
fun PairsBoardScreen(model: AppModel, cardIds: List<String>) {
    val box = model.box ?: return
    var board by remember(cardIds) { mutableStateOf(PairsBoards.deal(box, cardIds, seed = model.now(), nowEpochMillis = model.now())) }
    var armed by remember(cardIds) { mutableStateOf<AdvanceBeat?>(null) }
    var beatToken by remember(cardIds) { mutableIntStateOf(0) }
    val view = LocalView.current
    val screenReaderOn = model.pronouncer.readsScreenAloud

    fun reduce(intent: PairsIntent) {
        val reduction = PairsBoards.reduce(board, intent, model.now())
        board = reduction.board
        for (effect in reduction.effects) when (effect) {
            is PairsEffect.Answer -> model.answerBoard(effect.grades)
            is PairsEffect.Cued -> when (val cue = effect.cue) {
                is Cue.ArmAdvance -> if (!screenReaderOn) { armed = cue.beat; beatToken += 1 }
                Cue.CancelAdvance -> armed = null
                is Cue.Tone -> view.cueTone(cue.kind, model.cues)
                Cue.ReleaseFocus -> {}
            }
        }
    }

    LaunchedEffect(beatToken) {
        val beat = armed ?: return@LaunchedEffect
        delay(beat.delayMs)
        reduce(PairsIntent.Done)
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
    ) {
        PauseLine(model.chrome.sessionPairsCaption)
        Row(horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md)) {
            for (faces in listOf(board.words, board.meanings)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
                    for (face in faces) Face(model, board, face) { reduce(PairsIntent.Tap(face)) }
                }
            }
        }
        // why: no beat runs under TalkBack, so the cleared board waits on this instead.
        if (board.cleared && screenReaderOn) {
            NextButton(model.chrome, model.targetChrome?.commonNext) { reduce(PairsIntent.Done) }
        }
    }
}

@Composable
private fun Face(model: AppModel, board: PairsBoard, face: PairsFace, onClick: () -> Unit) {
    val state = board.state(face)
    AnswerTile(
        look = state.look,
        enabled = state != PairsFaceState.Matched,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = Theme.reserve.tile).semantics {
            selected = state == PairsFaceState.Selected
            tileVerdict(state.look, model.chrome)
        },
    ) {
        Text(
            localizedTarget(face.text, face.lang),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(Theme.spacing.sm),
        )
    }
}
