package net.spross.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager

/**
 * Other audio ducked for as long as one word sounds (`docs/audio.md`):
 * `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK` lowers a podcast under the word and lets it back up when abandoned.
 * A loss is ignored, as a word is over before anything taking focus would be held up by it.
 */
class WordAudioFocus(context: Context) {

    private val manager =
        context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build(),
        )
        .setOnAudioFocusChangeListener { }
        .build()

    private var held = false

    fun take() {
        if (held) return
        held = manager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    fun release() {
        if (!held) return
        held = false
        manager.abandonAudioFocusRequest(request)
    }
}
