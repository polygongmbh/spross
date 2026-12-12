package net.spross.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import net.spross.app.AppModel
import net.spross.app.Chrome
import net.spross.kern.memory.MemoryFaces
import net.spross.kern.memory.MemoryGames
import net.spross.kern.memory.MemoryPlayer
import net.spross.kern.memory.MemoryPool
import net.spross.kern.memory.MemorySetup
import net.spross.kern.memory.MemorySize

/**
 * What a memory game is played with: how many players and their names, the faces,
 * the one language the board's translations are in, and the board size.
 * Which sizes the words can fill is kern's ([MemoryPool.sizes]), as are the translation languages ([MemoryPool.languages]).
 */
@Composable
internal fun MemorySetupPane(model: AppModel, pool: MemoryPool, setup: MemorySetup, onChange: (MemorySetup) -> Unit, play: () -> Unit) {
    val chrome = model.chrome
    val catalog = model.catalog ?: return
    val playable = setup.size in pool.sizes(setup.translation, setup.faces)

    fun update(index: Int, player: MemoryPlayer) =
        onChange(setup.copy(players = setup.players.toMutableList().also { it[index] = player }))

    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.md)) {
        SetupTitle(chrome.memorySetupPlayers)
        Segments((1..MemorySetup.MAX_PLAYERS).toList(), setup.players.size, { "$it" }) { onChange(setup.seating(it)) }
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

        SetupTitle(chrome.memorySetupFaces)
        Column(Modifier.selectableGroup()) {
            for (faces in MemoryFaces.entries) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                        .selectable(faces == setup.faces, role = Role.RadioButton) { onChange(setup.copy(faces = faces)) }
                        .padding(vertical = Theme.spacing.xs),
                ) {
                    RadioButton(selected = faces == setup.faces, onClick = null)
                    Text(chrome.facesLabel(faces), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = Theme.spacing.sm))
                }
            }
        }
        if (setup.faces != MemoryFaces.Pictures) {
            LanguageMenu(chrome.memorySetupTranslation, setup.translation, pool.languages, catalog, { onChange(setup.copy(translation = it)) }, Modifier.fillMaxWidth())
        }

        SetupTitle(chrome.memorySetupSize)
        Segments(MemorySize.entries, setup.size, { chrome.memorySizePairs.format(it.pairs) }) { onChange(setup.copy(size = it)) }
        val best = model.memoryRecords.best(MemoryGames.recordKey(setup.size, setup.faces))
        val note = when {
            !playable -> chrome.memorySetupShort
            setup.players.size == 1 && best != null -> chrome.memorySetupBest.format(memoryTime(best))
            else -> null
        }
        note?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Theme.colors.textSecondary) }

        Button(onClick = play, enabled = playable, modifier = Modifier.fillMaxWidth()) { Text(chrome.memorySetupPlay) }
    }
}

private fun Chrome.facesLabel(faces: MemoryFaces): String = when (faces) {
    MemoryFaces.Words -> memoryFacesWords
    MemoryFaces.WordsWithPictures -> memoryFacesWordsWithPictures
    MemoryFaces.Pictures -> memoryFacesPictures
}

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
