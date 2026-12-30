package dev.zameel.speaknib

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.math.abs
import kotlin.math.sqrt

/** One dictation: from the microphone, through the engine, to text. [on] is called on the main thread. */
class Dictation(private val on: Listener, private val app: String? = null, private val search: Boolean = false) {
    interface Listener {
        /** 0..1 */
        fun level(v: Float)
        fun text(done: String, open: String)
        /** The end. Null: nothing was said. */
        fun said(text: String?, seconds: Float)
        fun failed(why: String)
    }

    private val main = Handler(Looper.getMainLooper())
    private val heard = LinkedBlockingQueue<FloatArray>()
    @Volatile private var stopping = false
    @Volatile private var cancelled = false
    /** Nobody takes the audio. */
    private var deaf = false

    /** Writes what was said. */
    fun finish() { stopping = true }

    fun cancel() { cancelled = true; stopping = true }

    private fun tell(what: () -> Unit) = main.post { if (!cancelled) what() }

    @SuppressLint("MissingPermission") // asked by start()
    private fun record() {
        val chunk = FloatArray(RATE / 25)
        val mic = AudioRecord.Builder()
            .setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION)
            .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_FLOAT).setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_IN_MONO).build())
            .setBufferSizeInBytes(RATE * 4)
            .build()
        try {
            mic.startRecording()
            // people let go on their last syllable
            var tail = RATE / 4
            var total = 0
            var loudest = 0f
            val rehearsed = Rehearsal.audio(Store.dir)
            while (!cancelled && tail > 0 && total < LONGEST * RATE) {
                val n = mic.read(chunk, 0, chunk.size, AudioRecord.READ_BLOCKING)
                if (n <= 0) break
                rehearsed?.let { r -> for (i in 0 until n) chunk[i] = r.getOrElse(total + i) { 0.0001f } }
                if (!deaf) heard += chunk.copyOf(n)
                total += n
                if (stopping) tail -= n
                var peak = 0f
                for (i in 0 until n) peak = maxOf(peak, abs(chunk[i]))
                // against the loudest of the last seconds, so that a quiet voice moves the wave too, and a quiet room doesn't
                loudest = maxOf(peak, loudest * 0.992f, 0.02f)
                val v = ((peak - 0.003f) / loudest).coerceIn(0f, 1f)
                tell { on.level(sqrt(v)) }
            }
        } finally {
            mic.release()
            heard += FloatArray(0)
        }
    }

    private fun run(languages: List<Language>) {
        thread(name = "microphone") {
            try { record() } catch (e: Exception) { tell { on.failed("The microphone isn't available.") }; cancelled = true }
        }
        thread(name = "dictation") {
            var samples = 0
            var peak = 0f
            var rest = FloatArray(0)
            val io = object : Engine.Io {
                override fun read(into: FloatArray): Int {
                    while (rest.isEmpty()) {
                        if (cancelled) return Engine.CANCEL
                        rest = heard.poll(100, TimeUnit.MILLISECONDS) ?: continue
                        if (rest.isEmpty()) return Engine.END
                    }
                    val n = minOf(into.size, rest.size)
                    rest.copyInto(into, 0, 0, n)
                    rest = rest.copyOfRange(n, rest.size)
                    samples += n
                    for (i in 0 until n) peak = maxOf(peak, abs(into[i]))
                    return n
                }

                override fun text(done: String, open: String) { tell { on.text(done, open) } }
            }
            try {
                val text = Engine.dictate(languages, Store.names(), io)?.let { Store.finish(it.trim(), app, search) }
                tell {
                    // a microphone always has some noise: exact zeros mean the system withheld it
                    if (text.isNullOrEmpty() && peak == 0f) on.failed("The microphone gave only silence. Is another app using it?")
                    else on.said(text?.ifEmpty { null }, samples / RATE.toFloat())
                }
            } catch (e: Exception) {
                android.util.Log.e("Speaknib", "dictation", e)
                tell { on.failed("Something went wrong. Try again.") }
            }
        }
    }

    companion object {
        const val RATE = 16_000
        /** Seconds. */
        const val LONGEST = 600

        /** What stands in the way of dictating, if anything does. */
        fun blocked(c: Context) = when {
            c.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED -> "Open Speaknib to allow the microphone."
            usable().isEmpty() -> if (Models.progress.isEmpty()) "Open Speaknib to download a language." else "Your language is still downloading."
            else -> null
        }

        /** [app]: the one it goes to. */
        fun start(on: Listener, app: String? = null, search: Boolean = false) = Dictation(on, app, search).also { it.run(usable()) }

        private fun usable() = Store.languages.filter { Models.ready[it.model] == true }

        /** Only the loudness, to check the microphone. Returns how to stop. */
        fun listen(level: (Float) -> Unit): () -> Unit {
            val d = Dictation(object : Listener {
                override fun level(v: Float) = level(v)
                override fun text(done: String, open: String) {}
                override fun said(text: String?, seconds: Float) {}
                override fun failed(why: String) {}
            })
            d.deaf = true
            thread(name = "microphone") { try { d.record() } catch (e: Exception) { android.util.Log.e("Speaknib", "microphone", e) } }
            return d::cancel
        }

        fun warm() {
            val first = usable().firstOrNull() ?: return
            thread(name = "warm") { try { Engine.load(first.model) } catch (e: Exception) { android.util.Log.e("Speaknib", "load", e) } }
        }
    }
}
