package dev.zameel.speaknib

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import kotlin.math.abs
import kotlin.math.hypot

/**
 * The bubble. At rest a rounded square with the nib; while listening it parts into cancel, the voice, and done, and folds
 * back when the words are typed. It draws from the screen edge it sits at, so its window can grow without it moving.
 */
class BubbleView(context: Context, private val on: Listener) : View(context) {
    enum class State { IDLE, HANDSFREE, HOLDING, WRITING, DONE }

    interface Listener {
        fun tapped()
        fun held()
        fun released()
        fun cancel()
        fun finish()
        fun dragged(dx: Float, dy: Float, x: Float, y: Float)
        fun dropped()
        /** The window must fit the bubble like this now. */
        fun resized()
    }

    private val dp = resources.displayMetrics.density
    var state = State.IDLE; private set
    var right = true
        set(v) { field = v; invalidate() }

    /** Side of the bubble at rest. */
    val side get() = 56 * dp * Store.size * rest
    /** 1, or less while it is shrunk out of the way. */
    private var rest = 1f
    val pad = 10 * dp
    private val gap get() = 6 * dp
    private val pill get() = side * 2.1f
    private val split get() = state == State.HANDSFREE || (state == State.WRITING && wasSplit)
    private var wasSplit = false
    private var wide = false

    val fitWidth get() = (if (wide) side * 2 + pill + gap * 2 else side) + pad * 2
    val fitHeight get() = side + pad * 2

    /** 0: the bubble. 1: the pill, and with [apart] 1 also the two buttons. */
    private var open = 0f
    private var apart = 0f
    private var press = 0f
    private var animator: ValueAnimator? = null

    private val wave = Wave(11)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.4f * dp; color = INK; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val rect = RectF()
    private val path = Path()

    init {
        contentDescription = "Dictate with Speaknib"
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
    }

    fun level(v: Float) = wave.hear(v)

    fun show(next: State) {
        if (next == state) return
        val before = state
        if (next == State.WRITING) wasSplit = before == State.HANDSFREE
        state = next
        wave.mode = if (next == State.WRITING) Wave.Mode.WORKING else Wave.Mode.VOICE
        if (before == State.IDLE || before == State.DONE) wave.quiet()
        contentDescription = when (next) {
            State.IDLE, State.DONE -> "Dictate with Speaknib"
            State.WRITING -> "Speaknib is writing"
            else -> "Speaknib is listening. Double tap to finish"
        }
        alpha = if (next == State.IDLE) Store.opacity else 1f
        val opening = next == State.HANDSFREE || next == State.HOLDING
        if (opening) { rest = 1f; wide = true; on.resized() }
        val (o0, a0) = open to apart
        val o1 = if (next == State.IDLE || next == State.DONE) 0f else 1f
        val a1 = if (split) 1f else 0f
        animator?.cancel()
        if (o0 != o1 || a0 != a1) {
            var stopped = false
            animator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = if (opening) 380 else 240
                interpolator = if (opening) OvershootInterpolator(1.3f) else DecelerateInterpolator(1.6f)
                addUpdateListener { val f = it.animatedValue as Float; open = o0 + (o1 - o0) * f; apart = a0 + (a1 - a0) * f; invalidate() }
                addListener(object : android.animation.AnimatorListenerAdapter() {
                    override fun onAnimationCancel(a: android.animation.Animator) { stopped = true }
                    override fun onAnimationEnd(a: android.animation.Animator) {
                        if (!stopped && open == 0f) { wide = false; on.resized() }
                    }
                })
                start()
            }
        }
        invalidate()
    }

    /** Out of the way, until touched. */
    fun shrink(on: Boolean) {
        val to = if (!on || state != State.IDLE) 1f else if (Store.dot) 0.3f else 0.64f
        if (to == rest) return
        val from = rest
        ValueAnimator.ofFloat(from, to).apply {
            duration = 220
            addUpdateListener { if (state == State.IDLE) { rest = it.animatedValue as Float; on(); invalidate() } }
            start()
        }
    }

    private fun on() = on.resized()

    override fun onDraw(c: Canvas) {
        val s = side
        val r0 = s * 0.32f
        // x counts from the edge the bubble sits at
        fun x(d: Float) = if (right) width - pad - d else pad + d
        val cy = height / 2f
        val scale = 1 - 0.07f * press
        c.save()
        c.scale(scale, scale, x(s / 2), cy)

        val pillW = s + (pill - s) * open
        // from the edge: done, voice, cancel; on the left edge the other way round, so that done is always on the right
        val near = s / 2
        val far = s + gap + pill + gap + s / 2
        val pillAt = pillW / 2 + (s + gap) * apart
        if (apart > 0.01f) {
            val a = apart.coerceIn(0f, 1f)
            val (done, cancel) = if (right) near to far else far to near
            val from = s / 2
            button(c, x(from + (cancel - from) * apart), cy, s * (0.6f + 0.4f * a), LAVENDER, a) { bx -> cross(c, bx, cy, s * 0.13f) }
            button(c, x(from + (done - from) * apart), cy, s * (0.6f + 0.4f * a), CREAM, a) { bx -> tick(c, bx, cy, s * 0.17f, 1f) }
        }

        val px = x(pillAt)
        val h = s * (1 - 0.06f * open.coerceIn(0f, 1f))
        val r = r0 + (h / 2 - r0) * open.coerceIn(0f, 1f)
        rect.set(px - pillW / 2, cy - h / 2, px + pillW / 2, cy + h / 2)
        slab(c, r, if (state == State.DONE) CREAM else if (state == State.HOLDING) HELD else LAVENDER)
        val o = open.coerceIn(0f, 1f)
        if (o > 0.35f) {
            val w = pillW - s * 0.62f
            wave.draw(c, px - w / 2, cy - h * 0.37f, w, h * 0.74f, TONES, (o - 0.35f) / 0.65f)
        }
        if (o < 0.5f) {
            val a = 1 - o * 2
            if (state == State.DONE) tick(c, px, cy, s * 0.2f, a) else if (rest > 0.45f) nib(c, px, cy, s * 0.56f * (0.7f + 0.3f * a), a)
        }
        c.restore()
        if (open > 0f) postInvalidateOnAnimation()
    }

    /** A flat key with a hard edge under it. */
    private fun slab(c: Canvas, r: Float, color: Int, alpha: Float = 1f) {
        val a = (alpha * 255).toInt()
        val drop = 2.4f * dp
        fill.color = INK; fill.alpha = a
        c.drawRoundRect(rect.left, rect.top + drop, rect.right, rect.bottom + drop, r, r, fill)
        fill.color = color; fill.alpha = a
        c.drawRoundRect(rect, r, r, fill)
        line.strokeWidth = 1.4f * dp; line.alpha = a
        c.drawRoundRect(rect, r, r, line)
    }

    private fun button(c: Canvas, x: Float, y: Float, size: Float, color: Int, alpha: Float, sign: (Float) -> Unit) {
        val r = size * 0.47f
        rect.set(x - r, y - r, x + r, y + r)
        slab(c, r, color, alpha)
        sign(x)
    }

    private fun cross(c: Canvas, x: Float, y: Float, r: Float) {
        line.strokeWidth = 2 * dp
        c.drawLine(x - r, y - r, x + r, y + r, line)
        c.drawLine(x - r, y + r, x + r, y - r, line)
    }

    private fun tick(c: Canvas, x: Float, y: Float, r: Float, alpha: Float) {
        line.strokeWidth = 2.2f * dp; line.alpha = (alpha * 255).toInt()
        path.rewind()
        path.moveTo(x - r, y + r * 0.05f); path.lineTo(x - r * 0.25f, y + r * 0.75f); path.lineTo(x + r, y - r * 0.7f)
        c.drawPath(path, line)
    }

    /** src/icon.svg, whose drawing spans 235..792 by 220..789. */
    private fun nib(c: Canvas, x: Float, y: Float, size: Float, alpha: Float) {
        val k = size / 570f
        c.save()
        c.translate(x, y); c.scale(k, k); c.translate(-512f, -505f)
        path.rewind()
        path.moveTo(247f, 777f); path.lineTo(557.4f, 742.5f)
        path.addCircle(530f, 494f, 250f, Path.Direction.CW)
        path.moveTo(247f, 777f); path.lineTo(557.4f, 742.5f); path.lineTo(281.5f, 466.6f); path.close()
        fill.color = INK; fill.alpha = (alpha * 255).toInt()
        c.drawPath(path, fill)
        fill.color = LAVENDER; fill.alpha = (alpha * 255).toInt(); fill.strokeWidth = 34f; fill.style = Paint.Style.STROKE
        c.drawLine(226f, 798f, 530f, 494f, fill)
        fill.style = Paint.Style.FILL
        c.drawCircle(530f, 494f, 70f, fill)
        c.restore()
    }

    // touch

    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var dragging = false
    private var holding = false
    private var quietUntil = 0L
    private val hold = Runnable {
        holding = true
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        pressed(false)
        on.held()
    }

    private fun pressed(down: Boolean) {
        ValueAnimator.ofFloat(press, if (down) 1f else 0f).apply { duration = 110; addUpdateListener { press = it.animatedValue as Float; invalidate() } }.start()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                // in a page the view can be wider than the bubble
                if (!wide && (if (right) e.x < width - pad * 2 - side else e.x > pad * 2 + side)) return false
                downX = e.rawX; downY = e.rawY; lastX = downX; lastY = downY
                dragging = false; holding = false
                if (state == State.IDLE) { pressed(true); postDelayed(hold, 280) }
            }
            MotionEvent.ACTION_MOVE -> {
                if (!dragging && !holding && state == State.IDLE && hypot(e.rawX - downX, e.rawY - downY) > slop) {
                    dragging = true
                    removeCallbacks(hold)
                }
                if (dragging) on.dragged(e.rawX - lastX, e.rawY - lastY, e.rawX, e.rawY)
                lastX = e.rawX; lastY = e.rawY
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                removeCallbacks(hold)
                pressed(false)
                when {
                    holding -> { holding = false; on.released() }
                    dragging -> on.dropped()
                    e.actionMasked == MotionEvent.ACTION_CANCEL -> {}
                    abs(e.rawX - downX) + abs(e.rawY - downY) < slop * 3 -> tap(e.x)
                }
            }
        }
        return true
    }

    private fun tap(x: Float) {
        // the second tap of a nervous double tap would end what the first began
        val now = android.os.SystemClock.uptimeMillis()
        if (now < quietUntil) return
        quietUntil = now + 400
        performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        val cancelZone = if (right) x < width - pad - side - pill - gap * 1.5f else x < pad + side + gap / 2
        when (state) {
            State.IDLE -> performClick()
            State.HANDSFREE -> if (cancelZone) on.cancel() else on.finish()
            State.WRITING -> if (wasSplit && cancelZone) on.cancel()
            else -> {}
        }
    }

    override fun performClick(): Boolean {
        super.performClick()
        if (state == State.HANDSFREE) on.finish() else if (state == State.IDLE) on.tapped()
        return true
    }

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.className = "android.widget.Button"
        info.addAction(AccessibilityAction.ACTION_CLICK)
        if (state != State.IDLE) info.addAction(AccessibilityAction(AccessibilityAction.ACTION_DISMISS.id, "Cancel"))
    }

    override fun performAccessibilityAction(action: Int, args: Bundle?): Boolean {
        if (action == AccessibilityAction.ACTION_DISMISS.id) { on.cancel(); return true }
        return super.performAccessibilityAction(action, args)
    }

    companion object {
        const val INK = 0xFF1D1B18.toInt()
        const val LAVENDER = 0xFFD9D9F2.toInt()
        const val HELD = 0xFFBDBBE6.toInt()
        const val CREAM = 0xFFFFFCF0.toInt()
        val TONES = intArrayOf(0xFFC3C2E6.toInt(), 0xFF9390CF.toInt(), 0xFF35315F.toInt())
    }
}
