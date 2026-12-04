package com.example.smartclick.app.data.repository

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UnsavedScreenshotRetentionTest {
    @Test fun pruneKeepsNewestTwentyAndRemovesOldestWhenOverLimit() {
        val dir = createTempDir(prefix = "retention-limit-")
        try {
            val files = (0..20).map { index -> File(dir, "shot$index.jpg").apply { writeText("x"); setLastModified(1_000L + index) } }
            UnsavedScreenshotRetention.prune(dir, 2_000L)
            assertEquals(20, dir.listFiles()?.size)
            assertFalse(files.first().exists())
            assertTrue(files.last().exists())
        } finally { dir.deleteRecursively() }
    }

    @Test fun pruneRemovesImagesOlderThanSevenDaysUsingSuppliedClock() {
        val dir = createTempDir(prefix = "retention-age-")
        try {
            val now = 20L * UnsavedScreenshotRetention.MAX_AGE_MILLIS
            val expired = File(dir, "expired.jpg").apply { writeText("x"); setLastModified(now - UnsavedScreenshotRetention.MAX_AGE_MILLIS - 1) }
            val fresh = File(dir, "fresh.jpg").apply { writeText("x"); setLastModified(now - UnsavedScreenshotRetention.MAX_AGE_MILLIS + 1) }
            UnsavedScreenshotRetention.prune(dir, now)
            assertFalse(expired.exists())
            assertTrue(fresh.exists())
        } finally { dir.deleteRecursively() }
    }
}
