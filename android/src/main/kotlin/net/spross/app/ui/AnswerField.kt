package net.spross.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import net.spross.app.Chrome
import net.spross.app.audio.Pronouncer
import net.spross.kern.design.VerdictMotion
import net.spross.kern.session.FieldVerdict
import net.spross.kern.session.TurnFeedback

/**
 * The one field every asking surface types into — the review loop's and all four drills'.
 *
 * The verdict tint, the checkmark and the state a screen reader hears are the whole of what
 * it renders, and they are the same wherever the answer is written ([FieldVerdict]).
 *
 * Open after grading unless [locked]: a review miss keeps typing, because the retype IS the
 * answer; a drill's miss locks it on what was written, since nothing there is retyped
 * (kern's `AnswerControls.Slot.Typed.editable`).
 */
@Composable
fun AnswerField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    feedback: TurnFeedback,
    /** How the field moves (kern's `AnswerControls.fieldMotion`). */
    motion: VerdictMotion,
    chrome: Chrome,
    onDone: () -> Unit,
    /**
     * Who holds the focus. The review loop leaves this null and the field claims the
     * keyboard as it MOUNTS, which is what makes the write-out step usable the moment
     * "Unbekannt" opens it. A drill hands its own requester instead: the letter run gives
     * the focus to the replay button under a screen reader, and every run gives the keyboard
     * back on an amber hold and wants it again with the next question ([QuestionFocus]).
     */
    focus: FocusRequester? = null,
    /** A task that owes digits the number pad can type — the keyboard is the one thing this decides. */
    numberPad: Boolean = false,
    /** Keeps what was written and takes no more. */
    locked: Boolean = false,
    /** The mark a right answer wears for its pace (kern `AnswerPace.pace`), null where the answer is not timed. */
    pace: String? = null,
) {
    val verdict = FieldVerdict.of(feedback)
    // why: an open field keeps Material's own focused and resting outline.
    val tint: Color? = if (verdict == FieldVerdict.Open) null else verdict.ink.tint()
    val owned = remember { FocusRequester() }
    val requester = focus ?: owned
    LaunchedEffect(Unit) { if (focus == null) requester.claimWhenPlaced() }
    // why: held as a TextFieldValue so a lock can drop the keyboard's composing region —
    // the String overload keeps it, and the locked word stood underlined as if still typed.
    var field by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    val synced = if (field.text == value) field else TextFieldValue(value, TextRange(value.length))
    OutlinedTextField(
        value = if (locked) synced.copy(composition = null) else synced,
        onValueChange = {
            // why: the answer is one line — a hardware Enter in the wrapping field submits
            // rather than breaking the line.
            val line = it.text.filter { c -> c != '\n' && c != '\r' }
            field = if (line == it.text) it else TextFieldValue(line, TextRange(line.length))
            if (line != value) onValueChange(line)
            if (line != it.text) onDone()
        },
        readOnly = locked,
        modifier = Modifier
            .fillMaxWidth()
            .verdictMotion(motion)
            .focusRequester(requester)
            .focusProperties { canFocus = !locked }
            .semantics {
                when (feedback) {
                    TurnFeedback.Correct -> stateDescription = chrome.a11yVerdictCorrect
                    // why: the amber edge is the whole of what tells a near miss from a
                    // clean answer, and a color says nothing to TalkBack (WCAG 1.4.1).
                    is TurnFeedback.Almost -> stateDescription = chrome.a11yVerdictAlmost
                    // why: a reveal leaves the field its amber edge and nothing else — the
                    // one state that has to SAY it was never answered.
                    TurnFeedback.Revealed -> stateDescription = chrome.a11yVerdictNotAnswered
                    else -> {}
                }
            },
        placeholder = { Text(placeholder, Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
        textStyle = LocalTextStyle.current.copy(textAlign = TextAlign.Center),
        // why: mirrors the mark so the answer stays centered under the card when a verdict lands.
        leadingIcon = if (verdict.check) {
            {
                Box(Modifier.size(24.dp).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
                    pace?.let { Text(it, style = MaterialTheme.typography.labelMedium) }
                }
            }
        } else {
            null
        },
        trailingIcon = if (verdict.check) {
            { Icon(SprossIcons.Check, contentDescription = null, tint = verdict.ink.tint()) }
        } else {
            null
        },
        colors = if (tint == null) {
            OutlinedTextFieldDefaults.colors()
        } else {
            OutlinedTextFieldDefaults.colors(focusedBorderColor = tint, unfocusedBorderColor = tint)
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = if (numberPad) KeyboardType.Number else KeyboardType.Text,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        // why: a long answer wraps instead of scrolling out of sight, so the learner still
        // sees all they typed once the field locks on it.
        singleLine = false,
        maxLines = 4,
    )
}

/**
 * Who holds the keyboard as a question arrives, on every run that asks one.
 *
 * The field takes it back with every question — an amber hold gives it up so the button it
 * waits for is not covered, and the next prompt is typed into rather than tapped. Both
 * targets are the CALLER's to name, because what deserves the focus is what this question
 * is asked with: [field] is null where the question is tapped or heard rather than written,
 * and [screenReader] is what TalkBack is handed instead — the letter drill's replay button,
 * since its whole question is the sound; null everywhere else, which leaves the focus where
 * the screen reader already put it rather than dragging it off the card.
 */
@Composable
fun QuestionFocus(
    question: Any?,
    pronouncer: Pronouncer,
    field: FocusRequester?,
    screenReader: FocusRequester? = null,
) {
    LaunchedEffect(question) {
        val target = if (pronouncer.readsScreenAloud) screenReader else field
        target?.claimWhenPlaced()
    }
}

/**
 * why: a requester answers only once its node has been placed; one frame is what that
 * takes, and a request fired inside the same composition lands on nothing.
 */
suspend fun FocusRequester.claimWhenPlaced() {
    withFrameNanos { }
    runCatching { requestFocus() }
}
