package dev.zameel.speaknib.voice

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import expo.modules.kotlin.exception.Exceptions
import expo.modules.kotlin.functions.Coroutine
import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class SpeaknibModule : Module() {
  private val context: Context get() = appContext.reactContext ?: throw Exceptions.ReactContextLost()
  private val store by lazy { Store(context) }
  private var ear: Ear? = null

  override fun definition() = ModuleDefinition {
    Name("Speaknib")

    Events("onProgress", "onLevel")

    Function("state") {
      val on = context.getSystemService(AccessibilityManager::class.java)
        .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        .any { it.resolveInfo.serviceInfo.packageName == context.packageName }
      mapOf("button" to on, "model" to store.model, "lang" to store.lang, "downloaded" to store.downloaded(), "languages" to store.languages.map { mapOf("model" to it.first, "lang" to it.second) }, "welcomed" to store.prefs.getBoolean("welcomed", false))
    }

    AsyncFunction("download") Coroutine { file: String, url: String, size: Double, sha256: String ->
      withContext(Dispatchers.IO) {
        store.download(file, url, size.toLong(), sha256) { sendEvent("onProgress", mapOf("file" to file, "done" to it)) }
      }
    }

    Function("choose") { model: String, lang: String -> store.choose(model, lang) }

    Function("setLanguages") { all: List<Map<String, String>> -> store.languages = all.map { it.getValue("model") to it.getValue("lang") } }

    Function("setWelcomed") { done: Boolean -> store.prefs.edit().putBoolean("welcomed", done).apply() }

    Function("listen") {
      ear?.stop()
      ear = if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) null
      else Ear { sendEvent("onLevel", mapOf("level" to it)) }
    }

    Function("stopListening") { hush() }

    OnActivityEntersBackground { hush() }

    OnDestroy { hush() }

    Function("openButtonSettings") { open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }

    Function("openAppInfo") { open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))) }
  }

  private fun hush() {
    ear?.stop()
    ear = null
  }

  private fun open(intent: Intent) = context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
