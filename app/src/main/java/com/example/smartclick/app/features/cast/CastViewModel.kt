package com.example.smartclick.app.features.cast

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.smartclick.app.domain.model.MediaItem
import android.net.Uri
import android.util.Log
import com.example.smartclick.app.domain.connection.CastError
import com.example.smartclick.app.domain.model.CastMediaType
import com.example.smartclick.app.domain.model.TvCapability
import com.example.smartclick.app.domain.model.SubscriptionPlan
import com.example.smartclick.app.domain.policy.FeatureGate
import com.example.smartclick.app.domain.policy.PremiumFeature
import com.example.smartclick.app.domain.repository.ISubscriptionRepository
import com.example.smartclick.app.domain.repository.ISettingsRepository
import com.example.smartclick.app.domain.model.TvDevice
import com.example.smartclick.app.domain.repository.IMediaRepository
import com.example.smartclick.app.domain.connection.IActiveTvSession
import com.example.smartclick.app.domain.connection.TvConnectionState
import com.example.smartclick.app.domain.connection.ICastController
import com.example.smartclick.app.domain.cast.CastPlaybackState
import com.example.smartclick.app.domain.cast.CastSessionInfo
import com.example.smartclick.app.domain.cast.CastCommand
import com.example.smartclick.app.domain.usecase.CastMediaUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

import com.example.smartclick.app.domain.model.CastPlaylist
import com.example.smartclick.app.domain.model.PlaylistStatus
import com.example.smartclick.app.domain.usecase.PlaylistController

data class CastUiState(
    val mediaItems: List<MediaItem> = emptyList(),
    val selectedMediaIds: Set<String> = emptySet(),
    val isCasting: Boolean = false,
    val activeTvName: String? = null,
    val playbackState: CastPlaybackState = CastPlaybackState.IDLE,
    val sessionInfo: CastSessionInfo = CastSessionInfo(),
    val requestState: CastRequestState = CastRequestState.IDLE,
    val playlist: CastPlaylist = CastPlaylist(),
    val permissionState: MediaPermissionState = MediaPermissionState.DENIED,
    val hasRequestedPermission: Boolean = false,
    val castingMediaId: String? = null,
    val errorAction: CastErrorAction? = null,
    val userPaused: Boolean = false
)

enum class CastRequestState { IDLE, PREPARING, SENT, ERROR }

sealed class CastUiEvent {
    data object OpenPicker : CastUiEvent()
    data object PremiumRequired : CastUiEvent()
    data object NoActiveDevice : CastUiEvent()
    data object NotConnected : CastUiEvent()
    data object NoVisualCapability : CastUiEvent()
    data object CapabilityMissing : CastUiEvent()
    data object UnsupportedFormat : CastUiEvent()
    data object MediaUnavailable : CastUiEvent()
    data object PlaylistNotSupported : CastUiEvent()
    data class CastFailed(val presentation: CastErrorPresentation) : CastUiEvent()
}

@HiltViewModel
class CastViewModel @Inject constructor(
    private val mediaRepository: IMediaRepository,
    private val activeTvSession: IActiveTvSession,
    private val castMediaUseCase: CastMediaUseCase,
    private val featureGate: FeatureGate,
    private val subscriptionRepository: ISubscriptionRepository,
    private val playlistController: PlaylistController,
    private val settingsRepository: ISettingsRepository
) : ViewModel() {

    private val _selectedMediaIds = MutableStateFlow<Set<String>>(emptySet())
    private val _isCasting = MutableStateFlow(false)
    private val _requestState = MutableStateFlow(CastRequestState.IDLE)
    private val _singleCastingMediaId = MutableStateFlow<String?>(null)
    private val _errorAction = MutableStateFlow<CastErrorAction?>(null)
    private val _userPaused = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            var lastIndex = playlistController.playlistState.value.currentIndex
            playlistController.playlistState.collect { playlist ->
                if (playlist.currentIndex != lastIndex) {
                    lastIndex = playlist.currentIndex
                    _userPaused.value = false
                }
            }
        }
    }

    private val _uiEvents = MutableSharedFlow<CastUiEvent>(extraBufferCapacity = 8)
    val uiEvents = _uiEvents.asSharedFlow()

    private val _libraryMediaItems = MutableStateFlow<List<MediaItem>>(emptyList())
    private val _pickerMediaItems = MutableStateFlow<List<MediaItem>>(emptyList())
    private val _permissionState = MutableStateFlow<MediaPermissionState>(MediaPermissionState.DENIED)
    private val _hasRequestedPermission = MutableStateFlow(false)

    fun updatePermissionState(state: MediaPermissionState) {
        _permissionState.value = state
    }

    fun setHasRequestedPermission(requested: Boolean) {
        _hasRequestedPermission.value = requested
    }

    fun loadDeviceMedia(context: android.content.Context) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val items = mutableListOf<MediaItem>()
            val projection = arrayOf(
                android.provider.MediaStore.Files.FileColumns._ID,
                android.provider.MediaStore.Files.FileColumns.DISPLAY_NAME,
                android.provider.MediaStore.Files.FileColumns.MIME_TYPE,
                android.provider.MediaStore.Files.FileColumns.SIZE,
                android.provider.MediaStore.Files.FileColumns.DATE_ADDED,
                android.provider.MediaStore.Files.FileColumns.MEDIA_TYPE,
                android.provider.MediaStore.Video.VideoColumns.DURATION
            )
            val selection = "${android.provider.MediaStore.Files.FileColumns.MEDIA_TYPE}=? OR ${android.provider.MediaStore.Files.FileColumns.MEDIA_TYPE}=?"
            val selectionArgs = arrayOf(
                android.provider.MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString(),
                android.provider.MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString()
            )
            val queryUri = android.provider.MediaStore.Files.getContentUri("external")
            try {
                val cursor = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    val args = android.os.Bundle().apply {
                        putString(android.content.ContentResolver.QUERY_ARG_SQL_SELECTION, selection)
                        putStringArray(android.content.ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, selectionArgs)
                        putStringArray(android.content.ContentResolver.QUERY_ARG_SORT_COLUMNS, arrayOf(android.provider.MediaStore.Files.FileColumns.DATE_ADDED))
                        putInt(android.content.ContentResolver.QUERY_ARG_SORT_DIRECTION, android.content.ContentResolver.QUERY_SORT_DIRECTION_DESCENDING)
                        putInt(android.content.ContentResolver.QUERY_ARG_LIMIT, 300)
                    }
                    context.contentResolver.query(queryUri, projection, args, null)
                } else {
                    val sortOrder = "${android.provider.MediaStore.Files.FileColumns.DATE_ADDED} DESC LIMIT 300"
                    context.contentResolver.query(queryUri, projection, selection, selectionArgs, sortOrder)
                }

                cursor?.use { c ->
                    val idCol = c.getColumnIndexOrThrow(android.provider.MediaStore.Files.FileColumns._ID)
                    val nameCol = c.getColumnIndex(android.provider.MediaStore.Files.FileColumns.DISPLAY_NAME)
                    val mimeCol = c.getColumnIndex(android.provider.MediaStore.Files.FileColumns.MIME_TYPE)
                    val sizeCol = c.getColumnIndex(android.provider.MediaStore.Files.FileColumns.SIZE)
                    val mediaTypeCol = c.getColumnIndex(android.provider.MediaStore.Files.FileColumns.MEDIA_TYPE)

                    while (c.moveToNext()) {
                        val id = c.getLong(idCol)
                        val name = if (nameCol >= 0) c.getString(nameCol) else "media_$id"
                        val mimeType = if (mimeCol >= 0) c.getString(mimeCol) else "image/jpeg"
                        val size = if (sizeCol >= 0) c.getLong(sizeCol) else 0L
                        val mediaType = if (mediaTypeCol >= 0) c.getInt(mediaTypeCol) else 0

                        if (mimeType == null || (!mimeType.startsWith("image/") && !mimeType.startsWith("video/"))) continue

                    val durationCol = c.getColumnIndex(android.provider.MediaStore.Video.VideoColumns.DURATION)
                    val duration = if (durationCol >= 0 && !c.isNull(durationCol)) c.getLong(durationCol).takeIf { it > 0 } else null
                    val durationMs = if (mimeType.startsWith("video/")) duration else null

                    val contentUri = when (mediaType) {
                        android.provider.MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE ->
                            android.content.ContentUris.withAppendedId(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
                        android.provider.MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO ->
                            android.content.ContentUris.withAppendedId(android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
                        else -> {
                            if (mimeType.startsWith("image/"))
                                android.content.ContentUris.withAppendedId(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
                            else
                                android.content.ContentUris.withAppendedId(android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
                        }
                    }

                    items.add(
                        CastSelectionLogic.buildLibraryMediaItem(id, name, mimeType, size, contentUri.toString(), durationMs)
                    )
                    }
                }
                _libraryMediaItems.value = items
            } catch (e: Exception) {
                Log.w("CastGallery", "Failed to load device media from MediaStore", e)
            }
        }
    }

    val isPremium: StateFlow<Boolean> by lazy {
        subscriptionRepository.currentPlan
            .map { it == SubscriptionPlan.PREMIUM }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)
    }
    val lastPairedAt: StateFlow<Long> = settingsRepository.settings
        .map { it.lastPairedAt }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    init {
        playlistController.bindScope(viewModelScope)
        viewModelScope.launch {
            var previous: com.example.smartclick.app.domain.connection.ITvController? = null
            var initialized = false
            activeTvSession.currentController.collect { next ->
                if (initialized && previous !== next) {
                    castMediaUseCase.teardown()
                    playlistController.stop()
                    mediaRepository.clearSelectedMedia()
                    _selectedMediaIds.value = emptySet()
                    _isCasting.value = false
                    _requestState.value = CastRequestState.IDLE
                    _singleCastingMediaId.value = null
                }
                previous = next
                initialized = true
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val connectionState: StateFlow<TvConnectionState> = activeTvSession.connectionState

    val activeDevice: StateFlow<TvDevice?> = activeTvSession.currentController
        .map { it?.device }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = null
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val playbackState: StateFlow<CastPlaybackState> = castMediaUseCase.activeCastController
        .flatMapLatest { controller ->
            (controller as? ICastController)?.castPlaybackState ?: flowOf(CastPlaybackState.IDLE)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = CastPlaybackState.IDLE
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val sessionInfo: StateFlow<CastSessionInfo> = castMediaUseCase.activeCastController
        .flatMapLatest { controller ->
            (controller as? ICastController)?.castSessionInfo ?: flowOf(CastSessionInfo())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = CastSessionInfo()
        )

    private val combinedMedia = combine(
        mediaRepository.getLocalMedia(),
        _pickerMediaItems,
        _libraryMediaItems
    ) { repoMedia, picker, library ->
        CastSelectionLogic.buildDisplayMedia(repoMedia, picker, library)
    }

    private val mediaSelectionState = combine(
        combinedMedia,
        _selectedMediaIds,
        _isCasting
    ) { media, selected, casting -> Triple(media, selected, casting) }

    val uiState: StateFlow<CastUiState> = combine(
        mediaSelectionState, _requestState, activeDevice, playbackState, playlistController.playlistState
    ) { selection, request, device, playback, playlist ->
        val currentRequestState = when {
            playback == CastPlaybackState.PLAYING -> CastRequestState.SENT
            playback == CastPlaybackState.ERROR -> CastRequestState.ERROR
            playlist.status == PlaylistStatus.PLAYING -> CastRequestState.SENT
            playlist.status == PlaylistStatus.ERROR -> CastRequestState.ERROR
            else -> request
        }
        val isCastingActive = selection.third || playlist.status == PlaylistStatus.PLAYING || playlist.status == PlaylistStatus.PAUSED
        CastUiState(
            mediaItems = selection.first,
            selectedMediaIds = selection.second,
            isCasting = isCastingActive,
            activeTvName = device?.name,
            playbackState = playback,
            sessionInfo = CastSessionInfo(),
            requestState = currentRequestState,
            playlist = playlist
        )
    }.combine(_singleCastingMediaId) { state, singleCastingId ->
        val sessionActive = CastSelectionLogic.isSessionActive(
            state.isCasting,
            state.requestState,
            state.playlist.status,
            state.playbackState
        )
        val castingId = CastSelectionLogic.castingItemId(
            sessionActive,
            state.playlist.items,
            state.playlist.currentIndex,
            state.playlist.status,
            singleCastingId
        )
        state.copy(castingMediaId = castingId)
    }.combine(_permissionState) { state, permState ->
        state.copy(permissionState = permState)
    }.combine(_hasRequestedPermission) { state, req ->
        state.copy(hasRequestedPermission = req)
    }.combine(sessionInfo) { state, session ->
        state.copy(sessionInfo = session)
    }.combine(_errorAction) { state, errAction ->
        state.copy(errorAction = CastSelectionLogic.resolveErrorAction(errAction, state.playlist.status))
    }.combine(_userPaused) { state, paused ->
        state.copy(userPaused = paused)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = CastUiState()
    )

    fun startPlaylist(imageSeconds: Int = slideshowImageSeconds.value) {
        _userPaused.value = false
        val selectedIds = _selectedMediaIds.value
        if (!CastSelectionLogic.canStartSlideshow(selectedIds)) return
        val items = CastSelectionLogic.playlistItems(uiState.value.mediaItems, selectedIds)
        if (items.isNotEmpty()) {
            val device = activeDevice.value
            val supportsPlaylist = device?.capabilities?.contains(TvCapability.CAST_PLAYLIST) ?: true
            if (!supportsPlaylist && items.size > 1) {
                viewModelScope.launch {
                    _uiEvents.emit(CastUiEvent.PlaylistNotSupported)
                }
                _selectedMediaIds.value = setOf(items.first().id)
                startCasting()
                return
            }
            val reliableEnd = device?.capabilities?.contains(TvCapability.CAST_PLAYBACK) ?: true
            val filteredItems = if (!reliableEnd) {
                items.filter { !it.mimeType.startsWith("video/") }
            } else {
                items
            }
            if (filteredItems.isEmpty()) {
                viewModelScope.launch {
                    _uiEvents.emit(CastUiEvent.PlaylistNotSupported)
                }
                return
            }
            _isCasting.value = true
            playlistController.start(filteredItems, imageDurationSeconds = imageSeconds)
        }
    }

    val slideshowImageSeconds: StateFlow<Int> = settingsRepository.settings
        .map { it.slideshowImageSeconds }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 5)

    fun startSlideshow(seconds: Int) {
        setSlideshowImageSeconds(seconds)
        startPlaylist(seconds)
    }

    fun setSlideshowImageSeconds(seconds: Int) {
        viewModelScope.launch { settingsRepository.setSlideshowImageSeconds(seconds) }
    }

    /** Casts the finished video again, without moving to another item. */
    private suspend fun replayCompleted() {
        val playlist = uiState.value.playlist
        if (playlist.items.isNotEmpty()) {
            playlistController.moveToIndex(playlist.currentIndex)
            return
        }
        val media = uiState.value.mediaItems.firstOrNull { it.id == _singleCastingMediaId.value } ?: return
        _isCasting.value = true
        val result = castMediaUseCase(media)
        if (result.isFailure) {
            _isCasting.value = false
            _requestState.value = CastRequestState.ERROR
            val error = result.exceptionOrNull()
            val presentation = (error as? CastError ?: CastError.ProtocolCommandFailed(error?.message ?: "Cast failed")).toPresentation()
            _errorAction.value = presentation.action
            _uiEvents.emit(CastUiEvent.CastFailed(presentation))
        }
    }

    fun pausePlaylist() {
        playlistController.pause()
    }

    fun resumePlaylist() {
        playlistController.resume()
    }

    fun nextPlaylist() {
        _userPaused.value = false
        playlistController.next()
    }

    fun prevPlaylist() {
        _userPaused.value = false
        playlistController.prev()
    }

    fun stopPlaylist() {
        _userPaused.value = false
        _isCasting.value = false
        _errorAction.value = null
        playlistController.stop()
    }

    fun setImageDuration(seconds: Int) {
        playlistController.setImageDuration(seconds)
    }

    fun setLoop(loop: Boolean) {
        playlistController.setLoop(loop)
    }

    private fun isSessionActiveNow(): Boolean {
        return CastSelectionLogic.isSessionActive(
            _isCasting.value,
            _requestState.value,
            playlistController.playlistState.value.status,
            playbackState.value
        )
    }

    fun toggleSelection(mediaId: String) {
        if (isSessionActiveNow()) return
        val current = _selectedMediaIds.value
        val newSelected = LinkedHashSet(current).apply {
            if (contains(mediaId)) {
                remove(mediaId)
            } else {
                add(mediaId)
            }
        }
        _selectedMediaIds.value = newSelected
        val allItems = uiState.value.mediaItems
        val selectedItems = newSelected.mapNotNull { id -> allItems.firstOrNull { it.id == id } }
        viewModelScope.launch {
            mediaRepository.selectMediaItems(selectedItems)
        }
    }

    fun clearSelection() {
        if (isSessionActiveNow()) return
        _selectedMediaIds.value = emptySet()
        viewModelScope.launch {
            mediaRepository.clearSelectedMedia()
        }
    }

    fun requestMediaPicker() {
        if (isSessionActiveNow()) return
        viewModelScope.launch {
            val gate = checkAccess(mediaType = null)
            _uiEvents.emit(gate ?: CastUiEvent.OpenPicker)
        }
    }

    fun onMediaPicked(uri: Uri, context: android.content.Context? = null) {
        viewModelScope.launch {
            val prepared = mediaRepository.prepareMedia(uri)
            val item = prepared.getOrElse { error ->
                emitMediaError(error)
                return@launch
            }
            val enrichedItem = if (context != null) enrichMediaDuration(context, item) else item
            val mediaType = enrichedItem.toCastMediaTypeOrNull()
            if (mediaType == null) {
                _uiEvents.emit(CastUiEvent.UnsupportedFormat)
                return@launch
            }
            val gate = checkAccess(mediaType)
            if (gate != null) {
                _uiEvents.emit(gate)
                return@launch
            }
            val updatedPicker = CastSelectionLogic.mergePickerItems(_pickerMediaItems.value, listOf(enrichedItem))
            _pickerMediaItems.value = updatedPicker
            mediaRepository.selectMedia(enrichedItem)
            _selectedMediaIds.value = setOf(enrichedItem.id)
        }
    }

    fun onMediaPickedList(uris: List<Uri>, context: android.content.Context? = null) {
        if (isSessionActiveNow()) return
        viewModelScope.launch {
            val preparedItems = mutableListOf<MediaItem>()
            var lastError: Throwable? = null
            for (uri in uris) {
                val prepared = mediaRepository.prepareMedia(uri)
                val item = prepared.getOrElse { error ->
                    lastError = error
                    null
                } ?: continue
                val enrichedItem = if (context != null) enrichMediaDuration(context, item) else item
                val mediaType = enrichedItem.toCastMediaTypeOrNull()
                if (mediaType != null) {
                    val gate = checkAccess(mediaType)
                    if (gate == null) {
                        preparedItems.add(enrichedItem)
                    } else {
                        _uiEvents.emit(gate)
                    }
                } else {
                    _uiEvents.emit(CastUiEvent.UnsupportedFormat)
                }
            }
            if (preparedItems.isEmpty()) {
                if (lastError != null) {
                    emitMediaError(lastError)
                } else {
                    _uiEvents.emit(CastUiEvent.UnsupportedFormat)
                }
                return@launch
            }
            val updatedPicker = CastSelectionLogic.mergePickerItems(_pickerMediaItems.value, preparedItems)
            _pickerMediaItems.value = updatedPicker
            val newSelectedIds = CastSelectionLogic.selectionAfterPick(_selectedMediaIds.value, preparedItems)
            _selectedMediaIds.value = newSelectedIds
            val allItems = uiState.value.mediaItems
            val selectedItems = allItems.filter { newSelectedIds.contains(it.id) }
            mediaRepository.selectMediaItems(selectedItems)
        }
    }

    fun startCasting() {
        _userPaused.value = false
        val selectedIds = _selectedMediaIds.value
        if (selectedIds.isEmpty()) return
        if (selectedIds.size > 1) {
            startMultiItemCast()
            return
        }
        viewModelScope.launch {
            _errorAction.value = null
            val mediaList = uiState.value.mediaItems
            val targetMedia = mediaList.firstOrNull { selectedIds.contains(it.id) }
            if (targetMedia != null) {
                val mediaType = targetMedia.toCastMediaTypeOrNull()
                if (mediaType == null) {
                    _uiEvents.emit(CastUiEvent.UnsupportedFormat)
                    _selectedMediaIds.value = emptySet()
                    return@launch
                }
                val gate = checkAccess(mediaType)
                if (gate != null) {
                    _uiEvents.emit(gate)
                    return@launch
                }
                val readable = mediaRepository.verifyReadable(targetMedia)
                if (readable.isFailure) {
                    emitMediaError(readable.exceptionOrNull())
                    _selectedMediaIds.value = emptySet()
                    return@launch
                }
                _singleCastingMediaId.value = targetMedia.id
                _isCasting.value = true
                _requestState.value = CastRequestState.PREPARING
                val result = castMediaUseCase(targetMedia)
                if (result.isFailure) {
                    _singleCastingMediaId.value = null
                    _isCasting.value = false
                    _requestState.value = CastRequestState.ERROR
                    val error = result.exceptionOrNull()
                    runCatching {
                        val exName = error?.javaClass?.simpleName ?: "CastError"
                        Log.w("CastError", "$exName: ${error?.message ?: "Cast failed"}")
                    }
                    val presentation = (error as? CastError ?: CastError.ProtocolCommandFailed(error?.message ?: "Cast failed")).toPresentation()
                    _errorAction.value = presentation.action
                    _uiEvents.emit(CastUiEvent.CastFailed(presentation))
                } else {
                    _requestState.value = CastRequestState.SENT
                    _errorAction.value = null
                    _selectedMediaIds.value = emptySet()
                }
            }
        }
    }

    fun startMultiItemCast() {
        _userPaused.value = false
        val selectedIds = _selectedMediaIds.value
        if (selectedIds.isEmpty()) return
        viewModelScope.launch {
            _errorAction.value = null
            val mediaList = uiState.value.mediaItems
            val items = CastSelectionLogic.playlistItems(mediaList, selectedIds)
            if (items.isNotEmpty()) {
                val device = activeDevice.value
                val reliableEnd = device?.capabilities?.contains(TvCapability.CAST_PLAYBACK) ?: true
                val filteredItems = if (!reliableEnd) {
                    items.filter { !it.mimeType.startsWith("video/") }
                } else {
                    items
                }
                if (filteredItems.isEmpty()) {
                    _uiEvents.emit(CastUiEvent.PlaylistNotSupported)
                    return@launch
                }
                _singleCastingMediaId.value = null
                _isCasting.value = true
                _requestState.value = CastRequestState.SENT
                playlistController.start(filteredItems, autoAdvancePhotos = false, autoAdvanceVideos = false)
                _selectedMediaIds.value = emptySet()
            }
        }
    }

    fun retry() {
        _userPaused.value = false
        _errorAction.value = null
        playlistController.resetErrors()
        val playlist = uiState.value.playlist
        if (playlist.status == PlaylistStatus.ERROR || playlist.items.isNotEmpty()) {
            playlistController.moveToIndex(playlist.currentIndex)
        } else {
            startCasting()
        }
    }

    /** Gate order is intentionally active TV, connection, capability, then Premium. */
    private suspend fun checkAccess(mediaType: CastMediaType?): CastUiEvent? {
        val controller = activeTvSession.currentController.value ?: return CastUiEvent.NoActiveDevice
        val device = controller.device ?: return CastUiEvent.NoActiveDevice
        if (controller.connectionState.value !is TvConnectionState.Connected) return CastUiEvent.NotConnected
        val hasCapability = when (mediaType) {
            CastMediaType.PHOTO -> TvCapability.CAST_IMAGE in device.capabilities
            CastMediaType.VIDEO -> TvCapability.CAST_VIDEO in device.capabilities
            CastMediaType.AUDIO -> false
            null -> TvCapability.CAST_IMAGE in device.capabilities || TvCapability.CAST_VIDEO in device.capabilities
        }
        if (!hasCapability) {
            return if (mediaType == null) CastUiEvent.NoVisualCapability else CastUiEvent.CapabilityMissing
        }
        val plan = subscriptionRepository.currentPlan.first()
        if (!featureGate.isFeatureAllowed(PremiumFeature.CAST, plan)) return CastUiEvent.PremiumRequired
        return null
    }

    private fun MediaItem.toCastMediaTypeOrNull(): CastMediaType? = when {
        mimeType.startsWith("image/") -> CastMediaType.PHOTO
        mimeType.startsWith("video/") -> CastMediaType.VIDEO
        else -> null
    }

    private fun emitMediaError(error: Throwable?) {
        if (error is CastError) {
            _requestState.value = CastRequestState.ERROR
            _uiEvents.tryEmit(CastUiEvent.CastFailed(error.toPresentation()))
            return
        }
        _uiEvents.tryEmit(
            when (error) {
                is CastError.UnsupportedMediaFormat -> CastUiEvent.UnsupportedFormat
                is CastError.MediaSourceUnavailable -> CastUiEvent.MediaUnavailable
                else -> CastUiEvent.MediaUnavailable
            }
        )
    }

    fun stopCasting() {
        _userPaused.value = false
        viewModelScope.launch {
            castMediaUseCase.teardown()
            playlistController.stop()
            mediaRepository.clearSelectedMedia()
            _selectedMediaIds.value = emptySet()
            _isCasting.value = false
            _requestState.value = CastRequestState.IDLE
            _singleCastingMediaId.value = null
            _errorAction.value = null
        }
    }

    override fun onCleared() {
        _userPaused.value = false
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            castMediaUseCase.teardown()
            playlistController.stop()
            mediaRepository.clearSelectedMedia()
            _singleCastingMediaId.value = null
        }
        super.onCleared()
    }

    fun play() {
        viewModelScope.launch {
            _userPaused.value = false
            if (playbackState.value == CastPlaybackState.COMPLETED) {
                replayCompleted()
                return@launch
            }
            val playlistStatus = uiState.value.playlist.status
            if (playlistStatus == PlaylistStatus.PAUSED) {
                playlistController.resume()
            } else {
                val controller = castMediaUseCase.activeCastController.value as? ICastController
                val result = controller?.controlCast(CastCommand.Play) ?: Result.success(Unit)
                if (result.isFailure) {
                    _userPaused.value = true
                }
            }
        }
    }

    fun pause() {
        viewModelScope.launch {
            _userPaused.value = true
            val playlistStatus = uiState.value.playlist.status
            if (playlistStatus == PlaylistStatus.PLAYING) {
                playlistController.pause()
            } else {
                val controller = castMediaUseCase.activeCastController.value as? ICastController
                val result = controller?.controlCast(CastCommand.Pause) ?: Result.success(Unit)
                if (result.isFailure) {
                    _userPaused.value = false
                }
            }
        }
    }

    fun stop() {
        stopCasting()
    }

    fun seekTo(positionMs: Long) {
        viewModelScope.launch {
            val controller = castMediaUseCase.activeCastController.value as? ICastController
            controller?.controlCast(CastCommand.SeekTo(positionMs))
        }
    }

    private suspend fun enrichMediaDuration(context: android.content.Context, item: MediaItem): MediaItem {
        if (!item.mimeType.startsWith("video/")) return item
        val durMs = item.durationMs
        if (durMs != null && durMs > 0) return item
        return withContext(Dispatchers.IO) {
            try {
                val retriever = android.media.MediaMetadataRetriever()
                retriever.setDataSource(context, Uri.parse(item.url))
                val durStr = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)
                retriever.release()
                val dur = durStr?.toLongOrNull()
                if (dur != null && dur > 0) {
                    item.copy(durationMs = dur)
                } else {
                    item
                }
            } catch (_: Exception) {
                item
            }
        }
    }
}
