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
        rationaleResults: Map<String, Boolean>
    ): MediaPermissionState {
        if (sdkInt >= 34) {
            val visualSelected = grantResults[permissionReadMediaVisualUserSelected] == true
            val imagesGranted = grantResults[permissionReadMediaImages] == true
            val videoGranted = grantResults[permissionReadMediaVideo] == true

            if (imagesGranted && videoGranted) {
                return MediaPermissionState.FULL
            }
            if (visualSelected && !imagesGranted && !videoGranted) {
                return MediaPermissionState.PARTIAL
            }
            if (imagesGranted || videoGranted) {
                return MediaPermissionState.FULL
            }
            val anyRationale = getRequiredPermissions(sdkInt).any { perm ->
                rationaleResults[perm] == true
            }
            return if (anyRationale) {
                MediaPermissionState.DENIED
            } else {
                MediaPermissionState.DENIED_PERMANENT
            }
        } else if (sdkInt == 33) {
            val imagesGranted = grantResults[permissionReadMediaImages] == true
            val videoGranted = grantResults[permissionReadMediaVideo] == true
            if (imagesGranted && videoGranted) {
                return MediaPermissionState.FULL
            }
            if (imagesGranted || videoGranted) {
                return MediaPermissionState.FULL
            }
            val anyRationale = getRequiredPermissions(sdkInt).any { perm ->
                rationaleResults[perm] == true
            }
            return if (anyRationale) {
                MediaPermissionState.DENIED
            } else {
                MediaPermissionState.DENIED_PERMANENT
            }
        } else {
            val granted = grantResults[aospReadExternalStorage] == true
            if (granted) {
                return MediaPermissionState.FULL
            }
            val rationale = rationaleResults[aospReadExternalStorage] == true
            return if (rationale) {
                MediaPermissionState.DENIED
            } else {
                MediaPermissionState.DENIED_PERMANENT
            }
        }
    }
}
