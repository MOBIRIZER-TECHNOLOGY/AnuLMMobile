package ai.anulm.mobile

import java.io.File

/**
 * Stand-in for the sherpa-onnx Hindi ear when its AAR is not in app/libs (it is not in git). Making one always
 * fails, which the caller already handles: Hindi then goes to the model's own ear.
 */
class SherpaEngine(@Suppress("UNUSED_PARAMETER") dir: File, @Suppress("UNUSED_PARAMETER") threads: Int = 2) : AsrEngine {
    init { throw UnsupportedOperationException("This build has no Hindi speech AAR (app/libs)") }

    override fun newStream(): AsrStream = throw UnsupportedOperationException()
    override fun close() {}
}
