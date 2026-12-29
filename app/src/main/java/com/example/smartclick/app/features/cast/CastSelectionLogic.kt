package com.example.smartclick.app.features.cast

import com.example.smartclick.app.domain.model.MediaItem
import com.example.smartclick.app.domain.model.PlaylistStatus
import com.example.smartclick.app.domain.cast.CastPlaybackState

object CastSelectionLogic {
    fun isSessionActive(
        isCasting: Boolean,
        requestState: CastRequestState,
        playlistStatus: PlaylistStatus,
        playbackState: CastPlaybackState
    ): Boolean {
        return isCasting &&
            requestState != CastRequestState.ERROR &&
            playlistStatus != PlaylistStatus.FINISHED &&
            playlistStatus != PlaylistStatus.ERROR &&
            // A finished video inside a loaded playlist keeps the session: the TV still holds it
            (playbackState != CastPlaybackState.COMPLETED ||
                playlistStatus == PlaylistStatus.PLAYING ||
                playlistStatus == PlaylistStatus.PAUSED) &&
            playbackState != CastPlaybackState.ERROR
    }

    fun castingItemId(
        isSessionActive: Boolean,
        playlistItems: List<MediaItem>,
        playlistIndex: Int,
        playlistStatus: PlaylistStatus,
        singleCastingId: String?
    ): String? {
        if (!isSessionActive) return null
        if (playlistItems.isNotEmpty()) {
            if (playlistStatus == PlaylistStatus.PLAYING || playlistStatus == PlaylistStatus.PAUSED || playlistStatus == PlaylistStatus.PREPARING) {
                return playlistItems.getOrNull(playlistIndex)?.id
            }
            return null
        }
        if (playlistStatus == PlaylistStatus.ERROR || playlistStatus == PlaylistStatus.FINISHED) {
            return null
        }
        return singleCastingId
    }
    fun buildLibraryMediaItem(id: Long, name: String?, mimeType: String, size: Long, uri: String, durationMs: Long? = null): MediaItem {
        return MediaItem(
            id = "ms:$id",
            title = name?.takeIf { it.isNotBlank() } ?: "Media $id",
            url = uri,
            mimeType = mimeType,
            sizeBytes = size,
            durationMs = durationMs
        )
    }

    fun formatDuration(ms: Long?): String? {
        if (ms == null || ms <= 0L) return null
        val totalSeconds = ms / 1000
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            String.format(java.util.Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(java.util.Locale.ROOT, "%d:%02d", minutes, seconds)
        }
    }

    fun mergePickerItems(existing: List<MediaItem>, picked: List<MediaItem>): List<MediaItem> {
        return (picked + existing).distinctBy { it.url }
    }

    fun buildDisplayMedia(repoMedia: List<MediaItem>, picker: List<MediaItem>, library: List<MediaItem>): List<MediaItem> {
        return (picker + library + repoMedia).distinctBy { it.url }
    }

    fun selectionAfterPick(current: Set<String>, picked: List<MediaItem>): Set<String> {
        val result = LinkedHashSet(current)
        for (item in picked) {
            result.add(item.id)
        }
        return result
    }

    fun canStartSlideshow(selectedIds: Set<String>): Boolean {
        return selectedIds.size >= 2
    }

    fun playlistItems(all: List<MediaItem>, selectedIds: Set<String>): List<MediaItem> {
        if (selectedIds.isEmpty()) return emptyList()
        val map = all.associateBy { it.id }
        return selectedIds.mapNotNull { map[it] }
    }

    fun resolveErrorAction(explicit: CastErrorAction?, playlistStatus: PlaylistStatus): CastErrorAction? {
        return if (explicit != null && explicit != CastErrorAction.NONE) {
            explicit
        } else if (playlistStatus == PlaylistStatus.ERROR) {
            CastErrorAction.RETRY
        } else {
            null
        }
    }
}
