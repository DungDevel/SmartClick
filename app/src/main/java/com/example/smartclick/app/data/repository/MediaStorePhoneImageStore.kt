package com.example.smartclick.app.data.repository

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.smartclick.app.domain.repository.PhoneImageStore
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
}
