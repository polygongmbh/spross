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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.TextAutoSize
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
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import net.spross.app.AppModel
import net.spross.app.Chrome
import net.spross.app.PlacementPick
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
private fun gridColumns(): Int {
    val scale = LocalDensity.current.fontScale
    return when {
        scale >= 1.6f -> 1
        scale >= 1.2f -> 2
        else -> GRID_COLUMNS
    }
}

/**
 * First launch, in three pages: the name and pair, how much of the learning language the
 * learner already knows, then the areas to start with ([OnboardingPage]), the level's check
 * full-screen between them ([PlacementCommit]). Only the end of the flow commits, so the box is joined once.
 *
 * Chrome speaks the language being picked: the device language greets first
 * (it seeds the source pick), and every later tap re-renders in that pick —
 * English for a source we have no chrome for yet.
 * Coverage-driven: sources are languages with at least one learnable target, and neither
 * side hides the other's pick — choosing it swaps the two selections ([LanguageChoices]).
 *
 * It is reached on a device with no profile yet. A learner who wants ANOTHER pair changes it in the
 * box's own settings, where the pickers stand beside everything else the box is configured
 * by, and takes none of these pages.
 *
 * One side stands open as compact tiles rather than hiding the other's list: name and both
 * questions fit the first page without scrolling at default text size, and a pick is answered
 * on the side it was made and kept in view on the other ([ChoiceTile]).
 */
@Composable
fun OnboardingScreen(model: AppModel) {
    val catalog = model.catalog ?: return
    val initialSource = model.defaultSource(catalog)
    var page by rememberSaveable { mutableStateOf(OnboardingPage.Languages) }
    var source by rememberSaveable { mutableStateOf(initialSource) }
    var target by rememberSaveable {
        mutableStateOf(catalog.availableTargets(initialSource).firstOrNull()?.code)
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
    // The line the check ended on, over the areas.
    var areasResult by rememberSaveable { mutableStateOf<String?>(null) }
    val choices = remember(catalog, source, target) {
        LanguageChoices.targetChoices(catalog, LanguageChoices.Selection(source, target))
    }

    fun apply(sel: LanguageChoices.Selection) {
        if (sel.source != source || sel.target != target) draft.forgetPair()
        source = sel.source
        target = sel.target
    }

    fun start(learning: String, pick: PlacementPick) {
        // why: the join activates the profile and opens the first round when no
        // assessment ran — the spinner stands in until that screen arrives.
        starting = true
        // A blank field is no name at all, which is what it looked like.
        model.renameLearner(name)
        model.completeOnboarding(source, learning, thenPractice = true, placement = pick)
    }

    val label: (String) -> String = { LanguageChoices.tileLabel(it, catalog.languages[it]) }
    val subtitle: (String) -> String? = { LanguageChoices.tileSubtitle(catalog, it, LanguageChoices.chromeLanguage(source)) }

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
                OnboardingHero(current.emoji, chrome.onboardingWelcome) {
                    OnboardingImport(model, chrome, source)
                }

                NameSection(chrome, name) { name = it }

                PickerSection(
                    heading = chrome.onboardingKnownQuestion,
                    options = catalog.coveredSources(),
                    selected = source,
                    label = label,
                    subtitle = subtitle,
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
                    subtitle = subtitle,
                ) { code ->
                    val picked = LanguageChoices.Selection(source, target)
                    apply(LanguageChoices.pickTarget(picked, code))
                }

                OnboardingPrimary(chrome.commonNext, enabled = target != null) {
                    if (target != null) current.next?.let { page = it }
                }
            }

            OnboardingPage.Level -> OnboardingStoryPage {
                val learning = target
                val languageName = learning?.let { LanguageChoices.name(it, catalog.languages[it]) }.orEmpty()
                OnboardingHero(current.emoji, chrome.onboardingLevelQuestion.format(languageName))

                PlacementLevelPicker(chrome, placement, draft)

                val leadsOn = placement?.ladder?.let(draft::leadsOn) != false
                OnboardingPrimary(
                    label = if (leadsOn) chrome.commonNext else chrome.onboardingStart,
                    enabled = learning != null && placement != null,
                    busy = starting,
                ) {
                    if (learning != null && placement != null) checking = true
                }
                if (checking && placement != null && learning != null) {
                    PlacementCommit(
                        model = model,
                        chrome = chrome,
                        catalog = catalog,
                        source = source,
                        target = learning,
                        placement = placement,
                        draft = draft,
                        coached = true,
                        onAreas = {
                            checking = false
                            areasResult = it
                            current.next?.let { next -> page = next }
                        },
                        onDone = { pick ->
                            checking = false
                            start(learning, pick)
                        },
                        onCancel = { checking = false },
                    )
                }
            }

            OnboardingPage.Areas -> OnboardingStoryPage {
                OnboardingHero(current.emoji, chrome.placementShelfPick)
                val learning = target
                if (placement != null && learning != null) {
                    PlacementAreasStep(chrome, catalog, source, placement, draft, null, areasResult)
                }
                OnboardingPrimary(
                    label = chrome.onboardingStart,
                    enabled = learning != null && placement != null,
                    busy = starting,
                ) {
                    if (learning != null && placement != null) start(learning, draft.pick(placement.ladder))
                }
            }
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
    subtitle: (String) -> String?,
    onPick: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
        Text(heading, style = MaterialTheme.typography.titleSmall)
        val columns = gridColumns()
        Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
            options.chunked(columns).forEach { row ->
                // why: where a large font pushes a second line past the tap floor, the whole row grows with it,
                // a tile whose name needs no second line included.
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
                ) {
                    row.forEach { code ->
                        ChoiceTile(
                            text = label(code),
                            picked = selected == code,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            subtitle = subtitle(code),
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
 * One tile of a single choice — a language's flag and own name — the picked one tinted and edged
 * in the accent. The tint and the edge ARE the choice — no second control stands beside it.
 * A [subtitle] sits under the text, smaller and secondary, within the tile's tap floor at the default font size.
 */
@Composable
internal fun ChoiceTile(
    text: String,
    picked: Boolean,
    modifier: Modifier,
    subtitle: String? = null,
    onClick: () -> Unit,
) {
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
            .padding(horizontal = Theme.spacing.sm, vertical = Theme.spacing.xs),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                autoSize = shrinkToFit(MaterialTheme.typography.labelLarge.fontSize),
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            subtitle?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    autoSize = shrinkToFit(MaterialTheme.typography.labelSmall.fontSize),
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** A tile's line shrinks to 60% before it ends in "…", as iOS's minimumScaleFactor(0.6) does: "🇺🇦 Українська" on a 360 dp phone. */
private fun shrinkToFit(size: TextUnit): TextAutoSize = TextAutoSize.StepBased(minFontSize = size * 0.6f, maxFontSize = size)
