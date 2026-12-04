package com.example.smartclick.app.domain.repository

import android.net.Uri

/** Writes screenshots to the user's image library and removes images owned by the app. */
interface PhoneImageStore {
    suspend fun save(uri: Uri): Result<Uri>
    suspend fun delete(uri: Uri): Boolean
}
