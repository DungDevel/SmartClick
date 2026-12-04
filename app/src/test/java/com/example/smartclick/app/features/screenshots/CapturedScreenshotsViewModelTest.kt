package com.example.smartclick.app.features.screenshots

import android.net.Uri
import com.example.smartclick.app.domain.repository.PhoneImageStore
import com.example.smartclick.app.domain.repository.SavedScreenshotDeleteResult
import com.example.smartclick.app.domain.repository.StoredScreenshot
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CapturedScreenshotsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var store: FakeStore
    private lateinit var viewModel: CapturedScreenshotsViewModel

    @Before fun setup() {
        Dispatchers.setMain(dispatcher)
        store = FakeStore()
        viewModel = CapturedScreenshotsViewModel(store)
    }
    @After fun tearDown() = Dispatchers.resetMain()

    @Test fun galleryMergesBothSourcesNewestFirstAndKeepsUnsavedLabelFlag() = runTest(dispatcher) {
        store.images = listOf(image("saved-old", 10, false), image("temp-new", 30, true), image("saved-new", 20, false))
        viewModel.refresh(); advanceUntilIdle()
        assertEquals(listOf("temp-new", "saved-new", "saved-old"), viewModel.state.value.images.map { it.uri.lastPathSegment })
        assertTrue(viewModel.state.value.images.first().unsaved)
    }

    @Test fun selectionCanToggleMultipleAndEmptyStateIsRepresentedByEmptyList() = runTest(dispatcher) {
        store.images = listOf(image("one", 1, true), image("two", 2, false))
        viewModel.refresh(); advanceUntilIdle()
        val first = store.images[0].uri
        val second = store.images[1].uri
        viewModel.toggle(first); viewModel.toggle(second); viewModel.toggle(first)
        assertEquals(setOf(second), viewModel.state.value.selected)
        store.images = emptyList(); viewModel.refresh(); advanceUntilIdle()
        assertTrue(viewModel.state.value.images.isEmpty())
    }

    @Test fun mixedDeleteRemovesUnsavedAfterAppConfirmAndSystemCancelKeepsSaved() = runTest(dispatcher) {
        val temporary = image("temp", 2, true)
        val saved = image("saved", 1, false)
        store.images = listOf(temporary, saved)
        store.systemConfirmation = mockk(relaxed = true)
        viewModel.refresh(); advanceUntilIdle()
        viewModel.toggle(temporary.uri); viewModel.toggle(saved.uri)
        viewModel.confirmDialog(true); viewModel.deleteConfirmed(); advanceUntilIdle()
        assertEquals(listOf(temporary.uri), store.unsavedDeleted)
        assertTrue(viewModel.state.value.deleteConfirmationPending)
        viewModel.systemDeleteResult(false); advanceUntilIdle()
        assertEquals(listOf(saved.uri), viewModel.state.value.images.map { it.uri })
    }

    private fun image(name: String, modified: Long, unsaved: Boolean): StoredScreenshot {
        val uri = mockk<Uri>()
        io.mockk.every { uri.lastPathSegment } returns name
        io.mockk.every { uri.scheme } returns if (unsaved) "file" else "content"
        io.mockk.every { uri.toString() } returns "test://$name"
        return StoredScreenshot(uri, modified, unsaved)
    }

    private class FakeStore : PhoneImageStore {
        var images = emptyList<StoredScreenshot>()
        val unsavedDeleted = mutableListOf<Uri>()
        var systemConfirmation: android.content.IntentSender? = null
        override suspend fun save(uri: Uri) = Result.success(uri)
        override suspend fun delete(uri: Uri) = true
        override suspend fun listScreenshots() = images.filterNot { it.uri in unsavedDeleted }
        override suspend fun deleteUnsaved(uri: Uri): Boolean { unsavedDeleted += uri; return true }
        override suspend fun requestDeleteSaved(uris: List<Uri>) = SavedScreenshotDeleteResult(confirmation = systemConfirmation)
    }
}
