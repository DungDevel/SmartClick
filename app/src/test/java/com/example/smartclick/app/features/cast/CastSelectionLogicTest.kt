package com.example.smartclick.app.features.cast

import com.example.smartclick.app.domain.model.MediaItem
import com.example.smartclick.app.domain.model.PlaylistStatus
import com.example.smartclick.app.domain.cast.CastPlaybackState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test

class CastSelectionLogicTest {

    @Test
    fun `buildLibraryMediaItem produces correct image and video uris and stable ms prefix id`() {
        val imgItem = CastSelectionLogic.buildLibraryMediaItem(7L, "a.jpg", "image/jpeg", 1024L, "content://media/external/images/media/7")
        assertEquals("ms:7", imgItem.id)
        assertEquals("content://media/external/images/media/7", imgItem.url)
        assertFalse(imgItem.url.contains("/file/file/"))

        val vidItem = CastSelectionLogic.buildLibraryMediaItem(9L, "v.mp4", "video/mp4", 2048L, "content://media/external/video/media/9")
        assertEquals("ms:9", vidItem.id)
        assertEquals("content://media/external/video/media/9", vidItem.url)
        assertFalse(vidItem.url.contains("/file/file/"))
    }

    @Test
    fun `mergePickerItems prepends and deduplicates by url`() {
        val existing = listOf(MediaItem("1", "Old", "content://media/1", "image/jpeg"))
        val picked = listOf(
            MediaItem("p1", "New 1", "content://picker/1", "image/jpeg"),
            MediaItem("p2", "Duplicate Old", "content://media/1", "image/jpeg")
        )
        val merged = CastSelectionLogic.mergePickerItems(existing, picked)
        assertEquals(2, merged.size)
        assertEquals("content://picker/1", merged[0].url)
        assertEquals("content://media/1", merged[1].url)
    }

    @Test
    fun `selectionAfterPick adds picked ids and keeps existing`() {
        val current = setOf("1")
        val picked = listOf(MediaItem("p1", "New", "content://picker/1", "image/jpeg"))
        val updated = CastSelectionLogic.selectionAfterPick(current, picked)
        assertTrue(updated.contains("1"))
        assertTrue(updated.contains("p1"))
        assertEquals(2, updated.size)
    }

    @Test
    fun `canStartSlideshow validates size requirement`() {
        assertFalse(CastSelectionLogic.canStartSlideshow(emptySet()))
        assertFalse(CastSelectionLogic.canStartSlideshow(setOf("1")))
        assertTrue(CastSelectionLogic.canStartSlideshow(setOf("1", "2")))
        assertTrue(CastSelectionLogic.canStartSlideshow(setOf("1", "2", "3")))
    }

    @Test
    fun `playlistItems returns items in exact selection order and ignores non-existent ids`() {
        val all = listOf(
            MediaItem("1", "A", "url1", "image/jpeg"),
            MediaItem("2", "B", "url2", "image/jpeg"),
            MediaItem("3", "C", "url3", "image/jpeg"),
            MediaItem("4", "D", "url4", "image/jpeg"),
            MediaItem("5", "E", "url5", "image/jpeg"),
            MediaItem("6", "F", "url6", "image/jpeg")
        )
        assertTrue(CastSelectionLogic.playlistItems(all, emptySet()).isEmpty())

        val selectedIds = linkedSetOf("1", "3", "6", "4", "5", "2", "non_existent")
        val selected = CastSelectionLogic.playlistItems(all, selectedIds)
        assertEquals(6, selected.size)
        assertEquals("1", selected[0].id)
        assertEquals("3", selected[1].id)
        assertEquals("6", selected[2].id)
        assertEquals("4", selected[3].id)
        assertEquals("5", selected[4].id)
        assertEquals("2", selected[5].id)
    }

    @Test
    fun `isSessionActive evaluates session correctly`() {
        assertTrue(
            CastSelectionLogic.isSessionActive(
                isCasting = true,
                requestState = CastRequestState.SENT,
                playlistStatus = PlaylistStatus.PLAYING,
                playbackState = CastPlaybackState.PLAYING
            )
        )
        assertFalse(
            CastSelectionLogic.isSessionActive(
                isCasting = true,
                requestState = CastRequestState.SENT,
                playlistStatus = PlaylistStatus.FINISHED,
                playbackState = CastPlaybackState.IDLE
            )
        )
        assertFalse(
            CastSelectionLogic.isSessionActive(
                isCasting = true,
                requestState = CastRequestState.SENT,
                playlistStatus = PlaylistStatus.ERROR,
                playbackState = CastPlaybackState.IDLE
            )
        )
        assertFalse(
            CastSelectionLogic.isSessionActive(
                isCasting = true,
                requestState = CastRequestState.ERROR,
                playlistStatus = PlaylistStatus.IDLE,
                playbackState = CastPlaybackState.IDLE
            )
        )
        assertTrue(
            CastSelectionLogic.isSessionActive(
                isCasting = true,
                requestState = CastRequestState.SENT,
                playlistStatus = PlaylistStatus.IDLE,
                playbackState = CastPlaybackState.IDLE
            )
        )
        assertFalse(
            CastSelectionLogic.isSessionActive(
                isCasting = true,
                requestState = CastRequestState.SENT,
                playlistStatus = PlaylistStatus.IDLE,
                playbackState = CastPlaybackState.COMPLETED
            )
        )
        assertFalse(
            CastSelectionLogic.isSessionActive(
                isCasting = false,
                requestState = CastRequestState.SENT,
                playlistStatus = PlaylistStatus.IDLE,
                playbackState = CastPlaybackState.PLAYING
            )
        )
    }

    @Test
    fun `castingItemId returns correct item id`() {
        val items = listOf(
            MediaItem("1", "A", "url1", "image/jpeg"),
            MediaItem("2", "B", "url2", "image/jpeg")
        )
        assertEquals("2", CastSelectionLogic.castingItemId(true, items, 1, PlaylistStatus.PLAYING, null))
        assertNull(CastSelectionLogic.castingItemId(false, items, 1, PlaylistStatus.PLAYING, null))
        assertNull(CastSelectionLogic.castingItemId(true, items, 1, PlaylistStatus.FINISHED, null))
        assertEquals("single_id", CastSelectionLogic.castingItemId(true, emptyList(), 0, PlaylistStatus.IDLE, "single_id"))
        assertNull(CastSelectionLogic.castingItemId(true, emptyList(), 0, PlaylistStatus.ERROR, "single_id"))
    }

    @Test
    fun `buildDisplayMedia preserves picker then library then repo order and deduplicates by url`() {
        val picker = listOf(MediaItem("p1", "Picker 1", "content://picker/1", "image/jpeg"))
        val library = listOf(
            MediaItem("1", "Lib 1", "content://media/1", "image/jpeg"),
            MediaItem("2", "Lib 2", "content://media/2", "image/jpeg")
        )
        val repo = listOf(
            MediaItem("1", "Lib 1 Selected", "content://media/1", "image/jpeg"),
            MediaItem("r1", "Repo Only", "content://repo/1", "image/jpeg")
        )

        val display = CastSelectionLogic.buildDisplayMedia(repo, picker, library)
        assertEquals(4, display.size)
        assertEquals("content://picker/1", display[0].url)
        assertEquals("content://media/1", display[1].url)
        assertEquals("content://media/2", display[2].url)
        assertEquals("content://repo/1", display[3].url)
    }

    @Test
    fun `buildDisplayMedia keeps order stable when repoMedia content changes due to selection`() {
        val picker = emptyList<MediaItem>()
        val library = (1..6).map { MediaItem(it.toString(), "Item $it", "content://media/$it", "image/jpeg") }

        val repoBefore = emptyList<MediaItem>()
        val displayBefore = CastSelectionLogic.buildDisplayMedia(repoBefore, picker, library)

        val repoAfter = listOf(library[5]) // simulating selecting item 6
        val displayAfter = CastSelectionLogic.buildDisplayMedia(repoAfter, picker, library)

        assertEquals(displayBefore, displayAfter)
        assertEquals("6", displayAfter[5].id)
    }

    @Test
    fun `resolveErrorAction resolves correct action based on explicit and playlist status`() {
        assertEquals(CastErrorAction.RETRY, CastSelectionLogic.resolveErrorAction(CastErrorAction.RETRY, PlaylistStatus.IDLE))
        assertEquals(CastErrorAction.REPAIR_DEVICE, CastSelectionLogic.resolveErrorAction(CastErrorAction.REPAIR_DEVICE, PlaylistStatus.ERROR))
        assertEquals(CastErrorAction.RETRY, CastSelectionLogic.resolveErrorAction(null, PlaylistStatus.ERROR))
        assertEquals(CastErrorAction.RETRY, CastSelectionLogic.resolveErrorAction(CastErrorAction.NONE, PlaylistStatus.ERROR))
        assertNull(CastSelectionLogic.resolveErrorAction(null, PlaylistStatus.PLAYING))
        assertNull(CastSelectionLogic.resolveErrorAction(null, PlaylistStatus.IDLE))
    }

    @Test
    fun `formatDuration formats millisecond durations correctly`() {
        assertNull(CastSelectionLogic.formatDuration(null))
        assertNull(CastSelectionLogic.formatDuration(0L))
        assertNull(CastSelectionLogic.formatDuration(-1000L))
        assertEquals("0:05", CastSelectionLogic.formatDuration(5000L))
        assertEquals("0:59", CastSelectionLogic.formatDuration(59999L))
        assertEquals("1:05", CastSelectionLogic.formatDuration(65000L))
        assertEquals("1:00:00", CastSelectionLogic.formatDuration(3600000L))
        assertEquals("1:02:05", CastSelectionLogic.formatDuration(3725000L))
    }
}
