package net.spross.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import net.spross.app.AppModel
import net.spross.app.SessionCoach
import net.spross.app.SessionUi
import net.spross.app.newTurn
import net.spross.kern.catalog.rulesSection
import net.spross.kern.catalog.rulesSheet
import net.spross.kern.session.CoachLine
import net.spross.kern.session.Coaching

@Composable
fun SessionScreen(model: AppModel) {
    val ui = model.sessionUi ?: return
    BackHandler { model.finishSession() }

    RunFrame(Theme.spacing.lg) {
        if (ui.card == null && ui.board == null) {
            SessionSummary(model, ui)
            return@RunFrame
        }
        RunTopBar(
            model, ui.segments, model::finishSession, ui.remaining,
            closeLabel = model.chrome.commonDone,
            // why: the session reads both prompt and answer aloud, so it owes the
            // learner a way to silence them here.
            showsMuteButton = true,
        )
        val board = ui.board
        if (board != null) PairsBoardScreen(model, board) else TurnCard(model, ui)
    }
}

/**
 * One card, one turn. Every tap and keystroke below becomes a `TurnIntent`, and what
 * comes back is the whole next state plus the only acts this screen takes — kern's
 * `TurnMachine` decides what an answer is worth, this decides what it looks like.
 */
@Composable
private fun TurnCard(model: AppModel, ui: SessionUi) {
    val card = ui.card ?: return
    val hooks = rememberTurnHooks(model)
    // why: keyed on the card AND on how many answers stand behind it — an endless refill
    // can bring the same word back, and a turn carried over would arrive already answered.
    val flow = remember(card.id, ui.segments.size) {
        model.newTurn(ui, onTone = hooks.tone, onReleaseFocus = hooks.releaseFocus)
    } ?: return

    // why: the word in the air belongs to this card alone — leaving it stops it.
    DisposableEffect(flow) { onDispose { model.pronouncer.stop() } }
    // why: keyed on the turn too — a card dealt again straight after itself says both sides afresh.
    key(flow) { QuestionEffects(flow, model) }
    // The rules sheet section the card's plural line opens; null where the learned language's sheet has none.
    val stamp = model.box?.joinStamp
    val rulesAnchor = stamp?.let { model.catalog?.rulesSection(it.target, it.source, flow.question?.closing?.plural) }
    var rulesOpen by remember(flow) { mutableStateOf<String?>(null) }
    // Whether this card carries the round's one rules aside — it keeps it until it leaves.
    var rulesAsideHere by remember(flow) { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
    ) {
        ReportableCard(model, card, flow.answerOut, typed = { flow.answerForReport }) {
            QuestionStage(flow) { question ->
                QuestionCard(
                    question,
                    model.chrome,
                    surface = QuestionSurface.Review,
                    voice = model.cardVoice,
                    openRules = rulesAnchor?.let { anchor -> { rulesOpen = anchor } },
                )
            }
        }
        // Recognition is never typed: a reveal, then an honest self-grade — so no schedule is
        // ever graded against a language it was not learned with (contract §3).
        val coachLine = Coaching.promptLine(
            model.coachActive, ui.role, flow.answerRevealed,
            linksRules = rulesAnchor != null, rulesOwed = model.coachRulesOwed || rulesAsideHere,
        )
        // why: the rules aside shows on one card a round — the first to carry it spends it and keeps it.
        LaunchedEffect(coachLine) {
            if (coachLine == CoachLine.Rules) {
                rulesAsideHere = true
                model.spendRulesAside()
            }
        }
        coachLine?.let { PauseLine(SessionCoach.line(model.chrome, it)) }
        ReviewAnswer(model, ui, flow)
        Spacer(Modifier.height(Theme.spacing.sm))
    }
    val open = rulesOpen
    val sections = stamp?.let { model.catalog?.rulesSheet(it.target, it.source) }
    if (open != null && stamp != null && sections != null) {
        RulesSheet(model.chrome.rulesTitle.format(model.languageName(stamp.target)), sections, open) { rulesOpen = null }
    }
}
