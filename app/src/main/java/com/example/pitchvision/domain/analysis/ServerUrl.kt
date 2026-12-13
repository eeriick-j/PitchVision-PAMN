package com.example.pitchvision.domain.analysis

/** Normalises the backend address typed by the user. */
object ServerUrl {
    const val DEFAULT = "http://localhost:8000" // needs `adb reverse tcp:8000 tcp:8000` on the emulator

    private val pattern = Regex("^(https?://[A-Za-z0-9._-]+(:\\d{1,5})?)(/.*)?$")

    /** Returns the clean base URL (no trailing slash) or null when it is not a valid http(s) address. */
    fun normalize(input: String): String? {
        val trimmed = input.trim().trimEnd('/')
        // Only scheme, host and port are kept: a pasted path such as /api/health is dropped.
        return pattern.matchEntire(trimmed)?.groupValues?.get(1)
    }
}
