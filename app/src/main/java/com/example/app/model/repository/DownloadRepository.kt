package com.example.app.model.repository

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import com.example.app.model.ApiService
import com.example.app.model.offline.MusicDownloadService
import com.example.app.model.offline.OfflineMedia
import com.example.app.model.offline.OfflineSyncRequest
import com.example.app.model.response.Song
import com.example.app.model.room.DownloadState
import com.example.app.model.room.DownloadedSongEntity
import com.example.app.model.room.SongDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URL

/**
 * Tải nhạc offline theo chuẩn Media3:
 * - Server chỉ cấp link CDN ([ApiService.issueDownloadTicket]), file tải thẳng từ CDN.
 * - [MusicDownloadService] tải ở nền, có thông báo, tải tiếp khi rớt mạng; file nằm trong cache riêng của app.
 * - Room giữ metadata và trạng thái để màn hình Download hoạt động cả khi không có mạng.
 *
 * Bản tải cũ (file .mp3 trong filesDir/downloads) vẫn được giữ và phát bình thường.
 */
@OptIn(UnstableApi::class)
class DownloadRepository(
    private val apiService: ApiService,
    private val songDao: SongDao,
    context: Context
) {
    /** Luôn dùng applicationContext: repository sống lâu hơn Activity. */
    val appContext: Context = context.applicationContext
    private val context: Context get() = appContext

    fun getAllDownloadedSongs(userId: String): Flow<List<DownloadedSongEntity>> = songDao.getAllDownloadedSongs(userId)

    /** Chỉ trả về bài hát người dùng chủ động tải (downloadedByUser = true), mới nhất trước. */
    fun getUserDownloadedSongs(userId: String): Flow<List<DownloadedSongEntity>> = songDao.getUserDownloadedSongs(userId)

    fun observeDownloadedSong(songId: String, userId: String): Flow<DownloadedSongEntity?> =
        songDao.observeDownloadedSong(songId, userId)

    fun observeTotalBytes(userId: String): Flow<Long> = songDao.observeTotalBytes(userId)

    suspend fun getDownloadedSongById(songId: String, userId: String): DownloadedSongEntity? =
        songDao.getDownloadedSongById(songId, userId)

    /**
     * Bài có phát được khi không có mạng không. Chỉ tin dữ liệu trên máy:
     * hỏi server "đã tải chưa" là sai, vì server ghi nhận lượt tải nhưng file trên máy có thể đã mất.
     */
    suspend fun checkDownloaded(songId: String, userId: String): Boolean = withContext(Dispatchers.IO) {
        val entity = songDao.getDownloadedSongById(songId, userId) ?: return@withContext false
        isPlayableOffline(entity)
    }

    fun isPlayableOffline(entity: DownloadedSongEntity): Boolean =
        hasLegacyFile(entity) || OfflineMedia.isFullyDownloaded(context, entity.id)

    /**
     * Đưa bài vào hàng đợi tải. Trả về true khi đã xếp hàng thành công;
     * việc tải thật diễn ra trong [MusicDownloadService] (vẫn chạy khi người dùng rời màn hình).
     */
    suspend fun downloadSong(song: Song, userId: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val url = resolveDownloadUrl(song) ?: return@withContext false
            val imagePath = saveThumbnail(song, userId)

            songDao.insertSong(
                DownloadedSongEntity(
                    id = song.id,
                    userId = userId,
                    name = song.name,
                    artistName = song.artistName ?: "Unknown",
                    duration = song.duration,
                    localAudioPath = "",
                    localImagePath = imagePath,
                    state = DownloadState.QUEUED,
                    remoteUrl = url,
                    downloadedAt = System.currentTimeMillis()
                )
            )
            enqueue(song.id, url)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Không xếp được bài ${song.id} vào hàng đợi tải", e)
            false
        }
    }

    /** Thử tải lại bài bị lỗi (dùng link đã lưu, không cần mạng tới server API). */
    suspend fun retryDownload(entity: DownloadedSongEntity): Boolean = withContext(Dispatchers.IO) {
        if (entity.remoteUrl.isBlank()) return@withContext false
        songDao.updateState(entity.id, DownloadState.QUEUED, 0L)
        enqueue(entity.id, entity.remoteUrl)
        true
    }

    /** Xóa bản tải (hoặc hủy nếu đang tải). File trong cache chỉ bị xóa khi không còn tài khoản nào trên máy giữ bài. */
    suspend fun deleteDownload(songId: String, userId: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val localSong = songDao.getDownloadedSongById(songId, userId)
            songDao.deleteSong(songId, userId)
            if (songDao.countOwners(songId) == 0) {
                DownloadService.sendRemoveDownload(context, MusicDownloadService::class.java, songId, false)
            }
            localSong?.let { deleteLocalFiles(it) }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Lỗi khi xóa bản tải $songId", e)
            false
        }
    }

    /**
     * Đối chiếu với server: xóa các bài đã bị xóa / chặn, cập nhật tên và nghệ sĩ mới.
     * Gọi khi có mạng; lỗi mạng thì bỏ qua (không bao giờ xóa bản tải chỉ vì mất mạng).
     * Trả về số bài đã bị xóa.
     */
    suspend fun syncWithServer(userId: String): Int = withContext(Dispatchers.IO) {
        try {
            val local = songDao.getDownloadedSongsOnce(userId)
            if (local.isEmpty()) return@withContext 0
            val response = apiService.syncOfflineSongs(OfflineSyncRequest(local.map { it.id }))
            val result = response.body()?.result
            if (!response.isSuccessful || result == null) return@withContext 0

            result.removedSongIds.forEach { deleteDownload(it, userId) }
            val byId = local.associateBy { it.id }
            result.availableSongs.forEach { fresh ->
                val old = byId[fresh.id] ?: return@forEach
                val artist = fresh.artistName ?: old.artistName
                if (old.name != fresh.name || old.artistName != artist) {
                    songDao.insertSong(old.copy(name = fresh.name, artistName = artist))
                }
            }
            result.removedSongIds.size
        } catch (e: Exception) {
            Log.w(TAG, "Bỏ qua đồng bộ offline (không có mạng hoặc server cũ)", e)
            0
        }
    }

    private fun enqueue(songId: String, url: String) {
        val request = DownloadRequest.Builder(songId, Uri.parse(url))
            .setCustomCacheKey(songId) // Khóa theo songId: link CDN có đổi vẫn trúng cache khi phát
            .setMimeType("audio/mpeg")
            .build()
        DownloadService.sendAddDownload(context, MusicDownloadService::class.java, request, false)
    }

    /** Ưu tiên link CDN do server cấp; server cũ chưa có endpoint thì dùng audioUrl của bài. */
    private suspend fun resolveDownloadUrl(song: Song): String? {
        val ticketUrl = try {
            val response = apiService.issueDownloadTicket(song.id)
            if (response.isSuccessful) response.body()?.result?.url
            else if (response.code() == 404 || response.code() == 405) null
            else return null // Server từ chối (bài bị chặn, chưa đăng nhập...): không tải
        } catch (e: Exception) {
            Log.w(TAG, "Không lấy được vé tải, dùng audioUrl", e)
            null
        }
        return ticketUrl?.takeIf { it.isNotBlank() } ?: song.audioUrl?.takeIf { it.startsWith("http") }
    }

    /** Tải ảnh bìa để màn hình offline không bị vỡ ảnh. Ghi ra file tạm rồi mới đổi tên, lỗi thì giữ URL. */
    private fun saveThumbnail(song: Song, userId: String): String {
        val imageUrl = song.imageUrl
        if (imageUrl.isNullOrBlank() || !imageUrl.startsWith("http")) return imageUrl ?: ""
        val dir = File(context.filesDir, "downloads").apply { mkdirs() }
        val target = File(dir, "${userId}_${song.id}.jpg")
        val tmp = File(dir, "${userId}_${song.id}.jpg.part")
        return try {
            val connection = URL(imageUrl).openConnection().apply {
                connectTimeout = 5000
                readTimeout = 5000
            }
            connection.getInputStream().use { input -> tmp.outputStream().use { output -> input.copyTo(output) } }
            if (tmp.length() > 0 && tmp.renameTo(target)) target.absolutePath else imageUrl
        } catch (e: Exception) {
            Log.w(TAG, "Không tải được ảnh bìa, dùng URL", e)
            imageUrl
        } finally {
            tmp.delete()
        }
    }

    private fun hasLegacyFile(entity: DownloadedSongEntity): Boolean =
        entity.localAudioPath.isNotBlank() && File(entity.localAudioPath).let { it.exists() && it.length() > 0 }

    private fun deleteLocalFiles(entity: DownloadedSongEntity) {
        if (entity.localAudioPath.isNotBlank()) File(entity.localAudioPath).delete()
        if (entity.localImagePath.isNotBlank() && !entity.localImagePath.startsWith("http")) {
            File(entity.localImagePath).delete()
        }
    }

    companion object {
        private const val TAG = "DownloadRepository"
    }
}
