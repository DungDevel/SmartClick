package com.example.smartclick.app.features.remote

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.smartclick.app.domain.connection.IActiveTvSession
import com.example.smartclick.app.domain.connection.DebugScreenCaptureOverride
import com.example.smartclick.app.domain.connection.ScreenCaptureFailure
import com.example.smartclick.app.domain.repository.ISettingsRepository
import com.example.smartclick.app.domain.repository.IScreenshotRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface ScreenshotState {
    data object Idle : ScreenshotState
    data object Capturing : ScreenshotState
    data class Captured(val uri: Uri, val looksBlack: Boolean = false) : ScreenshotState
    data object Deleted : ScreenshotState
    data class Error(val reason: ScreenCaptureFailure) : ScreenshotState
}

@HiltViewModel
class ScreenshotViewModel @Inject constructor(private val repository: IScreenshotRepository, private val session: IActiveTvSession, val settingsRepository: ISettingsRepository, private val debugCaptureOverride: DebugScreenCaptureOverride) : ViewModel() {
    private val _state = MutableStateFlow<ScreenshotState>(ScreenshotState.Idle)
    val state = _state.asStateFlow()
    var lastCapturedUri: Uri? = null
        private set
    val support = session.currentController.map { controller ->
        debugCaptureOverride.providerOrNull()?.support() ?: controller?.screenCaptureProvider?.support()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    fun capture() = viewModelScope.launch {
        if (session.currentController.value == null) { _state.value = ScreenshotState.Error(ScreenCaptureFailure.NOT_CONNECTED); return@launch }
        _state.value = ScreenshotState.Capturing
        val result = repository.capture()
        if (result.isSuccess) { lastCapturedUri = result.getOrNull(); _state.value = ScreenshotState.Captured(requireNotNull(lastCapturedUri), repository.lastCaptureLooksBlack()) }
        else { val code = result.exceptionOrNull()?.message; val failure = repository.lastFailure()?.reason ?: runCatching { ScreenCaptureFailure.valueOf(code.orEmpty()) }.getOrDefault(ScreenCaptureFailure.ERROR); _state.value = ScreenshotState.Error(failure) }
    }
    fun delete() = viewModelScope.launch {
        val uri = lastCapturedUri ?: return@launch
        if (repository.delete(uri)) { lastCapturedUri = null; _state.value = ScreenshotState.Deleted }
    }
    fun saveToPhone() = viewModelScope.launch {
        val uri = lastCapturedUri ?: return@launch
        repository.saveToPhone(uri).onSuccess { saved ->
            repository.delete(uri)
            lastCapturedUri = saved
            _state.value = ScreenshotState.Captured(saved, repository.lastCaptureLooksBlack())
        }
    }
}
