package com.example.smartclick.app.domain.usecase

import com.example.smartclick.app.domain.cast.CastPlaybackState
import com.example.smartclick.app.domain.connection.ICastController
import com.example.smartclick.app.domain.model.MediaItem
import com.example.smartclick.app.domain.model.PlaylistStatus
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlaylistControllerTest {

    private lateinit var castMediaUseCase: CastMediaUseCase
    private lateinit var castController: ICastController
    private lateinit var playlistController: PlaylistController

    private val photo1 = MediaItem("1", "Photo 1", "content://photo1", "image/jpeg")
    private val photo2 = MediaItem("2", "Photo 2", "content://photo2", "image/jpeg")
    private val video1 = MediaItem("3", "Video 1", "content://video1", "video/mp4")
    private val video2 = MediaItem("4", "Video 2", "content://video2", "video/mp4")

    @Before
    fun setup() {
        castMediaUseCase = mockk(relaxed = true)
        castController = mockk(relaxed = true)
        every { castController.castPlaybackState } returns MutableStateFlow(CastPlaybackState.IDLE)
        every { castMediaUseCase.activeCastController } returns MutableStateFlow(castController)
        coEvery { castMediaUseCase(any()) } returns Result.success(Unit)
    }

    @After
    fun tearDown() {
        if (::playlistController.isInitialized) {
            playlistController.stop()
        }
    }

    @Test
    fun `start playlist sets initial state and plays first item`() = runTest {
        playlistController = PlaylistController(castMediaUseCase, StandardTestDispatcher(testScheduler))
        playlistController.bindScope(this)
        playlistController.start(listOf(photo1, photo2), imageDurationSeconds = 3, loop = false)
        runCurrent()

        val state = playlistController.playlistState.value
        assertEquals(PlaylistStatus.PLAYING, state.status)
        assertEquals(0, state.currentIndex)
        assertEquals(photo1, state.currentItem)
        assertEquals(3, state.imageDurationSeconds)
        assertEquals(false, state.loop)
        playlistController.stop()
    }

    @Test
    fun `pause and resume updates status correctly`() = runTest {
        playlistController = PlaylistController(castMediaUseCase, StandardTestDispatcher(testScheduler))
        playlistController.bindScope(this)
        playlistController.start(listOf(photo1, photo2))
        runCurrent()

        playlistController.pause()
        assertEquals(PlaylistStatus.PAUSED, playlistController.playlistState.value.status)

        playlistController.resume()
        assertEquals(PlaylistStatus.PLAYING, playlistController.playlistState.value.status)
        playlistController.stop()
    }

    @Test
    fun `next and prev navigate playlist correctly`() = runTest {
        playlistController = PlaylistController(castMediaUseCase, StandardTestDispatcher(testScheduler))
        playlistController.bindScope(this)
        playlistController.start(listOf(photo1, photo2, video1))

        playlistController.next()
        assertEquals(1, playlistController.playlistState.value.currentIndex)
        assertEquals(photo2, playlistController.playlistState.value.currentItem)

        playlistController.prev()
        assertEquals(0, playlistController.playlistState.value.currentIndex)
        assertEquals(photo1, playlistController.playlistState.value.currentItem)
        playlistController.stop()
    }

    @Test
    fun `consecutive errors transition to Error status after threshold`() = runTest {
        playlistController = PlaylistController(castMediaUseCase, StandardTestDispatcher(testScheduler))
        playlistController.bindScope(this)
        coEvery { castMediaUseCase(any()) } returns Result.failure(Exception("Failed"))

        playlistController.start(listOf(photo1, photo2, video1))
        advanceUntilIdle()

        val state = playlistController.playlistState.value
        assertEquals(PlaylistStatus.ERROR, state.status)
        assertTrue(state.errorCount >= 3)
        playlistController.stop()
    }

    @Test
    fun `rapid next and prev calls do not overlap`() = runTest {
        playlistController = PlaylistController(castMediaUseCase, StandardTestDispatcher(testScheduler))
        playlistController.bindScope(this)
        playlistController.start(listOf(photo1, photo2, video1))
        playlistController.next()
        playlistController.next()
        playlistController.prev()
        assertEquals(1, playlistController.playlistState.value.currentIndex)
        playlistController.stop()
    }

    @Test
    fun `loop enabled loops back to start when reaching end`() = runTest {
        playlistController = PlaylistController(castMediaUseCase, StandardTestDispatcher(testScheduler))
        playlistController.bindScope(this)
        playlistController.start(listOf(photo1, photo2), loop = true)
        playlistController.moveToIndex(1)
        playlistController.next()
        assertEquals(0, playlistController.playlistState.value.currentIndex)
        playlistController.stop()
    }

    @Test
    fun `prev at first item stays at index 0`() = runTest {
        playlistController = PlaylistController(castMediaUseCase, StandardTestDispatcher(testScheduler))
        playlistController.bindScope(this)
        playlistController.start(listOf(photo1, photo2))
        playlistController.prev()
        assertEquals(0, playlistController.playlistState.value.currentIndex)
        playlistController.stop()
    }

    @Test
    fun `change imageDuration while playing updates state`() = runTest {
        playlistController = PlaylistController(castMediaUseCase, StandardTestDispatcher(testScheduler))
        playlistController.bindScope(this)
        playlistController.start(listOf(photo1, photo2), imageDurationSeconds = 5)
        playlistController.setImageDuration(10)
        assertEquals(10, playlistController.playlistState.value.imageDurationSeconds)
        playlistController.stop()
    }

    @Test
    fun `loop disabled transitions to finished at end of playlist`() = runTest {
        playlistController = PlaylistController(castMediaUseCase, StandardTestDispatcher(testScheduler))
        playlistController.bindScope(this)
        playlistController.start(listOf(photo1, photo2), loop = false)
        playlistController.moveToIndex(1)
        playlistController.next()
        assertEquals(PlaylistStatus.FINISHED, playlistController.playlistState.value.status)
        playlistController.stop()
    }

    @Test
    fun `item error skips to next item`() = runTest {
        playlistController = PlaylistController(castMediaUseCase, StandardTestDispatcher(testScheduler))
        playlistController.bindScope(this)
        coEvery { castMediaUseCase(photo1) } returns Result.failure(Exception("Error"))
        coEvery { castMediaUseCase(photo2) } returns Result.success(Unit)
        playlistController.start(listOf(photo1, photo2), imageDurationSeconds = 1)
        runCurrent()
        assertEquals(1, playlistController.playlistState.value.currentIndex)
        playlistController.stop()
    }

    @Test
    fun `last item next transitions to finished when loop is false`() = runTest {
        playlistController = PlaylistController(castMediaUseCase, StandardTestDispatcher(testScheduler))
        playlistController.bindScope(this)
        playlistController.start(listOf(photo1), loop = false)
        playlistController.next()
        assertEquals(PlaylistStatus.FINISHED, playlistController.playlistState.value.status)
        playlistController.stop()
    }

    @Test
    fun `null controller handles item error gracefully`() = runTest {
        every { castMediaUseCase.activeCastController } returns MutableStateFlow(null)
        playlistController = PlaylistController(castMediaUseCase, StandardTestDispatcher(testScheduler))
        playlistController.bindScope(this)
        playlistController.start(listOf(video1))
        runCurrent()
        assertEquals(PlaylistStatus.ERROR, playlistController.playlistState.value.status)
        playlistController.stop()
    }

    @Test
    fun `manual playlist stays on a finished video`() = runTest {
        val stateFlow = MutableStateFlow(CastPlaybackState.IDLE)
        every { castController.castPlaybackState } returns stateFlow
        playlistController = PlaylistController(castMediaUseCase, StandardTestDispatcher(testScheduler))
        playlistController.bindScope(this)
        playlistController.start(listOf(video1, video2), autoAdvancePhotos = false, autoAdvanceVideos = false)
        runCurrent()

        stateFlow.value = CastPlaybackState.PLAYING
        runCurrent()
        stateFlow.value = CastPlaybackState.COMPLETED
        runCurrent()

        assertEquals(0, playlistController.playlistState.value.currentIndex)
        assertEquals(PlaylistStatus.PLAYING, playlistController.playlistState.value.status)
        playlistController.stop()
    }

    @Test
    fun `video playing for 60 seconds completes normally and auto next`() = runTest {
        val stateFlow = MutableStateFlow(CastPlaybackState.IDLE)
        every { castController.castPlaybackState } returns stateFlow
        playlistController = PlaylistController(castMediaUseCase, StandardTestDispatcher(testScheduler), startTimeoutMs = 5000L, completionTimeoutMs = 120000L)
        playlistController.bindScope(this)
        playlistController.start(listOf(video1, video2))
        runCurrent()

        stateFlow.value = CastPlaybackState.PLAYING
        advanceTimeBy(1000)
        runCurrent()

        assertEquals(0, playlistController.playlistState.value.currentIndex)
        assertEquals(PlaylistStatus.PLAYING, playlistController.playlistState.value.status)
        assertEquals(0, playlistController.playlistState.value.errorCount)

        advanceTimeBy(60000)
        stateFlow.value = CastPlaybackState.COMPLETED
        runCurrent()

        assertEquals(1, playlistController.playlistState.value.currentIndex)
        assertNotEquals(PlaylistStatus.ERROR, playlistController.playlistState.value.status)
        assertEquals(0, playlistController.playlistState.value.errorCount)
        playlistController.stop()
    }

    @Test
    fun `video not entering PLAYING within startTimeout and idle state results in item error`() = runTest {
        val stateFlow = MutableStateFlow(CastPlaybackState.IDLE)
        every { castController.castPlaybackState } returns stateFlow
        playlistController = PlaylistController(castMediaUseCase, StandardTestDispatcher(testScheduler), startTimeoutMs = 1000L)
        playlistController.bindScope(this)
        playlistController.start(listOf(video1))
        advanceTimeBy(1001)
        runCurrent()
        assertEquals(PlaylistStatus.ERROR, playlistController.playlistState.value.status)
        playlistController.stop()
    }

    @Test
    fun `stale completed state from previous item does not skip new item`() = runTest {
        val stateFlow = MutableStateFlow(CastPlaybackState.COMPLETED)
        every { castController.castPlaybackState } returns stateFlow
        playlistController = PlaylistController(castMediaUseCase, StandardTestDispatcher(testScheduler), startTimeoutMs = 1000L)
        playlistController.bindScope(this)
        playlistController.start(listOf(video1))
        advanceTimeBy(1001)
        runCurrent()
        // Should not treat stale COMPLETED as success, but timeout because it never played
        assertEquals(PlaylistStatus.ERROR, playlistController.playlistState.value.status)
        playlistController.stop()
    }

    @Test
    fun `error state before playing results in item error`() = runTest {
        val stateFlow = MutableStateFlow(CastPlaybackState.IDLE)
        every { castController.castPlaybackState } returns stateFlow
        playlistController = PlaylistController(castMediaUseCase, StandardTestDispatcher(testScheduler), startTimeoutMs = 5000L)
        playlistController.bindScope(this)
        playlistController.start(listOf(video1))
        runCurrent()

        stateFlow.value = CastPlaybackState.ERROR
        runCurrent()

        assertEquals(PlaylistStatus.ERROR, playlistController.playlistState.value.status)
        playlistController.stop()
    }

    @Test
    fun `completed state before playing results in item error`() = runTest {
        val stateFlow = MutableStateFlow(CastPlaybackState.IDLE)
        every { castController.castPlaybackState } returns stateFlow
        playlistController = PlaylistController(castMediaUseCase, StandardTestDispatcher(testScheduler), startTimeoutMs = 5000L)
        playlistController.bindScope(this)
        playlistController.start(listOf(video1))
        runCurrent()

        stateFlow.value = CastPlaybackState.COMPLETED
        runCurrent()

        assertEquals(PlaylistStatus.ERROR, playlistController.playlistState.value.status)
        playlistController.stop()
    }

    @Test
    fun `error state during playback results in item error`() = runTest {
        val stateFlow = MutableStateFlow(CastPlaybackState.IDLE)
        every { castController.castPlaybackState } returns stateFlow
        playlistController = PlaylistController(castMediaUseCase, StandardTestDispatcher(testScheduler), startTimeoutMs = 5000L, completionTimeoutMs = 10000L)
        playlistController.bindScope(this)
        playlistController.start(listOf(video1, video2))
        runCurrent()

        stateFlow.value = CastPlaybackState.PLAYING
        runCurrent()

        stateFlow.value = CastPlaybackState.ERROR
        runCurrent()

        assertEquals(1, playlistController.playlistState.value.currentIndex)
        playlistController.stop()
    }

    @Test
    fun `completion timeout advances to next item without increasing error count`() = runTest {
        val stateFlow = MutableStateFlow(CastPlaybackState.IDLE)
        every { castController.castPlaybackState } returns stateFlow
        playlistController = PlaylistController(castMediaUseCase, StandardTestDispatcher(testScheduler), startTimeoutMs = 5000L, completionTimeoutMs = 1000L)
        playlistController.bindScope(this)
        playlistController.start(listOf(video1, video2))
        runCurrent()

        stateFlow.value = CastPlaybackState.PLAYING
        runCurrent()

        advanceTimeBy(1001)
        runCurrent()

        assertEquals(1, playlistController.playlistState.value.currentIndex)
        assertEquals(0, playlistController.playlistState.value.errorCount)
        playlistController.stop()
    }

    @Test
    fun `cancellation while waiting does not cause overlapping playback`() = runTest {
        val stateFlow = MutableStateFlow(CastPlaybackState.IDLE)
        every { castController.castPlaybackState } returns stateFlow
        playlistController = PlaylistController(castMediaUseCase, StandardTestDispatcher(testScheduler), startTimeoutMs = 5000L)
        playlistController.bindScope(this)
        playlistController.start(listOf(video1, video2))
        runCurrent()

        stateFlow.value = CastPlaybackState.PLAYING
        runCurrent()

        stateFlow.value = CastPlaybackState.COMPLETED
        runCurrent()

        coVerify(exactly = 1) { castMediaUseCase(video1) }
        playlistController.stop()
    }

    @Test
    fun `resetErrors resets error count and moveToIndex re-enters error on failure`() = runTest {
        playlistController = PlaylistController(castMediaUseCase, StandardTestDispatcher(testScheduler))
        playlistController.bindScope(this)
        coEvery { castMediaUseCase(any()) } returns Result.failure(Exception("Failed"))

        playlistController.start(listOf(photo1, photo2, video1))
        advanceUntilIdle()

        assertEquals(PlaylistStatus.ERROR, playlistController.playlistState.value.status)
        assertEquals(3, playlistController.playlistState.value.errorCount)

        playlistController.resetErrors()
        assertEquals(PlaylistStatus.PREPARING, playlistController.playlistState.value.status)
        assertEquals(0, playlistController.playlistState.value.errorCount)

        playlistController.moveToIndex(0)
        runCurrent()

        assertEquals(PlaylistStatus.ERROR, playlistController.playlistState.value.status)
        playlistController.stop()
    }
}
