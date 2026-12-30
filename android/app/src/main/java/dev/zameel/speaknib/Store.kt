package dev.zameel.speaknib

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.provider.ContactsContract
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.BreakIterator
import java.time.LocalDate
import kotlin.concurrent.thread

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Models.init(this)
        Store.init(this)
        Dictation.warm()
    }
}

class Said(val at: Long, val text: String)

/** [write] is what to spell. [heard]: what the engine writes instead, if leaning towards the word is not enough. */
data class Entry(val write: String, val heard: String, val snippet: Boolean = false)

/** How dictated text looks, by the kind of app it goes to. */
enum class Style(val title: String, val hint: String) {
    FORMAL("Formal", "Caps and punctuation"), CASUAL("Casual", "Caps, no full stop at the end"), LOW("Very casual", "no caps, no full stop at the end");

    fun apply(t: String): String {
        if (this == FORMAL) return t
        val open = if (t.endsWith('.') && !t.endsWith("..")) t.dropLast(1) else if (t.endsWith('。') || t.endsWith('।')) t.dropLast(1) else t
        return if (this == LOW) open.lowercase() else open
    }
}

enum class Kind(val title: String, val apps: String, private vararg val packages: String) {
    CHAT("Personal", "WhatsApp, Telegram, Messages", "whatsapp", "telegram", "messag", "messenger", "facebook.orca", "instagram", "signal", "snapchat", "discord", ".mms"),
    WORK("Work", "Slack, Teams, Notion", "slack", ".teams", "notion", "linear", "atlassian", "asana"),
    MAIL("Email", "Gmail, Outlook", "android.gm", "outlook", "mail"),
    OTHER("Other", "Notes, browsers and the rest");

    companion object {
        fun of(app: String?) = entries.firstOrNull { k -> app != null && k.packages.any { it in app } } ?: OTHER
    }
}

/** Everything the app remembers. It is all in the app's own folder and excluded from backups. */
object Store {
    private lateinit var prefs: SharedPreferences
    lateinit var dir: File; private set

    var onboarded by mutableStateOf(false); private set
    var languages by mutableStateOf(listOf<Language>()); private set
    var size by mutableStateOf(1f); private set
    var keep by mutableStateOf(true); private set
    /** Null: as the phone is. */
    var dark by mutableStateOf<Boolean?>(null); private set
    var opacity by mutableStateOf(1f); private set
    var shrink by mutableStateOf(false); private set
    var dot by mutableStateOf(false); private set
    var shrinkInSearch by mutableStateOf(false); private set
    var styles by mutableStateOf(mapOf<Kind, Style>()); private set
    var words by mutableStateOf(0); private set
    var seconds by mutableStateOf(0f); private set
    var streak by mutableStateOf(0); private set
    /** Words by day (since 1970), for the last week. */
    private var days by mutableStateOf(mapOf<Long, Int>())
    /** The last seven days, today last. */
    fun week() = LocalDate.now().let { t -> (6L downTo 0L).map { t.minusDays(it) } }.map { it to (days[it.toEpochDay()] ?: 0) }
    /** Minutes that typing would have taken longer: people type about 36 words a minute on a phone (Palin et al., 2019). */
    val saved get() = (words / 36f - seconds / 60f).toInt()
    var contacts by mutableStateOf(listOf<String>()); private set
    val entries = mutableStateListOf<Entry>()
    val said = mutableStateListOf<Said>()

    fun init(app: Context) {
        prefs = app.getSharedPreferences("settings", Context.MODE_PRIVATE)
        dir = app.noBackupFilesDir
        onboarded = prefs.getBoolean("onboarded", false)
        languages = prefs.getString("languages", "")!!.lines().mapNotNull { l -> l.split('\t').takeIf { it.size == 2 }?.let { Language(it[0], it[1]) } }
            .filter { l -> Models.all.any { it.file == l.model && l.lang in it.langs } }
        size = prefs.getFloat("size", 1f)
        keep = prefs.getBoolean("keep", true)
        dark = if ("dark" in prefs) prefs.getBoolean("dark", false) else null
        opacity = prefs.getFloat("opacity", 1f)
        shrink = prefs.getBoolean("shrink", false)
        dot = prefs.getBoolean("dot", false)
        shrinkInSearch = prefs.getBoolean("search", false)
        styles = Kind.entries.associateWith { k -> Style.entries.firstOrNull { it.name == prefs.getString("style.$k", null) } ?: Style.FORMAL }
        words = prefs.getInt("words", 0)
        seconds = prefs.getFloat("seconds", 0f)
        days = (prefs.getString("days", null) ?: "").split(' ').mapNotNull { d -> d.split(':').takeIf { it.size == 2 }?.let { it[0].toLong() to it[1].toInt() } }.toMap()
        // a day without dictating ends it
        streak = if (prefs.getLong("day", 0) >= LocalDate.now().toEpochDay() - 1) prefs.getInt("streak", 0) else 0
        contacts = read("contacts.json").let { a -> List(a.length()) { a.getString(it) } }
        entries += read("words.json").let { a -> List(a.length()) { a.getJSONObject(it) }.map { Entry(it.getString("write"), it.optString("heard"), it.optBoolean("snippet")) } }
        said += read("said.json").let { a -> List(a.length()) { a.getJSONObject(it) }.map { Said(it.getLong("at"), it.getString("text")) } }
    }

    fun finishOnboarding() { onboarded = true; prefs.edit().putBoolean("onboarded", true).apply() }
    fun resize(to: Float) { size = to; prefs.edit().putFloat("size", to).apply() }

    fun dark(on: Boolean?) { dark = on; prefs.edit().apply { if (on == null) remove("dark") else putBoolean("dark", on) }.apply() }
    fun fade(to: Float) { opacity = to; prefs.edit().putFloat("opacity", to).apply() }
    fun shrink(on: Boolean) { shrink = on; prefs.edit().putBoolean("shrink", on).apply() }
    fun dot(on: Boolean) { dot = on; prefs.edit().putBoolean("dot", on).apply() }
    fun shrinkInSearch(on: Boolean) { shrinkInSearch = on; prefs.edit().putBoolean("search", on).apply() }
    fun style(k: Kind, s: Style) { styles = styles + (k to s); prefs.edit().putString("style.$k", s.name).apply() }

    fun toggle(l: Language) {
        languages = if (l in languages) languages - l else languages + l
        prefs.edit().putString("languages", languages.joinToString("\n") { "${it.model}\t${it.lang}" }).apply()
    }

    fun keepSaid(on: Boolean) {
        keep = on
        prefs.edit().putBoolean("keep", on).apply()
        if (!on) clearSaid()
    }

    fun clearSaid() { said.clear(); write("said.json", JSONArray()) }
    fun forget(s: Said) { said.remove(s); writeSaid() }

    fun add(e: Entry) { entries.removeAll { it.write == e.write && it.heard == e.heard }; entries.add(0, e); writeEntries() }
    fun remove(e: Entry) { entries.remove(e); writeEntries() }

    /** Counts a dictation, and keeps its text unless the field asked not to. */
    fun note(text: String, took: Float, private: Boolean) {
        val it = BreakIterator.getWordInstance().apply { setText(text) }
        var n = 0
        var from = it.first()
        while (true) {
            val to = it.next()
            if (to == BreakIterator.DONE) break
            if (text.substring(from, to).any(Char::isLetterOrDigit)) n++
            from = to
        }
        words += n
        seconds += took
        val today = LocalDate.now().toEpochDay()
        days = (days + (today to (days[today] ?: 0) + n)).filterKeys { it > today - 7 }
        val day = prefs.getLong("day", 0)
        streak = if (day == today) maxOf(streak, 1) else if (day == today - 1) streak + 1 else 1
        prefs.edit().putInt("words", words).putFloat("seconds", seconds).putInt("streak", streak).putLong("day", today).putString("days", days.entries.joinToString(" ") { "${it.key}:${it.value}" }).apply()
        if (keep && !private) {
            said.add(0, Said(System.currentTimeMillis(), text))
            if (said.size > 300) said.removeRange(300, said.size)
            writeSaid()
        }
    }

    /** Reads the names in the contacts, once: no numbers, addresses or anything else. */
    fun readContacts(app: Context) = thread(name = "contacts") {
        val names = sortedSetOf<String>()
        app.contentResolver.query(ContactsContract.Contacts.CONTENT_URI, arrayOf(ContactsContract.Contacts.DISPLAY_NAME_PRIMARY), null, null, null)?.use {
            while (it.moveToNext()) it.getString(0)?.let { n -> if ('@' !in n && n.any(Char::isLetter)) names += n }
        }
        contacts = names.toList()
        write("contacts.json", JSONArray(contacts))
    }

    fun removeContact(name: String) { contacts = contacts - name; write("contacts.json", JSONArray(contacts)) }
    fun forgetContacts() { contacts = emptyList(); write("contacts.json", JSONArray()) }

    /** What the engine should lean towards. */
    fun names() = entries.filter { !it.snippet }.map { it.write } + contacts

    /** The style of the app it goes to, and then the user's own spellings and snippets, which stay as they were written. */
    fun finish(text: String, app: String?, search: Boolean = false): String {
        val style = styles[Kind.of(app)] ?: Style.FORMAL
        // nobody searches with a full stop
        val styled = (if (search && style == Style.FORMAL) Style.CASUAL else style).apply(text)
        return entries.filter { it.heard.isNotBlank() }.sortedByDescending { it.heard.length }.fold(styled) { t, e ->
            // however the engine punctuates between the words
            val heard = e.heard.trim().split(Regex("\\s+")).joinToString("[\\s,.]+") { Regex.escape(it) }
            Regex("(?<![\\p{L}\\p{N}])$heard(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE).replace(t) { e.write }
        }
    }

    private fun writeSaid() = write("said.json", JSONArray(said.map { JSONObject().put("at", it.at).put("text", it.text) }))
    private fun writeEntries() = write("words.json", JSONArray(entries.map { JSONObject().put("write", it.write).put("heard", it.heard).put("snippet", it.snippet) }))

    private fun read(name: String) = try { JSONArray(File(dir, name).readText()) } catch (_: Exception) { JSONArray() }

    @Synchronized
    private fun write(name: String, a: JSONArray) {
        val part = File(dir, "$name.part")
        part.writeText(a.toString())
        part.renameTo(File(dir, name))
    }
}
