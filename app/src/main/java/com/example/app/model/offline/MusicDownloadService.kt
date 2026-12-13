package com.example.app.model.offline

import android.app.Notification
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadNotificationHelper
import androidx.media3.exoplayer.offline.DownloadService
import androidx.media3.exoplayer.scheduler.PlatformScheduler
import androidx.media3.exoplayer.scheduler.Scheduler
import com.example.app.R

/**
 * Service foreground của Media3: tải tiếp khi app ở nền, hiện tiến độ trên thanh thông báo,
 * và (qua PlatformScheduler) tự chạy lại khi có mạng / có Wi-Fi.
 */
@OptIn(UnstableApi::class)
class MusicDownloadService : DownloadService(
    FOREGROUND_NOTIFICATION_ID,
    DEFAULT_FOREGROUND_NOTIFICATION_UPDATE_INTERVAL,
    OfflineMedia.NOTIFICATION_CHANNEL_ID,
    R.string.download_channel_name,
    R.string.download_channel_description
) {
    private val notificationHelper by lazy {
        DownloadNotificationHelper(this, OfflineMedia.NOTIFICATION_CHANNEL_ID)
    }

    override fun getDownloadManager(): DownloadManager = OfflineMedia.downloadManager(this)

    override fun getScheduler(): Scheduler = PlatformScheduler(this, JOB_ID)

    override fun getForegroundNotification(downloads: MutableList<Download>, notMetRequirements: Int): Notification =
        notificationHelper.buildProgressNotification(
            this,
            android.R.drawable.stat_sys_download,
            null,
            if (notMetRequirements != 0) getString(R.string.download_waiting_network) else null,
            downloads,
            notMetRequirements
        )

    companion object {
        private const val FOREGROUND_NOTIFICATION_ID = 4201
        private const val JOB_ID = 4202
    }
}
