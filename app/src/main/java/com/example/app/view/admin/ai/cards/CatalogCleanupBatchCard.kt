package com.example.app.view.admin.ai.cards

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.app.model.ai.AdminActionCardDto
import com.example.app.model.ai.CatalogCleanupItemDto

private const val COLLAPSED_ITEM_COUNT = 5

/**
 * Thẻ duyệt hàng loạt của Catalog Steward: liệt kê các đề xuất trong lô,
 * cho phép "Duyệt tất cả", duyệt theo từng loại hoặc hủy cả lô.
 */
@Composable
fun CatalogCleanupBatchCard(
    card: AdminActionCardDto,
    isProcessing: Boolean,
    onExecute: (batchId: String, actionType: String?) -> Unit,
    onCancel: (batchId: String) -> Unit
) {
    val batchId = card.batchId ?: return
    val items = card.batchItems.orEmpty()
    val pending = items.filter { it.status == "PENDING" || it.status == "FAILED" }
    val pendingUpdates = pending.count { it.actionType == "UPDATE_SONG" }
    val pendingDeletes = pending.count { it.actionType == "DELETE_SONG" }
    var expanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(
            1.dp,
            if (pending.isEmpty()) Color(0xFF4CAF50) else MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.AutoFixHigh,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(card.title ?: "Dọn dẹp kho nhạc", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Spacer(Modifier.weight(1f))
                Text(
                    text = if (pending.isEmpty()) "HOÀN TẤT" else "${pending.size} CHỜ DUYỆT",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (pending.isEmpty()) Color(0xFF2E7D32) else MaterialTheme.colorScheme.secondary
                )
            }

            Spacer(Modifier.height(10.dp))
            val visible = if (expanded) items else items.take(COLLAPSED_ITEM_COUNT)
            visible.forEach { item -> BatchItemRow(item) }
            if (items.size > COLLAPSED_ITEM_COUNT) {
                TextButton(onClick = { expanded = !expanded }) {
                    Text(if (expanded) "Thu gọn" else "Xem thêm ${items.size - COLLAPSED_ITEM_COUNT} mục", fontSize = 12.sp)
                }
            }

            card.warnings.orEmpty().forEach { warning ->
                Row(modifier = Modifier.padding(top = 4.dp), verticalAlignment = Alignment.Top) {
                    Icon(
                        Icons.Default.Warning,
                        contentDescription = null,
                        tint = Color(0xFFF9A825),
                        modifier = Modifier.size(14.dp).padding(top = 2.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(warning, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            if (pending.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { onExecute(batchId, null) },
                    enabled = !isProcessing,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isProcessing) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Text("Duyệt tất cả (${pending.size})")
                    }
                }
                // Chỉ hiện nút theo loại khi lô có cả hai loại
                if (pendingUpdates > 0 && pendingDeletes > 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onExecute(batchId, "UPDATE_SONG") },
                            enabled = !isProcessing,
                            modifier = Modifier.weight(1f)
                        ) { Text("Chỉ bổ sung ($pendingUpdates)", fontSize = 12.sp) }
                        OutlinedButton(
                            onClick = { onExecute(batchId, "DELETE_SONG") },
                            enabled = !isProcessing,
                            modifier = Modifier.weight(1f)
                        ) { Text("Chỉ xóa trùng ($pendingDeletes)", fontSize = 12.sp) }
                    }
                }
                TextButton(
                    onClick = { onCancel(batchId) },
                    enabled = !isProcessing,
                    modifier = Modifier.align(Alignment.End)
                ) { Text("Hủy cả lô", color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

@Composable
private fun BatchItemRow(item: CatalogCleanupItemDto) {
    val (badge, badgeColor) = when (item.status) {
        "EXECUTED" -> "✓" to Color(0xFF2E7D32)
        "CANCELLED", "SKIPPED" -> "—" to MaterialTheme.colorScheme.outline
        "FAILED" -> "!" to MaterialTheme.colorScheme.error
        else -> (if (item.actionType == "DELETE_SONG") "🗑" else "✎") to MaterialTheme.colorScheme.secondary
    }
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
        Text(badge, color = badgeColor, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.width(22.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(item.songName ?: "(không rõ tên)", fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            val detail = item.failureReason ?: item.change
            if (!detail.isNullOrBlank()) {
                Text(detail, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
