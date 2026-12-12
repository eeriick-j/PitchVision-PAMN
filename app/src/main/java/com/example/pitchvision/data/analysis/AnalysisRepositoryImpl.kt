package com.example.pitchvision.data.analysis

import android.net.Uri
import com.example.pitchvision.data.local.AnalysisDao
import com.example.pitchvision.data.local.AnalysisEntity
import com.example.pitchvision.data.local.AnalysisRow
import com.example.pitchvision.data.remote.AnalysisApi
import com.example.pitchvision.data.remote.ResultParser
import com.example.pitchvision.domain.analysis.AnalysisDetail
import com.example.pitchvision.domain.analysis.AnalysisException
import com.example.pitchvision.domain.analysis.AnalysisRepository
import com.example.pitchvision.domain.analysis.AnalysisStatus
import com.example.pitchvision.domain.analysis.AnalysisSummary
import com.example.pitchvision.domain.analysis.Engine
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONException

/**
 * Single source of truth is Room: the UI only observes the database, and a background
 * coroutine (owned by [scope], so it outlives screens) polls the server and writes progress.
 * Finished analyses stay readable offline.
 */
class AnalysisRepositoryImpl(
    private val dao: AnalysisDao,
    private val api: AnalysisApi,
    private val settings: SettingsStore,
    private val scope: CoroutineScope,
    /** Reads the bundled example result; injected so the repository stays free of Android assets. */
    private val sampleJson: () -> String = { error("No hay resultado de ejemplo") },
    private val clock: () -> Long = System::currentTimeMillis,
) : AnalysisRepository {
    private val tracking: MutableSet<String> = ConcurrentHashMap.newKeySet()

    override fun observeAll(userId: String): Flow<List<AnalysisSummary>> =
        dao.observeAll(userId).map { rows -> rows.map(AnalysisRow::toSummary) }

    override fun observe(id: String): Flow<AnalysisDetail?> =
        dao.observe(id)
            .map { entity -> entity?.let { toDetail(it) } }
            .flowOn(Dispatchers.Default) // parsing a ~100 KB document stays off the main thread

    override suspend fun submit(userId: String, videoUri: String, title: String, engine: Engine): String {
        val baseUrl = settings.serverUrl.first()
        val id = api.create(baseUrl, Uri.parse(videoUri), engine)
        dao.insert(
            AnalysisEntity(
                id = id,
                userId = userId,
                title = title,
                createdAt = clock(),
                engine = engine.apiName,
                status = AnalysisStatus.PROCESSING.name,
                progress = 0f,
                error = null,
                resultJson = null,
            ),
        )
        track(id)
        return id
    }

    override suspend fun addSample(userId: String, title: String): String {
        val json = withContext(Dispatchers.IO) { sampleJson() }
        val id = "ejemplo-" + UUID.randomUUID().toString().take(8)
        dao.insert(
            AnalysisEntity(
                id = id,
                userId = userId,
                title = title,
                createdAt = clock(),
                engine = Engine.DEMO.apiName,
                status = AnalysisStatus.DONE.name,
                progress = 1f,
                error = null,
                resultJson = json,
            ),
        )
        return id
    }

    override fun resumePending(userId: String) {
        scope.launch {
            dao.pending(userId).forEach { track(it.id) }
        }
    }

    override suspend fun delete(id: String) = dao.delete(id)

    private fun track(id: String) {
        if (!tracking.add(id)) return
        scope.launch {
            try {
                poll(id)
            } finally {
                tracking.remove(id)
            }
        }
    }

    private suspend fun poll(id: String) {
        var failures = 0
        while (true) {
            try {
                val baseUrl = settings.serverUrl.first()
                val remote = api.fetch(baseUrl, id)
                failures = 0
                when (remote.status) {
                    "done" -> {
                        val json = remote.resultJson
                        if (json == null) dao.fail(id, "El servidor no devolvió el resultado.") else dao.complete(id, json)
                        return
                    }

                    "failed" -> {
                        dao.fail(id, remote.error ?: "El análisis ha fallado en el servidor.")
                        return
                    }

                    else -> dao.setProgress(id, remote.progress)
                }
            } catch (e: AnalysisException.NotFound) {
                dao.fail(id, "El servidor ya no conserva este análisis.")
                return
            } catch (e: AnalysisException) {
                // Transient problems (Wi-Fi drop, server restart) are retried a few times.
                if (++failures >= MAX_FAILURES) {
                    dao.fail(id, "Se perdió la conexión con el servidor.")
                    return
                }
            }
            delay(POLL_INTERVAL_MS)
        }
    }

    private fun toDetail(entity: AnalysisEntity): AnalysisDetail {
        val summary = AnalysisSummary(
            id = entity.id,
            title = entity.title,
            createdAt = entity.createdAt,
            engine = Engine.fromApi(entity.engine),
            status = AnalysisStatus.valueOf(entity.status),
            progress = entity.progress,
            error = entity.error,
        )
        val json = entity.resultJson ?: return AnalysisDetail(summary, null)
        return try {
            AnalysisDetail(summary, ResultParser.parse(json))
        } catch (e: JSONException) {
            AnalysisDetail(summary.copy(status = AnalysisStatus.FAILED, error = "El resultado guardado está dañado."), null)
        }
    }

    private companion object {
        const val POLL_INTERVAL_MS = 1_500L
        const val MAX_FAILURES = 5
    }
}

private fun AnalysisRow.toSummary() = AnalysisSummary(
    id = id,
    title = title,
    createdAt = createdAt,
    engine = Engine.fromApi(engine),
    status = AnalysisStatus.valueOf(status),
    progress = progress,
    error = error,
)
