package dev.zameel.speaknib

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Debug builds only: no_backup/say.pcm (16 kHz mono, 32-bit float) is heard instead of the microphone, to test without a voice. */
object Rehearsal {
    fun audio(dir: File): FloatArray? = File(dir, "say.pcm").takeIf { it.exists() }?.readBytes()?.let { b ->
        FloatArray(b.size / 4).also { ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(it) }
    }
}
