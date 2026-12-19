package com.example.pitchvision.data.remote

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.pitchvision.domain.analysis.AnalysisException
import com.example.pitchvision.domain.analysis.Engine
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.Response
import okio.BufferedSink
import okio.source
import org.json.JSONException
import org.json.JSONObject

/** Remote state of a job as reported by `GET /api/analyses/{id}`. */
data class RemoteAnalysis(
    val status: String, // queued | processing | done | failed
    val progress: Float,
    val error: String?,
    val resultJson: String?,
)

/** Thin OkHttp client for the Pitch Vision backend. Every call is cancellable. */
class AnalysisApi(
    context: Context,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build(),
) {
    private val resolver: ContentResolver = context.applicationContext.contentResolver

    /** Uploads the video and returns the job id. */
    suspend fun create(baseUrl: String, videoUri: Uri, engine: Engine): String {
        val (name, size) = describe(videoUri)
        val mime = (resolver.getType(videoUri) ?: "video/mp4").toMediaTypeOrNull()
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("engine", engine.apiName)
            .addFormDataPart("video", name, UriRequestBody(resolver, videoUri, mime, size))
            .build()
        val request = Request.Builder().url("$baseUrl/api/analyses").post(body).build()
        return parse(execute(request)).getString("id")
    }

    suspend fun fetch(baseUrl: String, id: String): RemoteAnalysis {
        val json = parse(execute(Request.Builder().url("$baseUrl/api/analyses/$id").build()))
        return RemoteAnalysis(
            status = json.getString("status"),
            progress = json.optDouble("progress", 0.0).toFloat(),
            error = json.optString("error").takeIf { json.has("error") && !json.isNull("error") },
            resultJson = json.optJSONObject("result")?.toString(),
        )
    }

    /** Null when the server answers `/api/health`; otherwise a short reason for the failure. */
    suspend fun health(baseUrl: String): String? = try {
        execute(Request.Builder().url("$baseUrl/api/health").build())
        null
    } catch (e: AnalysisException.Server) {
        "HTTP ${e.code}"
    } catch (e: AnalysisException) {
        e.message ?: e::class.simpleName
    }

    private fun describe(uri: Uri): Pair<String, Long> {
        var name = "video.mp4"
        var size = -1L
        resolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) cursor.getString(nameIdx)?.let { name = it }
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
            }
        }
        // The server validates the extension, so make sure the file name has one.
        if (!name.contains('.')) name += ".mp4"
        return name to size
    }

    private suspend fun execute(request: Request): String {
        val response = try {
            client.newCall(request).await()
        } catch (e: IOException) {
            throw AnalysisException.Network(e.message)
        } catch (e: IllegalArgumentException) { // malformed URL
            throw AnalysisException.Network(e.message)
        }
        // The response may be resumed on the main thread: reading the body is blocking I/O.
        return withContext(Dispatchers.IO) {
            response.use {
                val text = try {
                    it.body?.string().orEmpty()
                } catch (e: IOException) {
                    throw AnalysisException.Network(e.message)
                }
                if (!it.isSuccessful) throw errorFor(it.code, text)
                text
            }
        }
    }

    private fun errorFor(code: Int, body: String): AnalysisException {
        val detail = try {
            JSONObject(body).optString("detail").ifBlank { null }
        } catch (e: JSONException) {
            null
        }
        return when (code) {
            413 -> AnalysisException.TooLarge
            415 -> AnalysisException.UnsupportedFormat
            404 -> AnalysisException.NotFound
            else -> AnalysisException.Server(code, detail)
        }
    }

    private fun parse(text: String): JSONObject = try {
        JSONObject(text)
    } catch (e: JSONException) {
        throw AnalysisException.InvalidResponse(e.message)
    }
}

internal suspend fun Call.await(): Response = suspendCancellableCoroutine { cont ->
    cont.invokeOnCancellation { cancel() }
    enqueue(
        object : Callback {
            override fun onResponse(call: Call, response: Response) = cont.resume(response)

            override fun onFailure(call: Call, e: IOException) = cont.resumeWithException(e)
        },
    )
}

/** Streams the picked video straight from its content URI, never loading it in memory. */
private class UriRequestBody(
    private val resolver: ContentResolver,
    private val uri: Uri,
    private val mime: MediaType?,
    private val size: Long,
) : RequestBody() {
    override fun contentType(): MediaType? = mime

    override fun contentLength(): Long = size

    override fun writeTo(sink: BufferedSink) {
        val input = resolver.openInputStream(uri) ?: throw IOException("No se pudo leer el vídeo")
        input.use { sink.writeAll(it.source()) }
    }
}
