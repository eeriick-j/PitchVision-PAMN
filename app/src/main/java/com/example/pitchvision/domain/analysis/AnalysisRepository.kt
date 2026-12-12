package com.example.pitchvision.domain.analysis

import kotlinx.coroutines.flow.Flow

interface AnalysisRepository {
    fun observeAll(userId: String): Flow<List<AnalysisSummary>>

    fun observe(id: String): Flow<AnalysisDetail?>

    /**
     * Uploads the video and registers the analysis. Returns once the server accepted the job;
     * progress is then tracked in the background and exposed through [observe].
     */
    suspend fun submit(userId: String, videoUri: String, title: String, engine: Engine): String

    /** Resumes tracking jobs that were still running when the app was closed. */
    fun resumePending(userId: String)

    suspend fun delete(id: String)
}
