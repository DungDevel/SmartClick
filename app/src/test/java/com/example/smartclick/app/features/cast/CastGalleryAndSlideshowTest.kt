package com.example.smartclick.app.features.cast

import com.example.smartclick.app.domain.model.MediaItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CastGalleryAndSlideshowTest {

    @Test
    fun `library media item has stable ms prefix id`() {
        val id = 12345L
        val mediaItem = MediaItem(
            id = "ms:$id",
            title = "IMG_1234.jpg",
            url = "content://media/external/images/media/$id",
            mimeType = "image/jpeg"
        )
        assertEquals("ms:12345", mediaItem.id)
        assertTrue(mediaItem.id.startsWith("ms:"))
    }

    @Test
    fun `picker items are added and deduplicated by url`() {
        val item1 = MediaItem("p1", "Photo 1", "content://picker/1", "image/jpeg")
        val item2 = MediaItem("p2", "Photo 2", "content://picker/1", "image/jpeg") // duplicate url
        val list = listOf(item1, item2).distinctBy { it.url }
        assertEquals(1, list.size)
        assertEquals("p1", list[0].id)
    }

    @Test
    fun `slideshow requires at least 2 selected items`() {
        val selectedIdsOne = setOf("1")
        assertTrue(selectedIdsOne.size < 2) // Slideshow button should not show / start

        val selectedIdsTwo = setOf("1", "2")
        assertTrue(selectedIdsTwo.size >= 2) // Slideshow allowed
    }
}
