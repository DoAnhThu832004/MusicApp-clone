package com.example.app.model.offline

import android.content.Context
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.scheduler.Requirements
import com.example.app.model.room.AppDatabase
import com.example.app.model.room.DownloadState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.Executors

/**
 * Hạ tầng nghe offline dùng chung cho cả app (chuẩn Media3):
 * - [SimpleCache] trong thư mục riêng của app: file chỉ được coi là xong khi Media3 tải ĐỦ, không còn file dở dang.
 * - [DownloadManager]: hàng đợi, tải tiếp khi rớt mạng (HTTP Range), tự thử lại, điều kiện "chỉ Wi-Fi".
 * - [playbackDataSourceFactory]: player đọc từ cache nếu bài đã tải, không thì phát qua mạng.
 *
 * Bài được khóa theo songId (customCacheKey) nên link CDN có đổi thì vẫn trúng cache.
 */
@OptIn(UnstableApi::class)
object OfflineMedia {

    const val NOTIFICATION_CHANNEL_ID = "song_downloads"
    private const val PREFS = "offline_prefs"
    private const val KEY_WIFI_ONLY = "wifi_only"
    private const val TAG = "OfflineMedia"

    private var databaseProvider: StandaloneDatabaseProvider? = null
    private var cache: SimpleCache? = null
    private var downloadManager: DownloadManager? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Synchronized
    private fun databaseProvider(context: Context): StandaloneDatabaseProvider =
        databaseProvider ?: StandaloneDatabaseProvider(context.applicationContext).also { databaseProvider = it }

    @Synchronized
    fun cache(context: Context): SimpleCache =
        cache ?: SimpleCache(
            File(context.applicationContext.filesDir, "media_downloads"),
            NoOpCacheEvictor(), // Bài người dùng chủ động tải: không tự xóa khi đầy
            databaseProvider(context)
        ).also { cache = it }

    private fun httpDataSourceFactory(): DefaultHttpDataSource.Factory =
        DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(20_000)

    /**
     * Nguồn dữ liệu cho player: đọc cache trước, thiếu thì lấy qua mạng (hoặc file:// cho bản tải cũ).
     * Cache chỉ-đọc khi phát (không ghi): cache này dành riêng cho bài người dùng đã chọn tải.
     */
    fun playbackDataSourceFactory(context: Context): DataSource.Factory =
        CacheDataSource.Factory()
            .setCache(cache(context))
            .setUpstreamDataSourceFactory(DefaultDataSource.Factory(context.applicationContext, httpDataSourceFactory()))
            .setCacheWriteDataSinkFactory(null)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

    @Synchronized
    fun downloadManager(context: Context): DownloadManager {
        downloadManager?.let { return it }
        val appContext = context.applicationContext
        val manager = DownloadManager(
            appContext,
            databaseProvider(appContext),
            cache(appContext),
            httpDataSourceFactory(),
            Executors.newFixedThreadPool(2)
        ).apply {
            maxParallelDownloads = 2
            requirements = requirementsFor(isWifiOnly(appContext))
            addListener(RoomSyncListener(appContext))
        }
        downloadManager = manager
        return manager
    }

    fun isWifiOnly(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_WIFI_ONLY, false)

    fun setWifiOnly(context: Context, wifiOnly: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_WIFI_ONLY, wifiOnly).apply()
        downloadManager(context).requirements = requirementsFor(wifiOnly)
    }

    private fun requirementsFor(wifiOnly: Boolean) =
        Requirements(if (wifiOnly) Requirements.NETWORK_UNMETERED else Requirements.NETWORK)

    /** Bài đã có ĐỦ trong cache Media3 chưa. */
    fun isFullyDownloaded(context: Context, songId: String): Boolean =
        try {
            downloadManager(context).downloadIndex.getDownload(songId)?.state == Download.STATE_COMPLETED
        } catch (e: Exception) {
            false
        }

    /** Tiến độ (0..100) của các bài đang tải; dùng cho vòng tiến độ trên UI. */
    fun currentProgress(context: Context): Map<String, Float> =
        downloadManager(context).currentDownloads
            .filter { it.state == Download.STATE_DOWNLOADING || it.state == Download.STATE_QUEUED }
            .associate { it.request.id to it.percentDownloaded.coerceAtLeast(0f) }

    /** Đồng bộ trạng thái Media3 sang Room để màn hình Download (kể cả khi offline) hiển thị đúng. */
    private class RoomSyncListener(private val context: Context) : DownloadManager.Listener {
        override fun onDownloadChanged(manager: DownloadManager, download: Download, finalException: Exception?) {
            val state = when (download.state) {
                Download.STATE_COMPLETED -> DownloadState.COMPLETED
                Download.STATE_FAILED -> DownloadState.FAILED
                Download.STATE_DOWNLOADING -> DownloadState.DOWNLOADING
                else -> DownloadState.QUEUED // QUEUED / STOPPED (chờ Wi-Fi) / RESTARTING
            }
            if (finalException != null) {
                Log.w(TAG, "Tải bài ${download.request.id} thất bại", finalException)
            }
            when (download.state) {
                Download.STATE_COMPLETED -> com.example.app.analytics.AnalyticsHelper.logDownloadSongSuccess(
                    songId = download.request.id,
                    durationSec = (download.updateTimeMs - download.startTimeMs).coerceAtLeast(0) / 1000,
                    fileSizeKb = download.bytesDownloaded / 1024
                )
                Download.STATE_FAILED -> com.example.app.analytics.AnalyticsHelper.logDownloadSongFailed(
                    songId = download.request.id,
                    errorCode = finalException?.javaClass?.simpleName ?: "DOWNLOAD_FAILED"
                )
            }
            scope.launch {
                AppDatabase.getDatabase(context).songDao()
                    .updateState(download.request.id, state, download.bytesDownloaded)
            }
        }
    }
}
