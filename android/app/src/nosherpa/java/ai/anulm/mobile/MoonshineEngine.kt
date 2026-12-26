package ai.anulm.mobile

import java.io.File

/** Built without the sherpa-onnx AAR: no English ear, so English stays with the model's own ear. */
class MoonshineEngine(@Suppress("UNUSED_PARAMETER") dir: File, @Suppress("UNUSED_PARAMETER") threads: Int = 2) : AutoCloseable {
    init { throw UnsupportedOperationException("This build has no sherpa-onnx AAR (app/libs)") }

    fun hear(@Suppress("UNUSED_PARAMETER") audio: FloatArray): String = ""
    override fun close() {}
}
