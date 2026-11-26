package com.smp.droidready.data.device

import com.smp.droidready.domain.model.SpeechSettings
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.smp.droidready.domain.repository.Narration
import com.smp.droidready.domain.repository.Narrator
import com.smp.droidready.domain.repository.Passage
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * [Narrator] on Android's [TextToSpeech]. The engine is started on the first read, so
 * opening notes costs nothing. Call it from the main thread.
 */
class AndroidNarrator @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : Narrator {
    private val state = MutableStateFlow<Narration>(Narration.Idle)
    override val narration: StateFlow<Narration> = state.asStateFlow()

    private val main = Handler(Looper.getMainLooper())
    private val audio = context.getSystemService(AudioManager::class.java)
    private var engine: TextToSpeech? = null
    private var ready = false

    /** What to read once the engine is ready. */
    private var waiting = emptyList<Passage>()
    private var voice = SpeechSettings()

    // An engine keeps a speed or pitch once set. Going back to the phone's own needs a
    // new engine.
    private var speedSet = false
    private var pitchSet = false

    /** Tells the callbacks of the current read from those of one already stopped. */
    private var generation = 0
    private var lastUtterance = ""

    // A call, or another app starting to play, ends the reading.
    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        if (change < 0) stop()
    }

    override fun read(passages: List<Passage>, voice: SpeechSettings) {
        stop()
        if (passages.isEmpty()) return
        if (speedSet && voice.speed.rate == null || pitchSet && voice.pitch.pitch == null) {
            release()
        }
        this.voice = voice
        waiting = passages
        state.value = Narration.Reading()
        if (ready) speakWaiting() else if (engine == null) start()
    }

    override fun stop() {
        generation++
        waiting = emptyList()
        if (state.value !is Narration.Reading) return
        engine?.stop()
        abandonFocus()
        state.value = Narration.Idle
    }

    override fun release() {
        stop()
        engine?.shutdown()
        engine = null
        ready = false
        speedSet = false
        pitchSet = false
    }

    private fun start() {
        engine = TextToSpeech(context) { status ->
            // Posted, so that [engine] is set even if the engine answers at once.
            main.post { onEngineStarted(status) }
        }
    }

    private fun onEngineStarted(status: Int) {
        val speech = engine ?: return
        if (status != TextToSpeech.SUCCESS) {
            giveUp()
            return
        }
        speech.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )
        speech.setOnUtteranceProgressListener(listener)
        ready = true
        if (waiting.isNotEmpty()) speakWaiting()
    }

    private fun speakWaiting() {
        val speech = engine ?: return
        if (!applyVoice(speech)) {
            giveUp()
            return
        }
        val passages = waiting
        waiting = emptyList()
        requestFocus()
        val limit = TextToSpeech.getMaxSpeechInputLength()
        val utterances = passages.flatMap { passage ->
            splitForSpeech(passage.text, limit).mapIndexed { part, text ->
                "$generation:${passage.id}:$part" to text
            }
        }
        lastUtterance = utterances.last().first
        utterances.forEach { (id, text) ->
            if (speech.speak(text, TextToSpeech.QUEUE_ADD, null, id) != TextToSpeech.SUCCESS) {
                stop()
                state.value = Narration.Unavailable
                return
            }
        }
    }

    /** False if the engine can't read English at all. */
    private fun applyVoice(speech: TextToSpeech): Boolean {
        // The study content is written in English, whatever the phone's language is. An
        // accent the engine lacks falls back to American English.
        val english = speech.setLanguage(Locale("en", voice.accent.country)) >=
            TextToSpeech.LANG_AVAILABLE ||
            speech.setLanguage(Locale.US) >= TextToSpeech.LANG_AVAILABLE
        if (!english) return false
        voice.speed.rate?.let {
            speech.setSpeechRate(it)
            speedSet = true
        }
        voice.pitch.pitch?.let {
            speech.setPitch(it)
            pitchSet = true
        }
        return true
    }

    private fun giveUp() {
        val wanted = state.value is Narration.Reading
        release()
        if (wanted) state.value = Narration.Unavailable
    }

    // The engine calls these on its own thread.
    private val listener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String) {
            main.post {
                val (read, passage) = utteranceId.split(':')
                if (read.toInt() == generation) state.value = Narration.Reading(passage.toInt())
            }
        }

        override fun onDone(utteranceId: String) {
            main.post { if (utteranceId == lastUtterance) stop() }
        }

        @Deprecated("Required by the base class")
        override fun onError(utteranceId: String) {
            main.post { if (utteranceId.substringBefore(':').toInt() == generation) stop() }
        }
    }

    // The newer request API needs Android 8, and this one still works there.
    @Suppress("DEPRECATION")
    private fun requestFocus() {
        audio.requestAudioFocus(
            focusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT,
        )
    }

    @Suppress("DEPRECATION")
    private fun abandonFocus() {
        audio.abandonAudioFocus(focusListener)
    }
}
