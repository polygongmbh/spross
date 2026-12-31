package net.spross.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import android.icu.text.DisplayContext
import android.icu.text.RelativeDateTimeFormatter
import android.icu.util.ULocale
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.delay
import net.spross.app.AppModel
import net.spross.app.Chrome
import net.spross.app.SyncStanding
import net.spross.app.locale
import net.spross.kern.sync.SyncAccount
import net.spross.kern.sync.SyncError
import net.spross.kern.sync.SyncInput

/**
 * The boxes on every device through an email account ([SyncStanding]): an address and its mailed code,
 * or a code another device shows; once signed in, when it last synced, a way in for another device,
 * signing out and deleting the account. No step here ever touches the box beyond what a sync merges.
 */
@Composable
internal fun SyncSetting(model: AppModel) {
    val chrome = model.chrome
    val sync = model.sync
    val account = sync.account
    val pendingEmail = sync.pendingEmail
    var withDevice by remember { mutableStateOf(false) }
    LaunchedEffect(account) { if (account != null) withDevice = false }

    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SettingTitle(SprossIcons.Sync, chrome.settingsSyncTitle)
            BetaLabel(chrome.settingsSyncBeta)
        }
        when {
            account != null -> SignedIn(chrome, sync, account)
            pendingEmail != null -> CodeStep(chrome, sync, pendingEmail)
            else -> EmailStep(chrome, sync) {
                sync.clearError()
                withDevice = true
            }
        }
    }

    if (withDevice && account == null) {
        DeviceSignInSheet(chrome, sync) {
            sync.clearError()
            withDevice = false
        }
    }
    sync.linked?.let { linked -> AddDeviceSheet(chrome, linked, onDone = sync::closeLink) }
}

@Composable
private fun EmailStep(chrome: Chrome, sync: SyncStanding, onWithDevice: () -> Unit) {
    var draft by rememberSaveable { mutableStateOf("") }
    val email = SyncInput.email(draft)
    val send = { if (email != null && !sync.busy) sync.requestCode(email, chrome.locale.language) }
    SettingHint(chrome.settingsSyncHint)
    OutlinedTextField(
        value = draft,
        onValueChange = { draft = it },
        singleLine = true,
        label = { Text(chrome.settingsSyncEmail) },
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.Email,
            imeAction = ImeAction.Send,
        ),
        keyboardActions = KeyboardActions(onSend = { send() }),
        modifier = Modifier.fillMaxWidth().semantics { contentType = ContentType.EmailAddress },
    )
    SyncErrorLine(chrome, sync.error)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md),
        verticalArrangement = Arrangement.Center,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        BusyButton(chrome.settingsSyncSendCode, enabled = email != null, busy = sync.busy, onClick = send)
        TextButton(onClick = onWithDevice, enabled = !sync.busy) { Text(chrome.settingsSyncWithDevice) }
    }
}

@Composable
private fun CodeStep(chrome: Chrome, sync: SyncStanding, email: String) {
    var draft by rememberSaveable(email) { mutableStateOf("") }
    val code = SyncInput.code(draft)
    val signIn = { if (code != null && !sync.busy) sync.verify(code) }
    Text(chrome.settingsSyncCodeSent.format(email), style = MaterialTheme.typography.bodyMedium)
    OutlinedTextField(
        value = draft,
        onValueChange = { draft = it },
        singleLine = true,
        label = { Text(chrome.settingsSyncCode) },
        keyboardOptions = KeyboardOptions(
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.NumberPassword,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { signIn() }),
        modifier = Modifier.fillMaxWidth().semantics { contentType = ContentType.SmsOtpCode },
    )
    SyncErrorLine(chrome, sync.error)
    BusyButton(chrome.settingsSyncSignIn, enabled = code != null, busy = sync.busy, onClick = signIn)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md)) {
        TextButton(
            onClick = { sync.requestCode(email, chrome.locale.language) },
            enabled = !sync.busy,
            contentPadding = SETTINGS_BUTTON_PADDING,
        ) { Text(chrome.settingsSyncResend) }
        TextButton(
            onClick = sync::otherAddress,
            enabled = !sync.busy,
            contentPadding = SETTINGS_BUTTON_PADDING,
        ) { Text(chrome.settingsSyncOtherAddress) }
    }
}

@Composable
private fun SignedIn(chrome: Chrome, sync: SyncStanding, account: SyncAccount) {
    var confirmingSignOut by remember { mutableStateOf(false) }
    var confirmingDelete by remember { mutableStateOf(false) }
    Text(chrome.settingsSyncSignedIn.format(account.email), style = MaterialTheme.typography.bodyMedium)
    if (sync.syncing) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
            SettingHint(chrome.settingsSyncSyncing)
        }
    } else {
        SettingHint(lastSyncedLine(chrome, sync.lastSynced))
    }
    SyncErrorLine(chrome, sync.error)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md)) {
        TextButton(
            onClick = { sync.trigger(manual = true) },
            enabled = !sync.syncing && !sync.busy,
            contentPadding = SETTINGS_BUTTON_PADDING,
        ) { SettingButtonLabel(SprossIcons.Sync, chrome.settingsSyncNow) }
        TextButton(
            onClick = sync::addDevice,
            enabled = !sync.busy,
            contentPadding = SETTINGS_BUTTON_PADDING,
        ) { SettingButtonLabel(SprossIcons.Plus, chrome.settingsSyncAddDevice) }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md)) {
        TextButton(
            onClick = { confirmingSignOut = true },
            enabled = !sync.busy,
            contentPadding = SETTINGS_BUTTON_PADDING,
        ) { Text(chrome.settingsSyncSignOut) }
        TextButton(
            onClick = { confirmingDelete = true },
            enabled = !sync.busy,
            contentPadding = SETTINGS_BUTTON_PADDING,
        ) { Text(chrome.settingsSyncDelete, color = MaterialTheme.colorScheme.error) }
    }

    if (confirmingSignOut) {
        AlertDialog(
            onDismissRequest = { confirmingSignOut = false },
            text = { Text(chrome.settingsSyncSignOutConfirm) },
            confirmButton = {
                TextButton(onClick = {
                    confirmingSignOut = false
                    sync.signOut()
                }) { Text(chrome.settingsSyncSignOut) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingSignOut = false }) { Text(chrome.commonCancel) }
            },
        )
    }
    if (confirmingDelete) {
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            text = { Text(chrome.settingsSyncDeleteConfirm) },
            confirmButton = {
                TextButton(onClick = {
                    confirmingDelete = false
                    sync.deleteAccount()
                }) { Text(chrome.settingsSyncDeleteButton, color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingDelete = false }) { Text(chrome.commonCancel) }
            },
        )
    }
}

/** "Last synced 5 minutes ago" in the chrome's language, taken again while it stands; or not yet. */
@Composable
private fun lastSyncedLine(chrome: Chrome, lastSynced: Long?): String {
    if (lastSynced == null) return chrome.settingsSyncNotYet
    val now by produceState(System.currentTimeMillis(), lastSynced) {
        while (true) {
            value = System.currentTimeMillis()
            delay(TICK_MILLIS)
        }
    }
    // why: a sync landing between two ticks lies ahead of `now`, and would read as still to come.
    return chrome.settingsSyncLastSynced.format(relativeTime(lastSynced, maxOf(now, lastSynced), chrome.locale))
}

/** [at] against [now] in words, past or ahead. */
internal fun relativeTime(at: Long, now: Long, locale: Locale, short: Boolean = false): String {
    val style = if (short) RelativeDateTimeFormatter.Style.SHORT else RelativeDateTimeFormatter.Style.LONG
    val formatter = RelativeDateTimeFormatter.getInstance(
        ULocale.forLocale(locale),
        null,
        style,
        DisplayContext.CAPITALIZATION_NONE,
    )
    val seconds = abs(now - at) / 1000
    val direction = if (at > now) RelativeDateTimeFormatter.Direction.NEXT else RelativeDateTimeFormatter.Direction.LAST
    val (count, unit) = when {
        seconds < 60 -> seconds to RelativeDateTimeFormatter.RelativeUnit.SECONDS
        seconds < 3600 -> seconds / 60 to RelativeDateTimeFormatter.RelativeUnit.MINUTES
        seconds < 86400 -> seconds / 3600 to RelativeDateTimeFormatter.RelativeUnit.HOURS
        else -> seconds / 86400 to RelativeDateTimeFormatter.RelativeUnit.DAYS
    }
    return formatter.format(count.toDouble(), direction, unit)
}

private const val TICK_MILLIS = 15_000L

/** The line under a step for what went wrong, where something did. */
@Composable
internal fun SyncErrorLine(chrome: Chrome, error: SyncError?) {
    if (error != null) SyncErrorText(chrome.syncErrorText(error))
}

@Composable
internal fun SyncErrorText(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
}

private fun Chrome.syncErrorText(error: SyncError): String = when (error) {
    SyncError.Offline -> settingsSyncErrorOffline
    SyncError.Busy -> settingsSyncErrorBusy
    SyncError.Server, SyncError.Conflict -> settingsSyncErrorServer
    SyncError.WrongCode -> settingsSyncErrorWrongCode
    SyncError.SignedOut -> settingsSyncErrorSignedOut
    SyncError.TooLarge -> settingsSyncErrorTooLarge
    SyncError.NewerApp -> settingsSyncErrorNewerApp
    SyncError.Unreadable -> settingsSyncErrorUnreadable
}

/** A step's one action: a spinner beside its words while the server is asked. */
@Composable
internal fun BusyButton(text: String, enabled: Boolean, busy: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick, enabled = enabled && !busy, modifier = modifier) {
        if (busy) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(Theme.spacing.sm))
        }
        Text(text)
    }
}

@Composable
private fun BetaLabel(text: String) {
    Surface(
        shape = MaterialTheme.shapes.extraSmall,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = Theme.spacing.sm, vertical = 2.dp),
        )
    }
}
