package dev.zameel.speaknib

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.InputMethod
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Intent
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.os.PersistableBundle
import android.os.SystemClock
import android.text.InputType
import android.text.SpannableStringBuilder
import android.text.style.ForegroundColorSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import android.view.animation.OvershootInterpolator
import android.view.inputmethod.EditorInfo
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.concurrent.thread
import kotlin.math.hypot

/**
 * Shows the bubble while a text field and the keyboard are open, and types into that field. It learns about the field the
 * way a keyboard does (its kind and its app) and never reads what is on the screen.
 */
class BubbleService : AccessibilityService(), BubbleView.Listener, Dictation.Listener {
    private val main = Handler(Looper.getMainLooper())
    private lateinit var windows: WindowManager
    private lateinit var bubble: BubbleView
    private lateinit var card: LinearLayout
    private lateinit var label: TextView
    private lateinit var words: TextView
    private lateinit var rest: TextView

    private var field: EditorInfo? = null
    private var dictation: Dictation? = null
    /** Where the words belong: the field that was open at the start. */
    private var target: EditorInfo? = null
    private var shown = false
    /** Bottom of the bubble's room: the top of the keyboard. */
    private var floor = 0
    private var y = -1
    private var drag: Pair<Float, Float>? = null
    private val dp get() = resources.displayMetrics.density
    private val screen: Rect get() = windows.maximumWindowMetrics.bounds

    private val place = params()
    private val cardPlace = params().apply { flags = flags or LayoutParams.FLAG_NOT_TOUCHABLE }
    private val restPlace = params().apply { flags = flags or LayoutParams.FLAG_NOT_TOUCHABLE }

    private fun params() = LayoutParams(
        LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_NOT_TOUCH_MODAL or LayoutParams.FLAG_LAYOUT_IN_SCREEN or LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT,
    ).apply {
        layoutInDisplayCutoutMode = LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        fitInsetsTypes = 0
    }

    override fun onServiceConnected() {
        windows = getSystemService(WindowManager::class.java)
        bubble = BubbleView(this, this)
        makeCard()
        makeRest()
        running = true
        instance = this
        refresh()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        running = false
        instance = null
        dictation?.cancel()
        hide()
        return super.onUnbind(intent)
    }

    override fun onCreateInputMethod() = object : InputMethod(this) {
        override fun onStartInput(attribute: EditorInfo, restarting: Boolean) {
            super.onStartInput(attribute, restarting)
            field = attribute
            later()
        }

        override fun onFinishInput() {
            super.onFinishInput()
            field = null
            later()
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = later()
    override fun onInterrupt() {}
    override fun onConfigurationChanged(newConfig: Configuration) { super.onConfigurationChanged(newConfig); y = -1; later() }

    private val look = Runnable { refresh() }
    private fun later() { main.removeCallbacks(look); main.postDelayed(look, 60) }

    /** Shows, moves or hides the bubble, after the keyboard and the field. */
    private fun refresh() {
        if (!running || drag != null) return
        val keyboard = getWindows().firstOrNull { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }?.let { w -> Rect().also(w::getBoundsInScreen) }
        val up = keyboard != null && keyboard.height() > 100 * dp
        if (dictation == null && bubble.state == BubbleView.State.IDLE && !(up && !practising && allowed(field) && SystemClock.elapsedRealtime() >= restUntil)) return hide()
        if (up) floor = keyboard.top
        if (floor == 0) floor = screen.height() * 2 / 3
        fit()
        if (!shown) {
            shown = true
            windows.addView(bubble, place)
            bubble.scaleX = 0.6f; bubble.scaleY = 0.6f; bubble.alpha = 0f
            bubble.animate().scaleX(1f).scaleY(1f).alpha(Store.opacity).setDuration(220).setInterpolator(OvershootInterpolator(1.6f)).start()
        }
        idle()
    }

    private val searching get() = (field?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION == EditorInfo.IME_ACTION_SEARCH
    private val shrink = Runnable { bubble.shrink(true) }

    /** Starts the wait after which the unused bubble shrinks, if it should. */
    private fun idle() {
        main.removeCallbacks(shrink)
        if (Store.shrinkInSearch && searching) main.post(shrink) else if (Store.shrink) main.postDelayed(shrink, 5000) else bubble.shrink(false)
    }

    private fun hide() {
        main.removeCallbacks(shrink)
        if (shown) { shown = false; windows.removeViewImmediate(bubble) }
        hideCard()
    }

    /** Not for secrets or numbers: speech is the wrong way to enter those. */
    private fun allowed(f: EditorInfo?): Boolean {
        val type = f?.inputType ?: return false
        return when (type and InputType.TYPE_MASK_CLASS) {
            InputType.TYPE_CLASS_TEXT -> when (type and InputType.TYPE_MASK_VARIATION) {
                InputType.TYPE_TEXT_VARIATION_PASSWORD, InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD, InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD -> false
                else -> true
            }
            else -> false
        }
    }

    // the windows

    private fun fit() {
        val h = bubble.fitHeight.toInt()
        val lowest = floor - h - (2 * dp).toInt()
        // above the row that chats and search boxes put on the keyboard
        val top = (if (y < 0) lowest - (68 * dp).toInt() else y).coerceIn((60 * dp).toInt(), maxOf(lowest, (60 * dp).toInt()))
        place.gravity = Gravity.TOP or if (bubble.right) Gravity.RIGHT else Gravity.LEFT
        place.width = bubble.fitWidth.toInt()
        place.height = h
        place.x = (4 * dp).toInt()
        place.y = top
        if (shown) windows.updateViewLayout(bubble, place)
        cardPlace.gravity = Gravity.BOTTOM or if (bubble.right) Gravity.RIGHT else Gravity.LEFT
        cardPlace.width = minOf(screen.width() - (28 * dp).toInt(), (340 * dp).toInt())
        cardPlace.x = (14 * dp).toInt()
        cardPlace.y = screen.height() - top
        if (card.isAttachedToWindow) windows.updateViewLayout(card, cardPlace)
    }

    override fun resized() { if (shown) fit() }

    override fun dragged(dx: Float, dy: Float, x: Float, y: Float) {
        if (!shown) return
        drag = x to y
        place.x += (if (bubble.right) -dx else dx).toInt()
        place.y += dy.toInt()
        windows.updateViewLayout(bubble, place)
        if (!rest.isAttachedToWindow) {
            restPlace.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            restPlace.y = (72 * dp).toInt()
            windows.addView(rest, restPlace)
            rest.alpha = 0f
            rest.animate().alpha(1f).setDuration(160).start()
        }
        val over = resting(x, y)
        if (over != rest.isSelected) {
            rest.isSelected = over
            rest.background = shape(if (over) BubbleView.LAVENDER else BubbleView.CREAM, 24f)
            if (over) bubble.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
        }
    }

    private fun resting(x: Float, y: Float) = hypot(x - screen.exactCenterX(), y - 94 * dp) < 90 * dp

    override fun dropped() {
        val (x, at) = drag ?: return
        drag = null
        if (rest.isAttachedToWindow) windows.removeViewImmediate(rest)
        if (!shown) return
        if (resting(x, at)) {
            restUntil = SystemClock.elapsedRealtime() + REST
            main.postDelayed(look, REST + 100)
            return hide()
        }
        val goRight = x > screen.exactCenterX()
        if (goRight != bubble.right) {
            place.x = screen.width() - place.x - place.width
            bubble.right = goRight
            place.gravity = Gravity.TOP or if (goRight) Gravity.RIGHT else Gravity.LEFT
        }
        y = place.y
        ValueAnimator.ofInt(place.x, (4 * dp).toInt()).apply {
            duration = 300
            interpolator = OvershootInterpolator(0.9f)
            addUpdateListener { if (shown && drag == null) { place.x = it.animatedValue as Int; windows.updateViewLayout(bubble, place) } }
            start()
        }
        main.postDelayed(look, 320)
    }

    private fun shape(color: Int, radius: Float) = GradientDrawable().apply { setColor(color); cornerRadius = radius * dp; setStroke((1.4f * dp).toInt(), BubbleView.INK) }

    private fun makeCard() {
        val pad = (16 * dp).toInt()
        label = TextView(this).apply { typeface = resources.getFont(R.font.mono); setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f); setTextColor(0xFF6D685E.toInt()) }
        words = TextView(this).apply {
            typeface = resources.getFont(R.font.body)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            setTextColor(BubbleView.INK)
            setLineSpacing(0f, 1.18f)
            setPadding(0, (4 * dp).toInt(), 0, 0)
        }
        card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 3 / 4, pad, pad * 7 / 8)
            background = shape(BubbleView.CREAM, 20f)
            addView(label); addView(words)
        }
    }

    private fun makeRest() {
        rest = TextView(this).apply {
            text = "Drop here to hide for 10 minutes"
            typeface = resources.getFont(R.font.body)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTextColor(BubbleView.INK)
            setPadding((20 * dp).toInt(), (12 * dp).toInt(), (20 * dp).toInt(), (12 * dp).toInt())
            background = shape(BubbleView.CREAM, 24f)
        }
    }

    private val hideCardLater = Runnable { hideCard() }

    @SuppressLint("SetTextI18n")
    private fun showCard(title: String, text: CharSequence) {
        main.removeCallbacks(hideCardLater)
        label.text = title
        words.text = text
        words.visibility = if (text.isEmpty()) View.GONE else View.VISIBLE
        if (!card.isAttachedToWindow) {
            windows.addView(card, cardPlace)
            card.alpha = 0f; card.translationY = 12 * dp
            card.animate().alpha(1f).translationY(0f).setDuration(200).start()
        }
    }

    private fun hideCard() { main.removeCallbacks(hideCardLater); if (card.isAttachedToWindow) windows.removeViewImmediate(card) }

    private fun say(title: String, text: String) { showCard(title, text); main.postDelayed(hideCardLater, 3500) }

    // dictating

    private fun begin(state: BubbleView.State) {
        if (dictation != null) return
        Dictation.blocked(this)?.let { return say("not yet", it) }
        target = field
        bubble.show(state)
        dictation = Dictation.start(this, field?.packageName, searching)
        showCard("listening", "")
    }

    override fun tapped() = begin(BubbleView.State.HANDSFREE)
    override fun held() = begin(BubbleView.State.HOLDING)
    override fun released() { if (bubble.state == BubbleView.State.HOLDING) finish() }

    override fun finish() {
        val d = dictation ?: return
        bubble.show(BubbleView.State.WRITING)
        label.text = "writing"
        d.finish()
    }

    override fun cancel() {
        dictation?.cancel()
        end(BubbleView.State.IDLE)
    }

    private fun end(state: BubbleView.State) {
        dictation = null
        hideCard()
        bubble.show(state)
        if (state == BubbleView.State.DONE) main.postDelayed({ if (bubble.state == state) { bubble.show(BubbleView.State.IDLE); refresh() } }, 900)
        else main.postDelayed(look, 300)
    }

    override fun level(v: Float) = bubble.level(v)

    override fun text(done: String, open: String) {
        // the end is what matters: the card holds about four lines
        val all = if (done.isEmpty() || open.isEmpty()) done + open else "$done $open"
        val cut = (all.length - 170).coerceAtLeast(0)
        val from = if (cut == 0) 0 else all.indexOf(' ', cut).let { if (it < 0) cut else it + 1 }
        val s = SpannableStringBuilder(if (from > 0) "… " else "").append(all, from, all.length)
        val soft = open.length.coerceAtMost(s.length)
        s.setSpan(ForegroundColorSpan(0xFF8B8577.toInt()), s.length - soft, s.length, 0)
        showCard(if (bubble.state == BubbleView.State.WRITING) "writing" else "listening", s)
    }

    override fun failed(why: String) { end(BubbleView.State.IDLE); say("sorry", why) }

    override fun said(text: String?, seconds: Float) {
        if (text == null) { end(BubbleView.State.IDLE); return say("nothing heard", "Tap and try again, a little closer.") }
        val to = target
        val private = to == null || to.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0
        val same = field?.let { it.packageName == to?.packageName && it.fieldId == to?.fieldId && allowed(it) } == true
        // asks the other app, which may be slow
        thread(name = "typing") {
            val typed = same && type(text)
            main.post {
                Store.note(text, seconds, private)
                if (typed) end(BubbleView.State.DONE)
                else {
                    copy(text, private)
                    end(BubbleView.State.IDLE)
                    say("copied", "The text field was gone, so your words are on the clipboard. Paste them anywhere.")
                }
            }
        }
    }

    private fun type(text: String): Boolean {
        val input = inputMethod ?: return false
        val to = input.currentInputConnection ?: return false
        if (!input.currentInputStarted) return false
        // the character before the cursor, to know whether a space is due
        val before = to.getSurroundingText(1, 0, 0)?.let { it.text.getOrNull(it.selectionStart - 1) }
        val space = before != null && !before.isWhitespace() && before !in "([{\"'“‘/@#-。！？，、"
        to.commitText(if (space) " $text" else text, 1, null)
        return true
    }

    private fun copy(text: String, private: Boolean) {
        val clip = ClipData.newPlainText("Speaknib", text)
        if (private) clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
        getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
    }

    companion object {
        private const val REST = 10 * 60_000L
        private var instance: BubbleService? = null

        /** The user has turned it on. */
        var running by mutableStateOf(false); private set
        var restUntil by mutableStateOf(0L); private set

        /** How many practice pages are open, which have a bubble of their own: during the slide from one to the next, two are. */
        private var pages = 0
        val practising get() = pages > 0
        fun practise(more: Int) { pages += more; instance?.later() }

        fun wake() { restUntil = 0; instance?.later() }
        fun resize() { instance?.run { bubble.shrink(false); if (shown) { bubble.alpha = Store.opacity; fit() }; bubble.invalidate(); later() } }
    }
}
