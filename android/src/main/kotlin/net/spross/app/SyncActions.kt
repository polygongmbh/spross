package net.spross.app

import android.app.Application
import android.content.Context
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import net.spross.kern.store.StoredBoxes
import net.spross.kern.sync.UrlConnectionTransport

/**
 * The model's sync: the account from the preferences, the boxes from the store, a merge through the import path.
 * Its triggers are the foreground (`SprossActivity.onResume`), "Sync now", and the screen leaving a run —
 * which is how the end of a session or a drill reaches it without the run's own code knowing.
 */
internal fun AppModel.syncStanding(app: Application): SyncStanding {
    val model = this
    val standing = SyncStanding(
        store = SyncStore(app.getSharedPreferences(ProfileStore.PREFS_NAME, Context.MODE_PRIVATE), KeystoreTokenVault()),
        transport = UrlConnectionTransport(),
        host = object : SyncHost {
            override fun mayApply(): Boolean = model.box != null && model.screen.takesSync()
            override fun storedBoxes(): StoredBoxes = store.everyLanguage()
            override suspend fun apply(merged: StoredBoxes) = restoreSynced(merged)
        },
        scope = viewModelScope,
    )
    viewModelScope.launch {
        var before: Screen? = null
        snapshotFlow { screen }.collect { now ->
            if (before?.takesSync() == false && now.takesSync()) standing.trigger()
            before = now
        }
    }
    return standing
}

/**
 * Whether a sync may run and land here: not while a session, a drill, a listening run or a memory game is on screen,
 * whose box a merge would re-open under the learner, nor before there is a box.
 */
internal fun Screen.takesSync(): Boolean = when (this) {
    Screen.Home, is Screen.Box, Screen.Settings, Screen.About,
    Screen.Numbers, Screen.Letters, Screen.Countries, Screen.Dates -> true
    Screen.Loading, Screen.Onboarding, Screen.Session, Screen.Listening,
    is Screen.NumbersRun, Screen.LetterDrill, Screen.WordScramble, Screen.SentenceScramble, Screen.Opposites,
    is Screen.CountryDrill, is Screen.DateDrill, is Screen.Memory -> false
}
