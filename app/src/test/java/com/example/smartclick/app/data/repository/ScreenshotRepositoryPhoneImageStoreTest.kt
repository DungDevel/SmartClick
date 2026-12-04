package com.example.smartclick.app.data.repository

import android.content.Context
import android.net.Uri
import com.example.smartclick.app.domain.connection.DebugScreenCaptureOverride
import com.example.smartclick.app.domain.connection.IActiveTvSession
import com.example.smartclick.app.domain.repository.ISettingsRepository
import com.example.smartclick.app.domain.repository.PhoneImageStore
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotRepositoryPhoneImageStoreTest {
    @Test
    fun `auto save mode chooses library path without unsaved cache destination`() {
        assertEquals(ScreenshotStorageDestination.PHONE_LIBRARY, screenshotStorageDestination("AUTO_SAVE_PHONE"))
        assertEquals(ScreenshotStorageDestination.UNSAVED_CACHE, screenshotStorageDestination("ASK"))
    }

    @Test
    fun `saved library image is deleted through phone image store`() = runTest {
        val context = mockk<Context>()
        every { context.cacheDir } returns File(System.getProperty("java.io.tmpdir"))
        val temporary = mockk<Uri>()
        val saved = mockk<Uri>()
        every { saved.scheme } returns "content"
        val phoneImageStore = FakePhoneImageStore(
            listOf(Result.failure(IllegalStateException("Unable to write image")), Result.success(saved))
        )
        val repository = ScreenshotRepository(
            context = context,
            session = mockk<IActiveTvSession>(),
            settings = mockk<ISettingsRepository>(),
            debugCaptureOverride = mockk<DebugScreenCaptureOverride>(),
            phoneImageStore = phoneImageStore
        )

        assertTrue(repository.saveToPhone(temporary).isFailure)
        assertEquals(saved, repository.saveToPhone(temporary).getOrThrow())
        assertTrue(repository.delete(saved))
        assertEquals(listOf(saved), phoneImageStore.deletedUris)
    }

    private class FakePhoneImageStore(private val saveResults: List<Result<Uri>>) : PhoneImageStore {
        val deletedUris = mutableListOf<Uri>()
        private var saveIndex = 0

        override suspend fun save(uri: Uri): Result<Uri> = saveResults[saveIndex++]

        override suspend fun delete(uri: Uri): Boolean {
            deletedUris += uri
            return true
        }
    }
}
