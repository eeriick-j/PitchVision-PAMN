package com.example.pitchvision.domain.analysis

/** Expected failures of the analysis flow; the UI maps each one to a message. */
sealed class AnalysisException(message: String? = null, cause: Throwable? = null) : Exception(message, cause) {
    /** Server unreachable (wrong URL, no connection, timeout). */
    data class Network(val detail: String? = null) : AnalysisException(detail)

    data object UnsupportedFormat : AnalysisException()

    data object TooLarge : AnalysisException()

    data object NotFound : AnalysisException()

    /** The server answered but refused the request, or failed internally. */
    data class Server(val code: Int, val detail: String?) : AnalysisException(detail)

    /** The response was not the JSON we expect. */
    data class InvalidResponse(val detail: String? = null) : AnalysisException(detail)
}
