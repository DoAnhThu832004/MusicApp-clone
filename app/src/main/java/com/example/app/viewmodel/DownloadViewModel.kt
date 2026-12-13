package com.example.app.viewmodel

import android.content.Context
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.app.model.offline.OfflineMedia
import com.example.app.model.repository.DownloadRepository
import com.example.app.model.response.Song
import com.example.app.model.room.DownloadState
import com.example.app.model.room.DownloadedSongEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Trạng thái tải offline cho UI. Việc tải thật chạy trong MusicDownloadService (Media3),
 * nên rời màn hình hay tắt app cũng không mất lượt tải; ViewModel chỉ quan sát Room và tiến độ.
 */
class DownloadViewModel(
    private val downloadRepository: DownloadRepository,
    private val sessionManager: SessionManager? = null
) : ViewModel() {

    private val appContext: Context? = downloadRepository.appContext

    private val _isDownloaded = mutableStateOf(false)
    val isDownloaded: State<Boolean> = _isDownloaded

    /** Đang chờ hoặc đang tải (bài đang phát). */
    private val _isDownloading = mutableStateOf(false)
    val isDownloading: State<Boolean> = _isDownloading

    private val _downloadError = mutableStateOf<String?>(null)
    val downloadError: State<String?> = _downloadError

    private val _downloadedSongs = MutableStateFlow<List<DownloadedSongEntity>>(emptyList())
    val downloadedSongs: StateFlow<List<DownloadedSongEntity>> = _downloadedSongs.asStateFlow()

    /** Tiến độ 0..100 theo songId, chỉ có cho bài đang tải. */
    private val _progress = MutableStateFlow<Map<String, Float>>(emptyMap())
    val progress: StateFlow<Map<String, Float>> = _progress.asStateFlow()

    private val _totalBytes = MutableStateFlow(0L)
    val totalBytes: StateFlow<Long> = _totalBytes.asStateFlow()

    private val _wifiOnly = mutableStateOf(appContext?.let { OfflineMedia.isWifiOnly(it) } ?: false)
    val wifiOnly: State<Boolean> = _wifiOnly

    private var currentSongsJob: Job? = null
    private var totalBytesJob: Job? = null
    private var currentSongJob: Job? = null
    private var progressJob: Job? = null

    /**
     * Tải danh sách bài hát của người dùng cụ thể.
     * Nên gọi hàm này mỗi khi vào màn hình Download hoặc khi userId thay đổi.
     */
    fun loadDownloadedSongs(userId: String) {
        currentSongsJob?.cancel()
        currentSongsJob = viewModelScope.launch {
            downloadRepository.getUserDownloadedSongs(userId).collect { songs ->
                _downloadedSongs.value = songs
                if (songs.any { it.state == DownloadState.QUEUED || it.state == DownloadState.DOWNLOADING }) {
                    startProgressPolling()
                }
            }
        }
        totalBytesJob?.cancel()
        totalBytesJob = viewModelScope.launch {
            downloadRepository.observeTotalBytes(userId).collect { _totalBytes.value = it }
        }
    }

    /**
     * Tự động load bài hát đã tải bằng cách lấy userId từ SessionManager.
     * Dùng khi không có mạng (offline mode).
     */
    fun loadDownloadedSongsOffline() {
        viewModelScope.launch {
            val savedUserId = sessionManager?.getSavedUserId()
            if (!savedUserId.isNullOrEmpty()) {
                loadDownloadedSongs(savedUserId)
            }
        }
    }

    /** Theo dõi trạng thái tải của bài đang hiển thị (nút tải ở màn hình Player). */
    fun checkDownloaded(songId: String, userId: String) {
        currentSongJob?.cancel()
        currentSongJob = viewModelScope.launch {
            downloadRepository.observeDownloadedSong(songId, userId).collect { entity ->
                val inProgress = entity != null &&
                    (entity.state == DownloadState.QUEUED || entity.state == DownloadState.DOWNLOADING)
                _isDownloading.value = inProgress
                _isDownloaded.value = entity != null && entity.state == DownloadState.COMPLETED &&
                    withContext(Dispatchers.IO) { downloadRepository.isPlayableOffline(entity) }
                _downloadError.value = if (entity?.state == DownloadState.FAILED) "Tải thất bại. Bấm để thử lại." else null
                if (inProgress) startProgressPolling()
            }
        }
    }

    /** Xếp bài vào hàng đợi tải. onComplete(true) nghĩa là đã xếp hàng, không phải đã tải xong. */
    fun downloadSong(song: Song, userId: String, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            com.example.app.analytics.AnalyticsHelper.logDownloadSongStart(song.id, appContext)
            _downloadError.value = null
            val queued = downloadRepository.downloadSong(song, userId)
            if (queued) {
                startProgressPolling()
            } else {
                com.example.app.analytics.AnalyticsHelper.logDownloadSongFailed(song.id, "ENQUEUE_FAILED")
                _downloadError.value = "Không thể tải bài này. Vui lòng thử lại."
            }
            onComplete(queued)
        }
    }

    fun retryDownload(entity: DownloadedSongEntity) {
        viewModelScope.launch {
            if (downloadRepository.retryDownload(entity)) startProgressPolling()
        }
    }

    /** Xóa bản tải, hoặc hủy nếu bài đang tải. */
    fun deleteDownload(songId: String, userId: String, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            val success = downloadRepository.deleteDownload(songId, userId)
            if (success) {
                _isDownloaded.value = false
                _isDownloading.value = false
            }
            onComplete(success)
        }
    }

    /** Đối chiếu với server khi có mạng: xóa bài đã bị gỡ, cập nhật tên. */
    fun syncWithServer(userId: String, onRemoved: (Int) -> Unit = {}) {
        viewModelScope.launch {
            val removed = downloadRepository.syncWithServer(userId)
            if (removed > 0) onRemoved(removed)
        }
    }

    fun setWifiOnly(enabled: Boolean) {
        val ctx = appContext ?: return
        OfflineMedia.setWifiOnly(ctx, enabled)
        _wifiOnly.value = enabled
    }

    /** DownloadManager không phát sự kiện theo từng byte, nên đọc tiến độ định kỳ khi còn bài đang tải. */
    private fun startProgressPolling() {
        val ctx = appContext ?: return
        if (progressJob?.isActive == true) return
        progressJob = viewModelScope.launch {
            while (isActive) {
                val current = withContext(Dispatchers.Main) { OfflineMedia.currentProgress(ctx) }
                _progress.value = current
                if (current.isEmpty()) break
                delay(PROGRESS_POLL_MS)
            }
        }
    }

    companion object {
        private const val PROGRESS_POLL_MS = 500L
    }
}
