package net.spross.app.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import net.spross.app.AppModel
import net.spross.app.TurnFlow
import net.spross.app.audio.CueSounds
import net.spross.kern.session.ToneKind

/** How a verdict's cue sounds and feels on a turn, and the languages its fields are named in. Everything else under the card is [AnswerArea]. */

/**
 * What kern's verdict cue becomes on this platform: the chime [CueSounds] holds, and the
 * haptic under it where the tone taps ([ToneKind.taps]).
 */
fun View.cueTone(kind: ToneKind, sounds: CueSounds) {
    sounds.play(kind)
    if (!kind.taps) return
    // why: the expressive constant only exists from API 30 — an older device taps with the
    // long press it has always had rather than letting a miss pass unfelt.
    performHapticFeedback(
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.REJECT
        } else {
            HapticFeedbackConstants.LONG_PRESS
        },
    )
}
