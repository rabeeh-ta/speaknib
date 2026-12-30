package dev.zameel.speaknib

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

class Palette(val page: Color, val sand: Color, val line: Color, val ink: Color, val soft: Color, val card: Color, val lavender: Color, val tones: IntArray)

private fun tones(vararg c: Long) = IntArray(c.size) { c[it].toInt() }

val Light = Palette(Color(0xFFFFFCF0), Color(0xFFF2ECDF), Color(0xFFE3DCCC), Color(0xFF1D1B18), Color(0xFF6D685E), Color(0xFFFFFFFF), Color(0xFFD9D9F2), tones(0xFFEBEAF8, 0xFFCFCEEB, 0xFFA5A3D6))
val Dark = Palette(Color(0xFF171611), Color(0xFF26241E), Color(0xFF3A372E), Color(0xFFF6F1E2), Color(0xFFA8A293), Color(0xFF201E19), Color(0xFF3B3963), tones(0xFF25243A, 0xFF46447A, 0xFFA9A7E0))

val dark @Composable @ReadOnlyComposable get() = Store.dark ?: isSystemInDarkTheme()
val colors @Composable @ReadOnlyComposable get() = if (dark) Dark else Light
/** On lavender or cream keys, which stay light in the dark. */
val OnKey = Color(0xFF1D1B18)
val Key = Color(0xFFD9D9F2)

val Serif = FontFamily(Font(R.font.serif, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400), FontVariation.Setting("opsz", 48f))))
val Mono = FontFamily(Font(R.font.mono))
val Body = FontFamily(
    Font(R.font.body, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.body, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
)

@Composable
fun Title(text: String, modifier: Modifier = Modifier, size: TextUnit = 36.sp, align: TextAlign = TextAlign.Start, fit: Boolean = false) =
    BasicText(text, modifier.semantics { heading() }, TextStyle(colors.ink, size, fontFamily = Serif, letterSpacing = (-0.015).em, lineHeight = 1.1.em, textAlign = align), softWrap = !fit, autoSize = if (fit) TextAutoSize.StepBased(16.sp, size) else null)

@Composable
fun Text(text: String, modifier: Modifier = Modifier, color: Color = colors.ink, size: TextUnit = 17.sp, bold: Boolean = false, align: TextAlign = TextAlign.Start, maxLines: Int = Int.MAX_VALUE) =
    BasicText(text, modifier, TextStyle(color, size, if (bold) FontWeight.SemiBold else FontWeight.Normal, fontFamily = Body, lineHeight = 1.42.em, textAlign = align), maxLines = maxLines, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)

@Composable
fun Label(text: String, modifier: Modifier = Modifier, color: Color = colors.soft) = BasicText(text, modifier, TextStyle(color, 13.sp, fontFamily = Mono))

/** One line, set smaller where it wouldn't fit: small screens, large text. */
@Composable
fun Fit(text: String, color: Color, size: TextUnit, bold: Boolean = false, font: FontFamily = Body) =
    BasicText(text, style = TextStyle(color, fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal, fontFamily = font, textAlign = TextAlign.Center), maxLines = 1, softWrap = false, autoSize = TextAutoSize.StepBased(7.sp, size))

/** The main thing to do on a page: a flat key with a hard edge that goes down when pressed. */
@Composable
fun BigKey(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val touch = remember { MutableInteractionSource() }
    val down by touch.collectIsPressedAsState()
    val drop by animateDpAsState(if (down || !enabled) 0.dp else 4.dp)
    val ink = if (dark) Color(0xFF000000) else OnKey
    Box(modifier.fillMaxWidth().height(62.dp).alpha(if (enabled) 1f else 0.45f).clickable(touch, null, enabled, role = Role.Button, onClick = onClick)) {
        Box(Modifier.fillMaxWidth().height(56.dp).offset(y = 4.dp).background(ink, CircleShape))
        Box(Modifier.fillMaxWidth().height(56.dp).offset(y = 4.dp - drop).background(Key, CircleShape).border(1.5.dp, ink, CircleShape), Alignment.Center) {
            Box(Modifier.padding(horizontal = 18.dp)) { Fit(text, OnKey, 17.sp, true) }
        }
    }
}

/** A quieter key, sand coloured. */
@Composable
fun SmallKey(text: String, modifier: Modifier = Modifier, on: Boolean = false, onClick: () -> Unit) =
    Box(modifier.heightIn(min = 44.dp).background(if (on) Key else colors.sand, CircleShape).then(if (on) Modifier.border(1.5.dp, OnKey, CircleShape) else Modifier).clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp), Alignment.Center) {
        Fit(text, if (on) OnKey else colors.ink, 15.sp)
    }

@Composable
fun Link(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) =
    Box(modifier.heightIn(min = 48.dp).clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = onClick).padding(horizontal = 12.dp), Alignment.Center) { Text(text, color = colors.soft, size = 16.sp) }

@Composable
fun Card(modifier: Modifier = Modifier, color: Color = colors.card, content: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxWidth().background(color, RoundedCornerShape(22.dp)).border(1.dp, colors.line, RoundedCornerShape(22.dp)).padding(18.dp), content = content)

@Composable
fun Switch(text: String, hint: String, on: Boolean, change: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().toggleable(on, remember { MutableInteractionSource() }, null, role = Role.Switch, onValueChange = change).padding(vertical = 4.dp),
    Arrangement.spacedBy(16.dp), Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f)) { Text(text); Text(hint, color = colors.soft, size = 14.sp) }
    val at by animateFloatAsState(if (on) 1f else 0f)
    Box(Modifier.size(52.dp, 30.dp).background(if (on) Key else colors.sand, CircleShape).border(1.5.dp, if (on) OnKey else colors.soft, CircleShape)) {
        Box(Modifier.offset(x = 5.dp + 22.dp * at, y = 5.dp).size(20.dp).background(if (on) OnKey else colors.soft, CircleShape))
    }
}

@Composable
fun Field(value: String, change: (String) -> Unit, hint: String, modifier: Modifier = Modifier, lines: Int = 1, size: TextUnit = 17.sp) =
    BasicTextField(
        value, change,
        modifier.fillMaxWidth().background(colors.card, RoundedCornerShape(18.dp)).border(1.5.dp, colors.line, RoundedCornerShape(18.dp)).padding(18.dp, 14.dp),
        textStyle = TextStyle(colors.ink, size, fontFamily = Body, lineHeight = 1.42.em), singleLine = lines == 1, minLines = lines,
        cursorBrush = SolidColor(Color(0xFF7D7AC4)), keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences),
        decorationBox = { inner -> Box { if (value.isEmpty()) Text(hint, color = colors.soft, size = size); inner() } },
    )

@Composable
fun Progress(done: Float, modifier: Modifier = Modifier) {
    val (track, bar) = colors.line to Color(0xFF9390CF)
    val at by animateFloatAsState(done)
    Canvas(modifier.fillMaxWidth().height(6.dp)) {
        drawRoundRect(track, cornerRadius = CornerRadius(size.height))
        if (at > 0) drawLine(bar, Offset(size.height / 2, size.height / 2), Offset(maxOf(size.height / 2, size.width * at - size.height / 2), size.height / 2), size.height, StrokeCap.Round)
    }
}

/** The big wave. Null [level]: it breathes by itself. */
@Composable
fun BigWave(modifier: Modifier = Modifier, level: Float? = null, working: Boolean = false, bars: Int = 12, tones: IntArray = colors.tones) {
    val wave = remember { Wave(bars) }
    var frame by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) { while (true) withFrameNanos { frame = it } }
    Canvas(modifier) {
        frame
        wave.mode = if (working) Wave.Mode.WORKING else if (level == null) Wave.Mode.REST else Wave.Mode.VOICE
        wave.hear(level ?: 0f)
        drawIntoCanvas { wave.draw(it.nativeCanvas, 0f, 0f, size.width, size.height, tones) }
    }
}

/** Light or dark: shows the one it goes to. */
@Composable
fun LookKey(modifier: Modifier = Modifier, color: Color) {
    val dark = dark
    Box(modifier.size(48.dp).clickable(remember { MutableInteractionSource() }, null, onClickLabel = if (dark) "Light mode" else "Dark mode", role = Role.Button) { Store.dark(!dark) }.semantics { contentDescription = if (dark) "Light mode" else "Dark mode" }, Alignment.Center) {
        Canvas(Modifier.size(24.dp)) {
            val r = size.width / 2
            if (dark) {
                drawCircle(color, r * 0.42f)
                repeat(8) { rotate(it * 45f) { drawLine(color, Offset(r, r * 0.04f), Offset(r, r * 0.28f), 2.dp.toPx(), StrokeCap.Round) } }
            } else drawPath(Path.combine(PathOperation.Difference, Path().apply { addOval(Rect(center, r * 0.84f)) }, Path().apply { addOval(Rect(Offset(r * 1.5f, r * 0.62f), r * 0.76f)) }), color)
        }
    }
}

/** The speech models on their way, or what stopped them. */
@Composable
fun Downloads(modifier: Modifier = Modifier) = Column(modifier, Arrangement.spacedBy(10.dp)) {
    for (model in (Models.progress.keys + Models.failed.keys).sorted()) Card {
        val names = Store.languages.filter { it.model == model }.joinToString { it.name }.ifEmpty { Models.of(model).file }
        val size = Models.of(model).size / 1_000_000
        val p = Models.progress[model]
        Text(names, bold = true)
        if (p != null) {
            Label("downloading speech model, ${(p * size).toInt()} of $size MB", Modifier.padding(top = 2.dp, bottom = 10.dp))
            Progress(p)
        } else {
            Text(Models.failed[model] ?: "", Modifier.padding(top = 2.dp, bottom = 10.dp), colors.soft, 15.sp)
            SmallKey("Try again") { Models.download(model) }
        }
    }
}

/** A drawing that is a key. */
@Composable
fun IconKey(name: String, onClick: () -> Unit, draw: androidx.compose.ui.graphics.drawscope.DrawScope.(Color) -> Unit) {
    val ink = colors.ink
    Box(Modifier.size(48.dp).clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = onClick).semantics { contentDescription = name }, Alignment.Center) {
        Canvas(Modifier.size(22.dp)) { draw(ink) }
    }
}

@Composable
fun Back(onClick: () -> Unit) = IconKey("Back", onClick) { c ->
    val (w, h) = size
    drawLine(c, Offset(w * 0.62f, h * 0.12f), Offset(w * 0.24f, h * 0.5f), 2.dp.toPx(), StrokeCap.Round)
    drawLine(c, Offset(w * 0.24f, h * 0.5f), Offset(w * 0.62f, h * 0.88f), 2.dp.toPx(), StrokeCap.Round)
}
