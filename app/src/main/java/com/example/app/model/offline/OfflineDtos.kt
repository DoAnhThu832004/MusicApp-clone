package com.example.app.model.offline

import com.example.app.model.response.Song

/** Link tải thẳng từ CDN do server cấp (POST songs/{id}/download-ticket). */
data class DownloadTicketDto(
    val songId: String,
    val url: String,
    val fileName: String? = null,
    val mimeType: String? = null
)

data class OfflineSyncRequest(val songIds: List<String>)

/** Kết quả đối chiếu: bài cần xóa khỏi máy và metadata mới của bài còn lại. */
data class OfflineSyncDto(
    val availableSongs: List<Song> = emptyList(),
    val removedSongIds: List<String> = emptyList()
)
