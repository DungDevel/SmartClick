package com.example.smartclick.app.data.repository

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.smartclick.app.domain.connection.IActiveTvSession
import com.example.smartclick.app.domain.connection.DebugScreenCaptureOverride
import com.example.smartclick.app.domain.connection.ScreenCaptureFailure
import com.example.smartclick.app.domain.connection.ScreenCaptureResult
import com.example.smartclick.app.domain.repository.ISettingsRepository
import com.example.smartclick.app.domain.repository.IScreenshotRepository
import com.example.smartclick.app.domain.repository.PhoneImageStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.io.File

fun screenshotDisplayName(timestamp: Long, format: String): String {
    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(timestamp))
    return "SmartClick_$stamp.${if (format == "JPEG") "jpg" else "png"}"
}

internal enum class ScreenshotStorageDestination { UNSAVED_CACHE, PHONE_LIBRARY }

internal fun screenshotStorageDestination(mode: String): ScreenshotStorageDestination =
    if (mode == "AUTO_SAVE_PHONE") ScreenshotStorageDestination.PHONE_LIBRARY else ScreenshotStorageDestination.UNSAVED_CACHE

@Singleton
class ScreenshotRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val session: IActiveTvSession,
    private val settings: ISettingsRepository,
    private val debugCaptureOverride: DebugScreenCaptureOverride,
    private val phoneImageStore: PhoneImageStore
) : IScreenshotRepository {
    private val ownedUris = mutableSetOf<Uri>()
    private var failure: ScreenCaptureResult.Failure? = null
    private var captureLooksBlack = false

    init {
        UnsavedScreenshotRetention.prune(File(context.cacheDir, "screenshots"), System.currentTimeMillis())
    }

    override suspend fun lastFailure() = failure
    override fun lastCaptureLooksBlack() = captureLooksBlack

    override suspend fun capture(): Result<Uri> {
        UnsavedScreenshotRetention.prune(File(context.cacheDir, "screenshots"), System.currentTimeMillis())
        val controller = session.currentController.value
        if (controller == null) {
            failure = ScreenCaptureResult.Failure(ScreenCaptureFailure.NOT_CONNECTED)
            return Result.failure(IllegalStateException("NOT_CONNECTED"))
        }
        val provider = debugCaptureOverride.providerOrNull() ?: controller.screenCaptureProvider
        return when (val result = provider.capture()) {
            is ScreenCaptureResult.Failure -> {
                failure = result
                return Result.failure(IllegalStateException(result.reason.name))
            }
            is ScreenCaptureResult.Success -> try {
                val prefs = settings.settings.first()
                val jpeg = prefs.screenshotFormat == "JPEG"
                val bitmap = BitmapFactory.decodeByteArray(result.bytes, 0, result.bytes.size)
                    ?: return Result.failure(IllegalArgumentException("Invalid image"))
                var sampled = 0
                var dark = 0
                val stepX = (bitmap.width / 32).coerceAtLeast(1)
                val stepY = (bitmap.height / 32).coerceAtLeast(1)
                for (y in 0 until bitmap.height step stepY) for (x in 0 until bitmap.width step stepX) {
                    val pixel = bitmap.getPixel(x, y)
                    val brightness = ((pixel shr 16 and 0xff) + (pixel shr 8 and 0xff) + (pixel and 0xff)) / 3
                    sampled++
                    if (brightness < 16) dark++
                }
                captureLooksBlack = sampled > 0 && dark.toFloat() / sampled >= 0.9f
                if (screenshotStorageDestination(prefs.screenshotAfterCapture) == ScreenshotStorageDestination.UNSAVED_CACHE) {
                    val dir = File(context.cacheDir, "screenshots").apply { mkdirs() }
                    val file = File(dir, "SmartClick_${System.currentTimeMillis()}.${if (jpeg) "jpg" else "png"}")
                    val quality = when (prefs.screenshotJpegQuality) { "LOW" -> 60; "MEDIUM" -> 80; else -> 95 }
                    file.outputStream().use { bitmap.compress(if (jpeg) Bitmap.CompressFormat.JPEG else Bitmap.CompressFormat.PNG, quality, it) }
                    bitmap.recycle()
                    val uri = Uri.fromFile(file)
                    ownedUris.add(uri)
                    UnsavedScreenshotRetention.prune(dir, System.currentTimeMillis())
                    return Result.success(uri)
                }
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, screenshotDisplayName(System.currentTimeMillis(), prefs.screenshotFormat))
                    put(MediaStore.Images.Media.MIME_TYPE, if (jpeg) "image/jpeg" else "image/png")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/SmartClick")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    } else {
                        val directory = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "SmartClick").apply { mkdirs() }
                        put(MediaStore.Images.Media.DATA, File(directory, screenshotDisplayName(System.currentTimeMillis(), prefs.screenshotFormat)).absolutePath)
                    }
                }
                val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return Result.failure(IllegalStateException("Unable to create media entry"))
                try {
                    context.contentResolver.openOutputStream(uri)?.use { output ->
                        val quality = when (prefs.screenshotJpegQuality) { "LOW" -> 60; "MEDIUM" -> 80; else -> 95 }
                        bitmap.compress(if (jpeg) Bitmap.CompressFormat.JPEG else Bitmap.CompressFormat.PNG, quality, output)
                    } ?: throw IllegalStateException("Unable to write image")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        context.contentResolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
                    }
                    ownedUris.add(uri)
                    Result.success(uri)
                } catch (e: Exception) {
                    context.contentResolver.delete(uri, null, null)
                    Result.failure(e)
                } finally { bitmap.recycle() }
            } catch (e: Exception) { Result.failure(e) }
        }
    }

    override suspend fun delete(uri: Uri): Boolean {
        if (!ownedUris.contains(uri)) return false
        return try {
            val deleted = phoneImageStore.delete(uri)
            if (deleted) ownedUris.remove(uri)
            deleted
        }
        catch (_: Exception) { false }
    }

    override suspend fun deleteTemporary(uri: Uri): Boolean {
        if (uri.scheme != "file" || !ownedUris.contains(uri)) return false
        return delete(uri)
    }

    override suspend fun saveToPhone(uri: Uri): Result<Uri> = phoneImageStore.save(uri).onSuccess(ownedUris::add)
}
