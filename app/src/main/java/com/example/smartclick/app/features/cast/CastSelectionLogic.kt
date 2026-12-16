package com.example.smartclick.app.features.cast

import com.example.smartclick.app.domain.model.MediaItem

object CastSelectionLogic {
    fun buildLibraryMediaItem(id: Long, name: String?, mimeType: String, size: Long, authorityBase: String = "content://media/external"): MediaItem {
        val contentUri = "$authorityBase/file/$id"
        return MediaItem(
            id = "ms:$id",
            title = name?.takeIf { it.isNotBlank() } ?: "Media $id",
            url = contentUri,
            mimeType = mimeType,
            sizeBytes = size
        )
    }

    fun mergePickerItems(existing: List<MediaItem>, picked: List<MediaItem>): List<MediaItem> {
        return (picked + existing).distinctBy { it.url }
    }

    fun selectionAfterPick(current: Set<String>, picked: List<MediaItem>): Set<String> {
        return current + picked.map { it.id }.toSet()
    }

    fun canStartSlideshow(selectedIds: Set<String>): Boolean {
        return selectedIds.size >= 2
    }

    fun playlistItems(all: List<MediaItem>, selectedIds: Set<String>): List<MediaItem> {
        if (selectedIds.isEmpty()) return emptyList()
        return all.filter { selectedIds.contains(it.id) }
    }
}
