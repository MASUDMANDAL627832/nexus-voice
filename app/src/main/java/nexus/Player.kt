package nexus

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.Locale

object Player {
    val status = MutableStateFlow("Idle")
    private val main = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var ready = false
    private var queue = listOf<String>()
    private var index = 0
    private var generation = 0
    private var paused = false
    lateinit var app: Context
    val prefs get() = app.getSharedPreferences("nexus", Context.MODE_PRIVATE)

    fun init(context: Context) {
        app = context.applicationContext
        if (tts != null) return
        tts = TextToSpeech(app) { result ->
            main.post {
                ready = result == TextToSpeech.SUCCESS
                if (!ready) { status.value = "Text-to-speech unavailable. Check phone settings."; tts = null }
                else {
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(id: String) {}
                        override fun onDone(id: String) { main.post { if (id == "$generation:$index") { index++; next() } } }
                        @Deprecated("Deprecated in Java")
                        override fun onError(id: String) { main.post { if (id == "$generation:$index") { index++; next() } } }
                    })
                    next()
                }
            }
        }
    }

    fun add(text: String) {
        val parts = if (prefs.getString("lang", "Auto") == "Auto") segments(text).flatMap { chunks(it) } else chunks(text)
        if (index >= queue.size) { queue = parts; index = 0; if (!paused) next() }
        else queue = queue + parts
    }

    private fun next() {
        val engine = tts ?: return
        if (!ready || paused) return
        val part = queue.getOrNull(index) ?: run { queue = emptyList(); index = 0; status.value = "Idle"; return }
        val mode = prefs.getString("lang", "Auto")
        val locale = if (mode == "Bengali" || (mode == "Auto" && isBengali(part))) Locale("bn", "BD") else Locale.US
        if (engine.setLanguage(locale) < TextToSpeech.LANG_AVAILABLE) {
            status.value = "No ${locale.displayLanguage} voice. Install it in Text-to-speech settings."
            android.widget.Toast.makeText(app, status.value, android.widget.Toast.LENGTH_LONG).show()
            index++; next(); return
        }
        engine.setSpeechRate(prefs.getFloat("speed", 1f))
        engine.setPitch(prefs.getFloat("pitch", 1f))
        status.value = "Speaking"
        engine.speak(part, TextToSpeech.QUEUE_FLUSH, null, "$generation:$index")
    }

    // Android TTS has no true pause: resume repeats the current chunk.
    fun pause() { paused = true; generation++; tts?.stop(); status.value = "Paused" }
    fun resume() { paused = false; generation++; next() }
    fun toggle() { if (paused) resume() else pause() }
    fun stop() { paused = false; generation++; queue = emptyList(); index = 0; tts?.stop(); status.value = "Idle" }
}
