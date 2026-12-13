package com.example.app.viewmodel

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.app.model.ai.AdminActionCardDto
import com.example.app.model.ai.AdminChatMessage
import com.example.app.model.ai.CatalogCleanupItemDto
import com.example.app.model.ai.DisambiguateSelectRequest
import com.example.app.model.ai.PatchProposalRequest
import com.example.app.model.repository.AdminAiRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class AdminAiUiState(
    val messages: List<AdminChatMessage> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val successSnackbar: String? = null
)

class AdminAiViewModel(
    private val repository: AdminAiRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        AdminAiUiState(
            messages = listOf(
                AdminChatMessage(
                    text = "Xin chào Quản trị viên! Tôi là AI Admin Co-pilot. Tôi có thể hỗ trợ bạn tra cứu, kiểm toán kho nhạc, thêm bài hát mới, cập nhật hoặc xóa bài hát. Hãy nhập lệnh hoặc chọn các gợi ý bên dưới.",
                    isFromAdmin = false
                )
            )
        )
    )
    val uiState: StateFlow<AdminAiUiState> = _uiState.asStateFlow()

    // BẢO VỆ STATE KHI SCROLL HOẶC XOAY MÀN HÌNH (State Hoisting)
    val stagedAudioUris = mutableStateMapOf<String, Uri>()
    val stagedImageUris = mutableStateMapOf<String, Uri>()
    val stagedAudioNames = mutableStateMapOf<String, String>()
    val stagedImageNames = mutableStateMapOf<String, String>()

    // Set các proposal đang thực thi (Khóa double-tap)
    val executingProposalIds = mutableStateListOf<String>()

    fun stageAudio(context: Context, proposalId: String, uri: Uri) {
        stagedAudioUris[proposalId] = uri
        stagedAudioNames[proposalId] = getFileNameFromUri(context, uri) ?: "audio.mp3"
    }

    fun stageImage(context: Context, proposalId: String, uri: Uri) {
        stagedImageUris[proposalId] = uri
        stagedImageNames[proposalId] = getFileNameFromUri(context, uri) ?: "image.jpg"
    }

    private fun getFileNameFromUri(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        } catch (e: Exception) {
            null
        }
    }

    // Mỗi lần mở màn hình Admin AI là một cuộc trò chuyện mới; backend nhớ ngữ cảnh theo mã này
    private val conversationId: String = UUID.randomUUID().toString()

    fun sendAdminMessage(messageText: String) {
        if (messageText.isBlank()) return

        val userMessage = AdminChatMessage(text = messageText, isFromAdmin = true)
        _uiState.update { it.copy(messages = it.messages + userMessage, isLoading = true, errorMessage = null) }

        viewModelScope.launch {
            try {
                val response = repository.sendAdminAiChat(messageText, conversationId)
                if (response.isSuccessful && response.body()?.code == 1000) {
                    val aiResult = response.body()?.result
                    val botMessage = AdminChatMessage(
                        text = aiResult?.message ?: "Đã xử lý xong yêu cầu.",
                        isFromAdmin = false,
                        actionCard = aiResult?.actionCard,
                        disambiguationCard = aiResult?.disambiguationCard
                    )
                    _uiState.update { it.copy(messages = it.messages + botMessage, isLoading = false) }
                } else {
                    val errorMsg = response.body()?.message ?: "Lỗi phản hồi từ máy chủ (${response.code()})"
                    _uiState.update { it.copy(isLoading = false, errorMessage = errorMsg) }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = "Lỗi kết nối: ${e.message}") }
            }
        }
    }

    fun executeProposal(context: Context, proposalId: String) {
        if (executingProposalIds.contains(proposalId)) return
        executingProposalIds.add(proposalId) // Khóa nút bấm ngay lập tức

        viewModelScope.launch {
            try {
                val audioUri = stagedAudioUris[proposalId]
                val imageUri = stagedImageUris[proposalId]

                val response = repository.executeAction(context, proposalId, audioUri, imageUri)
                if (response.isSuccessful && response.body()?.code == 1000) {
                    stagedAudioUris.remove(proposalId)
                    stagedImageUris.remove(proposalId)
                    stagedAudioNames.remove(proposalId)
                    stagedImageNames.remove(proposalId)

                    updateProposalStatusInMessages(proposalId, "EXECUTED")
                    _uiState.update { it.copy(successSnackbar = "Thực thi đề xuất thành công!") }
                } else {
                    val errorMsg = response.body()?.message ?: "Thực thi thất bại (${response.code()})"
                    updateProposalStatusInMessages(proposalId, "FAILED")
                    _uiState.update { it.copy(errorMessage = errorMsg) }
                }
            } catch (e: Exception) {
                updateProposalStatusInMessages(proposalId, "FAILED")
                _uiState.update { it.copy(errorMessage = "Lỗi thực thi: ${e.message}") }
            } finally {
                executingProposalIds.remove(proposalId) // Mở khóa nút bấm
            }
        }
    }

    fun cancelProposal(proposalId: String) {
        viewModelScope.launch {
            try {
                val response = repository.cancelProposal(proposalId)
                if (response.isSuccessful && response.body()?.code == 1000) {
                    stagedAudioUris.remove(proposalId)
                    stagedImageUris.remove(proposalId)
                    stagedAudioNames.remove(proposalId)
                    stagedImageNames.remove(proposalId)

                    updateProposalStatusInMessages(proposalId, "CANCELLED")
                    _uiState.update { it.copy(successSnackbar = "Đã hủy bỏ đề xuất") }
                } else {
                    _uiState.update { it.copy(errorMessage = response.body()?.message ?: "Hủy đề xuất thất bại") }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "Lỗi kết nối: ${e.message}") }
            }
        }
    }

    fun patchProposal(proposalId: String, patchRequest: PatchProposalRequest) {
        viewModelScope.launch {
            try {
                val response = repository.patchProposal(proposalId, patchRequest)
                if (response.isSuccessful && response.body()?.code == 1000) {
                    val updatedCard = response.body()?.result
                    if (updatedCard != null) {
                        _uiState.update { state ->
                            state.copy(
                                messages = state.messages.map { msg ->
                                    if (msg.actionCard?.proposalId == proposalId) {
                                        msg.copy(actionCard = updatedCard)
                                    } else msg
                                },
                                successSnackbar = "Đã cập nhật bản nháp đề xuất!"
                            )
                        }
                    }
                } else {
                    _uiState.update { it.copy(errorMessage = response.body()?.message ?: "Cập nhật đề xuất thất bại") }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "Lỗi kết nối: ${e.message}") }
            }
        }
    }

    fun selectDisambiguation(selectedSongId: String, intentAction: String, targetUpdates: Map<String, Any>? = null, reason: String? = null, disambiguationId: String? = null) {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            try {
                val request = DisambiguateSelectRequest(
                    selectedSongId = selectedSongId,
                    disambiguationId = disambiguationId,
                    intentAction = intentAction,
                    targetUpdates = targetUpdates,
                    reason = reason
                )
                val response = repository.disambiguateSong(request)
                if (response.isSuccessful && response.body()?.code == 1000) {
                    val newCard = response.body()?.result
                    val botMessage = AdminChatMessage(
                        text = "Tôi đã tạo đề xuất cho bài hát bạn vừa chọn. Vui lòng kiểm tra lại thẻ hành động bên dưới:",
                        isFromAdmin = false,
                        actionCard = newCard
                    )
                    _uiState.update { it.copy(messages = it.messages + botMessage, isLoading = false) }
                } else {
                    _uiState.update { it.copy(isLoading = false, errorMessage = response.body()?.message ?: "Lỗi chọn bài hát") }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = "Lỗi kết nối: ${e.message}") }
            }
        }
    }

    // ===== Catalog Steward: dọn kho nhạc theo lô =====

    // Lô đang được duyệt/hủy (khóa double-tap cho cả thẻ)
    val processingBatchIds = mutableStateListOf<String>()

    /** Nút nhanh "Dọn kho nhạc": gọi thẳng endpoint quét, không cần qua LLM để chọn tool. */
    fun runCatalogCleanup() {
        val adminMessage = AdminChatMessage(text = "Dọn dẹp kho nhạc giúp tôi", isFromAdmin = true)
        _uiState.update { it.copy(messages = it.messages + adminMessage, isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            try {
                val response = repository.runCatalogCleanup()
                val card = response.body()?.result
                if (response.isSuccessful && response.body()?.code == 1000 && card != null) {
                    val botMessage = AdminChatMessage(
                        text = card.summary ?: "Đã quét kho nhạc.",
                        isFromAdmin = false,
                        // Lô rỗng thì chỉ hiện câu trả lời, không hiện thẻ
                        actionCard = card.takeIf { it.batchId != null }
                    )
                    _uiState.update { it.copy(messages = it.messages + botMessage, isLoading = false) }
                } else {
                    _uiState.update { it.copy(isLoading = false, errorMessage = response.body()?.message ?: "Không quét được kho nhạc (${response.code()})") }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = "Lỗi kết nối: ${e.message}") }
            }
        }
    }

    /** Duyệt tất cả (actionType = null) hoặc chỉ các đề xuất cùng loại trong lô. */
    fun executeBatch(batchId: String, actionType: String? = null) =
        runBatchOperation(batchId, actionType, cancel = false)

    fun cancelBatch(batchId: String, actionType: String? = null) =
        runBatchOperation(batchId, actionType, cancel = true)

    private fun runBatchOperation(batchId: String, actionType: String?, cancel: Boolean) {
        if (processingBatchIds.contains(batchId)) return
        processingBatchIds.add(batchId)
        viewModelScope.launch {
            try {
                val response = if (cancel) repository.cancelProposalBatch(batchId, actionType)
                else repository.executeProposalBatch(batchId, actionType)
                val result = response.body()?.result
                if (response.isSuccessful && response.body()?.code == 1000 && result != null) {
                    applyBatchResult(batchId, result.items.orEmpty())
                    val message = when {
                        cancel -> "Đã hủy ${result.succeeded} đề xuất"
                        result.failed == 0 -> "Đã duyệt ${result.succeeded} đề xuất"
                        else -> "Đã duyệt ${result.succeeded}/${result.requested}, ${result.failed} đề xuất không thực hiện được"
                    }
                    _uiState.update { it.copy(successSnackbar = message) }
                } else {
                    _uiState.update { it.copy(errorMessage = response.body()?.message ?: "Xử lý lô thất bại (${response.code()})") }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "Lỗi kết nối: ${e.message}") }
            } finally {
                processingBatchIds.remove(batchId)
            }
        }
    }

    private fun applyBatchResult(batchId: String, results: List<CatalogCleanupItemDto>) {
        val byProposal = results.filter { it.proposalId != null }.associateBy { it.proposalId }
        _uiState.update { state ->
            state.copy(messages = state.messages.map { msg ->
                val card = msg.actionCard
                if (card?.batchId != batchId) return@map msg
                val updatedItems = card.batchItems.orEmpty().map { item ->
                    byProposal[item.proposalId]?.let { r -> item.copy(status = r.status, failureReason = r.failureReason) } ?: item
                }
                val stillPending = updatedItems.any { it.status == "PENDING" || it.status == "FAILED" }
                msg.copy(actionCard = card.copy(batchItems = updatedItems, status = if (stillPending) "PENDING" else "EXECUTED"))
            })
        }
    }

    private fun updateProposalStatusInMessages(proposalId: String, newStatus: String) {
        _uiState.update { state ->
            state.copy(
                messages = state.messages.map { msg ->
                    if (msg.actionCard?.proposalId == proposalId) {
                        msg.copy(actionCard = msg.actionCard.copy(status = newStatus))
                    } else msg
                }
            )
        }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(successSnackbar = null, errorMessage = null) }
    }
}
