package net.spross.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import net.spross.app.AppModel
import net.spross.app.Chrome
import net.spross.app.countLine
import net.spross.app.hasBriefing
import net.spross.app.startExtraSession
import net.spross.app.startListening
import net.spross.app.startMemory
import net.spross.app.startSession
import net.spross.app.startShortSession
import net.spross.kern.box.StreakHealth
import net.spross.kern.session.DayMark as DayMarkRule
import net.spross.kern.session.HomeStanding

/**
 * The one card the day stands on, whichever it is: hero, headline, what it holds, the way
 * on, fine print. The four Home cards differ in their content, never in that order.
 */
@Composable
internal fun DayCard(content: @Composable ColumnScope.() -> Unit) =
    Panel(shape = MaterialTheme.shapes.large, horizontalAlignment = Alignment.CenterHorizontally, content = content)

/**
 * The day's mark as kern names it ([DayMarkRule]): the card's own emoji or the run's flame
 * (at the grade [health] gives it), and the run's count beside it as ONE badge —
 * as two elements they sandwiched the prose between them.
 */
@Composable
internal fun DayMark(mark: DayMarkRule, streak: Int, health: StreakHealth, chrome: Chrome) {
    val emoji = mark.emoji
    if (!mark.counted) {
        emoji?.let { Text(it, style = MaterialTheme.typography.displaySmall) }
        return
    }
    val unit = if (streak == 1) chrome.commonDayOne else chrome.commonDayOther
    Row(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(percent = 50))
            .padding(horizontal = Theme.spacing.lg, vertical = Theme.spacing.md)
            .clearAndSetSemantics { },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    ) {
        if (emoji == null) {
            StreakFlame(health, MaterialTheme.typography.titleMedium)
        } else {
            Text(emoji, style = MaterialTheme.typography.titleMedium)
        }
        Text("$streak", style = MaterialTheme.typography.titleMedium, maxLines = 1, softWrap = false)
        if (DayMarkRule.showsUnit(streak)) {
            Text(
                unit,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/**
 * There is a round to sit down to.
 *
 * No progress ring: a growing box sets no daily quota, so any arc would divide work done
 * by work still queued — and both climb through the day, leaving the ring fullest exactly
 * when a capped backlog is worst. The counts say it without the false comfort.
 */
@Composable
fun SessionCard(model: AppModel, standing: HomeStanding, streak: Int, health: StreakHealth) {
    val chrome = model.chrome
    val offer = standing.offer
    DayCard {
        // A run wears its own flame; without one there is nothing to grade, so the day
        // gets a plain mark instead.
        DayMark(DayMarkRule.offer(streak), streak, health, chrome)
        val targetName = model.box?.joinStamp?.target?.let { model.languageName(it) }.orEmpty()
        Text(
            headlineText(chrome, offer.headline(model.now(), model.tz()), targetName),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Text(
            offerSummary(chrome, offer),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (offer.dueHeldBack > 0) {
            // The cap is a promise, not a loss: name the rest, so a backlog never looks
            // like cards that vanished.
            Text(
                chrome.homeOfferHeldBack.format(offer.dueHeldBack),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        Button(
            onClick = { model.startSession() },
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.small,
        ) {
            Text(chrome.homeOfferStart, style = MaterialTheme.typography.titleMedium)
        }
        // A long round is more than an evening some days, and an abandoned one leaves the
        // day unworked; kern says when the two are different enough to offer both.
        if (offer.shortRound > 0) {
            OutlinedButton(
                colors = secondaryActionColors(),
                onClick = { model.startShortSession() },
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.small,
            ) { Text(chrome.homeOfferShortRound) }
        }
    }
}

/**
 * Nothing is due. "Done" only once the day has actually been WORKED — otherwise nothing is
 * due right now, which is a different message and must not claim a finish the learner
 * never made ([net.spross.kern.box.TodayReport.worked] is the difference).
 */
@Composable
fun DoneCard(model: AppModel, standing: HomeStanding, streak: Int, health: StreakHealth) {
    val chrome = model.chrome
    val worked = standing.today.worked
    DayCard {
        DayMark(DayMarkRule.done(worked, streak), streak, health, chrome)
        Text(
            if (worked) chrome.homeDoneTitle else chrome.homeDoneCaughtUp,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        todayTally(chrome, standing.today)?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        // An extra round is an ordinary round composed on demand, so it stands in every
        // done state with active cards; hidden only when the box can compose nothing at all.
        if (standing.canPracticeMore) {
            OutlinedButton(
                colors = secondaryActionColors(),
                onClick = { model.startExtraSession() },
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.small,
            ) { Text(chrome.homeDoneExtraRound) }
        }
        // Under the button on purpose: what happens next is the smallest thing on the card,
        // and the way on is what the thumb is looking for.
        Text(
            tomorrowText(chrome, standing.tomorrow, standing.tomorrowDue),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * Listening: the quiet card under the day's round.
 *
 * The round is what the box ASKS of the learner; this is what the learner can do when
 * answering is not on the table — a walk, a commute, a sink full of dishes. It is not a
 * Sprosse and gets no chip on that row: a Sprosse is a step on a drill's ladder, and
 * listening asks nothing, grades nothing and has no Sprosse to reach (`docs/drills.md`).
 */
@Composable
fun ListenCard(model: AppModel) {
    if (!model.listeningOffered) return
    WayInCard("🎧", model.chrome.listenTitle, model.chrome.listenSubtitle) { model.startListening() }
}

/**
 * The memory game, beside listening: a game over the learner's own words that grades nothing,
 * so it earns no hub chip (`docs/drills.md`). A young box's board fills with the words it would introduce next.
 */
@Composable
fun MemoryCard(model: AppModel) {
    if (model.box == null) return
    WayInCard("🃏", model.chrome.memoryTitle, model.chrome.memorySubtitle) { model.startMemory() }
}

/**
 * The conversation the app does not host, under the listening card.
 *
 * Both are ways into the words that are not the round, and this one is the only way in that
 * leaves the app — a loop nobody finds is a loop nobody runs, and the Box screen's own-content
 * panel was the only door it had (`docs/design.md` § The companion).
 */
@Composable
fun TalkCard(model: AppModel, onOpen: () -> Unit) {
    if (!model.hasBriefing) return
    WayInCard("💬", model.chrome.briefingTitle, model.chrome.briefingRowSubtitle, onOpen)
}

/** The learned language's rules sheet, where one is written (`catalog/rules/README.md`). */
@Composable
fun RulesCard(model: AppModel, rules: LearnedRules, onOpen: () -> Unit) {
    WayInCard("📖", rules.title, model.chrome.rulesSubtitle, onOpen)
}

/**
 * The face the ways in share — listening and the companion: the glyph leads, the title names
 * the mode once, and the subtitle carries what the name cannot. The whole card is the tap target.
 */
@Composable
internal fun WayInCard(glyph: String, title: String, subtitle: String, onOpen: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .panel(MaterialTheme.shapes.large)
            .clip(MaterialTheme.shapes.large)
            .semantics(mergeDescendants = true) { }
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(Theme.spacing.lg),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md),
    ) {
        Text(glyph, fontSize = 30.sp, modifier = Modifier.clearAndSetSemantics { }) // card-parity: the meadow tiles' glyph size, not a card prompt
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            SprossIcons.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The card that states a condition rather than offering a round: a failure. */
@Composable
fun StateCard(
    emoji: String,
    title: String,
    message: String,
) {
    DayCard {
        Text(emoji, style = MaterialTheme.typography.displaySmall)
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(
            message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
