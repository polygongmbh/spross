package net.spross.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import net.spross.app.AppModel
import net.spross.app.Chrome
import net.spross.app.audioSources
import net.spross.app.counted
import net.spross.kern.box.AreaGroupSection
import net.spross.kern.box.AreaNaming
import net.spross.kern.box.BoxBrowser
import net.spross.kern.box.BoxFold
import net.spross.kern.box.BoxState
import net.spross.kern.box.BoxStatistics
import net.spross.kern.box.OwnWords
import net.spross.kern.catalog.Catalog

/**
 * The box browser: the shelves and the words standing on them.
 *
 * What the shelves show is kern's to answer ([BoxBrowser.sections] / [BoxBrowser.cardsInArea] /
 * [BoxBrowser.queueableCardIds] / [BoxBrowser.cardRowState]), and this screen renders those
 * answers; the box is changed through [AppModel.updateBox], never by walking `state.cards` here.
 *
 * [openAt] is the area the browser was reached BY — a search hit, later a tree — and it says
 * where the screen OPENS, not where it stands afterwards, which is why it arrives as a
 * parameter and is read once.
 */
@Composable
fun BoxScreen(model: AppModel, openAt: String? = null) {
    val catalog = model.catalog
    val box = model.box
    val stats = model.numbers.stats
    if (catalog == null || box == null || stats == null) {
        Column(Modifier.fillMaxSize().padding(horizontal = Theme.spacing.xl)) {
            BoxTitle(model.chrome, onSearch = null)
        }
        return
    }
    BoxBrowserScreen(model, catalog, box, stats, openAt)
}

/** The list key of the page's own lines above the shelves. */
private const val PAGE_HEADER_KEY = "page-header"

/** One entry of the scrolling box; the flat list is what lets a reveal find its row. */
private sealed interface BoxItem {
    data class Group(val section: AreaGroupSection) : BoxItem
    data class Area(val area: String) : BoxItem
    data object OwnContent : BoxItem
    data object Level : BoxItem
}

@Composable
private fun BoxBrowserScreen(
    model: AppModel,
    catalog: Catalog,
    box: BoxState,
    stats: BoxStatistics,
    openAt: String?,
) {
    val chrome = model.chrome
    val source = box.joinStamp.source
    val sections = remember(catalog, stats, source) { BoxBrowser.sections(catalog, stats, source) }
    val areaNames = remember(catalog, stats) { BoxBrowser.areaNames(catalog, stats) }
    val naming = remember(catalog, chrome, source) {
        AreaNaming(catalog, source, chrome.boxOwnShelf, chrome.boxOwnWordExplainer)
    }
    val areaStats = remember(stats) { stats.areas.associateBy { it.name } }

    // why: the opening fold reads the box ONCE (`BoxFold.opening`).
    val opening = remember { BoxFold.opening(sections, stats, openAt) }
    var openGroups by remember { mutableStateOf(opening.groups) }
    var openAreas by remember { mutableStateOf(opening.areas) }
    // The area whose words the second pane shows, in a split window.
    var chosen by remember {
        val areas = sections.flatMap { it.areas }
        mutableStateOf(openAt?.takeIf { it != OwnWords.AREA } ?: areas.firstOrNull { it in opening.areas } ?: areas.firstOrNull())
    }
    val panes = LocalWindowPanes.current
    val split = panes?.split == true
    var scrollTo by remember { mutableStateOf(openAt) }
    var searching by remember { mutableStateOf(false) }
    var rulesOpen by remember { mutableStateOf(false) }
    val rules = rememberLearnedRules(model)
    // The own-word form, on whatever draft opened it: blank from the section's add button,
    // a copy of a card or a word being rewritten from a row's menu.
    var writing by remember { mutableStateOf<OwnWordDraft?>(null) }
    val listState = rememberLazyListState()

    val items = remember(sections, openGroups, stats.settlingIn) {
        buildList {
            sections.forEach { section ->
                add(BoxItem.Group(section))
                if (section.id in openGroups) section.areas.forEach { add(BoxItem.Area(it)) }
            }
            // why: the learner's own words get no shelf of their own — they are queued the
            // moment they are written, so a shelf's controls and progress bar would say
            // nothing over them. They stand in the section below instead, after everything
            // the catalog brought. Kern still lists the area; only the box stops drawing it.
            add(BoxItem.OwnContent)
            if (!stats.settlingIn) add(BoxItem.Level)
        }
    }

    fun reveal(area: String) {
        val fold = BoxFold(openGroups, openAreas).revealing(area, sections)
        openGroups = fold.groups
        openAreas = fold.areas
        if (area != OwnWords.AREA) chosen = area
        scrollTo = area
    }

    LaunchedEffect(scrollTo, items) {
        val target = scrollTo ?: return@LaunchedEffect
        // The own words are the one "area" with no shelf: a reveal aimed at them lands on
        // the section that lists them instead.
        val index = items.indexOfFirst { item ->
            if (target == OwnWords.AREA) {
                item is BoxItem.OwnContent
            } else {
                item is BoxItem.Area && item.area == target
            }
        }
        // why: revealing is two moves — unfold, then bring the shelf up to the thumb.
        // The page header stands in front of the items in the list.
        if (index >= 0) listState.animateScrollToItem(index + 1)
        scrollTo = null
    }

    // The form and the search have no pane design: each stands in one readable column.
    writing?.let { draft ->
        Box(Modifier.fillMaxSize().singlePane()) {
            OwnWordForm(
                model = model,
                initial = draft,
                // why: the box comes back on the section the word landed in — written, rewritten
                // or still half-written, that is the one place it can now be found.
                onDone = { writing = null; reveal(OwnWords.AREA) },
                onCancel = { writing = null },
            )
        }
        return
    }

    if (searching) {
        Box(Modifier.fillMaxSize().singlePane()) {
            BoxSearchScreen(
                model = model,
                naming = naming,
                areas = areaNames,
                areaStats = areaStats,
                onReveal = { area -> searching = false; reveal(area) },
                onClose = { searching = false },
            )
        }
        return
    }

    // The hint is only honest where something can actually be heard — a box whose language
    // has neither a recording nor a device voice for a single word must not promise a tap
    // that would do nothing everywhere. Remembered: it answers once per box, not per frame;
    // which capability has to ask the cards at all is kern's (`AudioCapability.anyAudible`).
    val anyWordCanBeHeard = remember(catalog, box.cards) {
        model.audioSources(box.joinStamp.target).anyAudible {
            box.cards.values.any { model.boxPronounceAction(it.target) != null }
        }
    }
    val list = @Composable {
        Column(Modifier.fillMaxSize().padding(horizontal = Theme.spacing.xl)) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(Theme.spacing.lg),
                contentPadding = PaddingValues(bottom = Theme.spacing.lg),
            ) {
                // The page's title and its own lines scroll away with the shelves.
                item(key = PAGE_HEADER_KEY) {
                    Column {
                        BoxTitle(chrome, onSearch = { searching = true }, rules = rules, onRules = { rulesOpen = true })
                        Text(
                            chrome.boxSubtitle.format(chrome.counted(stats.activeCount), chrome.counted(box.cards.size)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        // why: same disclosure as the number and country reference tables —
                        // said once for the page rather than as a glyph competing with every
                        // row. Withheld where not one word can be heard, so the box never
                        // promises a tap that would do nothing.
                        if (anyWordCanBeHeard) {
                            TapToHearHint(chrome, chrome.boxTapToHear)
                        }
                        if (stats.settlingIn) PlacementAdjustRow(model, box, early = true)
                    }
                }
                itemsIndexed(items, key = { _, item -> itemKey(item) }) { _, item ->
                    when (item) {
                        is BoxItem.Group -> GroupHeader(
                            section = item.section,
                            emojis = naming.groupEmojis(item.section),
                            open = item.section.id in openGroups,
                            chrome = chrome,
                            onToggle = {
                                openGroups = if (item.section.id in openGroups) {
                                    openGroups - item.section.id
                                } else {
                                    openGroups + item.section.id
                                }
                            },
                        )

                        // In a split window an area opens by being chosen, its words standing in the other pane.
                        is BoxItem.Area -> AreaSection(
                            model = model,
                            area = item.area,
                            naming = naming,
                            stats = areaStats[item.area],
                            expanded = if (split) item.area == chosen else item.area in openAreas,
                            onToggle = {
                                if (split) {
                                    chosen = item.area
                                } else {
                                    openAreas = if (item.area in openAreas) {
                                        openAreas - item.area
                                    } else {
                                        openAreas + item.area
                                    }
                                }
                            },
                            onWriteOwn = { writing = it },
                            showsCards = !split,
                        )

                        BoxItem.OwnContent -> BoxOwnSection(model, onWriteOwn = { writing = it })

                        BoxItem.Level -> PlacementAdjustRow(model, box, early = false)
                    }
                }
            }
        }
    }
    if (panes != null && split) {
        // The areas in one pane, the chosen area's words in the other.
        PaneSplit(panes, Modifier.fillMaxSize(), leading = list) {
            val area = chosen
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Theme.spacing.xl)) {
                if (area != null) {
                    AreaSection(
                        model = model,
                        area = area,
                        naming = naming,
                        stats = areaStats[area],
                        expanded = true,
                        onToggle = {},
                        onWriteOwn = { writing = it },
                    )
                }
            }
        }
    } else {
        list()
    }
    if (rulesOpen && rules != null) RulesSheet(rules.title, model.chrome, rules.sections, anchor = null) { rulesOpen = false }
}

private fun itemKey(item: BoxItem): String = when (item) {
    is BoxItem.Group -> "group:${item.section.id}"
    is BoxItem.Area -> "area:${item.area}"
    BoxItem.OwnContent -> "own"
    BoxItem.Level -> "level"
}

/** The page's title, with the rules sheet where the learned language has one, and the search. */
@Composable
private fun BoxTitle(
    chrome: Chrome,
    onSearch: (() -> Unit)?,
    rules: LearnedRules? = null,
    onRules: () -> Unit = {},
) {
    PageTitle(chrome.boxTitle) {
        if (rules != null) {
            IconButton(onClick = onRules) {
                Icon(SprossIcons.Book, contentDescription = rules.title)
            }
        }
        onSearch?.let {
            IconButton(onClick = it) {
                Icon(SprossIcons.Search, contentDescription = chrome.boxSearchButton)
            }
        }
    }
}
