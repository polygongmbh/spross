package net.spross.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import kotlin.random.Random
import net.spross.app.AppModel
import net.spross.app.Chrome
import net.spross.app.SessionCoach
import net.spross.app.SessionUi
import net.spross.app.TurnFlow
import net.spross.app.newTurn
import net.spross.kern.box.PlacementCheckRun
import net.spross.kern.box.PlacementCheckStep
import net.spross.kern.catalog.Catalog
import net.spross.kern.catalog.LanguageChoices
import net.spross.kern.catalog.elidedGenderRulesSection
import net.spross.kern.catalog.rulesSection
import net.spross.kern.catalog.rulesSheet
import net.spross.kern.model.Card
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
    val stamp = model.box?.joinStamp
    SessionTurnBody(
        model = model,
        flow = flow,
        chrome = model.chrome,
        catalog = model.catalog,
        source = stamp?.source,
        target = stamp?.target,
        coached = model.coachActive,
        rulesOwed = model.coachRulesOwed,
        onSpendRulesAside = model::spendRulesAside,
        voice = model.cardVoice,
        nextSubtitle = model.targetChrome?.commonNext,
        voiced = true,
        reportCard = card,
    )
}

/**
 * The placement check on the session's own full-screen frame, progress bar, card, coaching and
 * rules sheet — each word a typed produce turn ([TurnFlow], [SessionTurnBody]) with no retype
 * (`TurnState.retypeAsked`) and no voice, since the language may have no box or voice yet.
 */
@Composable
internal fun PlacementCheckScreen(
    model: AppModel,
    chrome: Chrome,
    catalog: Catalog,
    source: String,
    target: String,
    run: PlacementCheckRun,
    floor: String?,
    coached: Boolean,
    onClose: (PlacementCheckStep) -> Unit,
    onFinished: (PlacementCheckStep) -> Unit,
) {
    val hooks = rememberTurnHooks(model)
    var step by remember(run) { mutableStateOf(run.open(floor, Random.nextLong(), System.currentTimeMillis())) }
    BackHandler { onClose(step) }
    var rulesOwed by remember(run) { mutableStateOf(coached) }
    val turn = remember(step) {
        step.turn?.let { start ->
            lateinit var flow: TurnFlow
            flow = TurnFlow(
                machine = run.machine,
                start = start,
                nowMillis = System::currentTimeMillis,
                onAnswer = { step = run.answered(step, flow.state, flow.input, System.currentTimeMillis()) },
                onTone = hooks.tone,
                onReleaseFocus = hooks.releaseFocus,
                screenReaderOn = { model.pronouncer.readsScreenAloud },
            )
            flow
        }
    }
    LaunchedEffect(step) { if (step.finished) onFinished(step) }
    val nextSubtitle = remember(target, chrome) {
        Chrome.forSource(target).takeIf { LanguageChoices.hasChrome(target) && it != chrome }?.commonNext
    }

    RunFrame(Theme.spacing.lg) {
        RunTopBar(
            model,
            step.outcomes,
            { onClose(step) },
            remaining = step.remainingWords,
            closeLabel = chrome.commonCancel,
            showsMuteButton = false,
        )
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
        ) {
            Text(
                chrome.placementCheckTitle,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                chrome.placementCheckSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        val flow = turn ?: return@RunFrame
        key(flow) { BeatEffect(flow.beatToken, flow.armedBeat, flow::advanceElapsed) }
        SessionTurnBody(
            model = model,
            flow = flow,
            chrome = chrome,
            catalog = catalog,
            source = source,
            target = target,
            coached = coached,
            rulesOwed = rulesOwed,
            onSpendRulesAside = { rulesOwed = false },
            voice = CardVoice.Silent,
            nextSubtitle = nextSubtitle,
            voiced = false,
        )
    }
}

/**
 * The shared turn column for both a review round ([TurnCard]) and the placement check
 * ([PlacementCheckScreen]): the session's card, its coaching line, its answer controls,
 * and the rules sheet its plural opens.
 */
@Composable
internal fun SessionTurnBody(
    model: AppModel,
    flow: TurnFlow,
    chrome: Chrome,
    catalog: Catalog?,
    source: String?,
    target: String?,
    coached: Boolean,
    rulesOwed: Boolean,
    onSpendRulesAside: () -> Unit,
    voice: CardVoice,
    nextSubtitle: String?,
    voiced: Boolean,
    reportCard: Card? = null,
    footer: @Composable ColumnScope.() -> Unit = {},
) {
    // The rules sheet section the card's plural line opens; null where the learned language's sheet has none.
    val rulesAnchor = if (target != null && source != null) {
        flow.question.closing.let { catalog?.rulesSection(target, source, it.plural, it.nounClass) }
    } else {
        null
    }
    val genderRulesAnchor = if (target != null && source != null &&
        (flow.question.prompt.elidedGender != null || flow.question.answer.elidedGender != null)
    ) {
        catalog?.elidedGenderRulesSection(target, source)
    } else {
        null
    }
    var rulesOpen by remember(flow) { mutableStateOf<String?>(null) }
    // Whether this card carries the round's one rules aside — it keeps it until it leaves.
    var rulesAsideHere by remember(flow) { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().verticalScrollBleeding(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
    ) {
        val stage: @Composable () -> Unit = {
            QuestionStage(flow) { question ->
                QuestionCard(
                    question,
                    chrome,
                    surface = QuestionSurface.Review,
                    voice = voice,
                    openRules = rulesAnchor?.let { anchor -> { rulesOpen = anchor } },
                    openGenderRules = genderRulesAnchor?.let { anchor -> { rulesOpen = anchor } },
                )
            }
        }
        if (reportCard != null) {
            ReportableCard(model, reportCard, flow.answerOut, typed = { flow.answerForReport }, content = stage)
        } else {
            stage()
        }
        // Recognition is never typed: a reveal, then an honest self-grade — so no schedule is
        // ever graded against a language it was not learned with (contract §3).
        val coachLine = Coaching.promptLine(
            coached, flow.state.role, flow.answerRevealed,
            linksRules = rulesAnchor != null || genderRulesAnchor != null,
            rulesOwed = rulesOwed || rulesAsideHere,
        )
        // why: the rules aside shows on one card a round — the first to carry it spends it and keeps it.
        LaunchedEffect(coachLine) {
            if (coachLine == CoachLine.Rules) {
                rulesAsideHere = true
                onSpendRulesAside()
            }
        }
        coachLine?.let { PauseLine(SessionCoach.line(chrome, it)) }
        ReviewAnswer(
            model = model,
            flow = flow,
            chrome = chrome,
            nextSubtitle = nextSubtitle,
            coached = coached,
            voiced = voiced,
        )
        footer()
        Spacer(Modifier.height(Theme.spacing.sm))
    }
    val open = rulesOpen
    val sections = if (target != null && source != null) catalog?.rulesSheet(target, source) else null
    if (open != null && target != null && sections != null) {
        val targetName = LanguageChoices.name(target, catalog?.languages?.get(target))
        RulesSheet(chrome.rulesTitle.format(targetName), chrome, sections, open) { rulesOpen = null }
    }
}
