package net.spross.app.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.spross.app.AppModel
import net.spross.app.Chrome
import net.spross.app.countLine
import net.spross.app.counted
import net.spross.kern.catalog.LanguageChoices
import net.spross.kern.trainer.ChallengeVerdict
import net.spross.kern.trainer.DrillHighlight
import net.spross.kern.memory.MemoryTopic
import net.spross.kern.memory.NextStep
import net.spross.kern.trainer.DrillRunSummary
import net.spross.kern.trainer.AnswerStreakMilestone
import net.spross.kern.trainer.TimedOutcome

/**
 * What a drill puts around whatever it happens to be asking, inside the shell every asking
 * surface shares ([DrillRunScaffold]): the score line, the way out offered where it is
 * wanted, and the tile a closed run leaves on the page that started it.
 */

/**
 * The score line above the card: which Sprosse the run stands on and how long the answer streak
 * is. The record stays off it — a record is named where it falls, on the pause and the result
 * tile, never counted mid-run. A timed run is scored, not streaked: its clock and score ([timed])
 * stand after the Sprosse in the streak's place.
 *
 * [Sprosse] is worded by the drill that owns it — a digit count reads differently from a plain
 * Sprosse — and is null where a run has one Sprosse only.
 */
@Composable
fun DrillStreakLine(
    sprosse: String?,
    answerStreak: Int,
    chrome: Chrome,
    timed: String? = null,
) {
    val streak = answerStreak.takeIf { timed == null }
    val parts = listOfNotNull(sprosse, timed, streak?.let { chrome.trainerRunStreak.format(chrome.counted(it)) })
    Text(
        parts.joinToString(" · "),
        style = MaterialTheme.typography.titleMedium,
        color = if ((streak ?: 0) > 0) Theme.colors.accent else Theme.colors.textSecondary,
        textAlign = TextAlign.Center,
        // why: the Sprosse and the streak are the eye's; a timed run's clock and score are what
        // TalkBack keeps.
        modifier = Modifier.fillMaxWidth().then(
            if (timed == null) Modifier.clearAndSetSemantics { } else Modifier.semantics { contentDescription = timed },
        ),
    )
}

/**
 * "Fertig", under the button that goes on. Between the pauses kern calls
 * ([net.spross.kern.trainer.DrillPacing]) an endless run has no end of its own, so the offer
 * is tied to the one moment a learner is weighing it — kern's [second miss in a
 * row][net.spross.kern.trainer.NumbersRunState.offersFinish]. The corner ✕ still works;
 * this is the same close, worded as finishing rather than abandoning.
 */
@Composable
fun DrillStopOffer(chrome: Chrome, onClick: () -> Unit) {
    OutlinedButton(
        colors = secondaryActionColors(),
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        shape = MaterialTheme.shapes.small,
    ) {
        Text(chrome.commonDone)
    }
}

/**
 * What a closed run leaves behind, as the page that started it wears it: one tile above the
 * picks, where the button that opens the next run already is. Three figures do not earn a
 * page, and a page they do not earn is one more ✕ between a learner and their next run.
 */
@Composable
fun DrillResultTile(summary: DrillRunSummary, title: String, chrome: Chrome, onHub: Boolean = false, next: NextStep.Play? = null, play: (MemoryTopic) -> Unit = {}) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Theme.colors.surfaceTint, MaterialTheme.shapes.medium)
            .padding(Theme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
    ) {
        ResultFigures(summary, title, chrome, onHub)
        next?.let { step ->
            NextStepButton("🃏 ${chrome.memoryTitle} · ${step.topic.title(chrome)}", step.opens, chrome) { play(step.topic) }
        }
    }
}

/** The one step offered where a run or a board ends ([NextStep]), with the pairs it adds to a memory topic; 0 says nothing about them. */
@Composable
internal fun NextStepButton(title: String, opens: Int, chrome: Chrome, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth(), colors = secondaryActionColors()) { Text(title, textAlign = TextAlign.Center) }
        if (opens > 0) {
            Text(chrome.countLine(chrome.nextPairsOne, chrome.nextPairs, opens), style = MaterialTheme.typography.bodySmall, color = Theme.colors.textSecondary)
        }
    }
}

@Composable
private fun ResultFigures(summary: DrillRunSummary, title: String, chrome: Chrome, onHub: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // why: one TalkBack stop, unless a share button must stay reachable.
            .semantics(mergeDescendants = summary.timed?.replyCode == null) { },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.lg),
    ) {
        Text(milestoneEmoji(summary.milestone), fontSize = 40.sp, modifier = Modifier.clearAndSetSemantics { }) // card-parity: the milestone emoji's own size, not a prompt role
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp), // card-parity: the tally lines sit tighter than xs
        ) {
            Text(
                chrome.countLine(chrome.trainerResultTasksDoneOne, chrome.trainerResultTasksDone, summary.done),
                style = MaterialTheme.typography.titleMedium,
            )
            summary.highlight?.let { highlight ->
                Text(
                    when (highlight.kind) {
                        DrillHighlight.Kind.Streak -> chrome.trainerResultBestStreak.format(chrome.counted(highlight.value))
                        DrillHighlight.Kind.Sprosse -> chrome.pauseSprosse[highlight.line(chrome.pauseSprosse.size)].format(chrome.counted(highlight.value))
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Theme.colors.textSecondary,
                )
            }
            summary.timed?.let { timed -> TimedLines(timed, chrome) }
            if (summary.newRecord) {
                Text(
                    chrome.trainerResultNewRecord,
                    style = MaterialTheme.typography.bodySmall,
                    color = Theme.colors.accent,
                )
            }
        }
        // Among every drill's chips (the hub), the run's own icon names it in place of its title.
        val icon = summary.drill?.emoji?.takeIf { onHub }
        if (icon != null) {
            Text(icon, fontSize = 30.sp, modifier = Modifier.semantics { contentDescription = title }) // card-parity: the hub chip's own glyph size
        } else {
            Text(title, style = MaterialTheme.typography.bodySmall, color = Theme.colors.textSecondary)
        }
    }
}

/** A timed run's tile additions: score, comparison with a challenge, and the reply code. */
@Composable
private fun TimedLines(timed: TimedOutcome, chrome: Chrome) {
    Text(
        chrome.countLine(chrome.trainerRunScoreOne, chrome.trainerRunScore, timed.score),
        style = MaterialTheme.typography.bodySmall,
    )
    val theirs = timed.challenge?.opponentScore
    val verdict = when (timed.verdict) {
        ChallengeVerdict.Won -> chrome.trainerChallengeWon
        ChallengeVerdict.Tied -> chrome.trainerChallengeTied
        ChallengeVerdict.Lost -> chrome.trainerChallengeLost
        null -> null
    }
    if (verdict != null && theirs != null) {
        Text(verdict.format(theirs), style = MaterialTheme.typography.bodySmall, color = Theme.colors.accent)
    }
    val reply = timed.replyCode ?: return
    val link = timed.replyLink ?: return
    val context = LocalContext.current
    TextButton(onClick = { context.shareChallenge(chrome.trainerChallengeMessage.format(timed.score, link)) }) {
        Text(chrome.trainerChallengeSend.format(reply), style = MaterialTheme.typography.bodySmall)
    }
}

/** Shares a challenge link through the system share sheet. */
private fun Context.shareChallenge(text: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    startActivity(Intent.createChooser(send, null))
}

/**
 * The ladder a run's best answer streak earns. Kern names the MILESTONES and their thresholds; which
 * glyph wears one is this platform's chrome.
 */
fun milestoneEmoji(milestone: AnswerStreakMilestone): String = when (milestone) {
    AnswerStreakMilestone.Trophy -> "🏆"
    AnswerStreakMilestone.Cheer -> "🎉"
    AnswerStreakMilestone.Effort -> "💪"
    AnswerStreakMilestone.Sprout -> "🌱"
}

/**
 * What a language is called wherever a drill names one — a page title.
 * Kern picks the name so both phones say the same one.
 */
fun AppModel.languageName(language: String): String =
    LanguageChoices.name(language, catalog?.languages?.get(language))

/** What an answer field asks for, in the language it wants ("Auf Deutsch …"). */
fun AppModel.answerPlaceholder(language: String): String =
    LanguageChoices.answerPlaceholder(language, catalog?.languages?.get(language))

/** A section title on either overview page. */
@Composable
fun OverviewHeading(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.semantics { heading() },
    )
}
