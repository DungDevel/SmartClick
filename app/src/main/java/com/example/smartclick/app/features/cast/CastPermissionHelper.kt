package com.example.smartclick.app.features.cast

enum class MediaPermissionState {
    FULL,
    PARTIAL,
    DENIED,
    DENIED_PERMANENT
}

object CastPermissionHelper {
    const val aospReadExternalStorage = "android.permission.READ_EXTERNAL_STORAGE"
    const val permissionReadMediaImages = "android.permission.READ_MEDIA_IMAGES"
    const val permissionReadMediaVideo = "android.permission.READ_MEDIA_VIDEO"
    const val permissionReadMediaVisualUserSelected = "android.permission.READ_MEDIA_VISUAL_USER_SELECTED"

    fun getRequiredPermissions(sdkInt: Int): List<String> {
        return when {
            sdkInt >= 34 -> listOf(
                permissionReadMediaImages,
                permissionReadMediaVideo,
                permissionReadMediaVisualUserSelected
            )
            sdkInt == 33 -> listOf(
                permissionReadMediaImages,
                permissionReadMediaVideo
            )
            else -> listOf(
                aospReadExternalStorage
            )
        }
    }

    fun evaluate(
        sdkInt: Int,
        grantResults: Map<String, Boolean>,
        rationaleResults: Map<String, Boolean>,
        hasRequested: Boolean
    ): MediaPermissionState {
        val anyGranted = grantResults.values.any { it }
        if (anyGranted) {
            if (sdkInt >= 34 && grantResults[permissionReadMediaVisualUserSelected] == true &&
                grantResults[permissionReadMediaImages] != true && grantResults[permissionReadMediaVideo] != true) {
                return MediaPermissionState.PARTIAL
            }
            return MediaPermissionState.FULL
        }

        if (!hasRequested) {
            return MediaPermissionState.DENIED
        }

        val anyRationale = getRequiredPermissions(sdkInt).any { perm ->
            rationaleResults[perm] == true
        }
        return if (anyRationale) {
            MediaPermissionState.DENIED
        } else {
            MediaPermissionState.DENIED_PERMANENT
        }
    }
}
