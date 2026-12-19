package com.example.pitchvision.viewmodel

import com.example.pitchvision.domain.matches.Competition
import com.example.pitchvision.domain.matches.MatchStatus
import com.example.pitchvision.domain.matches.MatchesException
import com.example.pitchvision.domain.matches.testMatch
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MatchesViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeMatchesRepository()
    private val now = 1_000_000L

    private fun viewModel() = MatchesViewModel(repository, clock = { now })

    private val laliga = listOf(
        testMatch(1, MatchStatus.FINISHED, now - 2_000),
        testMatch(2, MatchStatus.SCHEDULED, now + 5_000),
        testMatch(3, MatchStatus.FINISHED, now - 1_000),
        testMatch(4, MatchStatus.SCHEDULED, now + 1_000),
    )

    @Test
    fun `on start it shows LaLiga and refreshes without forcing`() {
        val viewModel = viewModel()

        assertEquals(Competition.LALIGA, viewModel.state.value.competition)
        assertEquals(listOf(FakeMatchesRepository.Refresh(Competition.LALIGA, force = false)), repository.refreshes)
    }

    @Test
    fun `the list is null while the cache has not been read`() {
        val viewModel = viewModel()

        assertNull(viewModel.state.value.shown)
    }

    @Test
    fun `the upcoming tab shows the next matches by date`() {
        repository.seasons.value = mapOf(Competition.LALIGA to laliga)
        val viewModel = viewModel()

        assertEquals(listOf(4L, 2L), viewModel.state.value.shown?.map { it.id })
    }

    @Test
    fun `the results tab shows finished matches, most recent first`() {
        repository.seasons.value = mapOf(Competition.LALIGA to laliga)
        val viewModel = viewModel()

        viewModel.selectTab(MatchTab.RESULTS)

        assertEquals(listOf(3L, 1L), viewModel.state.value.shown?.map { it.id })
    }

    @Test
    fun `changing the league shows its matches and refreshes it`() {
        repository.seasons.value = mapOf(
            Competition.LALIGA to laliga,
            Competition.PREMIER_LEAGUE to listOf(testMatch(9, MatchStatus.SCHEDULED, now + 1_000, "PL")),
        )
        val viewModel = viewModel()

        viewModel.selectCompetition(Competition.PREMIER_LEAGUE)

        assertEquals(Competition.PREMIER_LEAGUE, viewModel.state.value.competition)
        assertEquals(listOf(9L), viewModel.state.value.shown?.map { it.id })
        assertEquals(FakeMatchesRepository.Refresh(Competition.PREMIER_LEAGUE, force = false), repository.refreshes.last())
    }

    @Test
    fun `pull to refresh forces the download`() {
        val viewModel = viewModel()

        viewModel.refresh()

        assertEquals(FakeMatchesRepository.Refresh(Competition.LALIGA, force = true), repository.refreshes.last())
    }

    @Test
    fun `a failed download shows the error and keeps the cached matches`() {
        repository.seasons.value = mapOf(Competition.LALIGA to laliga)
        repository.error = MatchesException.MissingApiKey

        val viewModel = viewModel()

        val state = viewModel.state.value
        assertEquals(MatchesException.MissingApiKey, state.error)
        assertFalse(state.refreshing)
        assertEquals(2, state.shown?.size)
    }

    @Test
    fun `dismissing the error clears it`() {
        repository.error = MatchesException.RateLimited
        val viewModel = viewModel()

        viewModel.dismissError()

        assertNull(viewModel.state.value.error)
    }

    @Test
    fun `while downloading a second pull is ignored`() = runTest {
        val gate = CompletableDeferred<Unit>()
        repository.gate = gate
        val viewModel = viewModel()
        assertTrue(viewModel.state.value.refreshing)

        viewModel.refresh()
        assertEquals(1, repository.refreshes.size)

        gate.complete(Unit)
        advanceUntilIdle()
        assertFalse(viewModel.state.value.refreshing)
        assertEquals(123L, viewModel.state.value.lastUpdated)
    }

    @Test
    fun `changing the league while downloading cancels it and downloads the new one`() = runTest {
        repository.gate = CompletableDeferred()
        val viewModel = viewModel()

        viewModel.selectCompetition(Competition.SERIE_A)

        assertEquals(
            listOf(
                FakeMatchesRepository.Refresh(Competition.LALIGA, force = false),
                FakeMatchesRepository.Refresh(Competition.SERIE_A, force = false),
            ),
            repository.refreshes,
        )
        assertTrue(viewModel.state.value.refreshing)
    }
}
