package com.example.smartclick.app.data.repository

import android.content.ContentValues
import android.content.Context
import android.annotation.SuppressLint
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.app.RecoverableSecurityException
import com.example.smartclick.app.domain.repository.PhoneImageStore
import com.example.smartclick.app.domain.repository.StoredScreenshot
import com.example.smartclick.app.domain.repository.SavedScreenshotDeleteResult
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject

class MediaStorePhoneImageStore @Inject constructor(
    @ApplicationContext private val context: Context
) : PhoneImageStore {
    override suspend fun save(uri: Uri): Result<Uri> = runCatching {
        val name = uri.lastPathSegment?.substringAfterLast('/') ?: error("Missing image name")
        val jpeg = name.endsWith(".jpg", true)
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, if (jpeg) "image/jpeg" else "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/SmartClick")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            } else {
                val directory = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "SmartClick").apply { mkdirs() }
                put(MediaStore.Images.Media.DATA, File(directory, name).absolutePath)
            }
        }
        val destination = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("Unable to create media entry")
        try {
            val source = context.contentResolver.openInputStream(uri) ?: File(uri.path!!).inputStream()
            source.use { input ->
                context.contentResolver.openOutputStream(destination)?.use(input::copyTo)
                    ?: error("Unable to write image")
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val updated = context.contentResolver.update(
                    destination,
                    ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) },
                    null,
                    null
                )
                check(updated > 0) { "Unable to publish image to gallery" }
            }
            destination
        } catch (e: Exception) {
            context.contentResolver.delete(destination, null, null)
            throw e
        }
    }

    override suspend fun delete(uri: Uri): Boolean = try {
        if (uri.scheme == "file") uri.path?.let(::File)?.delete() == true
        else context.contentResolver.delete(uri, null, null) > 0
    } catch (_: Exception) {
        false
    }

    override suspend fun listScreenshots(): List<StoredScreenshot> {
        val results = mutableListOf<StoredScreenshot>()
        val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(MediaStore.Images.Media._ID, MediaStore.Images.Media.DATE_MODIFIED)
        val selection: String
        val args: Array<String>?
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            selection = "${MediaStore.Images.Media.RELATIVE_PATH}=?"
            args = arrayOf("Pictures/SmartClick/")
        } else {
            selection = "${MediaStore.Images.Media.DATA} LIKE ?"
            args = arrayOf(File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "SmartClick/%").absolutePath)
        }
        context.contentResolver.query(collection, projection, selection, args, "${MediaStore.Images.Media.DATE_MODIFIED} DESC")?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)
            while (cursor.moveToNext()) {
                val uri = Uri.withAppendedPath(collection, cursor.getLong(idColumn).toString())
                results += StoredScreenshot(uri, cursor.getLong(dateColumn) * 1000L, false)
            }
        }
        File(context.cacheDir, "screenshots").listFiles()?.filter(File::isFile)?.forEach { file ->
            results += StoredScreenshot(Uri.fromFile(file), file.lastModified(), true)
        }
        return results.sortedByDescending(StoredScreenshot::modifiedAt)
    }

    override suspend fun deleteUnsaved(uri: Uri): Boolean {
        val expected = File(context.cacheDir, "screenshots").canonicalFile
        val target = uri.path?.let(::File)?.canonicalFile ?: return false
        if (uri.scheme != "file" || target.parentFile != expected) return false
        return target.delete()
    }

    override suspend fun requestDeleteSaved(uris: List<Uri>): SavedScreenshotDeleteResult {
        if (uris.isEmpty()) return SavedScreenshotDeleteResult()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val request = MediaStore.createDeleteRequest(context.contentResolver, uris)
            return SavedScreenshotDeleteResult(confirmation = request.intentSender)
        }
        return deleteLegacy(uris)
    }

    override suspend fun retryDeleteSaved(uris: List<Uri>): SavedScreenshotDeleteResult = deleteLegacy(uris)

    @SuppressLint("NewApi")
    private fun deleteLegacy(uris: List<Uri>): SavedScreenshotDeleteResult {
        val deleted = mutableSetOf<Uri>()
        for (uri in uris) {
            try {
                if (context.contentResolver.delete(uri, null, null) > 0) deleted += uri
            } catch (error: RecoverableSecurityException) {
                return SavedScreenshotDeleteResult(
                    deleted = deleted,
                    confirmation = error.userAction.actionIntent.intentSender,
                    requiresRetryAfterConfirmation = true
                )
            }
        }
        return SavedScreenshotDeleteResult(deleted)
    }
}
