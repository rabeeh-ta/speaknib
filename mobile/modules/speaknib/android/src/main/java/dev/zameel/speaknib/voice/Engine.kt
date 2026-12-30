package dev.zameel.speaknib.voice

/** The Rust engine (mobile/engine). A handle is freed once, and used from one thread at a time. */
internal object Engine {
  init {
    System.loadLibrary("speaknib")
  }

  @JvmStatic external fun loadModel(path: String): Long
  @JvmStatic external fun freeModel(model: Long)

  /** The dictation keeps the model alive, so the model may be freed first. */
  @JvmStatic external fun start(model: Long, lang: String): Long

  /** Takes the first [n] samples (16 kHz) and returns the text so far. */
  @JvmStatic external fun push(dictation: Long, pcm: FloatArray, n: Int): String
  @JvmStatic external fun finish(dictation: Long): String
  @JvmStatic external fun free(dictation: Long)
}
