package com.example.app.view.Player

import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Close
import com.example.app.viewmodel.PlayerViewModel
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOn
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.VolumeDown
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import com.example.app.view.general.SelectReportBottomSheet
import com.example.app.viewmodel.CommentViewModel
import com.example.app.viewmodel.FavoriteViewModel
import com.example.app.viewmodel.ReportViewModel
import com.example.app.viewmodel.SongViewModel
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    playerViewModel: PlayerViewModel,
    songViewModel: SongViewModel,
    favoriteViewModel: FavoriteViewModel,
    reportViewModel: ReportViewModel,
    commentViewModel: CommentViewModel,
    downloadViewModel: com.example.app.viewmodel.DownloadViewModel,
    editProfileViewModel: com.example.app.viewmodel.EditProfileViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val song = playerViewModel.currentSong.value  // mutableStateOf → Compose recomposes khi thay đổi

    val userState by editProfileViewModel.editUiState.collectAsState()
    val userId = userState.userResponse?.result?.id ?: ""

    // Kiểm tra trạng thái favorite từ FavoriteViewModel (source of truth)
    val favoriteSongs by favoriteViewModel.favoriteSongs.collectAsState()
    val isCurrentSongFavorite = song?.let { s -> favoriteSongs.any { it.id == s.id } } ?: false

    val isPlaying = playerViewModel.isPlaying.value
    val repeatMode = playerViewModel.repeatMode.value
    val isShuffleMode = playerViewModel.isShuffleMode.value
    val duration = playerViewModel.duration.value
    var currentPosition by remember { mutableStateOf(playerViewModel.currentPosition.value) }
    var isSeeking by remember { mutableStateOf(false) }
    val maxVolume = playerViewModel.maxVolume.value
    var currentVolume by remember { mutableStateOf(playerViewModel.currentVolume.value) }
    var expanded by remember { mutableStateOf(false) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val scope = rememberCoroutineScope()
    var showBottomSheet by remember { mutableStateOf(false) }

    var showPlaylistSheet by remember { mutableStateOf(false) }
    val sheetStatePlaylist = rememberModalBottomSheetState()

    // Logic cập nhật position và volume giữ nguyên...
    LaunchedEffect(isPlaying) {
        while (isPlaying && !isSeeking) {
            playerViewModel.updatePosition()
            currentPosition = playerViewModel.currentPosition.value
            if (playerViewModel.duration.value <= 0L) {
                playerViewModel.updateDuration()
            }
            delay(100)
        }
    }
    LaunchedEffect(song?.id) {
        if (song != null) {
            playerViewModel.updateDuration()
            var count = 0
            while (playerViewModel.duration.value <= 0L && count < 10) {
                delay(500)
                playerViewModel.updateDuration()
                count++
            }
        }
    }
    LaunchedEffect(showBottomSheet) {
        if (showBottomSheet && song != null) {
            // Lấy ID trực tiếp từ bài hát đang phát
            commentViewModel.getComment(song.id)
        }
    }
    LaunchedEffect(song?.id, userId) {
        if (song != null && userId.isNotEmpty()) {
            downloadViewModel.checkDownloaded(song.id, userId)
        }
    }

    if (song == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Không có bài hát nào đang phát", color = Color.White)
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. Header Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding(),
            horizontalArrangement = Arrangement.Start
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.Default.ArrowBack,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            Box {
                IconButton(
                    onClick = {expanded = true}
                ) {
                    Icon(
                        Icons.Default.MoreVert,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }
                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = {expanded = false}
                ) {
                    DropdownMenuItem(
                        text = {
                            Text("Báo lỗi")
                        },
                        onClick = {
                            expanded = false
                            showPlaylistSheet = true
                        }
                    )
                }
            }
        }

        // 2. Không gian đệm phía trên ảnh
        Spacer(modifier = Modifier.weight(0.2f))

        // 3. Album Art: Sử dụng tỉ lệ màn hình để tự co giãn
        Image(
            painter = rememberAsyncImagePainter(song.imageUrl),
            contentDescription = null,
            modifier = Modifier
                .fillMaxWidth(0.8f) // Chiếm 80% chiều ngang
                .aspectRatio(1f)     // Luôn là hình vuông
                .clip(RoundedCornerShape(16.dp)),
            contentScale = ContentScale.Crop
        )

        // 4. Thông tin bài hát
        Spacer(modifier = Modifier.weight(0.3f))
        Text(
            text = song.name,
            color = MaterialTheme.colorScheme.onPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )

        // 5. Không gian đệm giữa text và slider
        Spacer(modifier = Modifier.weight(0.4f))

        // 6. Seek Bar (Slider thời gian)
        Column(modifier = Modifier.fillMaxWidth()) {
            Slider(
                value = if (duration > 0) currentPosition.toFloat() else 0f,
                onValueChange = { newValue ->
                    isSeeking = true
                    currentPosition = newValue.toLong()
                },
                onValueChangeFinished = {
                    playerViewModel.seekTo(currentPosition)
                    isSeeking = false
                },
                valueRange = 0f..duration.toFloat().coerceAtLeast(1f),
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    activeTrackColor = Color(0xFF1DB954),
                    inactiveTrackColor = Color(0xFF535353)
                )
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(formatTime(currentPosition), color = Color.Gray, fontSize = 12.sp)
                Text(formatTime(duration), color = Color.Gray, fontSize = 12.sp)
            }
        }

        // 7. Playback Controls
        Spacer(modifier = Modifier.height(16.dp)) // Khoảng cách nhỏ cố định
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { playerViewModel.toggleShuffle() }) {
                Icon(
                    Icons.Default.Shuffle, null,
                    tint = if(isShuffleMode) Color.White else MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(28.dp)
                )
            }
            IconButton(onClick = { playerViewModel.previous() }) {
                Icon(Icons.Default.SkipPrevious, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(32.dp))
            }
            IconButton(
                onClick = { playerViewModel.togglePlayPause() },
                modifier = Modifier.size(72.dp).background(MaterialTheme.colorScheme.onPrimaryContainer, CircleShape)
            ) {
                Icon(
                    if(isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    null, tint = Color.White, modifier = Modifier.size(40.dp)
                )
            }
            IconButton(onClick = { playerViewModel.next() }) {
                Icon(Icons.Default.SkipNext, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(32.dp))
            }
            IconButton(onClick = { playerViewModel.toggleRepeat() }) {
                Icon(
                    if (repeatMode == 2) Icons.Default.RepeatOn else Icons.Default.Repeat, "Repeat",
                    tint = if (repeatMode > 0) Color.White else MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        // 8. Volume Control - Đặt vào weight cuối cùng để tự động đẩy xuống dưới cùng
        Spacer(modifier = Modifier.weight(0.6f))
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 120.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.VolumeDown, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
            Slider(
                value = currentVolume.toFloat(),
                onValueChange = { currentVolume = it.toInt(); playerViewModel.setVolume(it.toInt()) },
                valueRange = 0f..maxVolume.toFloat().coerceAtLeast(1f),
                modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color(0xFF1DB954)
                )
            )
            Icon(Icons.Default.VolumeUp, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
        }
        Spacer(modifier = Modifier.height(8.dp))
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                .background(
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                .padding(vertical = 8.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(40.dp)
                    .height(4.dp)
                    .background(
                        MaterialTheme.colorScheme.onPrimaryContainer, CircleShape
                    )
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                IconButton(
                    onClick = {
                        favoriteViewModel.toggleFavorite(song.copy(favorite = isCurrentSongFavorite), playerViewModel)
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.Favorite,
                        contentDescription = null,
                        tint = if (isCurrentSongFavorite) Color.Red else Color.Gray,
                        modifier = Modifier.size(32.dp)
                    )
                }
                IconButton(onClick = { showBottomSheet = true }) {
                    Icon(Icons.Default.ChatBubble, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(32.dp))
                }

                val isDownloaded = downloadViewModel.isDownloaded.value
                val isDownloading = downloadViewModel.isDownloading.value
                val downloadFailed = downloadViewModel.downloadError.value != null
                val downloadProgress by downloadViewModel.progress.collectAsState()
                val percent = downloadProgress[song.id]
                IconButton(onClick = {
                    if (userId.isEmpty()) {
                        android.widget.Toast.makeText(context, "Vui lòng đăng nhập để tải bài hát", android.widget.Toast.LENGTH_SHORT).show()
                    } else if (isDownloading) {
                        // Bấm khi đang tải = hủy
                        downloadViewModel.deleteDownload(song.id, userId) { success ->
                            if (success) android.widget.Toast.makeText(context, "Đã hủy tải ${song.name}", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    } else if (isDownloaded) {
                        downloadViewModel.deleteDownload(song.id, userId) { success ->
                            if (success) android.widget.Toast.makeText(context, "Đã xóa bài hát ${song.name}", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        downloadViewModel.downloadSong(song, userId) { queued ->
                            val msg = if (queued) "Đang tải ${song.name}… (vẫn tiếp tục khi bạn rời màn hình)"
                                      else "Không thể tải ${song.name}"
                            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                }) {
                    if (isDownloading) {
                        Box(contentAlignment = Alignment.Center) {
                            if (percent != null && percent > 0f) {
                                androidx.compose.material3.CircularProgressIndicator(
                                    progress = { percent / 100f },
                                    modifier = Modifier.size(28.dp),
                                    color = Color(0xFF1DB954),
                                    strokeWidth = 2.5.dp
                                )
                            } else {
                                androidx.compose.material3.CircularProgressIndicator(
                                    modifier = Modifier.size(28.dp),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    strokeWidth = 2.dp
                                )
                            }
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Hủy tải",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    } else {
                        Icon(
                            imageVector = when {
                                isDownloaded -> Icons.Default.DownloadDone
                                downloadFailed -> Icons.Default.ErrorOutline
                                else -> Icons.Default.Download
                            },
                            contentDescription = if (downloadFailed) "Tải lại" else "Download",
                            tint = when {
                                isDownloaded -> Color(0xFF1DB954)
                                downloadFailed -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }

                IconButton(onClick = { }) {
                    Icon(Icons.Default.Share, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(32.dp))
                }
            }
        }

    }
    if(showPlaylistSheet) {
        ModalBottomSheet(
            onDismissRequest = { showPlaylistSheet = false },
            sheetState = sheetStatePlaylist
        ) {
            SelectReportBottomSheet(
                reportViewModel = reportViewModel,
                albumId = song.id,
                title = "Test",
                check = false
            )
        }
    }
    if (showBottomSheet) {
        ModalBottomSheet(
            onDismissRequest = { showBottomSheet = false },
            sheetState = sheetState,
            containerColor =  MaterialTheme.colorScheme.primaryContainer, // Màu nền tối cho phần bình luận
            contentColor = Color.White,
            tonalElevation = 8.dp,
            dragHandle = {
                Box(
                    modifier = Modifier
                        .padding(vertical = 12.dp)
                        .width(40.dp)
                        .height(4.dp)
                        .background(Color.Gray, CircleShape)
                )
            }
        ) {
            CommentScreen(song.id,commentViewModel)
        }
    }
}
fun formatTime(millis: Long): String {
    val totalSeconds = millis / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format("%02d:%02d", minutes, seconds)
}