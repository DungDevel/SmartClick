package com.example.smartclick.app.features.screenshots

import android.net.Uri
import android.content.IntentSender
import com.example.smartclick.app.domain.repository.PhoneImageStore
import com.example.smartclick.app.domain.repository.SavedScreenshotDeleteResult
import com.example.smartclick.app.domain.repository.StoredScreenshot
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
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

    @Test fun successfulSavedDeleteRefreshesAndEmitsSuccessCount() = runTest(dispatcher) {
        val saved = image("saved", 10, false)
        store.images = listOf(saved)
        store.deleteAllOnRequest = true
        val effects = mutableListOf<GalleryEffect>()
        val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.effects.collect(effects::add) }
        viewModel.refresh(); advanceUntilIdle()
        viewModel.toggle(saved.uri); viewModel.confirmDialog(true); viewModel.deleteConfirmed(); advanceUntilIdle()
        assertTrue(viewModel.state.value.images.isEmpty())
        assertEquals(listOf(GalleryEffect.ShowDeleteSuccess(1)), effects)
        collector.cancel()
    }

    @Test fun deleteFailureShowsGenericErrorAndKeepsImageInList() = runTest(dispatcher) {
        val saved = image("saved", 10, false)
        store.images = listOf(saved)
        store.requestFailure = SecurityException("app has no access to ${saved.uri}")
        viewModel.refresh(); advanceUntilIdle()
        viewModel.toggle(saved.uri); viewModel.confirmDialog(true); viewModel.deleteConfirmed(); advanceUntilIdle()
        assertEquals(1, store.requestDeleteCalls)
        assertEquals(listOf(saved.uri), viewModel.state.value.images.map { it.uri })
        assertEquals(GalleryError.DELETE_FAILED, viewModel.state.value.error)
        assertFalse(viewModel.state.value.error.toString().contains(saved.uri.toString()))
    }

    @Test fun mixedDeleteAfterSystemSuccessNeverRetriesDeletedSavedUri() = runTest(dispatcher) {
        val temporary = image("temp", 20, true)
        val saved = image("saved", 10, false)
        store.images = listOf(temporary, saved)
        store.systemConfirmation = mockk(relaxed = true)
        val effects = mutableListOf<GalleryEffect>()
        val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.effects.collect(effects::add) }
        viewModel.refresh(); advanceUntilIdle()
        viewModel.toggle(temporary.uri); viewModel.toggle(saved.uri)
        viewModel.confirmDialog(true); viewModel.deleteConfirmed(); advanceUntilIdle()
        assertEquals(listOf(temporary.uri), store.unsavedDeleted)
        assertTrue(viewModel.state.value.deleteConfirmationPending)
        store.completeSystemDelete()
        viewModel.systemDeleteResult(true); advanceUntilIdle()
        assertEquals(0, store.retryDeleteCalls)
        assertTrue(viewModel.state.value.images.isEmpty())
        assertNull(viewModel.state.value.error)
        assertEquals(listOf(GalleryEffect.ConfirmSystemDelete(requireNotNull(store.systemConfirmation)), GalleryEffect.ShowDeleteSuccess(2)), effects)
        collector.cancel()
    }

    @Test fun systemDeleteCancelKeepsSavedImageAndShowsNoSuccess() = runTest(dispatcher) {
        val temporary = image("temp", 20, true)
        val saved = image("saved", 10, false)
        store.images = listOf(temporary, saved)
        store.systemConfirmation = mockk(relaxed = true)
        val effects = mutableListOf<GalleryEffect>()
        val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.effects.collect(effects::add) }
        viewModel.refresh(); advanceUntilIdle()
        viewModel.toggle(temporary.uri); viewModel.toggle(saved.uri)
        viewModel.confirmDialog(true); viewModel.deleteConfirmed(); advanceUntilIdle()
        viewModel.systemDeleteResult(false); advanceUntilIdle()
        assertEquals(listOf(saved.uri), viewModel.state.value.images.map { it.uri })
        assertFalse(effects.any { it is GalleryEffect.ShowDeleteSuccess })
        collector.cancel()
    }

    @Test fun recoverableDeleteRetriesOnlyAfterSystemApproval() = runTest(dispatcher) {
        val saved = image("saved", 10, false)
        store.images = listOf(saved)
        store.systemConfirmation = mockk(relaxed = true)
        store.retryAfterConfirmation = true
        val effects = mutableListOf<GalleryEffect>()
        val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.effects.collect(effects::add) }
        viewModel.refresh(); advanceUntilIdle()
        viewModel.toggle(saved.uri); viewModel.confirmDialog(true); viewModel.deleteConfirmed(); advanceUntilIdle()
        assertEquals(0, store.retryDeleteCalls)
        viewModel.systemDeleteResult(true); advanceUntilIdle()
        assertEquals(1, store.retryDeleteCalls)
        assertTrue(viewModel.state.value.images.isEmpty())
        assertEquals(GalleryEffect.ShowDeleteSuccess(1), effects.last())
        collector.cancel()
    }

    private fun image(name: String, modified: Long, unsaved: Boolean): StoredScreenshot {
        val uri = mockk<Uri>()
        val value = if (unsaved) "file:///cache/$name" else "content://media/$name"
        io.mockk.every { uri.lastPathSegment } returns name
        io.mockk.every { uri.scheme } returns if (unsaved) "file" else "content"
        io.mockk.every { uri.toString() } returns value
        io.mockk.every { uri.hashCode() } returns value.hashCode()
        io.mockk.every { uri.equals(any()) } answers { firstArg<Any>() === uri }
        return StoredScreenshot(uri, modified, unsaved)
    }

    private class FakeStore : PhoneImageStore {
        var images = emptyList<StoredScreenshot>()
        val unsavedDeleted = mutableListOf<Uri>()
        var systemConfirmation: IntentSender? = null
        var directDeleted: Set<Uri> = emptySet()
        var deleteAllOnRequest = false
        var requestFailure: Throwable? = null
        var retryAfterConfirmation = false
        var requestDeleteCalls = 0
        var retryDeleteCalls = 0
        override suspend fun save(uri: Uri) = Result.success(uri)
        override suspend fun delete(uri: Uri) = true
        override suspend fun listScreenshots() = images.filterNot { it.uri in unsavedDeleted || it.uri in directDeleted }
        override suspend fun deleteUnsaved(uri: Uri): Boolean { unsavedDeleted += uri; return true }
        override suspend fun requestDeleteSaved(uris: List<Uri>): SavedScreenshotDeleteResult {
            requestDeleteCalls++
            requestFailure?.let { throw it }
            if (deleteAllOnRequest) {
                directDeleted = directDeleted + uris
                return SavedScreenshotDeleteResult(deleted = uris.toSet())
            }
            return if (systemConfirmation != null) SavedScreenshotDeleteResult(confirmation = systemConfirmation, requiresRetryAfterConfirmation = retryAfterConfirmation)
            else SavedScreenshotDeleteResult(deleted = directDeleted.intersect(uris.toSet()))
        }
        override suspend fun retryDeleteSaved(uris: List<Uri>): SavedScreenshotDeleteResult {
            retryDeleteCalls++
            if (uris.any { it in directDeleted }) throw SecurityException("Deleted URI was accessed again")
            directDeleted = directDeleted + uris
            return SavedScreenshotDeleteResult(deleted = uris.toSet())
        }
        fun completeSystemDelete() { directDeleted = directDeleted + images.filterNot(StoredScreenshot::unsaved).map { it.uri } }
    }
}
