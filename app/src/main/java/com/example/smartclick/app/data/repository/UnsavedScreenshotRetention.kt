package com.example.smartclick.app.data.repository

import java.io.File

object UnsavedScreenshotRetention {
    const val MAX_UNSAVED_SCREENSHOTS = 20
    const val MAX_AGE_MILLIS = 7L * 24 * 60 * 60 * 1000

    fun prune(directory: File, nowMillis: Long): List<File> {
        val files = directory.listFiles()?.filter(File::isFile)?.sortedBy(File::lastModified).orEmpty()
        val expired = files.filter { nowMillis - it.lastModified() > MAX_AGE_MILLIS }
        val remaining = files - expired.toSet()
        val excess = remaining.take((remaining.size - MAX_UNSAVED_SCREENSHOTS).coerceAtLeast(0))
        return (expired + excess).distinct().onEach(File::delete)
    }
}
