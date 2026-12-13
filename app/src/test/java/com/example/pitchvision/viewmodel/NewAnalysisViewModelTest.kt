package com.example.pitchvision.viewmodel

import com.example.pitchvision.domain.analysis.AnalysisException
import com.example.pitchvision.domain.analysis.Engine
import java.io.IOException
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
class NewAnalysisViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeAnalysisRepository()
    private val viewModel = NewAnalysisViewModel(repository, USER)

    private fun pickVideo() = viewModel.onVideoPicked(VIDEO, "partido.mp4")

    @Test
    fun `cannot submit until a video and a title are set`() {
        assertFalse(viewModel.state.value.canSubmit)

        pickVideo()
        assertEquals("partido.mp4", viewModel.state.value.title)
        assertTrue(viewModel.state.value.canSubmit)

        viewModel.onTitleChange("   ")
        assertFalse(viewModel.state.value.canSubmit)
    }

    @Test
    fun `picking another video keeps the title typed by the user`() {
        viewModel.onTitleChange("Final de liga")
        pickVideo()

        assertEquals("Final de liga", viewModel.state.value.title)
    }

    @Test
    fun `the title is limited to 60 characters`() {
        viewModel.onTitleChange("a".repeat(80))

        assertEquals(60, viewModel.state.value.title.length)
    }

    @Test
    fun `submitting without a video does nothing`() {
        viewModel.onTitleChange("Final de liga")
        viewModel.submit()

        assertTrue(repository.submissions.isEmpty())
    }

    @Test
    fun `submit uploads the video with the top view engine and a trimmed title`() {
        pickVideo()
        viewModel.onTitleChange("  Final de liga  ")
        viewModel.submit()

        assertEquals(
            listOf(FakeAnalysisRepository.Submission(USER, VIDEO, "Final de liga", Engine.TOPVIEW)),
            repository.submissions,
        )
        val state = viewModel.state.value
        assertEquals(FakeAnalysisRepository.JOB_ID, state.createdId)
        assertFalse(state.uploading)
        assertNull(state.error)
    }

    @Test
    fun `while uploading the button is disabled and a second tap is ignored`() = runTest {
        val gate = CompletableDeferred<Unit>()
        repository.uploadGate = gate
        pickVideo()

        viewModel.submit()
        assertTrue(viewModel.state.value.uploading)
        assertFalse(viewModel.state.value.canSubmit)

        viewModel.submit()
        assertEquals(1, repository.submissions.size)

        gate.complete(Unit)
        advanceUntilIdle()
        assertFalse(viewModel.state.value.uploading)
        assertEquals(FakeAnalysisRepository.JOB_ID, viewModel.state.value.createdId)
    }

    @Test
    fun `server unreachable shows the error and lets the user try again`() {
        repository.submitError = AnalysisException.Network("Failed to connect")
        pickVideo()

        viewModel.submit()

        val state = viewModel.state.value
        assertEquals(AnalysisException.Network("Failed to connect"), state.error)
        assertFalse(state.uploading)
        assertNull(state.createdId)
        assertTrue(state.canSubmit)
    }

    @Test
    fun `an unsupported format is reported`() {
        repository.submitError = AnalysisException.UnsupportedFormat
        pickVideo()

        viewModel.submit()

        assertEquals(AnalysisException.UnsupportedFormat, viewModel.state.value.error)
    }

    @Test
    fun `picking a new video clears the previous error`() {
        repository.submitError = AnalysisException.Network()
        pickVideo()
        viewModel.submit()

        pickVideo()

        assertNull(viewModel.state.value.error)
    }

    @Test
    fun `open sample adds the bundled example without a server`() {
        viewModel.openSample()

        assertEquals(listOf("Ejemplo (datos simulados)"), repository.sampleTitles)
        assertTrue(repository.submissions.isEmpty())
        assertEquals(FakeAnalysisRepository.SAMPLE_ID, viewModel.state.value.createdId)
    }

    @Test
    fun `an unreadable example becomes an invalid response error`() {
        repository.sampleError = IOException("asset no encontrado")

        viewModel.openSample()

        val state = viewModel.state.value
        assertTrue(state.error is AnalysisException.InvalidResponse)
        assertFalse(state.uploading)
    }

    private companion object {
        const val USER = "u1"
        const val VIDEO = "content://media/video/1"
    }
}
