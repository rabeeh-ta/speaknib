package dev.zameel.speaknib

import android.graphics.Canvas
import android.graphics.Paint
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * The voice: bars in three tones around a middle line. The dark ones follow the voice, the paler ones follow later and
 * fall slower, like an echo.
 */
class Wave(private val bars: Int) {
    enum class Mode { VOICE, WORKING, REST }

    var mode = Mode.VOICE
    private var target = 0f
    private val level = FloatArray(3)
    private var last = 0L
    private var time = 0f
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    fun hear(v: Float) { target = v }

    fun quiet() { target = 0f; level.fill(0f) }

    /** [colors]: from the pale outside in. */
    fun draw(c: Canvas, left: Float, top: Float, width: Float, height: Float, colors: IntArray, alpha: Float = 1f) {
        val now = System.nanoTime()
        val dt = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(0.1f)
        last = now
        time += dt
        for (i in 0..2) {
            val speed = if (target > level[i]) RISE[i] else FALL[i]
            level[i] += (target - level[i]) * (1 - exp(-dt * speed))
        }
        val step = width / bars
        val w = step * 0.56f
        val mid = top + height / 2
        for (tone in 0..2) {
            // the outermost tone is the slowest
            val l = level[2 - tone]
            val reach = floatArrayOf(1f, 0.76f, 0.46f)[tone]
            paint.color = colors[tone]
            paint.alpha = (paint.alpha * alpha).toInt()
            for (i in 0 until bars) {
                val x = (i + 0.5f) / bars
                val bell = sin(PI * x).toFloat().let { it * (0.55f + 0.45f * it) }
                val v = when (mode) {
                    Mode.VOICE -> bell * (0.12f + 0.98f * l * (0.72f + 0.28f * sin(time * 9f + i * 1.9f + tone)))
                    Mode.WORKING -> 0.1f + 0.34f * maxOf(0f, sin(time * 7f - i * 0.6f)) * (0.5f + bell / 2)
                    Mode.REST -> bell * (0.5f + 0.16f * sin(time * 1.7f + i * 0.7f - tone * 0.5f))
                }
                val h = maxOf(w / 2, height / 2 * reach * v.coerceIn(0f, 1f))
                val cx = left + (i + 0.5f) * step
                // two halves that meet in a pinch
                c.drawRoundRect(cx - w / 2, mid - h, cx + w / 2, mid + w * 0.12f, w / 2, w / 2, paint)
                c.drawRoundRect(cx - w / 2, mid - w * 0.12f, cx + w / 2, mid + h, w / 2, w / 2, paint)
            }
        }
    }

    private companion object {
        val RISE = floatArrayOf(26f, 13f, 7f)
        val FALL = floatArrayOf(11f, 5f, 2.4f)
    }
}
