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

data class CapturedScreenshotsState(
    val images: List<StoredScreenshot> = emptyList(),
    val selected: Set<Uri> = emptySet(),
    val confirmDelete: Boolean = false,
    val error: String? = null,
    val deleteConfirmationPending: Boolean = false,
    val permissionDenied: Boolean = false
)

sealed interface GalleryEffect {
    data class ConfirmSystemDelete(val intentSender: IntentSender) : GalleryEffect
}

@HiltViewModel
class CapturedScreenshotsViewModel @Inject constructor(private val store: PhoneImageStore) : ViewModel() {
    private val _state = MutableStateFlow(CapturedScreenshotsState())
    val state = _state.asStateFlow()
    private val effectsChannel = Channel<GalleryEffect>(Channel.BUFFERED)
    val effects = effectsChannel.receiveAsFlow()
    private var pendingSavedDelete: List<Uri> = emptyList()

    init { refresh() }
    fun refresh() = viewModelScope.launch {
        runCatching { store.listScreenshots() }
            .onSuccess { images -> _state.value = _state.value.copy(images = images.sortedByDescending { it.modifiedAt }, selected = _state.value.selected.intersect(images.map { it.uri }.toSet())) }
            .onFailure { _state.value = _state.value.copy(error = it.localizedMessage.orEmpty()) }
    }
    fun toggle(uri: Uri) {
        val selected = _state.value.selected.toMutableSet()
        if (!selected.add(uri)) selected.remove(uri)
        _state.value = _state.value.copy(selected = selected)
    }
    fun confirmDialog(show: Boolean) { _state.value = _state.value.copy(confirmDelete = show) }
    fun dismissError() { _state.value = _state.value.copy(error = null, permissionDenied = false) }
    fun reportPermissionDenied() { _state.value = _state.value.copy(error = "", permissionDenied = true) }

    fun deleteConfirmed() = viewModelScope.launch {
        val selected = _state.value.images.filter { it.uri in _state.value.selected }
        _state.value = _state.value.copy(confirmDelete = false, error = null)
        val unsaved = selected.filter(StoredScreenshot::unsaved)
        val saved = selected.filterNot(StoredScreenshot::unsaved)
        val failedUnsaved = unsaved.filterNot { store.deleteUnsaved(it.uri) }
        pendingSavedDelete = saved.map(StoredScreenshot::uri)
        val requestedSaved = pendingSavedDelete
        val result = runCatching { store.requestDeleteSaved(requestedSaved) }
        result.onFailure { _state.value = _state.value.copy(error = it.localizedMessage.orEmpty()) }
        result.getOrNull()?.let { deletion ->
            pendingSavedDelete = pendingSavedDelete.filterNot(deletion.deleted::contains)
            if (deletion.confirmation != null) {
                _state.value = _state.value.copy(deleteConfirmationPending = true)
                effectsChannel.send(GalleryEffect.ConfirmSystemDelete(deletion.confirmation))
            } else {
                val savedFailed = requestedSaved.any { it !in deletion.deleted }
                _state.value = _state.value.copy(selected = emptySet(), error = if (failedUnsaved.isNotEmpty() || savedFailed) "" else null)
                refresh()
            }
        }
    }

    fun systemDeleteResult(approved: Boolean) = viewModelScope.launch {
        _state.value = _state.value.copy(deleteConfirmationPending = false)
        if (!approved) { refresh(); return@launch }
        val requested = pendingSavedDelete
        val result = runCatching { store.retryDeleteSaved(requested) }
        result.onSuccess { deletion ->
            _state.value = _state.value.copy(selected = emptySet(), error = if (requested.any { it !in deletion.deleted }) "" else null)
        }
            .onFailure { _state.value = _state.value.copy(error = it.localizedMessage.orEmpty()) }
        refresh()
    }
}
