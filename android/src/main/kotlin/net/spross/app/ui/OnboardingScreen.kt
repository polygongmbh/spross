package net.spross.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import net.spross.app.AppModel
import net.spross.app.Chrome
import net.spross.app.defaultSource
import net.spross.app.suggestedLearnerName
import net.spross.kern.catalog.LanguageChoices
import net.spross.kern.catalog.Onboarding
import net.spross.kern.catalog.OnboardingPage

/** How many language tiles stand in a row: three names this long fit a phone's width. */
private const val GRID_COLUMNS = 3

/**
 * The columns a text scale leaves room for: a tile has to hold the same name at every
 * setting, so a large reader gets two columns and the largest one column rather than an ellipsis.
 */
@Composable
internal fun gridColumns(): Int {
    val scale = LocalDensity.current.fontScale
    return when {
        scale >= 1.6f -> 1
        scale >= 1.2f -> 2
        else -> GRID_COLUMNS
    }
}

/**
 * First launch, in two pages: the pair, then where things are, how a round is answered
 * and that the difficulty follows the learner ([TourPage]).
 * Only the last one commits — the pair merely turns the page —
 * so the box is joined once, behind something worth reading.
 *
 * Chrome speaks the language being picked: the device language greets first
 * (it seeds the source pick), and every later tap re-renders in that pick —
 * English for a source we have no chrome for yet.
 * Coverage-driven: sources are languages with at least one learnable target, and neither
 * side hides the other's pick — choosing it swaps the two selections ([LanguageChoices]).
 *
 * It is reached on a device with no profile yet, or through the box settings' own
 * "restart tutorial" row ([net.spross.app.AppModel.restartOnboarding]) — that one opens
 * past the pair, which is already made. A learner who wants ANOTHER pair changes it in the
 * box's own settings, where the pickers stand beside everything else the box is configured
 * by, and takes none of these pages.
 *
 * One side stands open as compact tiles rather than hiding the other's list: both
 * questions fit the page at once, and a pick is answered on the side it was made and
 * kept in view on the other ([ChoiceTile]).
 */
@Composable
fun OnboardingScreen(model: AppModel) {
    val catalog = model.catalog ?: return
    // A standing join means this is a RESTART (`AppModel.restartOnboarding`), so the pair
    // is the one in force and the page that asks for it has nothing left to ask.
    val joined = model.box?.joinStamp
    val initialSource = joined?.source ?: model.defaultSource(catalog)
    var page by rememberSaveable { mutableStateOf(Onboarding.openingPage(restart = joined != null)) }
    var source by rememberSaveable { mutableStateOf(initialSource) }
    var target by rememberSaveable {
        mutableStateOf(joined?.target ?: catalog.availableTargets(initialSource).firstOrNull()?.code)
    }
    // The name already saved, else the device's own guess where it is named after somebody
    // ([DeviceName]) — offered filled in, and worth nothing until the last page commits it.
    var name by rememberSaveable {
        mutableStateOf(model.learnerName ?: model.suggestedLearnerName().orEmpty())
    }
    // Plain remember: a restored `true` would outlive the model's coroutine and leave a
    // spinner nothing ever resolves. Rotation keeps the activity (`configChanges`), so
    // the only way back here is process death, where the join is gone anyway.
    var starting by remember { mutableStateOf(false) }
    val chrome = remember(source) { Chrome.forSource(source) }
    val placement = rememberPlacementCards(catalog, source, target) {
        target?.let { catalog.join(source, it) }.orEmpty()
    }
    val draft = rememberSaveable(saver = PlacementDraft.saver) { PlacementDraft.fresh() }
    var checking by rememberSaveable { mutableStateOf(false) }
    val choices = remember(catalog, source, target) {
        LanguageChoices.targetChoices(catalog, LanguageChoices.Selection(source, target))
    }

    fun apply(sel: LanguageChoices.Selection) {
        if (sel.source != source || sel.target != target) draft.forgetPair()
        source = sel.source
        target = sel.target
    }

    val label: (String) -> String = { LanguageChoices.tileLabel(it, catalog.languages[it]) }

    // why: without a handler, back on the reading page finishes the activity and throws the
    // language pick away. Page one keeps the default — leaving a first-run screen with no
    // profile is what back means there.
    BackHandler(enabled = page != OnboardingPage.Languages) {
        page.back?.let { page = it }
    }

    AnimatedContent(
        targetState = page,
        // why: `using null` drops the default size transform — the two pages differ in
        // height, and animating the container drags the button up the screen mid-fade.
        transitionSpec = {
            fadeIn(tween(Onboarding.PAGE_FADE_MS)) togetherWith fadeOut(tween(Onboarding.PAGE_FADE_MS)) using null
        },
        label = "onboarding",
    ) { current ->
        when (current) {
            OnboardingPage.Languages -> OnboardingStoryPage {
                // why: a first run only — a restart already has a box the file would replace.
                OnboardingHero(current.emoji, chrome.onboardingWelcome) {
                    if (joined == null) OnboardingImport(model, chrome, source)
                }

                PickerSection(
                    heading = chrome.onboardingKnownQuestion,
                    options = catalog.coveredSources(),
                    selected = source,
                    label = label,
                ) { code ->
                    apply(
                        LanguageChoices.pickSource(
                            catalog,
                            LanguageChoices.Selection(source, target),
                            code,
                        ),
                    )
                }

                PickerSection(
                    heading = chrome.onboardingLearningQuestion,
                    options = choices,
                    selected = target,
                    label = label,
                ) { code ->
                    val picked = LanguageChoices.Selection(source, target)
                    apply(LanguageChoices.pickTarget(picked, code))
                }

                target?.let {
                    PlacementQuestion(
                        chrome = chrome,
                        heading = chrome.onboardingLevelQuestion.format(LanguageChoices.nameInSentence(catalog, source, it)),
                        catalog = catalog,
                        source = source,
                        target = it,
                        placement = placement,
                        draft = draft,
                    )
                }

                NameSection(chrome, name) { name = it }

                // why: the level is the baseline; Next runs the check that refines it before the page turns.
                OnboardingPrimary(chrome.commonNext, enabled = target != null) {
                    val ladder = placement?.ladder
                    when {
                        target == null -> Unit
                        ladder != null && draft.checkFloor(ladder) != null -> checking = true
                        else -> current.next?.let { page = it }
                    }
                }
                val learning = target
                if (checking && placement != null && learning != null) {
                    PlacementCheckSheet(
                        chrome = chrome,
                        catalog = catalog,
                        source = source,
                        target = learning,
                        placement = placement,
                        floor = draft.checkFloor(placement.ladder),
                        onSkip = {
                            checking = false
                            current.next?.let { page = it }
                        },
                        onDone = {
                            draft.checked(it, placement.ladder)
                            checking = false
                            current.next?.let { page = it }
                        },
                        onDismiss = { checking = false },
                    )
                }
            }

            OnboardingPage.Tour -> TourPage(
                chrome = chrome,
                emoji = current.emoji,
                busy = starting,
                onStart = {
                    // why: the join activates the profile and raises the first round, both
                    // off this screen — the spinner stands in until that screen arrives.
                    target?.let {
                        starting = true
                        // A blank field is no name at all, which is what it looked like.
                        model.renameLearner(name)
                        // A restart opened past the question, onto a box a placement leaves untouched.
                        val pick = placement?.takeIf { joined == null }?.let { cards -> draft.pick(cards.ladder) }
                        model.completeOnboarding(source, it, thenPractice = true, placement = pick)
                    }
                },
            )
        }
    }
}

/**
 * The one question the first page does not need answered: what to call the learner.
 *
 * It gates nothing — the way on is the pair alone. The greeting has a
 * wording for a learner it cannot name, so an empty field costs nothing at all.
 */
@Composable
private fun NameSection(chrome: Chrome, name: String, onName: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
        Text(chrome.onboardingNameQuestion, style = MaterialTheme.typography.titleSmall)
        LearnerNameField(chrome, name, onName)
    }
}

/**
 * One side of the pair: its question, and its languages as compact tiles.
 *
 * Both sides stand open, so a tap is answered where the learner made it and
 * the other side keeps its pick in view ([ChoiceTile]).
 */
@Composable
private fun PickerSection(
    heading: String,
    options: List<String>,
    selected: String?,
    label: (String) -> String,
    onPick: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
        Text(heading, style = MaterialTheme.typography.titleSmall)
        val columns = gridColumns()
        Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
            options.chunked(columns).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
                ) {
                    row.forEach { code ->
                        ChoiceTile(
                            text = label(code),
                            picked = selected == code,
                            modifier = Modifier.weight(1f),
                        ) { onPick(code) }
                    }
                    // why: a short last row keeps the other rows' column width instead of stretching.
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/**
 * One tile of a single choice — a language's flag and own name, or a level — the picked one tinted and edged
 * in the accent. The tint and the edge ARE the choice — no second control stands beside it.
 */
@Composable
internal fun ChoiceTile(text: String, picked: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val palette = Theme.colors
    Box(
        modifier = modifier
            .sizeIn(minHeight = 48.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(if (picked) palette.surfaceTint else palette.surface)
            .border(
                width = if (picked) 2.dp else 1.dp,
                color = if (picked) palette.accent else palette.separator,
                shape = MaterialTheme.shapes.medium,
            )
            .selectable(selected = picked, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = Theme.spacing.sm),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}
