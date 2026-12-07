package com.example.smartclick.app.domain.repository

import android.net.Uri
import android.content.IntentSender

data class StoredScreenshot(val uri: Uri, val modifiedAt: Long, val unsaved: Boolean)
data class SavedScreenshotDeleteResult(
    val deleted: Set<Uri> = emptySet(),
    val confirmation: IntentSender? = null,
    val requiresRetryAfterConfirmation: Boolean = false
)

/** Writes screenshots to the user's image library and removes images owned by the app. */
interface PhoneImageStore {
    suspend fun save(uri: Uri): Result<Uri>
    suspend fun delete(uri: Uri): Boolean
    suspend fun listScreenshots(): List<StoredScreenshot> = emptyList()
    suspend fun deleteUnsaved(uri: Uri): Boolean = delete(uri)
    suspend fun requestDeleteSaved(uris: List<Uri>): SavedScreenshotDeleteResult = SavedScreenshotDeleteResult()
    suspend fun retryDeleteSaved(uris: List<Uri>): SavedScreenshotDeleteResult = SavedScreenshotDeleteResult()
}
