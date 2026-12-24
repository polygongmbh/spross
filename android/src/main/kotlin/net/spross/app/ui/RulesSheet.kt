package net.spross.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import net.spross.app.AppModel
import net.spross.app.Chrome
import net.spross.kern.catalog.RulesBlock
import net.spross.kern.catalog.RulesLine
import net.spross.kern.catalog.RulesSection
import net.spross.kern.catalog.rulesSheet

/**
 * The rules sheet of the language being learned (`catalog/rules/<lang>.json`), raised over Home,
 * the Box or the session's card.
 * Where a card's mark raised it, it holds [anchor]'s section alone, the whole sheet a tap away.
 * Reading matter: nothing here is asked or graded. Back dismisses it.
 *
 * Kern resolves the reader's wording and parses the markup (`rulesSheet`); this only draws the spans.
 * The iOS twin is `RulesSheetView`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RulesSheet(title: String, chrome: Chrome, sections: List<RulesSection>, anchor: String?, onDismiss: () -> Unit) {
    val placement = sheetPlacement()
    // why: the sheet is a window of its own, which would read its type at the platform's scale
    // rather than at the one a big window stands at (TypeScaled).
    val density = LocalDensity.current
    // why: the title is item 0, so a section's index is one past its place in the list.
    val start = sections.indexOfFirst { it.id == anchor }.let { if (it < 0) 0 else it + 1 }
    var showsAll by remember(anchor) { mutableStateOf(start == 0) }
    val list = rememberLazyListState()
    // why: the section just read stays in place as the rest of the sheet comes in around it.
    LaunchedEffect(showsAll) { if (showsAll) list.scrollToItem(start) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.offset(x = placement.offset),
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        sheetMaxWidth = placement.maxWidth,
    ) {
        CompositionLocalProvider(LocalDensity provides density) {
            LazyColumn(
                state = list,
                contentPadding = PaddingValues(Theme.spacing.lg),
                verticalArrangement = Arrangement.spacedBy(Theme.spacing.xl),
            ) {
                item {
                    Text(
                        title,
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.semantics { heading() },
                    )
                }
                items(if (showsAll) sections else sections.filter { it.id == anchor }, key = { it.id }) {
                    RulesSectionView(it)
                }
                if (!showsAll) item { OutlinedButton(onClick = { showsAll = true }) { Text(chrome.rulesAll) } }
            }
        }
    }
}

/** The learned language's rules sheet in the reader's words, under its title. */
class LearnedRules(val title: String, val sections: List<RulesSection>)

/** The learned language's sheet, or null where the language has none. */
@Composable
fun rememberLearnedRules(model: AppModel): LearnedRules? {
    val stamp = model.box?.joinStamp ?: return null
    val catalog = model.catalog ?: return null
    val title = model.chrome.rulesTitle.format(model.languageName(stamp.target))
    return remember(catalog, stamp.target, stamp.source, title) {
        catalog.rulesSheet(stamp.target, stamp.source)?.let { LearnedRules(title, it) }
    }
}

@Composable
private fun RulesSectionView(section: RulesSection) {
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.md)) {
        Text(
            section.title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        section.blocks.forEach { RulesBlockView(it) }
    }
}

@Composable
private fun RulesBlockView(block: RulesBlock) {
    val style = MaterialTheme.typography.bodyLarge
    when (block) {
        is RulesBlock.Text -> Text(rulesText(block.line), style = style)
        is RulesBlock.Bullets -> Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
            block.items.forEach { item ->
                Row(horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
                    Text("•", style = style, modifier = Modifier.clearAndSetSemantics { })
                    Text(rulesText(item), style = style)
                }
            }
        }
        is RulesBlock.Table -> Panel(spacing = Theme.spacing.sm) {
            if (block.header.isNotEmpty()) {
                TableRow(block.header, style.copy(color = Theme.colors.textSecondary))
            }
            block.rows.forEach { TableRow(it, style) }
        }
    }
}

/** One row, its cells sharing the width; one TalkBack stop, a rule and its example together. */
@Composable
private fun TableRow(cells: List<RulesLine>, style: TextStyle) {
    Row(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) { },
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.lg),
    ) {
        cells.forEach { Text(rulesText(it), style = style, modifier = Modifier.weight(1f)) }
    }
}

/**
 * A line's spans as one run of text: bold as bold, an article chip in its gender's hue,
 * set bold so it reads as a mark by its label as well as its color.
 */
@Composable
private fun rulesText(line: RulesLine): AnnotatedString {
    val colors = Theme.colors
    return buildAnnotatedString {
        line.spans.forEach { span ->
            val tint = colors.genderTint(span.gender)
            when {
                tint != null -> withStyle(SpanStyle(color = tint, fontWeight = FontWeight.Bold)) { append(span.text) }
                span.bold -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(span.text) }
                else -> append(span.text)
            }
        }
    }
}
