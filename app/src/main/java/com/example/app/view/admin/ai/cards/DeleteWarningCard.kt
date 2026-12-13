package com.example.app.view.admin.ai.cards

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.app.model.ai.AdminActionCardDto

@Composable
fun DeleteWarningCard(
    card: AdminActionCardDto,
    isExecuting: Boolean,
    onConfirm: (String) -> Unit,
    onCancel: (String) -> Unit
) {
    val status = card.status ?: "PENDING"
    val isPending = status == "PENDING" || status == "FAILED"

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFFFFF3E0) // Warning warm amber container
        ),
        border = BorderStroke(
            1.5.dp,
            if (status == "EXECUTED") Color(0xFF4CAF50)
            else if (status == "CANCELLED") Color(0xFF9E9E9E)
            else Color(0xFFE65100)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Header with Warning Icon
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Warning,
                        contentDescription = null,
                        tint = Color(0xFFE65100),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = card.title ?: "Cảnh Báo Xóa Mềm Bài Hát",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = Color(0xFFBF360C)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = when (status) {
                        "EXECUTED" -> Color(0xFFE8F5E9)
                        "CANCELLED" -> Color(0xFFECEFF1)
                        else -> Color(0xFFFFE0B2)
                    }
                ) {
                    Text(
                        text = when (status) {
                            "EXECUTED" -> "ĐÃ XÓA MỀM"
                            "CANCELLED" -> "ĐÃ HỦY"
                            else -> "YÊU CẦU DUYỆT"
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = when (status) {
                            "EXECUTED" -> Color(0xFF2E7D32)
                            "CANCELLED" -> Color(0xFF546E7A)
                            else -> Color(0xFFE65100)
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Bài hát: ${card.songName ?: "Chưa rõ"}",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = Color(0xFF212121)
            )

            // Impact Analysis (Lượt nghe, Yêu thích)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Lượt nghe: ${card.playCount ?: 0}",
                    fontSize = 12.sp,
                    color = Color(0xFF424242)
                )
                Text(
                    text = "Lượt yêu thích: ${card.favoriteCount ?: 0}",
                    fontSize = 12.sp,
                    color = Color(0xFF424242)
                )
            }

            Text(
                text = "Lưu ý: Bài hát sẽ bị ẩn khỏi toàn bộ người dùng và chuyển vào Thùng rác. Bạn có thể khôi phục lại bất kỳ lúc nào từ màn hình Thùng rác.",
                fontSize = 12.sp,
                color = Color(0xFF5D4037)
            )

            if (isPending) {
                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { card.proposalId?.let { onCancel(it) } },
                        enabled = !isExecuting,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Hủy", fontSize = 13.sp)
                    }

                    Button(
                        onClick = { card.proposalId?.let { onConfirm(it) } },
                        enabled = !isExecuting,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F)),
                        modifier = Modifier.weight(1.5f)
                    ) {
                        if (isExecuting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                        } else {
                            Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Xác nhận Xóa", fontSize = 13.sp, color = Color.White)
                        }
                    }
                }
            }
        }
    }
}
