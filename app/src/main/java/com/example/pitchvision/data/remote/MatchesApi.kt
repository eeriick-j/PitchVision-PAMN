package com.example.pitchvision.data.remote

import com.example.pitchvision.domain.matches.Competition
import com.example.pitchvision.domain.matches.Match
import com.example.pitchvision.domain.matches.MatchesException
import com.example.pitchvision.domain.matches.MatchesRemote
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONException

/**
 * Client for football-data.org (v4). The free plan allows 10 requests per minute, so a whole
 * season is fetched in one request per competition and split into upcoming/played on the device.
 */
class MatchesApi(
    private val apiKey: String,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build(),
    private val baseUrl: String = "https://api.football-data.org/v4",
) : MatchesRemote {
    override suspend fun seasonMatches(competition: Competition): List<Match> {
        if (apiKey.isBlank()) throw MatchesException.MissingApiKey
        val request = Request.Builder()
            .url("$baseUrl/competitions/${competition.code}/matches")
            .header("X-Auth-Token", apiKey)
            .build()
        val text = execute(request)
        return withContext(Dispatchers.Default) {
            try {
                MatchesParser.parse(text, competition.code)
            } catch (e: JSONException) {
                throw MatchesException.InvalidResponse(e.message)
            }
        }
    }

    private suspend fun execute(request: Request): String {
        val response = try {
            client.newCall(request).await()
        } catch (e: IOException) {
            throw MatchesException.Network(e.message)
        }
        return withContext(Dispatchers.IO) {
            response.use {
                val body = try {
                    it.body?.string().orEmpty()
                } catch (e: IOException) {
                    throw MatchesException.Network(e.message)
                }
                when {
                    it.isSuccessful -> body
                    it.code == 429 -> throw MatchesException.RateLimited
                    it.code == 400 || it.code == 403 -> throw MatchesException.NotAllowed
                    else -> throw MatchesException.Server(it.code)
                }
            }
        }
    }
}
