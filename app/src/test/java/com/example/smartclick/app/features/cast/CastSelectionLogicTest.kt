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
    fun `playlistItems filters strictly by selectedIds and returns in order`() {
        val all = listOf(
            MediaItem("1", "A", "url1", "image/jpeg"),
            MediaItem("2", "B", "url2", "image/jpeg"),
            MediaItem("3", "C", "url3", "image/jpeg")
        )
        assertTrue(CastSelectionLogic.playlistItems(all, emptySet()).isEmpty())

        val selected = CastSelectionLogic.playlistItems(all, setOf("3", "1"))
        assertEquals(2, selected.size)
        assertEquals("1", selected[0].id)
        assertEquals("3", selected[1].id)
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
}
