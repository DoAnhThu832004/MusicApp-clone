package com.example.app.view.admin.ai.cards

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.app.model.ai.AdminActionCardDto
import com.example.app.model.ai.PatchProposalRequest

@Composable
fun CreateSongActionCard(
    card: AdminActionCardDto,
    isExecuting: Boolean,
    stagedAudioName: String?,
    stagedImageName: String?,
    onPickAudio: (Uri) -> Unit,
    onPickImage: (Uri) -> Unit,
    onConfirm: (String) -> Unit,
    onCancel: (String) -> Unit,
    onPatch: (String, PatchProposalRequest) -> Unit
) {
    val context = LocalContext.current
    var showEditDialog by remember { mutableStateOf(false) }
    var editedName by remember(card.songName) { mutableStateOf(card.songName ?: "") }

    val audioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { onPickAudio(it) }
    }

    val imageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { onPickImage(it) }
    }

    val status = card.status ?: "PENDING"
    val isPending = status == "PENDING" || status == "FAILED"
    val hasAudio = !stagedAudioName.isNullOrBlank()
    val hasImage = !stagedImageName.isNullOrBlank()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        border = BorderStroke(
            1.dp,
            if (status == "EXECUTED") Color(0xFF4CAF50)
            else if (status == "FAILED") Color(0xFFE53935)
            else MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Header: Title & Status Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = card.title ?: "Đề xuất thêm bài hát mới",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = when (status) {
                        "EXECUTED" -> Color(0xFFE8F5E9)
                        "FAILED" -> Color(0xFFFFEBEE)
                        "CANCELLED" -> Color(0xFFECEFF1)
                        else -> MaterialTheme.colorScheme.primaryContainer
                    }
                ) {
                    Text(
                        text = when (status) {
                            "EXECUTED" -> "ĐÃ LƯU"
                            "FAILED" -> "THẤT BẠI"
                            "CANCELLED" -> "ĐÃ HỦY"
                            else -> "CHỜ XÁC NHẬN"
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = when (status) {
                            "EXECUTED" -> Color(0xFF2E7D32)
                            "FAILED" -> Color(0xFFC62828)
                            "CANCELLED" -> Color(0xFF546E7A)
                            else -> MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Metadata: Name, Artists, Genre
            Text(
                text = "Tên bài hát: ${card.songName ?: "Chưa rõ"}",
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp
            )
            if (!card.artistNames.isNullOrEmpty()) {
                Text(
                    text = "Nghệ sĩ: ${card.artistNames.joinToString(", ")}",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                )
            }
            if (!card.genreNames.isNullOrEmpty()) {
                Text(
                    text = "Thể loại: ${card.genreNames.joinToString(", ")}",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                )
            }

            if (isPending) {
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Đính kèm tệp đa phương tiện:",
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp
                )

                Spacer(modifier = Modifier.height(8.dp))

                // File Audio Picker
                OutlinedButton(
                    onClick = { audioLauncher.launch("audio/*") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Audiotrack, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (hasAudio) "Audio: $stagedAudioName" else "Chọn file nhạc (MP3, M4A, WAV)",
                        fontSize = 13.sp,
                        maxLines = 1
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                // File Image Picker
                OutlinedButton(
                    onClick = { imageLauncher.launch("image/*") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (hasImage) "Ảnh bìa: $stagedImageName" else "Chọn ảnh bìa (JPEG, PNG, WEBP)",
                        fontSize = 13.sp,
                        maxLines = 1
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Action Buttons: Edit, Cancel, Confirm
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { showEditDialog = true },
                        enabled = !isExecuting
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = "Sửa thông tin")
                    }

                    OutlinedButton(
                        onClick = { card.proposalId?.let { onCancel(it) } },
                        enabled = !isExecuting,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Hủy", fontSize = 13.sp)
                    }

                    Button(
                        onClick = { card.proposalId?.let { onConfirm(it) } },
                        enabled = !isExecuting && hasAudio && hasImage,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1.5f)
                    ) {
                        if (isExecuting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Xác nhận", fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }

    // Inline Edit Dialog
    if (showEditDialog) {
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Chỉnh sửa thông tin bài hát", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column {
                    OutlinedTextField(
                        value = editedName,
                        onValueChange = { editedName = it },
                        label = { Text("Tên bài hát") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        card.proposalId?.let {
                            onPatch(it, PatchProposalRequest(name = editedName))
                        }
                        showEditDialog = false
                    }
                ) {
                    Text("Lưu thay đổi")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text("Đóng")
                }
            }
        )
    }
}
