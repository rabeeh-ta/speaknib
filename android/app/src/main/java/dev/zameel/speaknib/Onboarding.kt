package dev.zameel.speaknib

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import java.util.Locale

enum class Step(val part: Int) { HELLO(0), HOW(0), LANGUAGE(1), MICROPHONE(2), TAP(2), HOLD(2), CONTACTS(3), BUBBLE(4), READY(4) }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Onboarding() {
    var at by rememberSaveable { mutableStateOf(Step.HELLO) }
    val next = { if (at == Step.READY) Store.finishOnboarding() else at = Step.entries[at.ordinal + 1] }
    BackHandler(at != Step.HELLO) { at = Step.entries[at.ordinal - 1] }
    Column(Modifier.fillMaxSize().background(colors.page).safeDrawingPadding().padding(horizontal = 22.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 26.dp).semantics { contentDescription = "Step ${at.ordinal + 1} of ${Step.entries.size}" }, Arrangement.spacedBy(7.dp)) {
            val parts = Step.entries.groupBy { it.part }
            for ((part, steps) in parts) Progress(when { part < at.part -> 1f; part > at.part -> 0f; else -> (steps.indexOf(at) + 1f) / (steps.size + if (part == Step.READY.part) 0 else 1) }, Modifier.weight(1f))
        }
        if (at > Step.LANGUAGE && !WindowInsets.isImeVisible && (Models.progress.isNotEmpty() || Models.failed.isNotEmpty())) Downloads(Modifier.padding(bottom = 18.dp))
        AnimatedContent(at, Modifier.weight(1f), transitionSpec = {
            val way = if (targetState > initialState) 1 else -1
            slideInHorizontally(tween(320)) { it / 6 * way } + fadeIn(tween(260)) togetherWith fadeOut(tween(120))
        }) { step ->
            Column(Modifier.fillMaxSize()) {
                when (step) {
                    Step.HELLO -> Hello(next)
                    Step.HOW -> How(next)
                    Step.LANGUAGE -> Languages(next)
                    Step.MICROPHONE -> Microphone(next)
                    Step.TAP -> Practice(false, next)
                    Step.HOLD -> Practice(true, next)
                    Step.CONTACTS -> Contacts(next)
                    Step.BUBBLE -> Bubble(next)
                    Step.READY -> Ready(next)
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.Foot(content: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 12.dp), horizontalAlignment = Alignment.CenterHorizontally, content = content)

@Composable
private fun ColumnScope.Hello(next: () -> Unit) {
    Column(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(Key).padding(26.dp)) {
        Box(Modifier.fillMaxWidth()) { LookKey(Modifier.align(Alignment.TopEnd), OnKey) }
        androidx.compose.foundation.text.BasicText("Talk, and\nSpeaknib types\nin every app", style = androidx.compose.ui.text.TextStyle(OnKey, 42.sp, fontFamily = Serif, lineHeight = 46.sp, letterSpacing = (-0.6).sp))
        BigWave(Modifier.fillMaxWidth().weight(1f).padding(vertical = 18.dp), bars = 13, tones = intArrayOf(0xFFE8E8F8.toInt(), 0xFFB9B8E2.toInt(), 0xFF7D7AC4.toInt()))
        Label("no login, no servers", color = OnKey)
        Text("Your voice becomes text on this phone. Nothing you say leaves it.", Modifier.padding(top = 6.dp), OnKey)
    }
    Foot { BigKey("Next", onClick = next) }
}

@Composable
private fun ColumnScope.How(next: () -> Unit) {
    Title("How it works", Modifier.fillMaxWidth(), align = TextAlign.Center)
    Text("Use it in any app, with the bubble above your keyboard", Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 18.dp), colors.soft, align = TextAlign.Center)
    Demo(Modifier.weight(1f).fillMaxWidth())
    Foot { BigKey("Set it up", onClick = next) }
}

/** A chat in which the real bubble plays itself: tap, talk, done. */
@Composable
private fun Demo(modifier: Modifier) {
    val said = "Running ten minutes late, save me a seat!"
    var state by remember { mutableStateOf(BubbleView.State.IDLE) }
    var shown by remember { mutableIntStateOf(0) }
    var level by remember { mutableFloatStateOf(0f) }
    var typed by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf("tap the bubble") }
    LaunchedEffect(Unit) {
        while (true) {
            state = BubbleView.State.IDLE; shown = 0; typed = false; hint = "tap the bubble"
            delay(1500)
            state = BubbleView.State.HANDSFREE; hint = "talk"
            delay(500)
            while (shown < said.length) {
                level = 0.3f + 0.65f * Math.random().toFloat()
                shown = said.indexOf(' ', shown + 1).let { if (it < 0) said.length else it }
                delay(260)
            }
            level = 0f; hint = "tap the check"
            delay(1000)
            state = BubbleView.State.WRITING
            delay(500)
            state = BubbleView.State.DONE; typed = true; hint = "it's typed"
            delay(2600)
        }
    }
    Column(modifier.clip(RoundedCornerShape(30.dp)).background(Color(0xFF1D1B18)).padding(18.dp)) {
        Box(Modifier.background(Color(0xFF35322B), RoundedCornerShape(18.dp)).padding(16.dp, 10.dp)) { Text("Are you on your way?", color = Color(0xFFF6F1E2), size = 16.sp) }
        Spacer(Modifier.weight(1f))
        Box(Modifier.height(74.dp).fillMaxWidth()) {
            if (shown > 0 && !typed) Box(Modifier.align(Alignment.BottomEnd).widthIn(max = 270.dp).background(Color(0xFFFFFCF0), RoundedCornerShape(16.dp)).padding(14.dp, 8.dp)) { Text(said.take(shown), color = OnKey, size = 15.sp) }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Label(hint, color = Color(0xFFC3C2E6))
            AndroidView({ c -> BubbleView(c, Still) }, Modifier.size(270.dp, 78.dp).semantics { contentDescription = "The bubble" }) { it.isEnabled = false; it.show(state); it.level(level) }
        }
        Box(Modifier.fillMaxWidth().heightIn(min = 50.dp).background(Color(0xFF35322B), RoundedCornerShape(25.dp)).padding(18.dp, 12.dp)) {
            Text(if (typed) said else "Message", color = if (typed) Color(0xFFF6F1E2) else Color(0xFFA8A293), size = 16.sp)
        }
        Column(Modifier.padding(top = 12.dp), Arrangement.spacedBy(6.dp)) {
            for (keys in listOf(10, 9, 7)) Row(Modifier.fillMaxWidth().padding(horizontal = ((10 - keys) * 13).dp), Arrangement.spacedBy(5.dp)) {
                repeat(keys) { Box(Modifier.weight(1f).height(30.dp).background(Color(0xFF2B2822), RoundedCornerShape(6.dp))) }
            }
        }
    }
}

/** For a bubble that is only a picture. */
private object Still : BubbleView.Listener {
    override fun tapped() {}
    override fun held() {}
    override fun released() {}
    override fun cancel() {}
    override fun finish() {}
    override fun dragged(dx: Float, dy: Float, x: Float, y: Float) {}
    override fun dropped() {}
    override fun resized() {}
}

@Composable
private fun ColumnScope.Languages(next: () -> Unit) {
    // most people only need to agree
    LaunchedEffect(Unit) {
        if (Store.languages.isEmpty()) Models.languages().firstOrNull { it.lang.substringBefore('-') == Locale.getDefault().language }?.let(Store::toggle)
    }
    Title("What will you speak?")
    Text("Each language has its own small speech model. Speaknib downloads only yours, once, and then works offline.", Modifier.padding(top = 10.dp, bottom = 16.dp), colors.soft)
    LanguageList(Modifier.weight(1f))
    val picked = Store.languages
    val missing = picked.map { it.model }.distinct().filter { Models.ready[it] != true }
    Foot {
        BigKey(
            when {
                picked.isEmpty() -> "Choose a language"
                missing.isEmpty() || missing.all { it in Models.progress } -> "Next"
                else -> "Download, ${missing.sumOf { Models.of(it).size } / 1_000_000} MB"
            }, enabled = picked.isNotEmpty(),
        ) { missing.forEach(Models::download); next() }
    }
}

@Composable
fun LanguageList(modifier: Modifier) {
    var find by remember { mutableStateOf("") }
    val keyboard = androidx.compose.ui.platform.LocalFocusManager.current
    // the phone's own languages first, and what is already chosen; the order stays put while choosing
    val all = remember {
        val own = androidx.core.os.LocaleListCompat.getAdjustedDefault().let { l -> List(l.size()) { l[it]!!.language } } + Locale.getDefault().language
        Models.languages().sortedBy { l -> if (l in Store.languages) -1 else own.indexOf(l.lang.substringBefore('-')).let { if (it < 0) own.size else it } }
    }
    Column(modifier) {
        Field(find, { find = it }, "Search languages")
        LazyColumn(Modifier.fillMaxSize().padding(top = 12.dp).clip(RoundedCornerShape(18.dp)), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(all.filter { it.name.contains(find.trim(), true) }, { it.model + it.lang }) { l ->
                val on = l in Store.languages
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 54.dp).clip(RoundedCornerShape(18.dp)).background(if (on) Key else colors.card).border(1.5.dp, if (on) OnKey else colors.line, RoundedCornerShape(18.dp))
                        .toggleable(on, role = Role.Checkbox) { Store.toggle(l); keyboard.clearFocus() }.padding(18.dp, 12.dp),
                    Arrangement.SpaceBetween, Alignment.CenterVertically,
                ) {
                    Text(l.name, Modifier.weight(1f), color = if (on) OnKey else colors.ink)
                    val p = Models.progress[l.model]
                    Label(if (p != null) "${(p * 100).toInt()}%" else if (Models.ready[l.model] == true) "on this phone" else "${Models.of(l.model).size / 1_000_000} MB", Modifier.padding(end = if (on) 12.dp else 0.dp), if (on) OnKey else colors.soft)
                    if (on) Tick(OnKey)
                }
            }
        }
    }
}

@Composable
fun Tick(color: Color, modifier: Modifier = Modifier) = Canvas(modifier.size(18.dp)) {
    drawPath(Path().apply { moveTo(size.width * 0.08f, size.height * 0.55f); lineTo(size.width * 0.38f, size.height * 0.84f); lineTo(size.width * 0.94f, size.height * 0.2f) }, color, style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** Whether [permission] is given, and how to ask: the system asks twice, and after that only its settings can. */
@Composable
fun permission(permission: String, given: () -> Unit = {}): Pair<Boolean, () -> Unit> {
    val c = LocalContext.current
    val a = LocalActivity.current
    val seen = resumes()
    var asked by remember { mutableIntStateOf(0) }
    val on = remember(seen, asked) { c.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED }
    val ask = rememberLauncherForActivityResult(RequestPermission()) { ok ->
        asked++
        if (ok) given() else if (a?.shouldShowRequestPermissionRationale(permission) == false && asked > 1) appSettings(c)
    }
    return on to { ask.launch(permission) }
}

private fun appSettings(c: Context) = c.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", c.packageName, null)))

@Composable
private fun ColumnScope.Microphone(next: () -> Unit) {
    val (on, ask) = permission(Manifest.permission.RECORD_AUDIO)
    val level = if (on) micLevel() else null
    var heard by remember { mutableStateOf(false) }
    if (level != null && level > 0.3f) heard = true
    Title(if (heard) "Speaknib can hear you" else "Let Speaknib hear you")
    Text(if (!on) "It listens only after you tap or hold the bubble, and stops when you do." else if (heard) "Your microphone works." else "Say something, and watch the wave.", Modifier.padding(top = 10.dp), colors.soft)
    Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) { BigWave(Modifier.fillMaxWidth(0.86f).height(230.dp), level) }
    Foot { if (on) BigKey(if (heard) "Next" else "Continue anyway", onClick = next) else BigKey("Allow the microphone", onClick = ask) }
}

@Composable
private fun micLevel(): Float {
    var level by remember { mutableFloatStateOf(0f) }
    DisposableEffect(Unit) {
        val stop = Dictation.listen { level = it }
        onDispose(stop)
    }
    return level
}

@Composable
private fun ColumnScope.Contacts(next: () -> Unit) {
    val c = LocalContext.current
    val (on, ask) = permission(Manifest.permission.READ_CONTACTS) { Store.readContacts(c.applicationContext) }
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
        Title("Spell your people's names right")
        Text("Speech apps guess at names. If Speaknib knows who you know, it can write them the way you do.", Modifier.padding(top = 10.dp, bottom = 20.dp), colors.soft)
        Card {
            Label("without your contacts")
            Text("Tell Zamil I'm on my way", Modifier.padding(top = 4.dp, bottom = 16.dp), colors.soft, 19.sp)
            Label("with them")
            Text("Tell Zameel I'm on my way", Modifier.padding(top = 4.dp), size = 19.sp)
        }
        Column(Modifier.padding(top = 20.dp), Arrangement.spacedBy(12.dp)) {
            Point("Only names are read. No numbers, emails or photos.")
            Point("They are read once, and kept inside this app.")
            Point("Nothing is sent anywhere. No login, no servers.")
        }
    }
    Foot {
        if (on) BigKey(if (Store.contacts.isEmpty()) "Next" else "Next, with ${Store.contacts.size} names") { if (Store.contacts.isEmpty()) Store.readContacts(c.applicationContext); next() }
        else { BigKey("Use my contacts' names", onClick = ask); Link("Not now", onClick = next) }
    }
}

@Composable
private fun Point(text: String) = Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { Tick(Color(0xFF7D7AC4), Modifier.padding(top = 3.dp)); Text(text, size = 16.sp) }

/** The bubble's own switch where the phone lets apps open that, else the list it is in. */
fun openAccessibility(c: Context) {
    val me = ComponentName(c, BubbleService::class.java).flattenToString()
    val own = Intent("android.settings.ACCESSIBILITY_DETAILS_SETTINGS").putExtra(Intent.EXTRA_COMPONENT_NAME, me)
    // many phones scroll to this row and highlight it
    val list = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).putExtra(":settings:fragment_args_key", me)
        .putExtra(":settings:show_fragment_args", Bundle().apply { putString(":settings:fragment_args_key", me) })
    try { c.startActivity(own) } catch (_: Exception) { c.startActivity(list) }
}

@Composable
private fun ColumnScope.Bubble(next: () -> Unit) {
    val c = LocalContext.current
    val on = BubbleService.running
    // turned on: come back by itself, there is nothing more to do over there
    LaunchedEffect(on) { if (on) c.startActivity(Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)) }
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
        Title(if (on) "The bubble is on" else "Let Speaknib type in your other apps")
        if (on) Text("It appears above the keyboard whenever you can type.", Modifier.padding(top = 10.dp, bottom = 20.dp), colors.soft)
        else Column(Modifier.padding(top = 18.dp, bottom = 22.dp), Arrangement.spacedBy(10.dp)) {
            Text("1. Find Downloaded apps. On some phones it is a page to open, or is called Installed apps."); Mock("Downloaded apps", null)
            Text("2. Tap this one"); Mock("Speaknib bubble", null)
            Text("3. Turn it on, and allow it"); Mock("On", true)
            Text("Leave the shortcut switch off.", color = colors.soft, size = 15.sp)
        }
        Label("what this access is for")
        Column(Modifier.padding(top = 12.dp), Arrangement.spacedBy(12.dp)) {
            Point("It sees that a text field and the keyboard are open, and which app they are in.")
            Point("When it types, it checks the one character before your cursor, to know if a space is due.")
            Point("It never reads your screen or what you type, and it stays away from password fields.")
        }
    }
    Foot {
        if (on) BigKey("Next", onClick = next)
        else { BigKey("Agree and open settings") { openAccessibility(c) }; Link("Not now", onClick = next) }
    }
}

/** A row as it looks in the system's settings. */
@Composable
private fun Mock(text: String, on: Boolean?) = Row(
    Modifier.padding(start = 20.dp).fillMaxWidth(0.86f).height(52.dp).background(colors.sand, RoundedCornerShape(14.dp)).padding(horizontal = 16.dp).clearAndSetSemantics {},
    Arrangement.SpaceBetween, Alignment.CenterVertically,
) {
    Text(text, size = 15.sp, bold = true)
    if (on == true) Box(Modifier.size(40.dp, 22.dp).background(Color(0xFF5B8C5A), CircleShape), Alignment.CenterEnd) { Box(Modifier.padding(3.dp).size(16.dp).background(Color.White, CircleShape)) }
}

/** The bubble, on this page only: it works before it is allowed into other apps. */
@Composable
private fun ColumnScope.Practice(hold: Boolean, next: () -> Unit) {
    var written by rememberSaveable { mutableStateOf("") }
    var state by remember { mutableStateOf(BubbleView.State.IDLE) }
    var live by remember { mutableStateOf("") }
    var note by remember { mutableStateOf<String?>(null) }
    var talked by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val c = LocalContext.current
    val loading = Models.progress.values.minOrNull()
    val blocked = Models.failed.entries.firstOrNull()
    val host = remember { arrayOfNulls<BubbleView>(1) }
    val lesson = remember {
        object : BubbleView.Listener, Dictation.Listener {
            var d: Dictation? = null
            fun begin(s: BubbleView.State) {
                note = Dictation.blocked(c)
                if (note != null || d != null) return
                live = ""; talked = false; state = s
                d = Dictation.start(this)
            }
            fun end(s: BubbleView.State) { d = null; live = ""; state = s }
            override fun tapped() { if (hold) note = "Keep holding while you talk" else begin(BubbleView.State.HANDSFREE) }
            override fun held() = begin(BubbleView.State.HOLDING)
            override fun released() = finish()
            override fun finish() { d?.let { state = BubbleView.State.WRITING; it.finish() } }
            override fun cancel() { d?.cancel(); end(BubbleView.State.IDLE) }
            override fun dragged(dx: Float, dy: Float, x: Float, y: Float) {}
            override fun dropped() {}
            override fun resized() {}
            override fun level(v: Float) { host[0]?.level(v) }
            override fun text(done: String, open: String) { live = listOf(done, open).filter { it.isNotEmpty() }.joinToString(" "); if (live.isNotEmpty()) talked = true }
            override fun failed(why: String) { end(BubbleView.State.IDLE); note = why }
            override fun said(text: String?, seconds: Float) {
                if (text == null) { end(BubbleView.State.IDLE); note = "Nothing heard. Try again, a little closer." }
                else { written = "$written $text".trim(); end(BubbleView.State.DONE) }
            }
        }
    }
    LaunchedEffect(Unit) { delay(420); focus.requestFocus() }
    LaunchedEffect(state) { if (state == BubbleView.State.DONE) { delay(1100); state = BubbleView.State.IDLE } }
    var shown by remember { mutableStateOf(TextFieldValue(written)) }
    LaunchedEffect(live, written) { val t = "$written $live".trim(); if (live.isNotEmpty() || t != shown.text.trim()) shown = TextFieldValue(t, TextRange(t.length)) }
    DisposableEffect(Unit) { BubbleService.practise(1); onDispose { BubbleService.practise(-1); lesson.d?.cancel() } }

    // gives way on small screens, so that the keyboard never covers the bubble or the way on
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
    Title(if (hold) "Or press and hold" else "Give it a try")
    Column(Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(colors.card).border(1.5.dp, colors.line, RoundedCornerShape(24.dp))) {
        Row(Modifier.fillMaxWidth().background(colors.sand).padding(18.dp, 11.dp), Arrangement.SpaceBetween) { Label(if (hold) "notes" else "message to Zameel") }
        Box(Modifier.fillMaxWidth().heightIn(min = 118.dp).padding(18.dp, 14.dp)) {
            androidx.compose.foundation.text.BasicTextField(
                shown, { if (live.isEmpty()) { written = it.text; shown = it } }, Modifier.fillMaxWidth().focusRequester(focus),
                textStyle = androidx.compose.ui.text.TextStyle(colors.ink, 18.sp, fontFamily = Body, lineHeight = 26.sp), cursorBrush = androidx.compose.ui.graphics.SolidColor(Color(0xFF7D7AC4)),
                decorationBox = { inner -> if (written.isEmpty() && live.isEmpty()) Text(if (hold) "Things to do today: buy groceries, go for a walk, call mom" else "Hey, are you free for lunch tomorrow?", color = colors.soft.copy(alpha = 0.6f), size = 18.sp); inner() },
            )
        }
    }
    }
    val done = written.isNotBlank() && state != BubbleView.State.HANDSFREE && state != BubbleView.State.HOLDING && state != BubbleView.State.WRITING
    Text(
        when {
            note != null && state == BubbleView.State.IDLE && loading == null && blocked == null -> note!!
            blocked != null -> blocked.value
            loading != null -> "Getting your language, ${(loading * 100).toInt()}%"
            state == BubbleView.State.WRITING -> "Writing…"
            state == BubbleView.State.HOLDING -> if (talked) "Let go when you're done" else "Say something!"
            state == BubbleView.State.HANDSFREE -> if (talked) "Tap the check when you're done" else "Say something!"
            done -> if (hold) "You've got it" else "Just like that"
            hold -> "Hold it while you talk"
            else -> "Tap the bubble"
        }, Modifier.fillMaxWidth().padding(end = 10.dp), size = 19.sp, align = TextAlign.End,
    )
    Box(Modifier.fillMaxWidth(), Alignment.CenterEnd) {
        if (state == BubbleView.State.IDLE && !done && loading == null && blocked == null) Rings(Modifier.size(84.dp))
        if (loading != null) Progress(loading, Modifier.padding(vertical = 38.dp))
        else if (blocked != null) SmallKey("Try again", Modifier.padding(vertical = 20.dp)) { Models.download(blocked.key) }
        else AndroidView({ v -> BubbleView(v, lesson).also { host[0] = it } }, Modifier.size(270.dp, 84.dp)) { it.show(state) }
    }
    Foot { if (done) BigKey("Next", onClick = next) else Link("Skip", onClick = next) }
}

/** Look here. */
@Composable
private fun Rings(modifier: Modifier) {
    val t by rememberInfiniteTransition().animateFloat(0f, 1f, infiniteRepeatable(tween(1700, easing = LinearEasing)))
    Canvas(modifier) {
        for (k in 0..1) {
            val p = (t + k * 0.5f) % 1f
            drawCircle(Color(0xFF9390CF).copy(alpha = 0.34f * (1 - p)), 26.dp.toPx() + 42.dp.toPx() * p)
        }
    }
}

@Composable
private fun ColumnScope.Ready(next: () -> Unit) {
    Column(Modifier.weight(1f).fillMaxWidth(), Arrangement.Center, Alignment.CenterHorizontally) {
        BigWave(Modifier.fillMaxWidth(0.8f).height(190.dp))
        Title("You're all set", Modifier.padding(top = 26.dp), 44.sp, TextAlign.Center)
        Text(
            if (BubbleService.running) "Open any app, tap where you'd type, and the bubble will be there." else "Turn on the bubble from the home page whenever you like.",
            Modifier.padding(top = 10.dp).fillMaxWidth(0.84f), colors.soft, align = TextAlign.Center,
        )
        Label("working offline, on this phone", Modifier.padding(top = 22.dp))
    }
    Foot { BigKey("Start using Speaknib", onClick = next) }
}
