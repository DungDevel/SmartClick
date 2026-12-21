package com.example.smartclick.app.features.cast

import com.example.smartclick.app.domain.cast.CastPlaybackState
import com.example.smartclick.app.domain.model.PlaylistStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class CastControlsLogicTest {

    @Test
    fun singlePhotoHasNoControls() {
        val state = CastControlsLogic.computeControls(
            mimeType = "image/jpeg",
            totalItems = 1,
            currentIndex = 0,
            playbackState = CastPlaybackState.IDLE,
            playlistStatus = PlaylistStatus.IDLE,
            userPaused = false,
            isError = false
        )
        assertEquals(false, state.showPlayPause)
        assertEquals(false, state.showNext)
    }

    @Test
    fun multiplePhotosHaveOnlyNext() {
        val state = CastControlsLogic.computeControls(
            mimeType = "image/png",
            totalItems = 3,
            currentIndex = 0,
            playbackState = CastPlaybackState.IDLE,
            playlistStatus = PlaylistStatus.IDLE,
            userPaused = false,
            isError = false
        )
        assertEquals(false, state.showPlayPause)
        assertEquals(true, state.showNext)
        assertEquals(true, state.nextEnabled)
    }

    @Test
    fun singleVideoIdleBufferingSentPlayingShowsPause() {
        listOf(
            CastPlaybackState.IDLE,
            CastPlaybackState.BUFFERING,
            CastPlaybackState.PLAYING
        ).forEach { playbackState ->
            val state = CastControlsLogic.computeControls(
                mimeType = "video/mp4",
                totalItems = 1,
                currentIndex = 0,
                playbackState = playbackState,
                playlistStatus = PlaylistStatus.IDLE,
                userPaused = false,
                isError = false
            )
            assertEquals(true, state.showPlayPause)
            assertEquals(true, state.isPlaying)
            assertEquals(false, state.showNext)
        }
    }

    @Test
    fun singleVideoPausedCompletedOrUserPausedShowsPlay() {
        val states = listOf(
            Triple(CastPlaybackState.PAUSED, PlaylistStatus.IDLE, false),
            Triple(CastPlaybackState.COMPLETED, PlaylistStatus.IDLE, false),
            Triple(CastPlaybackState.PLAYING, PlaylistStatus.PAUSED, false),
            Triple(CastPlaybackState.PLAYING, PlaylistStatus.IDLE, true)
        )
        states.forEach { (playback, playlist, userPaused) ->
            val state = CastControlsLogic.computeControls(
                mimeType = "video/mp4",
                totalItems = 1,
                currentIndex = 0,
                playbackState = playback,
                playlistStatus = playlist,
                userPaused = userPaused,
                isError = false
            )
            assertEquals(true, state.showPlayPause)
            assertEquals(false, state.isPlaying)
        }
    }

    @Test
    fun multipleVideoItemsHavePlayPauseAndNext() {
        val state = CastControlsLogic.computeControls(
            mimeType = "video/mp4",
            totalItems = 2,
            currentIndex = 0,
            playbackState = CastPlaybackState.PAUSED,
            playlistStatus = PlaylistStatus.IDLE,
            userPaused = false,
            isError = false
        )
        assertEquals(true, state.showPlayPause)
        assertEquals(false, state.isPlaying)
        assertEquals(true, state.showNext)
        assertEquals(true, state.nextEnabled)
    }

    @Test
    fun nextDisabledAtLastItem() {
        val state = CastControlsLogic.computeControls(
            mimeType = "image/jpeg",
            totalItems = 2,
            currentIndex = 1,
            playbackState = CastPlaybackState.IDLE,
            playlistStatus = PlaylistStatus.IDLE,
            userPaused = false,
            isError = false
        )
        assertEquals(true, state.showNext)
        assertEquals(false, state.nextEnabled)
    }

    @Test
    fun errorHidesControls() {
        val state = CastControlsLogic.computeControls(
            mimeType = "video/mp4",
            totalItems = 2,
            currentIndex = 0,
            playbackState = CastPlaybackState.PLAYING,
            playlistStatus = PlaylistStatus.PLAYING,
            userPaused = false,
            isError = true
        )
        assertEquals(false, state.showPlayPause)
        assertEquals(false, state.showNext)
    }
}
