package com.example.smartclick.app.features.screenshots

import android.net.Uri
import android.content.IntentSender
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.smartclick.app.domain.repository.PhoneImageStore
import com.example.smartclick.app.domain.repository.StoredScreenshot
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

enum class GalleryError { DELETE_FAILED, PERMISSION_DENIED }

data class CapturedScreenshotsState(
    val images: List<StoredScreenshot> = emptyList(),
    val selected: Set<Uri> = emptySet(),
    val confirmDelete: Boolean = false,
    val error: GalleryError? = null,
    val deleteConfirmationPending: Boolean = false
)

sealed interface GalleryEffect {
    data class ConfirmSystemDelete(val intentSender: IntentSender) : GalleryEffect
    data class ShowDeleteSuccess(val deletedCount: Int) : GalleryEffect
}

@HiltViewModel
class CapturedScreenshotsViewModel @Inject constructor(private val store: PhoneImageStore) : ViewModel() {
    private val _state = MutableStateFlow(CapturedScreenshotsState())
    val state = _state.asStateFlow()
    private val effectsChannel = Channel<GalleryEffect>(Channel.BUFFERED)
    val effects = effectsChannel.receiveAsFlow()

    private var pendingSavedDelete: List<Uri> = emptyList()
    private var pendingAlreadyDeletedCount = 0
    private var pendingRetryAfterConfirmation = false

    init { refresh() }

    fun refresh() = viewModelScope.launch {
        runCatching { store.listScreenshots() }
            .onSuccess { images ->
                _state.value = _state.value.copy(
                    images = images.sortedByDescending { it.modifiedAt },
                    selected = _state.value.selected.intersect(images.map { it.uri }.toSet())
                )
            }
            .onFailure {
                _state.value = _state.value.copy(error = GalleryError.DELETE_FAILED)
            }
    }

    fun toggle(uri: Uri) {
        val selected = _state.value.selected.toMutableSet()
        if (!selected.add(uri)) selected.remove(uri)
        _state.value = _state.value.copy(selected = selected)
    }

    fun confirmDialog(show: Boolean) { _state.value = _state.value.copy(confirmDelete = show) }
    fun dismissError() { _state.value = _state.value.copy(error = null) }
    fun reportPermissionDenied() { _state.value = _state.value.copy(error = GalleryError.PERMISSION_DENIED) }

    /** Removes an item whose stale content URI can no longer be opened. */
    fun dropUnavailable(uri: Uri) {
        _state.value = _state.value.copy(
            images = _state.value.images.filterNot { it.uri == uri },
            selected = _state.value.selected - uri
        )
    }

    fun deleteConfirmed() = viewModelScope.launch {
        val selected = _state.value.images.filter { it.uri in _state.value.selected }
        if (selected.isEmpty()) return@launch
        _state.value = _state.value.copy(confirmDelete = false, error = null)
        val unsaved = selected.filter(StoredScreenshot::unsaved)
        val saved = selected.filterNot(StoredScreenshot::unsaved)
        val failedUnsaved = unsaved.filterNot { image ->
            runCatching { store.deleteUnsaved(image.uri) }
                .getOrDefault(false)
        }
        val requestedSaved = saved.map(StoredScreenshot::uri)
        val result = runCatching { store.requestDeleteSaved(requestedSaved) }
        val deletion = result.getOrElse {
            _state.value = _state.value.copy(error = GalleryError.DELETE_FAILED)
            refresh()
            return@launch
        }
        pendingSavedDelete = requestedSaved.filterNot(deletion.deleted::contains)
        pendingAlreadyDeletedCount = unsaved.size - failedUnsaved.size + deletion.deleted.size
        pendingRetryAfterConfirmation = deletion.requiresRetryAfterConfirmation
        if (deletion.confirmation != null) {
            _state.value = _state.value.copy(deleteConfirmationPending = true)
            effectsChannel.send(GalleryEffect.ConfirmSystemDelete(deletion.confirmation))
            return@launch
        }
        finishDelete(
            failedUris = failedUnsaved.map(StoredScreenshot::uri) + pendingSavedDelete,
            successCount = deletion.deleted.size + unsaved.size - failedUnsaved.size
        )
    }

    fun systemDeleteResult(approved: Boolean) = viewModelScope.launch {
        _state.value = _state.value.copy(deleteConfirmationPending = false)
        if (!approved) {
            clearPendingDelete()
            refresh()
            return@launch
        }

        if (!pendingRetryAfterConfirmation) {
            // MediaStore's successful RESULT_OK already deleted these URIs. Never access them again.
            val deletedSaved = pendingSavedDelete
            val count = pendingAlreadyDeletedCount + deletedSaved.size
            clearPendingDelete()
            finishDelete(successCount = count)
            return@launch
        }

        val requested = pendingSavedDelete
        val result = runCatching { store.retryDeleteSaved(requested) }
        val deletion = result.getOrElse {
            clearPendingDelete()
            _state.value = _state.value.copy(error = GalleryError.DELETE_FAILED)
            refresh()
            return@launch
        }
        pendingSavedDelete = requested.filterNot(deletion.deleted::contains)
        pendingAlreadyDeletedCount += deletion.deleted.size
        if (deletion.confirmation != null) {
            pendingRetryAfterConfirmation = deletion.requiresRetryAfterConfirmation
            _state.value = _state.value.copy(deleteConfirmationPending = true)
            effectsChannel.send(GalleryEffect.ConfirmSystemDelete(deletion.confirmation))
            return@launch
        }
        val failed = pendingSavedDelete
        val count = pendingAlreadyDeletedCount
        clearPendingDelete()
        finishDelete(failedUris = failed, successCount = count)
    }

    private suspend fun finishDelete(
        failedUris: List<Uri> = emptyList(),
        successCount: Int
    ) {
        _state.value = _state.value.copy(
            selected = failedUris.toSet(),
            error = if (failedUris.isEmpty()) null else GalleryError.DELETE_FAILED
        )
        if (successCount > 0) effectsChannel.send(GalleryEffect.ShowDeleteSuccess(successCount))
        refresh()
    }

    private fun clearPendingDelete() {
        pendingSavedDelete = emptyList()
        pendingAlreadyDeletedCount = 0
        pendingRetryAfterConfirmation = false
    }
}
