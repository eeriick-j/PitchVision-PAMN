package com.example.pitchvision.viewmodel

import com.example.pitchvision.domain.analysis.AnalysisDetail
import com.example.pitchvision.domain.analysis.AnalysisStatus
import com.example.pitchvision.domain.analysis.AnalysisSummary
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ResultViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeAnalysisRepository()

    /** The state is only computed while someone observes it, as the screen does. */
    private fun TestScope.observe(viewModel: ResultViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect {} }
    }

    private fun store(summary: AnalysisSummary, withResult: Boolean) {
        val detail = AnalysisDetail(summary, if (withResult) testResult() else null)
        repository.details.value = repository.details.value + (summary.id to detail)
    }

    @Test
    fun `starts in the loading state`() {
        val viewModel = ResultViewModel(repository, "a1")

        assertEquals(ResultUiState.Loading, viewModel.state.value)
    }

    @Test
    fun `an id that is not in the history is not found`() = runTest {
        val viewModel = ResultViewModel(repository, "desconocido")
        observe(viewModel)

        assertEquals(ResultUiState.NotFound, viewModel.state.value)
    }

    @Test
    fun `an analysis in progress shows its progress`() = runTest {
        store(testSummary(status = AnalysisStatus.PROCESSING, progress = 0.4f), withResult = false)
        val viewModel = ResultViewModel(repository, "a1")
        observe(viewModel)

        val state = viewModel.state.value
        assertTrue(state is ResultUiState.Processing)
        assertEquals(0.4f, (state as ResultUiState.Processing).summary.progress, 0f)
    }

    @Test
    fun `a finished analysis with its result is ready`() = runTest {
        store(testSummary(status = AnalysisStatus.DONE), withResult = true)
        val viewModel = ResultViewModel(repository, "a1")
        observe(viewModel)

        val state = viewModel.state.value
        assertTrue(state is ResultUiState.Ready)
        assertEquals(testResult(), (state as ResultUiState.Ready).result)
    }

    @Test
    fun `a failed analysis shows the server error`() = runTest {
        store(testSummary(status = AnalysisStatus.FAILED, error = "No se pudo detectar el campo"), withResult = false)
        val viewModel = ResultViewModel(repository, "a1")
        observe(viewModel)

        val state = viewModel.state.value
        assertTrue(state is ResultUiState.Failed)
        assertEquals("No se pudo detectar el campo", (state as ResultUiState.Failed).summary.error)
    }

    @Test
    fun `a finished analysis without a result is treated as failed`() = runTest {
        store(testSummary(status = AnalysisStatus.DONE), withResult = false)
        val viewModel = ResultViewModel(repository, "a1")
        observe(viewModel)

        assertTrue(viewModel.state.value is ResultUiState.Failed)
    }

    @Test
    fun `the screen moves from processing to ready when the server finishes`() = runTest {
        store(testSummary(status = AnalysisStatus.PROCESSING, progress = 0.9f), withResult = false)
        val viewModel = ResultViewModel(repository, "a1")
        observe(viewModel)
        assertTrue(viewModel.state.value is ResultUiState.Processing)

        store(testSummary(status = AnalysisStatus.DONE), withResult = true)

        assertTrue(viewModel.state.value is ResultUiState.Ready)
    }
}
