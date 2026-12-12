package com.example.pitchvision.domain.analysis

/** Normalises the backend address typed by the user. */
object ServerUrl {
    const val DEFAULT = "http://10.0.2.2:8000" // host loopback as seen from the Android emulator

    private val pattern = Regex("^https?://[A-Za-z0-9._-]+(:\\d{1,5})?(/.*)?$")

    /** Returns the clean base URL (no trailing slash) or null when it is not a valid http(s) address. */
    fun normalize(input: String): String? {
        val trimmed = input.trim().trimEnd('/')
        return trimmed.takeIf { pattern.matches(it) }
    }
}
