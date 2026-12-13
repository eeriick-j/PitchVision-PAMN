package com.example.pitchvision.viewmodel

import com.example.pitchvision.domain.analysis.AnalysisDetail
import com.example.pitchvision.domain.analysis.AnalysisException
import com.example.pitchvision.domain.analysis.AnalysisRepository
import com.example.pitchvision.domain.analysis.AnalysisResult
import com.example.pitchvision.domain.analysis.AnalysisStatus
import com.example.pitchvision.domain.analysis.AnalysisSummary
import com.example.pitchvision.domain.analysis.Engine
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** In-memory repository: no Room, no network. Records every call so tests can check them. */
class FakeAnalysisRepository : AnalysisRepository {
    data class Submission(val userId: String, val videoUri: String, val title: String, val engine: Engine)

    val history = MutableStateFlow<List<AnalysisSummary>>(emptyList())
    val details = MutableStateFlow<Map<String, AnalysisDetail>>(emptyMap())

    val submissions = mutableListOf<Submission>()
    val sampleTitles = mutableListOf<String>()
    val resumedUsers = mutableListOf<String>()
    val deletedIds = mutableListOf<String>()

    /** When set, an upload stays "in flight" until the test completes it. */
    var uploadGate: CompletableDeferred<Unit>? = null
    var submitError: AnalysisException? = null
    var sampleError: IOException? = null

    override fun observeAll(userId: String): Flow<List<AnalysisSummary>> = history

    override fun observe(id: String): Flow<AnalysisDetail?> = details.map { it[id] }

    override suspend fun submit(userId: String, videoUri: String, title: String, engine: Engine): String {
        submissions += Submission(userId, videoUri, title, engine)
        uploadGate?.await()
        submitError?.let { throw it }
        return JOB_ID
    }

    override suspend fun addSample(userId: String, title: String): String {
        sampleTitles += title
        sampleError?.let { throw it }
        return SAMPLE_ID
    }

    override fun resumePending(userId: String) {
        resumedUsers += userId
    }

    override suspend fun delete(id: String) {
        deletedIds += id
    }

    companion object {
        const val JOB_ID = "job-1"
        const val SAMPLE_ID = "ejemplo-1"
    }
}

fun testSummary(
    id: String = "a1",
    status: AnalysisStatus = AnalysisStatus.DONE,
    progress: Float = 1f,
    error: String? = null,
) = AnalysisSummary(
    id = id,
    title = "Partido $id",
    createdAt = 0L,
    engine = Engine.TOPVIEW,
    status = status,
    progress = progress,
    error = error,
)

fun testResult() = AnalysisResult(
    engine = Engine.TOPVIEW,
    simulated = false,
    pitchLength = 105f,
    pitchWidth = 68f,
    durationS = 20.0,
    minimapFps = 2f,
    teams = emptyList(),
    players = emptyList(),
    frames = emptyList(),
)
