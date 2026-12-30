package net.spross.web

import net.spross.kern.box.AreaNaming
import net.spross.kern.box.BoxBrowser
import net.spross.kern.box.BoxEngine
import net.spross.kern.box.BoxState
import net.spross.kern.box.CardRowState
import net.spross.kern.box.ShelfControl
import net.spross.kern.model.article
import net.spross.kern.model.shownArticle

/*
 * The Box as the browser lists it — the phones' basics: the catalog's groups and their areas,
 * each area's queue control and its words, and the few things a word row offers.
 * Every answer is kern's (BoxBrowser, ShelfControl, CardRowState); a change goes through BoxEngine.
 */

/** The groups and areas of the open box; [ownTitle] and [ownSubtitle] name the learner's own shelf in the page's chrome. */
internal fun WebApp.shelfGroups(nowMillis: Double, ownTitle: String, ownSubtitle: String?): Array<WebShelfGroup> {
    val state = box ?: return emptyArray()
    val source = state.joinStamp.source
    val stats = BoxEngine.statistics(state, nowMillis.toLong(), tzId)
    val naming = AreaNaming(catalog, source, ownTitle, ownSubtitle)
    val areaStats = stats.areas.associateBy { it.name }
    val counts = BoxBrowser.shelfCounts(state)
    val open = BoxBrowser.defaultExpandedGroupId(BoxBrowser.sections(catalog, stats, source), stats)
    return BoxBrowser.sections(catalog, stats, source).map { section ->
        WebShelfGroup(
            id = section.id,
            title = section.title,
            emojis = naming.groupEmojis(section),
            opensFirst = section.id == open,
            areas = section.areas.map { area ->
                val s = areaStats[area]
                val control = ShelfControl.of(counts[area], s)
                WebShelf(
                    area = area,
                    title = naming.title(area),
                    subtitle = naming.subtitle(area),
                    emoji = naming.emoji(area),
                    total = s?.progressTotal ?: 0,
                    settled = s?.allSettled ?: 0,
                    growing = s?.allGrowing ?: 0,
                    queueable = counts[area]?.queueable ?: 0,
                    queued = counts[area]?.queued ?: 0,
                    control = control.name.lowercase(),
                )
            }.toTypedArray(),
        )
    }.toTypedArray()
}

/** One area's words in the box's own order, each with what its row states. */
internal fun WebApp.areaCards(area: String): Array<WebCardRow> {
    val state = box ?: return emptyArray()
    return BoxBrowser.cardsInArea(state, area).map { card ->
        val target = card.target
        WebCardRow(
            id = card.id,
            emoji = card.emoji,
            article = shownArticle(target.article, target.text, target.text),
            target = target.text,
            source = card.source.text,
            state = when (val row = BoxBrowser.cardRowState(state, card.id, queueOffered = false)) {
                CardRowState.Suspended -> "suspended"
                CardRowState.QueueOffered -> "queueoffered"
                is CardRowState.Queued -> "queued"
                CardRowState.Plain -> "plain"
                is CardRowState.Standing -> row.stage.name.lowercase()
            },
        )
    }.toTypedArray()
}

/** The shelf's own control: queue every word it can still take in. */
internal fun WebApp.queueShelf(area: String, nowMillis: Double) =
    change { BoxEngine.queue(it, BoxBrowser.queueableCardIds(it, area), nowMillis.toLong()) }

/** The shelf's own control: take its queued words back out. */
internal fun WebApp.unqueueShelf(area: String, nowMillis: Double) =
    change { BoxEngine.unqueueArea(it, area, nowMillis.toLong()) }

/** A queued row's way back out. */
internal fun WebApp.unqueueWord(cardId: String, nowMillis: Double) =
    change { BoxEngine.unqueue(it, cardId, nowMillis.toLong()) }

/** "Stop asking this", and waking it again. */
internal fun WebApp.suspendWord(cardId: String, suspended: Boolean, nowMillis: Double) =
    change { BoxEngine.setSuspended(it, cardId, suspended, nowMillis.toLong()) }

internal fun WebApp.change(edit: (BoxState) -> BoxState) {
    box = box?.let(edit)
}
