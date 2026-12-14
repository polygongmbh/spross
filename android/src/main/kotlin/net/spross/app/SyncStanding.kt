package net.spross.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.spross.kern.store.StoredBoxes
import net.spross.kern.sync.LinkInput
import net.spross.kern.sync.LinkOutcome
import net.spross.kern.sync.SignInOutcome
import net.spross.kern.sync.SyncAccount
import net.spross.kern.sync.SyncClient
import net.spross.kern.sync.SyncError
import net.spross.kern.sync.SyncOutcome
import net.spross.kern.sync.SyncProtocol
import net.spross.kern.sync.SyncSignIn
import net.spross.kern.sync.SyncTransport

/** What a sync needs of the app around it. */
interface SyncHost {
    /** Whether a merged result may land now: false while a session or a drill is on screen. */
    fun mayApply(): Boolean

    /** Every box the device holds, the one on screen as it stands; called off the main thread. */
    fun storedBoxes(): StoredBoxes

    /** Hands a sync's merged boxes to the store's import path and re-opens the box on screen. */
    suspend fun apply(merged: StoredBoxes)
}

/**
 * The Sync section's state and every call it makes: signing in by mail or another device,
 * a sync, a link code for another device, signing out, deleting the account.
 * Every decision about the wire is kern's ([SyncClient], [SyncSignIn]); this keeps the account and shows the outcome.
 *
 * [error] is the one line the section shows under whatever step stands:
 * every error of a step the learner waits on, only the non-quiet ones of a background sync.
 */
class SyncStanding(
    private val store: SyncStore,
    private val transport: SyncTransport,
    private val host: SyncHost,
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    var account by mutableStateOf<SyncAccount?>(null)
        private set

    /** Epoch millis of the last sync that ended agreed. */
    var lastSynced by mutableStateOf<Long?>(null)
        private set

    var syncing by mutableStateOf(false)
        private set

    /** A sign-in step or an account action is waiting on the server. */
    var busy by mutableStateOf(false)
        private set

    /** The address a code went to, while its code is asked for; memory only. */
    var pendingEmail by mutableStateOf<String?>(null)
        private set

    var error by mutableStateOf<SyncError?>(null)
        private set

    /** The code another device signs in with, while its sheet is open. */
    var linked by mutableStateOf<LinkOutcome.Linked?>(null)
        private set

    init {
        // why: the token opens through the Keystore, off the thread that draws the first frame; the launch is a foreground.
        scope.launch {
            account = withContext(io) { store.account() }
            lastSynced = store.lastSynced
            trigger()
        }
    }

    /** A foreground, the end of a run, or "Sync now" ([manual]): one sync, where signed in and none runs yet. */
    fun trigger(manual: Boolean = false) {
        val signedIn = account ?: return
        if (syncing || !host.mayApply()) return
        syncing = true
        scope.launch { sync(signedIn, manual) }
    }

    fun requestCode(email: String, language: String) = step {
        val base = SyncProtocol.DEFAULT_BASE_URL ?: return@step
        val failed = withContext(io) { SyncSignIn(transport, base).requestCode(email, language) }
        if (failed == null) pendingEmail = email else error = failed
    }

    fun verify(code: String) {
        val email = pendingEmail ?: return
        val base = SyncProtocol.DEFAULT_BASE_URL ?: return
        step { signedIn(withContext(io) { SyncSignIn(transport, base).verify(email, code) }) }
    }

    fun redeem(link: LinkInput) = step { signedIn(withContext(io) { SyncSignIn.redeem(link, transport) }) }

    /** Back to the address field. */
    fun otherAddress() {
        pendingEmail = null
        error = null
    }

    fun clearError() {
        error = null
    }

    fun addDevice() {
        val signedIn = account ?: return
        step {
            when (val outcome = withContext(io) { SyncClient(signedIn, transport).linkCode() }) {
                is LinkOutcome.Linked -> linked = outcome
                is LinkOutcome.Failed -> failed(outcome.error, shown = true)
            }
        }
    }

    fun closeLink() {
        linked = null
    }

    /** Best effort on the server; this device forgets the account whatever it answered. */
    fun signOut() {
        val signedIn = account ?: return
        step {
            withContext(io) { SyncClient(signedIn, transport).signOut() }
            forget()
        }
    }

    /** Forgotten here only once the server confirms; an error leaves the account standing with its line. */
    fun deleteAccount() {
        val signedIn = account ?: return
        step {
            val failed = withContext(io) { SyncClient(signedIn, transport).deleteAccount() }
            if (failed == null) forget() else failed(failed, shown = true)
        }
    }

    private fun step(work: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                work()
            } finally {
                busy = false
            }
        }
    }

    private suspend fun signedIn(outcome: SignInOutcome) {
        when (outcome) {
            is SignInOutcome.Failed -> error = outcome.error
            is SignInOutcome.SignedIn -> {
                withContext(io) { store.signIn(outcome.account) }
                account = outcome.account
                pendingEmail = null
                lastSynced = null
                syncing = true
                sync(outcome.account, manual = true)
            }
        }
    }

    private suspend fun sync(signedIn: SyncAccount, manual: Boolean) {
        try {
            val mark = store.mark
            val outcome = withContext(io) { SyncClient(signedIn, transport).sync(host.storedBoxes(), mark) }
            if (account != signedIn) return
            when (outcome) {
                is SyncOutcome.Synced -> {
                    outcome.merged?.let { merged ->
                        // why: a run opened while the sync ran; the run's end reads the server again, and the old mark is still true.
                        if (!host.mayApply()) return
                        host.apply(merged)
                    }
                    // why: kept only once the merge is on disk — a mark ahead of the box would push the box over the server's.
                    val now = clock()
                    store.synced(outcome.mark, now)
                    lastSynced = now
                    error = null
                }
                is SyncOutcome.Failed -> failed(outcome.error, shown = manual)
            }
        } finally {
            syncing = false
        }
    }

    private fun failed(failure: SyncError, shown: Boolean) {
        if (failure == SyncError.SignedOut) {
            forget()
            error = failure
        } else if (shown || !failure.quiet) {
            error = failure
        }
    }

    private fun forget() {
        store.forget()
        account = null
        lastSynced = null
        pendingEmail = null
        linked = null
    }
}
