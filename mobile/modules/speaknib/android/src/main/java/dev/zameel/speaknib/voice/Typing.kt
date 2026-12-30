package dev.zameel.speaknib.voice

import android.accessibilityservice.AccessibilityService
import android.content.ClipData
import android.content.ClipboardManager
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.accessibility.AccessibilityNodeInfo

/** Written without spaces between words. */
private val UNSPACED = setOf("zh", "ja", "yue", "th", "lo", "my", "km")

private fun AccessibilityService.box(): AccessibilityNodeInfo? =
  findFocus(AccessibilityNodeInfo.FOCUS_INPUT)?.takeIf { it.isEditable }

/** Whether the cursor is in a password box. The voice button stays away from those. */
internal fun AccessibilityService.inPassword(): Boolean {
  if (findFocus(AccessibilityNodeInfo.FOCUS_INPUT)?.isPassword == true) return true
  if (Build.VERSION.SDK_INT < 33) return false
  val type = inputMethod?.currentInputEditorInfo?.inputType ?: return false
  val kind = type and InputType.TYPE_MASK_VARIATION
  return when (type and InputType.TYPE_MASK_CLASS) {
    InputType.TYPE_CLASS_TEXT ->
      kind == InputType.TYPE_TEXT_VARIATION_PASSWORD || kind == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD || kind == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
    InputType.TYPE_CLASS_NUMBER -> kind == InputType.TYPE_NUMBER_VARIATION_PASSWORD
    else -> false
  }
}

/** Types [said] at the cursor. False: there was nowhere to type, and the words are on the clipboard. */
internal fun AccessibilityService.type(said: String, lang: String): Boolean {
  if (!inPassword()) {
    val spaced = lang.substringBefore('-') !in UNSPACED
    if (Build.VERSION.SDK_INT >= 33 && typeAsKeyboard(said, spaced)) return true
    if (replace(said, spaced)) return true
  }
  getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Speaknib", said))
  return !inPassword() && box()?.performAction(AccessibilityNodeInfo.ACTION_PASTE) == true
}

/** Android 13 and up: the same way a keyboard types. */
@androidx.annotation.RequiresApi(33)
private fun AccessibilityService.typeAsKeyboard(said: String, spaced: Boolean): Boolean {
  val method = inputMethod?.takeIf { it.currentInputStarted } ?: return false
  // a box that takes no text, such as a game that only wants keys
  if (method.currentInputEditorInfo?.inputType == InputType.TYPE_NULL) return false
  val into = method.currentInputConnection ?: return false
  val before = into.getSurroundingText(1, 0, 0)?.let { it.text.take(it.selectionStart.coerceAtLeast(0)) } ?: ""
  into.commitText(spacedAfter(before, said, spaced), 1, null)
  return true
}

/** Older Android: a box can only be given its whole text again, with the new words in it. */
private fun AccessibilityService.replace(said: String, spaced: Boolean): Boolean {
  val box = box() ?: return false
  // the grey example text of an empty box is not text
  val old = if (box.isShowingHintText) "" else box.text?.toString() ?: ""
  val a = box.textSelectionStart.let { if (it in 0..old.length) it else old.length }
  val b = box.textSelectionEnd.let { if (it in 0..old.length) it else old.length }
  val head = old.substring(0, minOf(a, b))
  val new = head + spacedAfter(head, said, spaced)
  val set = Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, new + old.substring(maxOf(a, b))) }
  if (!box.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, set)) return false
  val cursor = Bundle().apply {
    putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, new.length)
    putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, new.length)
  }
  box.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, cursor)
  return true
}

private fun spacedAfter(before: CharSequence, said: String, spaced: Boolean) =
  if (spaced && before.isNotEmpty() && !before.last().isWhitespace()) " $said" else said
