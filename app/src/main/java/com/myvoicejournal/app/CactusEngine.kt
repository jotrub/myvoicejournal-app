package com.myvoicejournal.app

object CactusEngine {
    init {
        System.loadLibrary("cactus_jni")
    }

    @JvmStatic external fun nativeLoadModel(path: String): Int

    @JvmStatic external fun nativeModels(): Int

    @JvmStatic external fun nativeLastError(): String

    /** 16 kHz mono floats in [-1, 1]; returns the engine's JSON or null on failure. */
    @JvmStatic external fun nativeTranscribe(
        samples: FloatArray,
        language: String?,
        keywords: String?
    ): String?
}
