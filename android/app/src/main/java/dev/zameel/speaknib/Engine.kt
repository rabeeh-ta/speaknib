package dev.zameel.speaknib

/** The speech engine: android/engine, in Rust. */
object Engine {
    const val END = -1
    const val CANCEL = -2

    interface Io {
        /** Waits for audio (16 kHz mono) and returns how many samples it put in [into], or [END] or [CANCEL]. */
        fun read(into: FloatArray): Int

        /** Everything said so far: [done] stays, [open] may still change. */
        fun text(done: String, open: String)
    }

    init {
        System.loadLibrary("speaknib_engine")
    }

    /** Runs until the audio ends, on this thread. Null: cancelled. */
    fun dictate(languages: List<Language>, names: List<String>, io: Io): String? =
        dictateNative(languages.map { Models.file(it.model).path }.toTypedArray(), languages.map { it.lang }.toTypedArray(), names.toTypedArray(), io)

    /** Ahead of the first dictation, so that it starts at once. */
    fun load(model: String) = loadNative(Models.file(model).path)

    fun unload() = unloadNative()

    @JvmStatic private external fun dictateNative(models: Array<String>, langs: Array<String>, names: Array<String>, io: Io): String?
    @JvmStatic private external fun loadNative(model: String)
    @JvmStatic private external fun unloadNative()
}
