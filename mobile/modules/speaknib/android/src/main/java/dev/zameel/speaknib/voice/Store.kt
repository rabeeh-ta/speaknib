package dev.zameel.speaknib.voice

import android.content.Context
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.DigestInputStream
import java.security.MessageDigest
import java.util.zip.GZIPInputStream

/** The downloaded languages and the chosen one. On disk, because the voice button works while the app is closed. */
internal class Store(context: Context) {
  private val dir = File(context.noBackupFilesDir, "models")
  val prefs = context.getSharedPreferences("speaknib", Context.MODE_PRIVATE)!!

  val model get() = prefs.getString("model", null)
  val lang get() = prefs.getString("lang", null)

  fun file(name: String): File {
    require(Regex("[a-z-]+\\.tzf").matches(name)) { "Unknown model: $name" }
    return File(dir, name)
  }

  fun downloaded() = dir.list { _, n -> n.endsWith(".tzf") }?.toList() ?: emptyList()

  /** Every language the person speaks, as model to language, downloaded or not. */
  var languages: List<Pair<String, String>>
    get() = prefs.getString("languages", null)?.lines()?.filter { it.isNotEmpty() }?.map { it.substringBefore('|') to it.substringAfter('|') }
      ?: listOfNotNull(model?.let { m -> lang?.let { m to it } })
    set(all) = prefs.edit().putString("languages", all.joinToString("\n") { "${it.first}|${it.second}" }).apply()

  fun choose(model: String, lang: String) {
    if (model to lang !in languages) languages = languages + (model to lang)
    prefs.edit().putString("model", model).putString("lang", lang).apply()
  }

  /** The languages that the button can switch between. */
  fun ready() = languages.filter { file(it.first).isFile }

  fun next() {
    val all = ready()
    if (all.isEmpty()) return
    val (model, lang) = all[(all.indexOf(this.model to this.lang) + 1) % all.size]
    choose(model, lang)
  }

  /** Writes to a temporary file first, so a broken download never stays under the real name. */
  fun download(name: String, url: String, size: Long, sha256: String, progress: (Float) -> Unit) {
    val target = file(name)
    dir.mkdirs()
    val gz = File(dir, "$name.gz")
    val raw = File(dir, "$name.part")
    val http = URL(url).openConnection() as HttpURLConnection
    try {
      http.connectTimeout = 15_000
      http.readTimeout = 30_000
      if (http.responseCode != 200) throw IOException("Download failed: the server answered ${http.responseCode}.")
      val digest = MessageDigest.getInstance("SHA-256")
      DigestInputStream(http.inputStream, digest).use { from ->
        gz.outputStream().use { to ->
          val buf = ByteArray(256 shl 10)
          var done = 0L
          var shown = 0L
          while (true) {
            val n = from.read(buf)
            if (n < 0) break
            to.write(buf, 0, n)
            done += n
            if (done > size) break
            if (done - shown > size / 100) {
              shown = done
              progress(done.toFloat() / size)
            }
          }
        }
      }
      if (digest.digest().joinToString("") { "%02x".format(it) } != sha256) throw IOException("The download is damaged. Try again.")
      GZIPInputStream(gz.inputStream()).use { from -> raw.outputStream().use { from.copyTo(it) } }
      if (!raw.renameTo(target)) throw IOException("Could not save the language.")
    } finally {
      http.disconnect()
      gz.delete()
      raw.delete()
    }
  }
}
