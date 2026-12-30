package dev.zameel.speaknib

import android.app.Activity
import android.os.Bundle
import android.text.InputType
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout

/** Debug builds only: one field of the kind asked for, to test the bubble. adb shell am start -n …/.FieldsActivity --es kind password */
class FieldsActivity : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val kind = intent.getStringExtra("kind") ?: "text"
        val field = EditText(this).apply {
            hint = kind
            setText(intent.getStringExtra("text"))
            setSelection(length())
            inputType = when (kind) {
                "password" -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                "number" -> InputType.TYPE_CLASS_NUMBER
                "search" -> InputType.TYPE_CLASS_TEXT
                else -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            }
            if (kind == "search") imeOptions = EditorInfo.IME_ACTION_SEARCH
        }
        setContentView(LinearLayout(this).apply { setPadding(60, 300, 60, 0); addView(field, -1, -2) })
        field.requestFocus()
    }
}
