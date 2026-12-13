package com.example.pitchvision.viewmodel

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AnalysisListViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeAnalysisRepository()

    @Test
    fun `opening the history resumes the analyses still in progress`() {
        AnalysisListViewModel(repository, "u1")

        assertEquals(listOf("u1"), repository.resumedUsers)
    }

    @Test
    fun `the history is null while loading and then lists the analyses`() = runTest {
        val analyses = listOf(testSummary("a1"), testSummary("a2"))
        repository.history.value = analyses
        val viewModel = AnalysisListViewModel(repository, "u1")

        assertNull(viewModel.analyses.value)

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.analyses.collect {} }
        assertEquals(analyses, viewModel.analyses.value)
    }

    @Test
    fun `the history follows changes in the database`() = runTest {
        val viewModel = AnalysisListViewModel(repository, "u1")
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.analyses.collect {} }
        assertEquals(emptyList<Any>(), viewModel.analyses.value)

        repository.history.value = listOf(testSummary("a1"))

        assertEquals(listOf(testSummary("a1")), viewModel.analyses.value)
    }

    @Test
    fun `delete removes the analysis through the repository`() {
        val viewModel = AnalysisListViewModel(repository, "u1")

        viewModel.delete("a1")

        assertEquals(listOf("a1"), repository.deletedIds)
    }
}
