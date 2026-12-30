package dev.zameel.speaknib.voice

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Locale
import kotlin.math.abs

private const val INK = 0xFF121212.toInt()
private const val EDGE = 0xFF404040.toInt()
private const val AMBER = 0xFFFFB627.toInt()
private const val AMBER_EDGE = 0xFFD98F00.toInt()
private const val ON_AMBER = 0xFF1D2433.toInt()

/** The button over other apps: the nib of the logo on its amber, which opens into a strip with the words while listening. */
@SuppressLint("ViewConstructor")
internal class Bubble(context: Context, private val actions: Actions) : LinearLayout(context) {
  interface Actions {
    fun tap()
    fun cancel()
    fun nextLanguage()
    fun drag(dx: Float, dy: Float)
    fun dropped()
  }

  enum class State { Idle, Listening, Finishing }

  private val dp = resources.displayMetrics.density
  private val close = icon(R.drawable.speaknib_close, R.string.speaknib_cancel).apply { setOnClickListener { actions.cancel() } }
  private val words = TextView(context).apply {
    setTextColor(Color.WHITE)
    textSize = 15f
    isSingleLine = true
    ellipsize = TextUtils.TruncateAt.START
  }
  private val main = Main(context)
  /** The language in use, for people who speak several: a tap goes to the next one. */
  private val language = TextView(context).apply {
    setTextColor(ON_AMBER)
    textSize = 14f
    typeface = Typeface.DEFAULT_BOLD
    gravity = Gravity.CENTER
    minWidth = px(48)
    setPadding(px(14), 0, 0, 0)
    background = RippleDrawable(ColorStateList.valueOf(0x33000000), null, null)
    setOnClickListener {
      performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
      actions.nextLanguage()
    }
  }
  private var idle = true
  private var code: String? = null

  init {
    gravity = Gravity.CENTER_VERTICAL
    background = GradientDrawable().apply { cornerRadius = 26 * dp }
    addView(close, LayoutParams(px(48), px(HEIGHT)))
    addView(language, LayoutParams(LayoutParams.WRAP_CONTENT, px(HEIGHT)))
    addView(words, LayoutParams(px(190), LayoutParams.WRAP_CONTENT))
    addView(main, LayoutParams(px(HEIGHT), px(HEIGHT)))
    show(State.Idle)
  }

  fun show(state: State) {
    val open = state != State.Idle
    idle = !open
    (background as GradientDrawable).apply {
      setColor(if (open) INK else AMBER)
      setStroke(px(1), if (open) EDGE else AMBER_EDGE)
    }
    speak(code)
    close.visibility = if (state == State.Listening) VISIBLE else GONE
    words.visibility = if (open) VISIBLE else GONE
    words.setPadding(if (state == State.Finishing) px(18) else 0, 0, px(8), 0)
    if (open) words.setText(if (state == State.Listening) R.string.speaknib_listening else R.string.speaknib_finishing)
    main.setImageResource(if (open) R.drawable.speaknib_check else R.drawable.speaknib_nib)
    // the nib has colors of its own
    main.imageTintList = if (open) ColorStateList.valueOf(if (state == State.Listening) ON_AMBER else Color.WHITE) else null
    main.contentDescription = context.getString(if (open) R.string.speaknib_stop else R.string.speaknib_start)
    main.isEnabled = state != State.Finishing
    main.alpha = if (state == State.Finishing) 0.5f else 1f
    main.level = if (state == State.Listening) 0f else null
  }

  /** Null when there is only one language, which needs no button. */
  fun speak(code: String?) {
    this.code = code
    language.visibility = if (code != null && idle) VISIBLE else GONE
    if (code == null) return
    language.text = code.uppercase(Locale.ROOT)
    language.contentDescription = context.getString(R.string.speaknib_language, Locale.forLanguageTag(code).displayName)
  }

  fun hear(text: String, level: Float) {
    if (text.isNotEmpty()) words.text = text
    main.level = level
  }

  private fun px(n: Int) = (n * dp).toInt()

  private fun icon(image: Int, says: Int) = ImageView(context).apply {
    setImageResource(image)
    scaleType = ImageView.ScaleType.CENTER
    contentDescription = context.getString(says)
    background = RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), null, null)
  }

  /** Tap to talk, drag to move. While listening it is amber, inside a ring that follows the voice. */
  private inner class Main(context: Context) : ImageView(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var fromX = 0f
    private var fromY = 0f
    private var dragging = false

    var level: Float? = null
      set(value) {
        field = value
        invalidate()
      }

    init {
      scaleType = ScaleType.CENTER
      setOnClickListener {
        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        actions.tap()
      }
    }

    override fun onDraw(canvas: Canvas) {
      level?.let {
        val (x, y) = width / 2f to height / 2f
        paint.color = AMBER
        paint.alpha = 90
        canvas.drawCircle(x, y, (17 + 8 * minOf(1f, it * 4)) * dp, paint)
        paint.alpha = 255
        canvas.drawCircle(x, y, 17 * dp, paint)
      }
      super.onDraw(canvas)
    }

    @SuppressLint("ClickableViewAccessibility") // super calls performClick
    override fun onTouchEvent(e: MotionEvent): Boolean {
      when (e.actionMasked) {
        MotionEvent.ACTION_DOWN -> {
          fromX = e.rawX
          fromY = e.rawY
          dragging = false
        }
        MotionEvent.ACTION_MOVE -> {
          if (!dragging && maxOf(abs(e.rawX - fromX), abs(e.rawY - fromY)) > slop) {
            dragging = true
            // so that the drag does not end in a click
            super.onTouchEvent(MotionEvent.obtain(e).apply { action = MotionEvent.ACTION_CANCEL })
          }
          if (dragging) {
            actions.drag(e.rawX - fromX, e.rawY - fromY)
            fromX = e.rawX
            fromY = e.rawY
          }
        }
        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> if (dragging) actions.dropped()
      }
      return dragging || super.onTouchEvent(e)
    }
  }

  companion object {
    /** In dp. */
    const val HEIGHT = 52
  }
}
