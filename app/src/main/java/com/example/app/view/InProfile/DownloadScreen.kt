package com.example.app.view.InProfile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.app.model.response.Song
import com.example.app.viewmodel.DownloadViewModel
import com.example.app.viewmodel.PlayerViewModel

import androidx.compose.material.icons.filled.Delete
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage

import com.example.app.viewmodel.EditProfileViewModel
import com.example.app.model.room.DownloadState
import com.example.app.model.room.DownloadedSongEntity
import androidx.compose.material.icons.filled.Refresh

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadScreen(
    downloadViewModel: DownloadViewModel,
    playerViewModel: PlayerViewModel,
    editProfileViewModel: EditProfileViewModel,
    onBack: () -> Unit,
    onSongClick: (Song) -> Unit
) {
    val userState by editProfileViewModel.editUiState.collectAsState()
    val userId = userState.userResponse?.result?.id ?: ""
    val downloadedSongs by downloadViewModel.downloadedSongs.collectAsState()
    val progress by downloadViewModel.progress.collectAsState()
    val totalBytes by downloadViewModel.totalBytes.collectAsState()
    val wifiOnly by downloadViewModel.wifiOnly
    val context = androidx.compose.ui.platform.LocalContext.current

    // Load bài hát đã tải ngay khi màn hình mở (offline-first)
    androidx.compose.runtime.LaunchedEffect(Unit) {
        // Thử load offline ngay lập tức (dùng userId đã lưu trong DataStore)
        downloadViewModel.loadDownloadedSongsOffline()
    }
    // Khi có userId từ network (online), load lại để đảm bảo chính xác
    androidx.compose.runtime.LaunchedEffect(userId) {
        if (userId.isNotEmpty()) {
            downloadViewModel.loadDownloadedSongs(userId)
            // Có mạng: dọn các bài đã bị gỡ trên server, cập nhật tên mới
            downloadViewModel.syncWithServer(userId) { removed ->
                android.widget.Toast.makeText(
                    context, "Đã xóa $removed bài không còn trên hệ thống", android.widget.Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    // Telemetry: offline_mode_enter
    androidx.compose.runtime.LaunchedEffect(downloadedSongs) {
        if (downloadedSongs.isNotEmpty()) {
            com.example.app.analytics.AnalyticsHelper.logOfflineModeEnter(downloadedSongs.size.toLong())
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Bài hát đã tải") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            DownloadSummaryHeader(
                songCount = downloadedSongs.count { it.state == DownloadState.COMPLETED },
                totalBytes = totalBytes,
                wifiOnly = wifiOnly,
                onWifiOnlyChange = downloadViewModel::setWifiOnly
            )
        if (downloadedSongs.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Chưa có bài hát nào được tải.")
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(downloadedSongs, key = { it.id }) { entity ->
                    val isReady = entity.state == DownloadState.COMPLETED
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = isReady || entity.remoteUrl.isNotBlank()) {
                                // Convert DownloadedSongEntity to Song so we can play it
                                val song = Song(
                                    id = entity.id,
                                    name = entity.name,
                                    description = "",
                                    status = "active",
                                    duration = entity.duration,
                                    releasedDate = "",
                                    type = "downloaded",
                                    artistName = entity.artistName,
                                    imageUrl = entity.localImagePath,
                                    // Bản tải cũ: file .mp3; bản tải Media3: link CDN, player đọc từ cache
                                    audioUrl = entity.localAudioPath.ifBlank { entity.remoteUrl },
                                    favorite = false
                                )
                                onSongClick(song)
                            }
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .border(
                                    width = 2.dp,
                                    brush = Brush.linearGradient(
                                        listOf(Color(0xFF6C63FF), Color(0xFF3EC6E0))
                                    ),
                                    shape = CircleShape
                                )
                                .padding(3.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            AsyncImage(
                                model = entity.localImagePath,
                                contentDescription = entity.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = entity.name, fontSize = 18.sp, fontWeight = FontWeight.Bold,maxLines = 1)
                            Text(text = entity.artistName, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            DownloadStatusLine(entity = entity, percent = progress[entity.id])
                        }
                        if (entity.state == DownloadState.FAILED) {
                            IconButton(onClick = { downloadViewModel.retryDownload(entity) }) {
                                Icon(Icons.Default.Refresh, contentDescription = "Tải lại")
                            }
                        }
                        IconButton(onClick = {
                            if (userId.isNotEmpty()) {
                                downloadViewModel.deleteDownload(entity.id, userId) {}
                            }
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = if (isReady) "Xóa" else "Hủy tải")
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun DownloadSummaryHeader(
    songCount: Int,
    totalBytes: Long,
    wifiOnly: Boolean,
    onWifiOnlyChange: (Boolean) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(
            text = "$songCount bài · ${formatBytes(totalBytes)}",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("Chỉ tải qua Wi-Fi", modifier = Modifier.weight(1f), fontSize = 15.sp)
            Switch(checked = wifiOnly, onCheckedChange = onWifiOnlyChange)
        }
        HorizontalDivider()
    }
}

@Composable
private fun DownloadStatusLine(entity: DownloadedSongEntity, percent: Float?) {
    when (entity.state) {
        DownloadState.DOWNLOADING, DownloadState.QUEUED -> {
            if (percent != null && percent > 0f) {
                LinearProgressIndicator(
                    progress = { percent / 100f },
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                )
            } else {
                Text("Đang chờ tải…", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
            }
        }
        DownloadState.FAILED -> Text("Tải thất bại", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
        else -> if (entity.bytes > 0) {
            Text(formatBytes(entity.bytes), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024 * 1024 -> String.format(java.util.Locale.US, "%.1f GB", bytes / (1024.0 * 1024 * 1024))
    bytes >= 1024L * 1024 -> String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024))
    else -> "${bytes / 1024} KB"
}
