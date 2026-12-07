package com.example.smartclick.app.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.example.smartclick.app.domain.connection.IActiveTvSession
import com.example.smartclick.app.domain.connection.ITvController
import com.example.smartclick.app.domain.connection.DebugScreenCaptureOverride
import com.example.smartclick.app.domain.connection.ScreenCaptureProvider
import com.example.smartclick.app.domain.connection.ScreenCaptureResult
import com.example.smartclick.app.domain.model.AppSettings
import com.example.smartclick.app.domain.repository.ISettingsRepository
import com.example.smartclick.app.domain.repository.PhoneImageStore
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotRepositoryPhoneImageStoreTest {
    @Test
    fun `auto save capture stores one library image and leaves no unsaved cache image`() = runTest {
        val cache = createTempDir(prefix = "smartclick-auto-shot-")
        try {
            val context = mockk<Context>()
            every { context.cacheDir } returns cache
            val provider = mockk<ScreenCaptureProvider>()
            coEvery { provider.capture() } returns ScreenCaptureResult.Success(byteArrayOf(1, 2, 3), "image/png")
            val override = mockk<DebugScreenCaptureOverride>()
            every { override.providerOrNull() } returns provider
            val controller = mockk<ITvController>(relaxed = true)
            val session = mockk<IActiveTvSession>()
            every { session.currentController } returns MutableStateFlow<ITvController?>(controller)
            every { controller.screenCaptureProvider } returns provider
            val settings = mockk<ISettingsRepository>()
            every { settings.settings } returns flowOf(AppSettings(screenshotAfterCapture = "AUTO_SAVE_PHONE"))
            val bitmap = mockk<Bitmap>(relaxed = true)
            every { bitmap.width } returns 1
            every { bitmap.height } returns 1
            every { bitmap.getPixel(any(), any()) } returns android.graphics.Color.WHITE
            every { bitmap.compress(any(), any(), any()) } returns true
            mockkStatic(BitmapFactory::class)
            every { BitmapFactory.decodeByteArray(any(), any(), any()) } returns bitmap
            mockkStatic(Uri::class)
            val temporaryUri = mockk<Uri>()
            every { Uri.fromFile(any()) } returns temporaryUri
            val savedUri = mockk<Uri>()
            every { savedUri.scheme } returns "content"
            val store = FakePhoneImageStore(listOf(Result.success(savedUri)))
            val repository = ScreenshotRepository(context, session, settings, override, store)

            assertEquals(savedUri, repository.capture().getOrThrow())
            assertEquals(listOf(temporaryUri), store.savedUris)
            assertTrue(File(cache, "screenshots").listFiles().orEmpty().isEmpty())
            assertEquals(0, store.deletedTemporaryCalls)
        } finally {
            io.mockk.unmockkAll()
            cache.deleteRecursively()
        }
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
        val savedUris = mutableListOf<Uri>()
        var deletedTemporaryCalls = 0
        private var saveIndex = 0

        override suspend fun save(uri: Uri): Result<Uri> {
            savedUris += uri
            return saveResults[saveIndex++]
        }

        override suspend fun delete(uri: Uri): Boolean {
            deletedUris += uri
            return true
        }

        override suspend fun deleteUnsaved(uri: Uri): Boolean { deletedTemporaryCalls++; return false }
    }
}
