package dev.zameel.speaknib

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.text.format.DateUtils
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            // the clock and the battery must stay readable on the page
            val dark = dark
            LaunchedEffect(dark) { SystemBarStyle.auto(0, 0) { dark }.let { enableEdgeToEdge(it, it) } }
            Crossfade(Store.onboarded) { if (it) Main() else Onboarding() }
        }
    }
}

/** Counts how often the page came back: what is changed in the system's settings shows then. */
@Composable
fun resumes(): Int {
    var n by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { n++ }
    return n
}

private enum class Page(val title: String) { HOME("Home"), DICTIONARY("Dictionary"), STYLE("Style"), SNIPPETS("Snippets"), SETTINGS("Settings") }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Main() {
    var page by rememberSaveable { mutableStateOf(Page.HOME) }
    BackHandler(page != Page.HOME) { page = Page.HOME }
    val typing = WindowInsets.isImeVisible
    Box(Modifier.fillMaxSize().background(colors.page).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))) {
        Crossfade(page, Modifier.fillMaxSize()) {
            when (it) {
                Page.HOME -> Home { page = Page.SETTINGS }
                Page.DICTIONARY -> Words(false)
                Page.STYLE -> Styles()
                Page.SNIPPETS -> Words(true)
                Page.SETTINGS -> SettingsPage { page = Page.HOME }
            }
        }
        // floats over the pages, and makes room for the keyboard
        if (!typing && page != Page.SETTINGS) Row(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(22.dp, 10.dp).widthIn(max = 460.dp).fillMaxWidth()
                .shadow(14.dp, RoundedCornerShape(33.dp), ambientColor = Color.Black.copy(0.5f), spotColor = Color.Black.copy(0.5f))
                .background(colors.sand, RoundedCornerShape(33.dp)).border(1.dp, colors.line, RoundedCornerShape(33.dp)).padding(5.dp),
        ) {
            for (p in Page.entries - Page.SETTINGS) {
                val on = p == page
                Column(
                    Modifier.weight(1f).height(56.dp).clip(CircleShape).background(if (on) Key else Color.Transparent).then(if (on) Modifier.border(1.5.dp, OnKey, CircleShape) else Modifier)
                        .selectable(on, remember { MutableInteractionSource() }, null, role = Role.Tab) { page = p },
                    Arrangement.Center, Alignment.CenterHorizontally,
                ) {
                    val ink = if (on) OnKey else colors.soft
                    Canvas(Modifier.size(20.dp)) { icon(p, ink) }
                    Box(Modifier.padding(horizontal = 6.dp)) { Fit(p.title, ink, 13.sp, on) }
                }
            }
        }
    }
}

/** Around a page: its end can scroll clear of the floating bar. */
@Composable
private fun room(more: Dp = 0.dp) = PaddingValues(22.dp, 26.dp, 22.dp, WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 104.dp + more)

private fun DrawScope.icon(p: Page, c: Color) {
    val w = 1.8.dp.toPx()
    val s = size.width
    fun line(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(c, Offset(x1 * s, y1 * s), Offset(x2 * s, y2 * s), w, StrokeCap.Round)
    when (p) {
        Page.HOME -> listOf(0.2f, 0.55f, 0.95f, 0.55f, 0.2f).forEachIndexed { i, h -> val x = 0.1f + i * 0.2f; line(x, 0.5f - h * 0.42f, x, 0.5f + h * 0.42f) }
        Page.DICTIONARY -> {
            drawRoundRect(c, Offset(s * 0.14f, s * 0.08f), Size(s * 0.72f, s * 0.84f), CornerRadius(s * 0.14f), Stroke(w))
            line(0.34f, 0.36f, 0.66f, 0.36f); line(0.34f, 0.6f, 0.54f, 0.6f)
        }
        Page.STYLE -> { line(0.06f, 0.16f, 0.66f, 0.16f); line(0.36f, 0.16f, 0.36f, 0.88f); line(0.58f, 0.46f, 0.96f, 0.46f); line(0.77f, 0.46f, 0.77f, 0.88f) }
        Page.SNIPPETS -> {
            line(0.2f, 0.06f, 0.66f, 0.68f); line(0.8f, 0.06f, 0.34f, 0.68f)
            drawCircle(c, s * 0.14f, Offset(s * 0.24f, s * 0.8f), style = Stroke(w)); drawCircle(c, s * 0.14f, Offset(s * 0.76f, s * 0.8f), style = Stroke(w))
        }
        Page.SETTINGS -> {
            line(0.06f, 0.3f, 0.94f, 0.3f); line(0.06f, 0.72f, 0.94f, 0.72f)
            drawCircle(c, s * 0.13f, Offset(s * 0.66f, s * 0.3f)); drawCircle(c, s * 0.13f, Offset(s * 0.34f, s * 0.72f))
        }
    }
}

@Composable
private fun Home(settings: () -> Unit) {
    val c = LocalContext.current
    val (mic, askMic) = permission(Manifest.permission.RECORD_AUDIO)
    var opened by remember { mutableStateOf<Said?>(null) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = room(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Title("Talk anywhere\nyou can type", Modifier.weight(1f), size = 38.sp, fit = true); Row { LookKey(color = colors.ink); IconKey("Settings", settings) { icon(Page.SETTINGS, it) } } }
            Spacer(Modifier.height(10.dp))
        }
        item {
            val loading = Models.progress.values.minOrNull()
            val failed = Models.failed.entries.firstOrNull()
            when {
                !mic -> Notice("The microphone is off", "Speaknib can't hear you without it.", "Allow it", askMic)
                !BubbleService.running -> Notice("The bubble is off", "Turn on Speaknib bubble in Accessibility settings to dictate in other apps.", "Open settings") { openAccessibility(c) }
                loading != null || failed != null -> Downloads()
                Store.languages.none { Models.ready[it.model] == true } -> Notice("No language yet", "Choose the languages you speak.", "Choose", settings)
                BubbleService.restUntil > android.os.SystemClock.elapsedRealtime() -> Notice("The bubble is resting", "It comes back by itself after 10 minutes.", "Bring it back") { BubbleService.wake() }
                else -> Column(Modifier.fillMaxWidth().background(Key, RoundedCornerShape(26.dp)).padding(20.dp)) {
                    BigWave(Modifier.fillMaxWidth().height(84.dp), bars = 21, tones = intArrayOf(0xFFE8E8F8.toInt(), 0xFFB9B8E2.toInt(), 0xFF7D7AC4.toInt()))
                    Text("Ready, even offline", Modifier.padding(top = 14.dp), OnKey, bold = true)
                    Text("Open any text field, then tap the bubble, or hold it while you talk.", Modifier.padding(top = 4.dp), OnKey)
                }
            }
        }
        if (Store.words > 0) item {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
                Stat("%,d".format(Store.words), "words")
                Stat(if (Store.seconds > 0) "${(Store.words * 60 / Store.seconds).toInt()}" else "0", "a minute")
                Stat("${Store.streak}", if (Store.streak == 1) "day" else "days in a row")
            }
        }
        if (Store.words > 0) item { Week() }
        if (Store.said.isNotEmpty()) item { Label("what you said, only on this phone", Modifier.padding(top = 14.dp)) }
        else if (Store.keep) item { Text("What you dictate will be listed here, only on this phone.", Modifier.padding(top = 14.dp), colors.soft, 15.sp) }
        items(Store.said, { it.at }) { s ->
            val open = opened === s
            Card(Modifier.clip(RoundedCornerShape(22.dp)).clickable { opened = if (open) null else s }) {
                Label(if (System.currentTimeMillis() - s.at < 60_000) "just now" else DateUtils.getRelativeDateTimeString(c, s.at, DateUtils.MINUTE_IN_MILLIS, DateUtils.WEEK_IN_MILLIS, 0).toString())
                Text(s.text, Modifier.padding(top = 4.dp), size = 16.sp, maxLines = if (open) Int.MAX_VALUE else 3)
                if (open) Row(Modifier.padding(top = 12.dp), Arrangement.spacedBy(8.dp)) {
                    SmallKey("Copy") { c.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Speaknib", s.text)); opened = null }
                    SmallKey("Delete") { Store.forget(s) }
                }
            }
        }
    }
}

@Composable
private fun Notice(title: String, text: String, action: String, onClick: () -> Unit) = Card(color = colors.sand) {
    Text(title, bold = true)
    Text(text, Modifier.padding(top = 2.dp, bottom = 14.dp), colors.soft, 16.sp)
    BigKey(action, onClick = onClick)
}

@Composable
private fun RowScope.Stat(n: String, what: String) = Column(Modifier.weight(1f).background(colors.sand, RoundedCornerShape(20.dp)).padding(14.dp)) {
    Fit(n, colors.ink, 30.sp, font = Serif)
    // as tall as the others when its own caption is set smaller
    Box(Modifier.height(with(androidx.compose.ui.platform.LocalDensity.current) { 20.sp.toDp() }), Alignment.CenterStart) { Fit(what, colors.soft, 13.sp, font = Mono) }
}

/** Words a day, as the wave draws them. */
@Composable
private fun Week() = Card {
    val week = Store.week()
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val most = maxOf(week.maxOf { it.second }, 1)
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        Label("your week")
        if (Store.saved > 0) Label(if (Store.saved < 60) "${Store.saved} min saved" else "%.1f hours saved".format(Store.saved / 60f))
    }
    Row(Modifier.fillMaxWidth().padding(top = 14.dp)) {
        for ((day, n) in week) {
            val today = day == week.last().first
            val name = day.dayOfWeek.getDisplayName(java.time.format.TextStyle.NARROW_STANDALONE, locale)
            val full = day.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, locale)
            Column(Modifier.weight(1f).clearAndSetSemantics { contentDescription = "$full, $n words" }, Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) {
                val (base, bar) = colors.line to Color(if (today) 0xFF7D7AC4 else 0xFFB4B2DF)
                Text(if (n > 0) "%,d".format(n) else "", color = if (today) colors.ink else colors.soft, size = 13.sp, maxLines = 1)
                Canvas(Modifier.width(14.dp).height(64.dp)) {
                    val h = if (n == 0) size.width / 2 else maxOf(size.width, size.height * n / most)
                    drawRoundRect(if (n == 0) base else bar, Offset(0f, size.height - h), Size(size.width, h), CornerRadius(size.width / 2))
                }
                Text(name, color = if (today) colors.ink else colors.soft, size = 13.sp, bold = today)
            }
        }
    }
}

/** The dictionary, or the snippets: a list to search, and a key that adds to it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Words(snippets: Boolean) {
    var find by rememberSaveable { mutableStateOf("") }
    var adding by rememberSaveable { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Entry?>(null) }
    val c = LocalContext.current
    val (contacts, askContacts) = permission(Manifest.permission.READ_CONTACTS) { Store.readContacts(c.applicationContext) }
    fun found(vararg t: String) = t.any { it.contains(find.trim(), true) }
    val own = Store.entries.filter { it.snippet == snippets && found(it.write, it.heard) }
    val names = if (snippets) emptyList() else Store.contacts.filter { found(it) }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize().imePadding(), contentPadding = room(76.dp)) {
            item {
                Title(if (snippets) "Snippets" else "Dictionary")
                Text(if (snippets) "Say a few words, and Speaknib types something longer." else "Names and words Speaknib should spell your way.", Modifier.padding(top = 6.dp, bottom = 16.dp), colors.soft)
                Field(find, { find = it }, "Search")
                Spacer(Modifier.height(16.dp))
            }
            itemsIndexed(own, { _, e -> "own\n${e.write}\n${e.heard}" }) { i, e ->
                Line(i, own.size, { editing = e }) {
                    if (snippets) Label("“${e.heard}”")
                    Text(e.write, maxLines = 2)
                    if (!snippets && e.heard.isNotEmpty()) Label("instead of ${e.heard}")
                }
            }
            if (own.isEmpty()) item {
                Text(if (find.isNotBlank()) "Nothing found." else if (snippets) "Your snippets show up here." else "Your own words show up here.", Modifier.fillMaxWidth().padding(vertical = 26.dp), colors.soft, align = TextAlign.Center)
            }
            if (!snippets && Store.contacts.isEmpty() && find.isBlank()) item {
                Card(Modifier.padding(top = 18.dp)) {
                    Text("Names from your contacts", bold = true)
                    Text("Speaknib reads the names only, once, and keeps them on this phone.", Modifier.padding(top = 4.dp, bottom = 12.dp), colors.soft, 15.sp)
                    SmallKey("Add them") { if (contacts) Store.readContacts(c.applicationContext) else askContacts() }
                }
            }
            if (names.isNotEmpty()) item { Label("from your contacts, ${names.size}", Modifier.padding(top = 22.dp, bottom = 10.dp)) }
            itemsIndexed(names, { _, n -> "contact\n$n" }) { i, n ->
                Line(i, names.size) { Row(verticalAlignment = Alignment.CenterVertically) { Text(n, Modifier.weight(1f), maxLines = 1); Link("Remove") { Store.removeContact(n) } } }
            }
        }
        if (!WindowInsets.isImeVisible) Box(
            Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 22.dp, bottom = 92.dp).size(60.dp).shadow(10.dp, CircleShape).background(colors.ink, CircleShape)
                .clickable(remember { MutableInteractionSource() }, null, role = Role.Button) { adding = true }.semantics { contentDescription = "Add" },
            Alignment.Center,
        ) {
            val ink = colors.page
            Canvas(Modifier.size(22.dp)) {
                drawLine(ink, Offset(0f, center.y), Offset(size.width, center.y), 2.4.dp.toPx(), StrokeCap.Round)
                drawLine(ink, Offset(center.x, 0f), Offset(center.x, size.height), 2.4.dp.toPx(), StrokeCap.Round)
            }
        }
    }
    if (adding || editing != null) Editor(editing, snippets) { adding = false; editing = null }
}

/** One of the lines that make up a card together. */
@Composable
private fun Line(i: Int, of: Int, tap: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val top = if (i == 0) 20.dp else 0.dp
    val end = if (i == of - 1) 20.dp else 0.dp
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(top, top, end, end)).background(colors.card).then(if (tap != null) Modifier.clickable(onClick = tap) else Modifier)) {
        if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
        Column(Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(18.dp, 8.dp), Arrangement.Center, content = content)
    }
}

/** Slides up to add an entry, or to change one. */
@Composable
private fun Editor(old: Entry?, snippets: Boolean, close: () -> Unit) {
    var write by rememberSaveable { mutableStateOf(old?.write ?: "") }
    var heard by rememberSaveable { mutableStateOf(old?.heard ?: "") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Dialog(close, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null, onClick = close).statusBarsPadding().padding(top = 10.dp), Alignment.BottomCenter) {
            Column(
                Modifier.widthIn(max = 560.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp, 28.dp)).background(colors.page).clickable(remember { MutableInteractionSource() }, null) {}
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)).verticalScroll(rememberScrollState()).padding(22.dp),
                Arrangement.spacedBy(10.dp),
            ) {
                Title(if (old != null) "Change it" else if (snippets) "New snippet" else "New word", size = 28.sp)
                if (snippets) {
                    Field(heard, { heard = it }, "When I say", Modifier.focusRequester(focus))
                    Field(write, { write = it }, "Type this", lines = 2)
                } else {
                    Field(write, { write = it }, "Write it like this", Modifier.focusRequester(focus))
                    Field(heard, { heard = it }, "Instead of (optional)")
                }
                BigKey("Save", Modifier.padding(top = 6.dp), enabled = write.isNotBlank() && (!snippets || heard.isNotBlank())) {
                    old?.let(Store::remove)
                    Store.add(Entry(write.trim(), heard.trim(), snippets))
                    close()
                }
                if (old != null) Link("Delete", Modifier.align(Alignment.CenterHorizontally)) { Store.remove(old); close() }
            }
        }
    }
}

@Composable
private fun Styles() {
    var kind by rememberSaveable { mutableStateOf(Kind.CHAT) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(room()), Arrangement.spacedBy(12.dp)) {
        Title("Your style")
        Row(Modifier.fillMaxWidth().background(colors.sand, CircleShape).padding(4.dp)) {
            for (k in Kind.entries) {
                val on = k == kind
                Box(
                    Modifier.weight(1f).height(44.dp).clip(CircleShape).background(if (on) Key else Color.Transparent).then(if (on) Modifier.border(1.5.dp, OnKey, CircleShape) else Modifier)
                        .selectable(on, remember { MutableInteractionSource() }, null, role = Role.Tab) { kind = k },
                    Alignment.Center,
                ) { Box(Modifier.padding(horizontal = 8.dp)) { Fit(k.title, if (on) OnKey else colors.soft, 15.sp, on) } }
            }
        }
        Text("For ${kind.apps}.", Modifier.padding(bottom = 4.dp), colors.soft)
        for (s in Style.entries) {
            val on = Store.styles[kind] == s
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(if (on) Key else colors.card).border(1.5.dp, if (on) OnKey else colors.line, RoundedCornerShape(22.dp))
                    .selectable(on, role = Role.RadioButton) { Store.style(kind, s) }.padding(18.dp),
            ) {
                val ink = if (on) OnKey else colors.ink
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text(s.title, color = ink, size = 19.sp, bold = true); if (on) Tick(ink) }
                Text(s.hint, color = if (on) OnKey else colors.soft, size = 15.sp)
                Text(s.apply("Hey, are you free for lunch tomorrow? Let's do 12 if that works for you."), Modifier.padding(top = 12.dp), ink, 16.sp)
            }
        }
    }
}

@Composable
private fun SettingsPage(back: () -> Unit) {
    val c = LocalContext.current
    var choosing by rememberSaveable { mutableStateOf(false) }
    val (contacts, askContacts) = permission(Manifest.permission.READ_CONTACTS) { Store.readContacts(c.applicationContext) }
    if (choosing) {
        BackHandler { choosing = false }
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)).padding(22.dp, 26.dp, 22.dp, 14.dp)) {
            Title("Languages")
            Text("With several, Speaknib listens for which one you're speaking.", Modifier.padding(top = 8.dp, bottom = 14.dp), colors.soft)
            LanguageList(Modifier.weight(1f))
            val more = Store.languages.map { it.model }.distinct().filter { Models.ready[it] != true && it !in Models.progress }.sumOf { Models.of(it).size } / 1_000_000
            BigKey(if (Store.languages.isEmpty()) "Choose a language" else if (more > 0) "Download, $more MB" else "Done", Modifier.padding(top = 12.dp), Store.languages.isNotEmpty()) { Store.languages.forEach { Models.download(it.model) }; choosing = false }
        }
        return
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(room()), Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) { Back(back); Title("Settings", Modifier.padding(bottom = 6.dp)) }
        Card {
            Label("languages")
            for (l in Store.languages) Column(Modifier.padding(top = 8.dp)) {
                Text(l.name)
                val size = "${Models.of(l.model).size / 1_000_000} MB"
                val p = Models.progress[l.model]
                Label(if (p != null) "${(p * 100).toInt()}% of $size" else if (Models.ready[l.model] == true) "on this phone, $size" else "not downloaded")
            }
            SmallKey("Change", Modifier.padding(top = 12.dp)) { choosing = true }
        }
        Card {
            Label("look")
            Row(Modifier.padding(top = 12.dp), Arrangement.spacedBy(8.dp)) {
                for ((n, v) in listOf("System" to null, "Light" to false, "Dark" to true)) SmallKey(n, Modifier.weight(1f), Store.dark == v) { Store.dark(v) }
            }
        }
        Card {
            Label("bubble")
            Row(Modifier.padding(top = 12.dp), Arrangement.spacedBy(8.dp)) {
                for ((n, v) in listOf("S" to 0.72f, "M" to 0.86f, "L" to 1f, "XL" to 1.15f)) SmallKey(n, Modifier.weight(1f), Store.size == v) { Store.resize(v); BubbleService.resize() }
            }
            Label("see-through", Modifier.padding(top = 16.dp))
            Row(Modifier.padding(top = 10.dp), Arrangement.spacedBy(8.dp)) {
                for ((n, v) in listOf("No" to 1f, "A little" to 0.75f, "A lot" to 0.45f)) SmallKey(n, Modifier.weight(1f), Store.opacity == v) { Store.fade(v); BubbleService.resize() }
            }
            Spacer(Modifier.height(14.dp))
            Switch("Shrink when not in use", "After 5 seconds.", Store.shrink) { Store.shrink(it); BubbleService.resize() }
            Switch("Shrink in search fields", "Right away.", Store.shrinkInSearch) { Store.shrinkInSearch(it); BubbleService.resize() }
            if (Store.shrink || Store.shrinkInSearch) Switch("Shrink to a dot", "Smaller still.", Store.dot) { Store.dot(it); BubbleService.resize() }
            Text("Drag the bubble to move it, or to the top of the screen to hide it for 10 minutes.", Modifier.padding(top = 12.dp), colors.soft, 14.sp)
        }
        Card {
            Label("names from your contacts")
            Text(if (Store.contacts.isEmpty()) "Not used. Speaknib would read the names only, once, and keep them on this phone." else "${Store.contacts.size} names, kept on this phone.", Modifier.padding(top = 6.dp, bottom = 12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallKey(if (Store.contacts.isEmpty()) "Use them" else "Read again") { if (contacts) Store.readContacts(c.applicationContext) else askContacts() }
                if (Store.contacts.isNotEmpty()) SmallKey("Forget them") { Store.forgetContacts() }
            }
        }
        Card {
            Switch("Keep what I dictate", "In the list on the home page, only on this phone. Turning it off empties the list.", Store.keep, Store::keepSaid)
        }
        Card {
            Label("privacy")
            Text("Your voice, your words and your contacts stay on this phone. There is no login and there are no servers. It goes online only to download a language from Hugging Face.", Modifier.padding(top = 6.dp), size = 16.sp)
        }
        Text("Speaknib ${c.packageManager.getPackageInfo(c.packageName, 0).versionName}. Free and open source, Apache 2.0. Speech engine: tinyasr.", color = colors.soft, size = 14.sp)
    }
}
