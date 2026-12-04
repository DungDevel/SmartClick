package com.example.smartclick.app.domain.repository

import android.net.Uri
import com.example.smartclick.app.domain.connection.ScreenCaptureResult

interface IScreenshotRepository {
    suspend fun capture(): Result<Uri>
    suspend fun delete(uri: Uri): Boolean
    suspend fun deleteTemporary(uri: Uri): Boolean = uri.scheme == "file" && delete(uri)
    suspend fun saveToPhone(uri: Uri): Result<Uri> = Result.failure(UnsupportedOperationException())
    suspend fun lastFailure(): ScreenCaptureResult.Failure? = null
    fun lastCaptureLooksBlack(): Boolean = false
}
