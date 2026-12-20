package net.spross.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.spross.app.AppModel
import net.spross.app.Chrome
import net.spross.app.areaEmoji
import net.spross.app.areaTitle
import net.spross.kern.memory.MemoryDeck
import net.spross.kern.memory.MemoryFace
import net.spross.kern.memory.MemoryFaces
import net.spross.kern.memory.MemoryGames
import net.spross.kern.memory.MemoryPlayer
import net.spross.kern.memory.MemoryPool
import net.spross.kern.memory.MemorySetup
import net.spross.kern.memory.MemorySize

/**
 * What a memory game is played with: how many players and their names, then a game to start —
 * one of three ready games ([MemoryPool.preset]), or the faces, translation and words picked by hand under Customize.
 * The board is always the largest the words fill among [offered] ([MemoryPool.fitted]); which faces, decks and languages there are is kern's.
 */
@Composable
internal fun MemorySetupPane(
    model: AppModel,
    pool: MemoryPool,
    setup: MemorySetup,
    offered: List<MemorySize>,
    onChange: (MemorySetup) -> Unit,
    play: (MemorySetup) -> Unit,
) {
    val chrome = model.chrome
    val catalog = model.catalog ?: return
    val custom = pool.fitted(setup, offered)
    var customizing by rememberSaveable { mutableStateOf(false) }
    fun best(game: MemorySetup): String? =
        model.memoryRecords.best(MemoryGames.recordKey(game)).takeIf { game.players.size == 1 }?.let { chrome.memorySetupBest.format(memoryTime(it)) }

    fun update(index: Int, player: MemoryPlayer) =
        onChange(setup.copy(players = setup.players.toMutableList().also { it[index] = player }))

    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.md)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md)) {
            Text(chrome.memorySetupPlayers, style = MaterialTheme.typography.bodyLarge)
            Box(Modifier.weight(1f)) {
                Segments((0..MemorySetup.MAX_PLAYERS).toList(), setup.seats, { if (it == 0) chrome.memoryPlayersOpen else "$it" }) { onChange(pool.seating(setup, it)) }
            }
        }
        if (setup.players.size > 1) {
            setup.players.forEachIndexed { index, player ->
                OutlinedTextField(
                    value = player.name.orEmpty(),
                    onValueChange = { update(index, player.copy(name = it)) },
                    label = { Text(chrome.memoryPlayerDefault.format(index + 1)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        FacesTiles { faces, modifier ->
            val game = pool.preset(setup, faces, offered)
            FacesTile(
                chrome.facesLabel(faces), pool.preview(setup.translation, faces).orEmpty(),
                selected = false, enabled = game != null && (!setup.open || faces.playsOpen), modifier = modifier,
                detail = game?.let { deckLabel(model, it.deck) }, best = game?.let(::best),
            ) { game?.let(play) }
        }
        LanguageMenu(
            chrome.memorySetupTranslation, setup.translation, pool.languages, catalog,
            { onChange(setup.copy(translation = it)) }, Modifier.fillMaxWidth(),
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().clickable { customizing = !customizing }.padding(vertical = Theme.spacing.sm),
        ) {
            Box(Modifier.weight(1f)) { SetupTitle(chrome.memorySetupCustomize) }
            Icon(SprossIcons.ChevronDown, contentDescription = null, modifier = Modifier.rotate(if (customizing) 180f else 0f))
        }
        if (customizing) {
            val fillable = pool.faces(setup.deck, setup.translation, setup.open)
            FacesTiles { faces, modifier ->
                FacesTile(
                    chrome.facesLabel(faces), pool.preview(setup.translation, faces).orEmpty(),
                    selected = faces == setup.faces, enabled = faces in fillable || faces == setup.faces, modifier = modifier,
                ) { onChange(pool.facing(setup, faces)) }
            }
            DeckMenu(model, pool, setup) { onChange(setup.copy(deck = it)) }
            if (custom == null) Text(chrome.memorySetupShort, style = MaterialTheme.typography.bodyMedium, color = Theme.colors.textSecondary)
            Button(onClick = { custom?.let(play) }, enabled = custom != null, modifier = Modifier.fillMaxWidth()) {
                Text(listOfNotNull(chrome.memorySetupPlay, custom?.let(::best)).joinToString(" · "))
            }
        }
    }
}

/** Which words the board is dealt from, in kern's order ([MemoryPool.decks]): the three mixes, then the reached areas by their shelf's name. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeckMenu(model: AppModel, pool: MemoryPool, setup: MemorySetup, onPick: (MemoryDeck) -> Unit) {
    val chrome = model.chrome
    val selected = setup.deck
    fun label(deck: MemoryDeck): String = deckLabel(model, deck)
    var open by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it }, modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = label(selected),
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            label = { Text(chrome.memorySetupDeck) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = open) },
            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            val item: @Composable (MemoryDeck) -> Unit = { deck ->
                DropdownMenuItem(
                    text = { Text(label(deck)) },
                    onClick = { open = false; onPick(deck) },
                    trailingIcon = if (deck == selected) {
                        { Icon(SprossIcons.Check, contentDescription = null, tint = Theme.colors.accent) }
                    } else null,
                )
            }
            val (areas, mixes) = pool.decks(setup).partition { it is MemoryDeck.Area }
            mixes.forEach { item(it) }
            HorizontalDivider()
            areas.forEach { item(it) }
        }
    }
}

/** A deck's name: an area by its shelf, a mix by what it holds. */
private fun deckLabel(model: AppModel, deck: MemoryDeck): String = when (deck) {
    is MemoryDeck.Area -> "${model.areaEmoji(deck.area)} ${model.areaTitle(deck.area)}"
    MemoryDeck.Met -> model.chrome.memoryDeckMet
    MemoryDeck.Shaky -> model.chrome.memoryDeckShaky
    else -> model.chrome.memoryDeckEverything
}

private fun Chrome.facesLabel(faces: MemoryFaces): String = when (faces) {
    MemoryFaces.Words -> memoryFacesWords
    MemoryFaces.WordsWithPictures -> memoryFacesWordsWithPictures
    MemoryFaces.Pictures -> memoryFacesPictures
}

/** The three faces side by side, each its own tile; stacked once the system's font scale leaves three captions no room in a row. */
@Composable
private fun FacesTiles(tile: @Composable (MemoryFaces, Modifier) -> Unit) {
    val stacked = LocalDensity.current.fontScale >= LARGE_FONT_SCALE
    if (stacked) {
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
            for (faces in MemoryFaces.entries) tile(faces, Modifier.fillMaxWidth())
        }
    } else {
        Row(Modifier.selectableGroup().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
            for (faces in MemoryFaces.entries) tile(faces, Modifier.weight(1f).fillMaxHeight())
        }
    }
}

/**
 * One choice of faces, a selectable card: a pair of small cards as the board would show them, over its name;
 * a ready game adds the words it brings ([detail]) and its [best] time.
 */
@Composable
private fun FacesTile(
    title: String,
    preview: List<MemoryFace>,
    selected: Boolean,
    enabled: Boolean,
    modifier: Modifier,
    detail: String? = null,
    best: String? = null,
    onPick: () -> Unit,
) {
    val shape = MaterialTheme.shapes.medium
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
        modifier = modifier
            .clip(shape)
            .border(if (selected) 2.dp else 1.dp, if (selected) Theme.colors.accent else Theme.colors.separator, shape)
            .selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onPick)
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .padding(Theme.spacing.sm),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs), modifier = Modifier.clearAndSetSemantics { }) {
            for (face in preview) MiniCard(face)
        }
        Text(
            title,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) Theme.colors.accent else Theme.colors.textPrimary,
            textAlign = TextAlign.Center,
        )
        for (line in listOfNotNull(detail, best)) {
            Text(line, style = MaterialTheme.typography.labelMedium, color = Theme.colors.textSecondary, textAlign = TextAlign.Center)
        }
    }
}

/** A card of the preview pair, a few dp wide: its picture over its word, as a turned card lies. */
@Composable
private fun MiniCard(face: MemoryFace) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.size(width = 40.dp, height = 52.dp) // card-parity: a preview card, smaller than any board's
            .clip(RoundedCornerShape(6.dp)) // card-parity: a preview card, scaled below every token
            .background(Theme.colors.surfaceTint)
            .padding(2.dp), // card-parity: a preview card, scaled below every token
    ) {
        face.emoji?.let { Text(it, fontSize = if (face.text == null) 20.sp else 13.sp) } // card-parity: the picture is the face
        face.text?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = Theme.colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}

/** The font scale from which three captions no longer share a row. */
private const val LARGE_FONT_SCALE = 1.5f

@Composable
private fun SetupTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
}

@Composable
private fun <T> Segments(options: List<T>, selected: T, label: (T) -> String, onPick: (T) -> Unit) {
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, option ->
            SegmentedButton(
                selected = option == selected,
                onClick = { onPick(option) },
                shape = SegmentedButtonDefaults.itemShape(index, options.size),
            ) { Text(label(option), style = MaterialTheme.typography.labelMedium) }
        }
    }
}

/** Material's opacity for a disabled control's content. */
private const val DISABLED_ALPHA = 0.38f
