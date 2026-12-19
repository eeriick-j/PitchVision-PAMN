package com.example.pitchvision.domain.matches

/** Expected failures when loading matches, so the screen can show a specific message. */
sealed class MatchesException(message: String? = null) : Exception(message) {
    /** FOOTBALL_DATA_API_KEY is missing from local.properties. */
    data object MissingApiKey : MatchesException()

    data class Network(val reason: String? = null) : MatchesException(reason)

    /** HTTP 429: more than 10 requests per minute on the free plan. */
    data object RateLimited : MatchesException()

    /** HTTP 400/403: wrong key, or the competition is not on the current plan. */
    data object NotAllowed : MatchesException()

    data class Server(val code: Int) : MatchesException("HTTP $code")

    data class InvalidResponse(val reason: String? = null) : MatchesException(reason)
}
