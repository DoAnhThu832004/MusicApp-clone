package com.example.app.view.admin.ai.cards

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.app.model.ai.AdminActionCardDto
import com.example.app.model.ai.PatchProposalRequest

@Composable
fun UpdateSongActionCard(
    card: AdminActionCardDto,
    isExecuting: Boolean,
    onConfirm: (String) -> Unit,
    onCancel: (String) -> Unit,
    onPatch: (String, PatchProposalRequest) -> Unit
) {
    var showEditDialog by remember { mutableStateOf(false) }
    var editedName by remember(card.songName) { mutableStateOf(card.songName ?: "") }

    val status = card.status ?: "PENDING"
    val isPending = status == "PENDING" || status == "FAILED"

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
            else Color(0xFF2196F3).copy(alpha = 0.5f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = card.title ?: "Đề xuất cập nhật bài hát",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = when (status) {
                        "EXECUTED" -> Color(0xFFE8F5E9)
                        "FAILED" -> Color(0xFFFFEBEE)
                        "CANCELLED" -> Color(0xFFECEFF1)
                        else -> Color(0xFFE3F2FD)
                    }
                ) {
                    Text(
                        text = when (status) {
                            "EXECUTED" -> "ĐÃ CẬP NHẬT"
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
                            else -> Color(0xFF1565C0)
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Bài hát: ${card.songName ?: "Chưa rõ"}",
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp
            )
            card.summary?.let {
                Text(
                    text = it,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                )
            }

            if (isPending) {
                Spacer(modifier = Modifier.height(14.dp))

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
                        enabled = !isExecuting,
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
                            Text("Cập nhật", fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Chỉnh sửa tên bài hát", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                OutlinedTextField(
                    value = editedName,
                    onValueChange = { editedName = it },
                    label = { Text("Tên bài hát mới") },
                    modifier = Modifier.fillMaxWidth()
                )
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
