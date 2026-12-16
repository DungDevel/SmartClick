package com.example.smartclick.app.features.cast

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ThumbnailUtils
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size

object MediaThumbnailLoader {
    private val lruCache = LruCache<String, Bitmap>(60)

    fun loadThumbnail(context: Context, uriString: String, mimeType: String): Bitmap? {
        lruCache.get(uriString)?.let { return it }
        val uri = Uri.parse(uriString)
        try {
            val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                context.contentResolver.loadThumbnail(uri, Size(192, 192), null)
            } else {
                if (mimeType.startsWith("video/")) {
                    val path = uri.path ?: return null
                    ThumbnailUtils.createVideoThumbnail(path, MediaStore.Images.Thumbnails.MINI_KIND)
                } else {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val options = BitmapFactory.Options().apply { inSampleSize = 4 }
                        BitmapFactory.decodeStream(stream, null, options)
                    }
                }
            }
            if (bitmap != null) {
                lruCache.put(uriString, bitmap)
            }
            return bitmap
        } catch (_: Exception) {
            return null
        }
    }
}
