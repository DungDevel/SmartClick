package com.example.smartclick.app.features.cast

import com.example.smartclick.app.domain.cast.CastPlaybackState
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
            isError = false
        )
        assertEquals(false, state.showPlayPause)
        assertEquals(true, state.showNext)
        assertEquals(true, state.nextEnabled)
    }

    @Test
    fun singleVideoPlayingHasPlayPauseAndNoNext() {
        val state = CastControlsLogic.computeControls(
            mimeType = "video/mp4",
            totalItems = 1,
            currentIndex = 0,
            playbackState = CastPlaybackState.PLAYING,
            isError = false
        )
        assertEquals(true, state.showPlayPause)
        assertEquals(true, state.isPlaying)
        assertEquals(false, state.showNext)
    }

    @Test
    fun multipleVideoItemsHavePlayPauseAndNext() {
        val state = CastControlsLogic.computeControls(
            mimeType = "video/mp4",
            totalItems = 2,
            currentIndex = 0,
            playbackState = CastPlaybackState.PAUSED,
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
            isError = true
        )
        assertEquals(false, state.showPlayPause)
        assertEquals(false, state.showNext)
    }
}
