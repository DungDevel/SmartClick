package com.example.smartclick.app.features.cast

import com.example.smartclick.app.domain.cast.CastPlaybackState
import com.example.smartclick.app.domain.model.PlaylistStatus

data class CastControlsState(
    val showPlayPause: Boolean,
    val isPlaying: Boolean,
    val showNext: Boolean,
    val nextEnabled: Boolean
)

object CastControlsLogic {
    fun computeControls(
        mimeType: String?,
        totalItems: Int,
        currentIndex: Int,
        playbackState: CastPlaybackState,
        playlistStatus: PlaylistStatus = PlaylistStatus.IDLE,
        userPaused: Boolean = false,
        isError: Boolean
    ): CastControlsState {
        if (isError) {
            return CastControlsState(
                showPlayPause = false,
                isPlaying = false,
                showNext = false,
                nextEnabled = false
            )
        }
        val isVideo = mimeType?.startsWith("video/") == true
        val showPlayPause = isVideo
        val isPaused = userPaused ||
            playbackState == CastPlaybackState.PAUSED ||
            playbackState == CastPlaybackState.COMPLETED ||
            playlistStatus == PlaylistStatus.PAUSED
        val isPlaying = !isPaused
        val showNext = totalItems >= 2
        val nextEnabled = totalItems >= 2 && currentIndex < totalItems - 1

        return CastControlsState(
            showPlayPause = showPlayPause,
            isPlaying = isPlaying,
            showNext = showNext,
            nextEnabled = nextEnabled
        )
    }
}
