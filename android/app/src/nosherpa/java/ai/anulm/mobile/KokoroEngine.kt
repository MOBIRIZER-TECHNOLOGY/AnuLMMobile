package ai.anulm.mobile

import java.io.File

/** Built without the sherpa-onnx AAR: there is no neural voice, so अनु speaks with the phone's own voice. */
fun openKokoro(dir: File, threads: Int): TtsEngine = throw UnsupportedOperationException("no sherpa-onnx in this build")
