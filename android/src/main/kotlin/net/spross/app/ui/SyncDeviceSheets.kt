package net.spross.app.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import net.spross.app.Chrome
import net.spross.app.SyncStanding
import net.spross.kern.sync.LinkOutcome
import net.spross.kern.sync.SyncInput

/**
 * Signing this device in with a code a signed-in one shows: scanned from its QR or typed.
 * The camera is asked for only once the learner taps to scan; without one the typed code still works.
 */
@Composable
internal fun DeviceSignInSheet(chrome: Chrome, sync: SyncStanding, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var draft by rememberSaveable { mutableStateOf("") }
    val link = SyncInput.link(draft)
    var scanning by remember { mutableStateOf(false) }
    var cameraFailed by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) scanning = true else cameraFailed = true
    }
    val scan = {
        cameraFailed = false
        sync.clearError()
        when {
            !context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) -> cameraFailed = true
            context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED -> scanning = true
            else -> ask.launch(Manifest.permission.CAMERA)
        }
    }
    val signIn = { if (link != null && !sync.busy) sync.redeem(link) }

    GrowableSheet(
        onDismiss = onDismiss,
        content = {
            Text(chrome.settingsSyncWithDevice, style = MaterialTheme.typography.headlineSmall)
            Text(chrome.settingsSyncWithDeviceHint, style = MaterialTheme.typography.bodyMedium)
            if (scanning) {
                QrScanner(
                    onText = { text ->
                        // why: any other QR in view is passed over; the first sign-in link ends the scan.
                        val scanned = SyncInput.link(text)
                        if (scanned != null) {
                            scanning = false
                            sync.redeem(scanned)
                        }
                        scanned != null
                    },
                    onUnavailable = {
                        scanning = false
                        cameraFailed = true
                    },
                    modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.medium),
                )
            } else {
                OutlinedButton(onClick = scan, enabled = !sync.busy, colors = secondaryActionColors()) { Text(chrome.settingsSyncScan) }
            }
            if (cameraFailed) SyncErrorText(chrome.settingsSyncErrorCamera)
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                singleLine = true,
                label = { Text(chrome.settingsSyncLinkCode) },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Ascii,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { signIn() }),
                modifier = Modifier.fillMaxWidth(),
            )
            SyncErrorLine(chrome, sync.error)
        },
        action = {
            BusyButton(
                chrome.settingsSyncSignIn,
                enabled = link != null,
                busy = sync.busy,
                modifier = Modifier.fillMaxWidth().padding(horizontal = Theme.spacing.lg, vertical = Theme.spacing.md),
                onClick = signIn,
            )
        },
    )
}

/** The way in for another device: [linked]'s QR and its grouped code, good once and for a few minutes. */
@Composable
internal fun AddDeviceSheet(chrome: Chrome, linked: LinkOutcome.Linked, onDone: () -> Unit) {
    GrowableSheet(
        onDismiss = onDone,
        content = {
            Text(chrome.settingsSyncAddDevice, style = MaterialTheme.typography.headlineSmall)
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                QrCode(linked.link, chrome.a11ySyncQr, Modifier.size(QR_SIZE))
                SelectionContainer {
                    Text(
                        linked.code,
                        style = MaterialTheme.typography.headlineMedium,
                        fontFamily = FontFamily.Monospace,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = Theme.spacing.md),
                    )
                }
            }
            Text(chrome.settingsSyncAddDeviceHint, style = MaterialTheme.typography.bodyMedium)
        },
        action = {
            Button(
                onClick = onDone,
                modifier = Modifier.fillMaxWidth().padding(horizontal = Theme.spacing.lg, vertical = Theme.spacing.md),
                shape = MaterialTheme.shapes.small,
            ) { Text(chrome.commonDone) }
        },
    )
}

/**
 * [text] as a QR code, its quiet zone included.
 * why: black on white in either theme — a scanner reads dark modules on a light ground.
 */
@Composable
private fun QrCode(text: String, description: String, modifier: Modifier) {
    val modules = remember(text) {
        QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 2))
    }
    Canvas(modifier.background(Color.White).semantics { contentDescription = description }) {
        val cell = size.minDimension / modules.width
        // why: a hair over one cell, so neighbors overlap rather than leave seams between them.
        val dot = Size(cell + 0.5f, cell + 0.5f)
        for (y in 0 until modules.height) {
            for (x in 0 until modules.width) {
                if (modules[x, y]) drawRect(Color.Black, topLeft = Offset(x * cell, y * cell), size = dot)
            }
        }
    }
}

private val QR_SIZE = 224.dp
