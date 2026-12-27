package net.spross.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import net.spross.app.AppModel
import net.spross.app.Chrome
import net.spross.app.SessionCoach
import net.spross.app.TurnFlow
import net.spross.app.isSounding
import net.spross.app.pronounceAction
import net.spross.kern.catalog.LanguageChoices
import net.spross.kern.session.Coaching

/**
 * What stands under the review card: kern's `TurnState.controls` on the shared [AnswerArea].
 *
 * Every keystroke and button here is a `TurnIntent` — what each one is worth, which beat it
 * earns and what a miss opens are `TurnMachine`'s. The answer field and the write-out keep
 * their own text; only one is ever mounted.
 * A surface that asks outside a round — the placement check — passes its own [chrome] and [nextSubtitle],
 * no coaching, and no [voiced] correction, since its language may have no box or voice yet.
 */
@Composable
fun ReviewAnswer(
    model: AppModel,
    flow: TurnFlow,
    chrome: Chrome = model.chrome,
    nextSubtitle: String? = model.targetChrome?.commonNext,
    coached: Boolean = model.coachActive,
    voiced: Boolean = true,
) {
    val writing = flow.copyStep != null
    // kern's answer side, read rather than re-derived from the role.
    val answerIsMeaning = !flow.state.answersInTarget
    val spoken = voiced && !answerIsMeaning
    // why: the recall pause running out shows the options and starts kern's clock.
    LaunchedEffect(flow, flow.state.optionsHeld) {
        if (!flow.state.optionsHeld) return@LaunchedEffect
        delay(flow.recallPauseMs)
        flow.showOptions()
    }
    AnswerArea(
        flow = flow,
        chrome = chrome,
        // A turn that owes the MEANING names the source language in its field —
        // kern's `answerLang`; the write-out only ever copies the target.
        placeholder = if (writing) {
            LanguageChoices.writeOutPlaceholder(model.catalog, flow.state.card.target.lang)
        } else {
            model.answerPlaceholder(flow.state.answerLang)
        },
        // why: no speaker where the answer is the meaning — the correction is then a
        // SOURCE word, and the target voice would say a German word in Swahili.
        correctionVoice = CorrectionVoice(
            pronounce = { if (spoken) model.pronounceAction(it) else null },
            isPlaying = { spoken && model.isSounding(it) },
        ),
        nextSubtitle = nextSubtitle,
        caption = Coaching.controlsLine(coached, writing)?.let { SessionCoach.line(chrome, it) },
        languageHint = LanguageChoices.languageReminder(model.catalog, flow.state.card.target.lang),
    ) { options, answer ->
        ChoiceGrid(
            options = options,
            answer = answer,
            chosen = flow.state.tilesChosen,
            pace = flow.state.pace?.mark,
            optionStyle = MaterialTheme.typography.titleMedium,
            chrome = chrome,
            held = flow.state.optionsHeld,
            onShowOptions = flow::showOptions,
            onPick = flow::choose,
        )
    }
}
