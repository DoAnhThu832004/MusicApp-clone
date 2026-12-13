package com.example.app.model.room

import androidx.room.ColumnInfo
import androidx.room.Entity

/**
 * Bài hát người dùng đã tải để nghe offline.
 *
 * File nhạc của bản tải mới do Media3 DownloadManager giữ trong cache riêng của app (khóa theo songId),
 * nên [localAudioPath] để trống. Bản tải cũ (trước khi chuyển sang Media3) vẫn có đường dẫn file .mp3.
 */
@Entity(tableName = "downloaded_songs", primaryKeys = ["id", "userId"])
data class DownloadedSongEntity(
    val id: String,
    val userId: String, // ID của người dùng đã tải bài hát này
    val name: String,
    val artistName: String,
    val duration: Int,
    val localAudioPath: String,
    val localImagePath: String,
    val downloadedByUser: Boolean = true,
    /** QUEUED | DOWNLOADING | COMPLETED | FAILED (xem [DownloadState]). */
    @ColumnInfo(defaultValue = "COMPLETED") val state: String = DownloadState.QUEUED,
    @ColumnInfo(defaultValue = "0") val bytes: Long = 0L,
    /** Link CDN để player đọc từ cache Media3 (cache khóa theo songId nên link có đổi vẫn trúng cache). */
    @ColumnInfo(defaultValue = "") val remoteUrl: String = "",
    @ColumnInfo(defaultValue = "0") val downloadedAt: Long = 0L
)

object DownloadState {
    const val QUEUED = "QUEUED"
    const val DOWNLOADING = "DOWNLOADING"
    const val COMPLETED = "COMPLETED"
    const val FAILED = "FAILED"
}
