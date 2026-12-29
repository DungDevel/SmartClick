package com.example.smartclick.app.tvconnection

import com.example.smartclick.app.domain.connection.ICastController
import com.example.smartclick.app.domain.connection.ITvController
import com.example.smartclick.app.domain.connection.TvConnectionState
import com.example.smartclick.app.domain.cast.CastCommand
import com.example.smartclick.app.domain.cast.CastPlaybackState
import com.example.smartclick.app.domain.cast.CastSessionInfo
import com.example.smartclick.app.domain.model.CastMediaType
import com.example.smartclick.app.domain.model.RemoteCommand
import com.example.smartclick.app.domain.model.TvApp
import com.example.smartclick.app.domain.model.TvCapability
import com.example.smartclick.app.domain.model.TvDevice
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

class FakeTvController @Inject constructor() : ITvController, ICastController {
    internal var scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var completionJob: kotlinx.coroutines.Job? = null

    private val _connectionState = MutableStateFlow<TvConnectionState>(TvConnectionState.Idle)
    override val connectionState: StateFlow<TvConnectionState> = _connectionState.asStateFlow()

    private var _device: TvDevice? = null
    override val device: TvDevice?
        get() = _device

    override val capabilities: Set<TvCapability> = setOf(
        TvCapability.VOLUME,
        TvCapability.DIGITS,
        TvCapability.POINTER,
        TvCapability.DPAD,
        TvCapability.KEYBOARD_TEXT,
        TvCapability.INSTALLED_APPS,
        TvCapability.FAVORITES,
        TvCapability.CAST_IMAGE,
        TvCapability.CAST_VIDEO,
        TvCapability.CAST_PLAYLIST,
        TvCapability.CAST_PLAYBACK
    )

    companion object {
        const val FAKE_VIDEO_DURATION_MS = 120_000L
    }

    private val _castPlaybackState = MutableStateFlow(CastPlaybackState.IDLE)
    override val castPlaybackState: StateFlow<CastPlaybackState> = _castPlaybackState.asStateFlow()

    private val _castSessionInfo = MutableStateFlow(CastSessionInfo())
    override val castSessionInfo: StateFlow<CastSessionInfo> = _castSessionInfo.asStateFlow()

    // Tests configure this to mock network errors
    var failConnect = false
    var failCommands = false

    override suspend fun connect(device: TvDevice): Result<Unit> {
        if (failConnect) {
            _connectionState.value = TvConnectionState.Failed("Fake failure")
            return Result.failure(Exception("Fake failure"))
        }

        _device = device
        _connectionState.value = TvConnectionState.Connected(device = device)
        return Result.success(Unit)
    }

    override suspend fun disconnect() {
        _connectionState.value = TvConnectionState.Idle
        _device = null
    }

    override suspend fun sendCommand(command: RemoteCommand): Result<Unit> {
        if (_connectionState.value !is TvConnectionState.Connected) {
            return Result.failure(Exception("FakeTvController: Blocked command $command because state is not Connected."))
        }
        if (failCommands) {
            return Result.failure(Exception("Fake commands failed."))
        }
        println("FakeTv: FakeTvController: Sent $command successfully.")
        return Result.success(Unit)
    }

    override suspend fun getApps(): Result<List<TvApp>> {
        val mockApps = mutableListOf(
            TvApp("12", "Netflix", null),
            TvApp("837", "YouTube", null)
        )
        for (i in 3..31) {
            if (i == 12) continue
            mockApps.add(TvApp(i.toString(), "App $i", null))
        }
        return Result.success(mockApps)
    }

    override suspend fun launchApp(appId: String): Result<Unit> {
        println("FakeTv: FakeTvController: Launched app $appId successfully.")
        return Result.success(Unit)
    }

    override suspend fun castMedia(url: String, mimeType: String, type: CastMediaType, title: String): Result<Unit> {
        if (FakeTvDebugFlags.failCasts.get()) {
            println("FakeTv: FakeTvController: simulated cast failure for title='$title'")
            return Result.failure(Exception("Fake TV: simulated cast failure"))
        }
        println("FakeTv: FakeTvController: Casting media title='$title', type=$type, mime=$mimeType, url=$url")
        completionJob?.cancel()
        _castSessionInfo.value = CastSessionInfo(currentUrl = url)
        _castPlaybackState.value = CastPlaybackState.BUFFERING
        delay(500L)
        _castPlaybackState.value = CastPlaybackState.PLAYING
        if (type == CastMediaType.VIDEO || mimeType.startsWith("video/")) {
            completionJob = scope.launch {
                val configured = FakeTvDebugFlags.videoDurationMs.get()
                val duration = if (configured > 0L) {
                    configured
                } else {
                    FAKE_VIDEO_DURATION_MS
                }
                val cappedDuration = minOf(duration, 120_000L)
                delay(cappedDuration)
                if (_castPlaybackState.value == CastPlaybackState.PLAYING || _castPlaybackState.value == CastPlaybackState.BUFFERING) {
                    _castPlaybackState.value = CastPlaybackState.COMPLETED
                }
            }
        }
        return Result.success(Unit)
    }

    override suspend fun controlCast(command: CastCommand): Result<Unit> {
        println("FakeTv: FakeTvController: controlCast $command")
        when (command) {
            CastCommand.Play -> _castPlaybackState.value = CastPlaybackState.PLAYING
            CastCommand.Pause -> _castPlaybackState.value = CastPlaybackState.PAUSED
            CastCommand.Stop -> _castPlaybackState.value = CastPlaybackState.IDLE
            is CastCommand.SeekTo -> {}
            is CastCommand.SeekBy -> {}
            is CastCommand.SetVolume -> {}
            CastCommand.Mute -> {}
            CastCommand.Unmute -> {}
        }
        return Result.success(Unit)
    }

    override suspend fun teardown(): Result<Unit> {
        println("FakeTv: FakeTvController: teardown")
        completionJob?.cancel()
        _castPlaybackState.value = CastPlaybackState.IDLE
        _castSessionInfo.value = CastSessionInfo()
        return Result.success(Unit)
    }
}
