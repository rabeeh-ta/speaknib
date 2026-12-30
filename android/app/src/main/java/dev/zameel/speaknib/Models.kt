package dev.zameel.speaknib

import android.content.Context
import androidx.compose.runtime.mutableStateMapOf
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.DigestInputStream
import java.security.MessageDigest
import java.util.zip.GZIPInputStream
import kotlin.concurrent.thread

data class Language(val model: String, val lang: String) {
    val name get() = Models.names[lang] ?: lang
}

class Model(val file: String, val langs: List<String>, val size: Long, val sha256: String)

/** The speech models: the desktop app's catalog, pinned to one revision, with checksums. The only thing here that uses the network. */
object Models {
    lateinit var all: List<Model>
    lateinit var names: Map<String, String>
    private lateinit var revision: String
    private lateinit var dir: File

    /** By model: how much of it is downloaded, 0..1. Only while it is. */
    val progress = mutableStateMapOf<String, Float>()
    val failed = mutableStateMapOf<String, String>()
    val ready = mutableStateMapOf<String, Boolean>()

    fun init(app: Context) {
        val text = { f: String -> app.assets.open(f).bufferedReader().use { it.readText() } }
        val catalog = JSONObject(text("catalog.json"))
        revision = catalog.getString("revision")
        all = catalog.getJSONArray("models").let { a ->
            List(a.length()) { a.getJSONObject(it) }.map { m ->
                val langs = m.getJSONArray("langs")
                Model(m.getString("file"), List(langs.length()) { langs.getString(it) }, m.getLong("size"), m.getString("sha256"))
            }
        }
        names = JSONObject(text("names.json")).let { n -> n.keys().asSequence().associateWith { n.getString(it) } }
        dir = File(app.noBackupFilesDir, "models").apply { mkdirs() }
        dir.listFiles { f -> f.name.endsWith(".part") }?.forEach { it.delete() }
        all.forEach { if (file(it.file).exists()) ready[it.file] = true }
    }

    fun file(model: String) = File(dir, model)
    fun of(model: String) = all.first { it.file == model }

    fun languages() = all.flatMap { m -> m.langs.map { Language(m.file, it) } }.sortedBy { it.name }

    fun download(model: String) {
        if (ready[model] == true || model in progress) return
        progress[model] = 0f
        failed.remove(model)
        thread(name = "download") {
            try {
                fetch(of(model))
                ready[model] = true
                Dictation.warm()
            } catch (e: IOException) {
                failed[model] = if (e is Damaged) "The download was damaged. Try again." else "Couldn't download. Check your connection and try again."
            } finally {
                progress.remove(model)
            }
        }
    }

    fun remove(model: String) {
        ready.remove(model)
        file(model).delete()
    }

    private class Damaged : IOException()

    private fun fetch(m: Model) {
        val part = File(dir, "${m.file}.part")
        val zipped = File(dir, "${m.file}.gz.part")
        try {
            val c = URL("https://huggingface.co/TelegramMessenger/TinyASR/resolve/$revision/models/${m.file}.gz").openConnection() as HttpURLConnection
            c.connectTimeout = 15_000
            c.readTimeout = 30_000
            if (c.responseCode != 200) throw IOException("HTTP ${c.responseCode}")
            val sha = MessageDigest.getInstance("SHA-256")
            DigestInputStream(c.inputStream, sha).use { from ->
                zipped.outputStream().use { to ->
                    val buf = ByteArray(1 shl 16)
                    var done = 0L
                    while (true) {
                        val n = from.read(buf)
                        if (n < 0) break
                        done += n
                        if (done > m.size) throw Damaged()
                        to.write(buf, 0, n)
                        progress[m.file] = done.toFloat() / m.size
                    }
                }
            }
            if (sha.digest().joinToString("") { "%02x".format(it) } != m.sha256) throw Damaged()
            GZIPInputStream(zipped.inputStream()).use { from -> part.outputStream().use { from.copyTo(it); it.fd.sync() } }
            // under its real name only when whole
            if (!part.renameTo(file(m.file))) throw IOException("rename")
        } finally {
            zipped.delete()
            part.delete()
        }
    }
}
