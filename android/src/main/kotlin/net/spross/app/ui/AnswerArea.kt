package net.spross.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import net.spross.app.AppModel
import net.spross.app.Chrome
import net.spross.kern.catalog.LanguageChoices
import net.spross.kern.design.Palette
import net.spross.kern.session.AlmostReason
import net.spross.kern.session.AnswerControls
import net.spross.kern.session.AnswerControls.Confirm
import net.spross.kern.session.AnswerControls.GiveUp
import net.spross.kern.session.AnswerControls.Primary
import net.spross.kern.session.AnswerControls.Slot
import net.spross.kern.session.AnswerNormalizer
import net.spross.kern.session.FieldVerdict
import net.spross.kern.session.TurnFeedback

/**
 * What stands under a question card, review and drill alike: kern's [AnswerControls] drawn.
 * Which controls stand is kern's call; this only draws them and hands each tap to [actions].
 * The field, the correction box and every button are drawn here once;
 * the one input a surface brings of its own — the tiles — plugs in as [tiles].
 * An arrangement's bank is the card itself, so its slot draws nothing here
 * (iOS `AnswerArea`).
 */
@Composable
fun AnswerArea(
    controls: AnswerControls,
    /** The learner's text in the field the slot asks for; the caller keeps one per field. */
    text: String,
    chrome: Chrome,
    actions: AnswerActions,
    /** What the field asks for, named in the language it is owed in. */
    placeholder: String = "",
    /** Who holds the focus; null lets the field claim the keyboard as it mounts ([AnswerField]). */
    focus: FocusRequester? = null,
    /** The armed beat became a tap ([net.spross.app.DrillRun.awaitsConfirm]). */
    awaitsConfirm: Boolean = false,
    /** The correction box's speaker; null where the surface has nothing to say it with. */
    correctionVoice: CorrectionVoice? = null,
    /** The line under the slot: the coaching under the write-out. */
    caption: String? = null,
    /** The line under a retype standing in the wrong language, naming the one owed; null where none is retyped. */
    languageHint: String? = null,
    /** The Next button's line in the language being learned ([targetChrome]); null drops it. */
    nextSubtitle: String? = null,
    /** The mark a right typed answer wears for its pace; null where the answer is not timed. */
    pace: String? = null,
    tiles: @Composable (options: List<String>, answer: String) -> Unit = { _, _ -> },
) {
    Column(
        modifier = Modifier.swallowStaleEnter(controls),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
    ) {
        when (val slot = controls.slot) {
            // why: a locked, empty field is not an input — it has nothing of the learner's to
            // show and cannot be typed into, so its placeholder would be an invitation it cannot honor.
            is Slot.Typed -> if (slot.editable || !AnswerNormalizer.isBlankAnswer(text)) {
                key(Slot.Typed::class) {
                    Field(controls, text, chrome, actions, placeholder, focus, numberPad = slot.numberPad, locked = !slot.editable, pace = pace)
                }
                if (controls.wrongLanguage) languageHint?.let { WrongLanguageHint(it) }
            }
            is Slot.WriteOut -> {
                key(Slot.WriteOut::class) {
                    Field(controls, text, chrome, actions, placeholder, focus, numberPad = false, locked = false)
                }
                caption?.let { PauseLine(it) }
                if (controls.wrongLanguage) {
                    languageHint?.let { WrongLanguageHint(it) }
                } else if (slot.missed) {
                    // why: the answer is already on the card, so this points back to it.
                    FieldHint(chrome.sessionCopyMismatch)
                }
            }
            is Slot.Choices -> tiles(slot.options, slot.answer)
            Slot.Arrangement, null -> {}
        }
        if (controls.slot is Slot.Typed || controls.slot is Slot.WriteOut) {
            (controls.fieldFeedback as? TurnFeedback.Almost)?.let { almost ->
                AlmostCorrection(
                    almostCaption(almost.reason, chrome),
                    almost.shownForm,
                    chrome,
                    correctionVoice?.pronounce?.invoke(almost.correctForm),
                    ink = FieldVerdict.of(almost).ink.tint(),
                    playing = correctionVoice?.isPlaying?.invoke(almost.correctForm) == true,
                )
            }
        }
        Buttons(controls, text, chrome, actions, awaitsConfirm, nextSubtitle)
    }
}

/** Names the language owed, strong enough to catch an eye that is on the keyboard. */
@Composable
private fun WrongLanguageHint(text: String) {
    FieldHint(text, MaterialTheme.typography.titleMedium, MaterialTheme.colorScheme.onSurface)
}

/** A line under the field about what stands in it, said by TalkBack as it appears. */
@Composable
private fun FieldHint(
    text: String,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Text(
        text,
        style = style,
        color = color,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/**
 * A hardware Enter acts once: the field submits on its key down,
 * and a key up that lands after the controls changed is dropped
 * rather than pressing the button that replaced the field, which skipped the verdict.
 */
@Composable
private fun Modifier.swallowStaleEnter(controls: AnswerControls): Modifier {
    val current by rememberUpdatedState(controls)
    val downOn = remember { arrayOfNulls<AnswerControls>(1) }
    return onPreviewKeyEvent { event ->
        if (event.key != Key.Enter && event.key != Key.NumPadEnter) return@onPreviewKeyEvent false
        when (event.type) {
            KeyEventType.KeyDown -> {
                downOn[0] = current
                false
            }
            KeyEventType.KeyUp -> (downOn[0] != null && downOn[0] != current).also { downOn[0] = null }
            else -> false
        }
    }
}

/** The field, every keystroke handed to kern: writing the answer out IS the answer. */
@Composable
private fun Field(
    controls: AnswerControls,
    text: String,
    chrome: Chrome,
    actions: AnswerActions,
    placeholder: String,
    focus: FocusRequester?,
    numberPad: Boolean,
    locked: Boolean,
    pace: String? = null,
) {
    AnswerField(
        value = text,
        onValueChange = actions.type,
        placeholder = placeholder,
        feedback = controls.fieldFeedback,
        motion = controls.fieldMotion,
        chrome = chrome,
        onDone = actions.submit,
        focus = focus,
        numberPad = numberPad,
        locked = locked,
        pace = pace,
    )
}

@Composable
private fun Buttons(
    controls: AnswerControls,
    text: String,
    chrome: Chrome,
    actions: AnswerActions,
    awaitsConfirm: Boolean,
    nextSubtitle: String?,
) {
    controls.primary?.let { primary ->
        PrimaryAction(primary, text, chrome, if (primary == Primary.Reveal) actions.reveal else actions.submit)
        // why: this card's whole content is a sound, and a learner who cannot listen to it
        // would otherwise answer blind — under the primary action, the way out and not through.
        if (controls.cantListen) {
            TextButton(onClick = actions.cantListen, modifier = Modifier.fillMaxWidth()) {
                Text(chrome.sessionHearCantListen, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    // A verdict that holds stands until tapped; one kern arms a beat for needs the tap only
    // where no timer runs — under a screen reader.
    val showsConfirm = controls.confirm == Confirm.Always ||
        (controls.confirm == Confirm.WhenNoBeat && awaitsConfirm)
    if (showsConfirm || controls.stop) {
        Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
            if (showsConfirm) NextButton(chrome, nextSubtitle, actions.confirm)
            if (controls.stop) DrillStopOffer(chrome, actions.stop)
        }
    }
    when (controls.giveUp) {
        GiveUp.Next -> NextButton(chrome, nextSubtitle, actions.giveUp)
        // why: always reachable — a step that cannot be left is a trap.
        GiveUp.Skip -> TextButton(
            onClick = actions.giveUp,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Text(chrome.sessionSkip, style = MaterialTheme.typography.bodyMedium)
        }
        null -> {}
    }
}

/**
 * ONE primary action, and kern decides which: a blank submit reveals ("I don't know", or skips in a race),
 * a typed one checks (`AnswerNormalizer.isBlankAnswer`). Only a typed check spans the full width;
 * "I don't know" stays centered and compact so a thumb near the screen edge does not hit it accidentally.
 */
@Composable
private fun PrimaryAction(primary: Primary, text: String, chrome: Chrome, onClick: () -> Unit) {
    val submitting = primary != Primary.Reveal && !AnswerNormalizer.isBlankAnswer(text)
    val label = when {
        primary == Primary.Reveal -> chrome.commonReveal
        submitting -> chrome.commonCheck
        primary == Primary.SubmitOrSkip -> chrome.sessionSkip
        else -> chrome.commonReveal
    }
    if (submitting) {
        Button(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = MaterialTheme.shapes.small,
        ) { Text(label) }
    } else {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            OutlinedButton(
                onClick = onClick,
                modifier = Modifier.heightIn(min = 48.dp),
                shape = MaterialTheme.shapes.small,
            ) { Text(label) }
        }
    }
}

/**
 * The button that books what the verdict already said, or goes on past a miss — its word
 * over the same word in the language being learned, for the immersion (iOS `ActionLabel`).
 */
@Composable
internal fun NextButton(chrome: Chrome, subtitle: String?, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        shape = MaterialTheme.shapes.small,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(chrome.commonNext)
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.labelSmall, modifier = Modifier.alpha(Palette.SUBTITLE.toFloat()))
            }
        }
    }
}

/**
 * The chrome of the language being learned, for an action's subtitle; null where that
 * language has none of its own (kern's `LanguageChoices.hasChrome`, no fallback) or the
 * screen already reads in it.
 */
val AppModel.targetChrome: Chrome?
    get() = profile.target
        ?.takeIf(LanguageChoices::hasChrome)
        ?.let(Chrome::forSource)
        ?.takeIf { it != chrome }

/** Which of the ambers a hold was, in the learner's own words. */
fun almostCaption(reason: AlmostReason, chrome: Chrome): String = when (reason) {
    AlmostReason.Typo -> chrome.sessionAlmostTypo
    AlmostReason.Family -> chrome.sessionAlmostFamily
}

/**
 * Where each control the answer area draws hands its tap. A surface fills in the ones its
 * controls can show; the rest stay inert.
 */
class AnswerActions(
    /** The Submit primary and Enter in the field. */
    val submit: () -> Unit = {},
    /** A keystroke, with the field's text after it. */
    val type: (String) -> Unit = {},
    val reveal: () -> Unit = {},
    val confirm: () -> Unit = {},
    val giveUp: () -> Unit = {},
    val stop: () -> Unit = {},
    val cantListen: () -> Unit = {},
)

/**
 * How the correction box says the form it carries: null from [pronounce] drops the speaker,
 * and [isPlaying] pulses it while that form is sounding.
 */
class CorrectionVoice(
    val pronounce: (String) -> (() -> Unit)?,
    val isPlaying: (String) -> Boolean = { false },
)
