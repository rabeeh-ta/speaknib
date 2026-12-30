package dev.zameel.speaknib

import java.io.File

/** Only debug builds can hear anything but the microphone. */
object Rehearsal {
    @Suppress("UNUSED_PARAMETER") fun audio(dir: File): FloatArray? = null
}
