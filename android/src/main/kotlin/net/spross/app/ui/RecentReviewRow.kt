package net.spross.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import net.spross.app.AppModel
import net.spross.app.Chrome
import net.spross.app.countLine
import net.spross.app.locale
import net.spross.kern.box.RecentReview
import net.spross.kern.session.AnswerOutcome

/** A word answered lately: the box's own row for it, over a line of its log. */
@Composable
internal fun RecentReviewRow(
    model: AppModel,
    review: RecentReview,
    onWriteOwn: (OwnWordDraft) -> Unit,
    onShowInBox: () -> Unit,
) {
    val chrome = model.chrome
    val small = MaterialTheme.typography.bodySmall
    Column(
        Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.medium),
    ) {
        BoxCardRow(model, review.card, onWriteOwn = onWriteOwn, onShowInBox = onShowInBox, embedded = true)
        Row(
            modifier = Modifier
                .padding(horizontal = Theme.spacing.md)
                .padding(bottom = Theme.spacing.sm)
                .semantics(mergeDescendants = true) { },
            horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
                for (outcome in review.outcomes) {
                    val label = outcome.label(chrome)
                    Text(
                        outcome.mark,
                        style = small,
                        fontWeight = FontWeight.Bold,
                        color = outcome.ink.tint(),
                        modifier = Modifier.semantics { contentDescription = label },
                    )
                }
            }
            Text(
                facts(review, model.now(), chrome),
                style = small,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun facts(review: RecentReview, now: Long, chrome: Chrome): String {
    val due = review.dueAtEpochMillis
    return listOfNotNull(
        relativeTime(review.reviewedAtEpochMillis, now, chrome.locale, short = true),
        chrome.countLine(chrome.homeTallyReviewsOne, chrome.homeTallyReviews, review.reviewCount),
        when {
            review.isDue(now) -> chrome.boxCardDue
            due != null -> chrome.boxRecentNext.format(relativeTime(due, now, chrome.locale, short = true))
            else -> null
        },
    ).joinToString(" · ")
}

/** Told apart by shape as well as by hue. */
private val AnswerOutcome.mark: String
    get() = when (this) {
        AnswerOutcome.Right -> "✓"
        AnswerOutcome.Almost -> "≈"
        AnswerOutcome.Wrong -> "✗"
    }

private fun AnswerOutcome.label(chrome: Chrome): String = when (this) {
    AnswerOutcome.Right -> chrome.a11yVerdictCorrect
    AnswerOutcome.Almost -> chrome.a11yVerdictAlmost
    AnswerOutcome.Wrong -> chrome.a11yVerdictWrong
}
