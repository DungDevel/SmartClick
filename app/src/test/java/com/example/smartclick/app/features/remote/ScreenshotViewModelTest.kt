package com.example.smartclick.app.features.remote

import android.net.Uri
import com.example.smartclick.app.domain.connection.IActiveTvSession
import com.example.smartclick.app.domain.connection.ITvController
import com.example.smartclick.app.domain.connection.DebugScreenCaptureOverride
import com.example.smartclick.app.domain.connection.ScreenCaptureFailure
import com.example.smartclick.app.domain.connection.ScreenCaptureResult
import com.example.smartclick.app.domain.connection.TvConnectionState
import com.example.smartclick.app.domain.repository.ISettingsRepository
import com.example.smartclick.app.domain.repository.IScreenshotRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ScreenshotViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repository = mockk<IScreenshotRepository>(relaxed = true)
    private val controller = mockk<ITvController>(relaxed = true)
    private val currentController = MutableStateFlow<ITvController?>(null)
    private val session = mockk<IActiveTvSession>(relaxed = true)
    private lateinit var viewModel: ScreenshotViewModel

    @Before fun setup() {
        Dispatchers.setMain(dispatcher)
        every { session.currentController } returns currentController
        every { session.connectionState } returns MutableStateFlow(TvConnectionState.Idle)
        viewModel = ScreenshotViewModel(repository, session, mockk<ISettingsRepository>(relaxed = true), mockk<DebugScreenCaptureOverride>(relaxed = true))
    }

    @After fun tearDown() { Dispatchers.resetMain() }

    @Test fun deleteDoesNothingBeforeCapture() = runTest(dispatcher) {
        viewModel.delete()
        advanceUntilIdle()
        assertNull(viewModel.lastCapturedUri)
        coVerify(exactly = 0) { repository.delete(any()) }
    }

    @Test fun shotReportsUnsupportedProviderFailure() = runTest(dispatcher) {
        currentController.value = controller
        coEvery { repository.capture() } returns Result.failure(IllegalStateException("UNSUPPORTED"))
        coEvery { repository.lastFailure() } returns ScreenCaptureResult.Failure(ScreenCaptureFailure.UNSUPPORTED)
        viewModel.capture()
        advanceUntilIdle()
        assertEquals(ScreenshotState.Error(ScreenCaptureFailure.UNSUPPORTED), viewModel.state.value)
    }

    @Test fun supportedShotStoresLastUriAndDeleteClearsIt() = runTest(dispatcher) {
        val uri = mockk<Uri>()
        every { uri.scheme } returns "file"
        currentController.value = controller
        coEvery { repository.capture() } returns Result.success(uri)
        every { repository.lastCaptureLooksBlack() } returns false
        coEvery { repository.deleteTemporary(uri) } returns true
        viewModel.capture()
        advanceUntilIdle()
        assertEquals(uri, viewModel.lastCapturedUri)
        viewModel.delete()
        advanceUntilIdle()
        assertNull(viewModel.lastCapturedUri)
        assertEquals(ScreenshotState.Deleted, viewModel.state.value)
    }

    @Test fun dismissingPreviewKeepsUnsavedScreenshot() = runTest(dispatcher) {
        val temporary = mockk<Uri>()
        every { temporary.scheme } returns "file"
        currentController.value = controller
        coEvery { repository.capture() } returns Result.success(temporary)
        every { repository.lastCaptureLooksBlack() } returns false
        viewModel.capture(); advanceUntilIdle()
        viewModel.dismissPreview()
        assertEquals(temporary, viewModel.lastCapturedUri)
        coVerify(exactly = 0) { repository.deleteTemporary(any()) }
    }

    @Test fun saveSuccessMovesToSavedStateAndSheetDeleteDoesNotDeleteLibraryCopy() = runTest(dispatcher) {
        val temporary = mockk<Uri>()
        val saved = mockk<Uri>()
        every { temporary.scheme } returns "file"
        every { saved.scheme } returns "content"
        currentController.value = controller
        coEvery { repository.capture() } returns Result.success(temporary)
        every { repository.lastCaptureLooksBlack() } returns false
        coEvery { repository.saveToPhone(temporary) } returns Result.success(saved)
        coEvery { repository.deleteTemporary(temporary) } returns true

        viewModel.capture()
        advanceUntilIdle()
        viewModel.saveToPhone()
        advanceUntilIdle()

        assertEquals(saved, viewModel.lastCapturedUri)
        assertEquals(ScreenshotState.Saved(saved, false), viewModel.state.value)
        coVerify(exactly = 1) { repository.deleteTemporary(temporary) }

        viewModel.delete()
        advanceUntilIdle()
        assertEquals(saved, viewModel.lastCapturedUri)
        coVerify(exactly = 0) { repository.delete(saved) }
    }

    @Test fun saveFailureKeepsCapturedImageAndRetryCanSucceed() = runTest(dispatcher) {
        val temporary = mockk<Uri>()
        val saved = mockk<Uri>()
        every { temporary.scheme } returns "file"
        every { saved.scheme } returns "content"
        currentController.value = controller
        coEvery { repository.capture() } returns Result.success(temporary)
        every { repository.lastCaptureLooksBlack() } returns false
        coEvery { repository.saveToPhone(temporary) } returnsMany listOf(
            Result.failure(IllegalStateException("Unable to write image")),
            Result.success(saved)
        )
        coEvery { repository.deleteTemporary(temporary) } returns true

        viewModel.capture()
        advanceUntilIdle()
        viewModel.saveToPhone()
        advanceUntilIdle()

        assertEquals(temporary, viewModel.lastCapturedUri)
        assertEquals("Unable to write image", (viewModel.state.value as ScreenshotState.SaveFailed).detail)
        viewModel.saveToPhone()
        advanceUntilIdle()

        assertEquals(saved, viewModel.lastCapturedUri)
        assertEquals(ScreenshotState.Saved(saved, false), viewModel.state.value)
        coVerify(exactly = 2) { repository.saveToPhone(temporary) }
    }

    @Test fun blackCaptureSetsWarningFlagForPreview() = runTest(dispatcher) {
        val uri = mockk<Uri>()
        currentController.value = controller
        coEvery { repository.capture() } returns Result.success(uri)
        every { repository.lastCaptureLooksBlack() } returns true

        viewModel.capture()
        advanceUntilIdle()

        val captured = viewModel.state.value as ScreenshotState.Captured
        assertTrue(captured.looksBlack)
    }
}
