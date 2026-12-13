package com.example.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.app.model.repository.AdminAiRepository
import com.example.app.model.response.Song
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AdminTrashUiState(
    val trashSongs: List<Song> = emptyList(),
    val currentPage: Int = 1,
    val totalPages: Int = 1,
    val totalElements: Long = 0,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val successSnackbar: String? = null
)

class AdminTrashViewModel(
    private val repository: AdminAiRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AdminTrashUiState())
    val uiState: StateFlow<AdminTrashUiState> = _uiState.asStateFlow()

    init {
        loadTrashSongs(1)
    }

    fun loadTrashSongs(page: Int = 1) {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            try {
                val response = repository.getTrashSongs(page = page, size = 10)
                if (response.isSuccessful && response.body()?.code == 1000) {
                    val pageData = response.body()?.result
                    _uiState.update {
                        it.copy(
                            trashSongs = pageData?.result ?: emptyList(),
                            currentPage = pageData?.currentPage ?: 1,
                            totalPages = pageData?.totalPages ?: 1,
                            totalElements = pageData?.totalElements ?: 0,
                            isLoading = false
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = response.body()?.message ?: "Lỗi tải danh sách thùng rác"
                        )
                    }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = "Lỗi kết nối: ${e.message}") }
            }
        }
    }

    fun restoreSong(songId: String) {
        viewModelScope.launch {
            try {
                val response = repository.restoreTrashSong(songId)
                if (response.isSuccessful && response.body()?.code == 1000) {
                    // Xóa bài hát vừa khôi phục khỏi danh sách hiển thị
                    _uiState.update { state ->
                        state.copy(
                            trashSongs = state.trashSongs.filter { it.id != songId },
                            totalElements = maxOf(0, state.totalElements - 1),
                            successSnackbar = "Đã khôi phục bài hát thành công!"
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(errorMessage = response.body()?.message ?: "Khôi phục bài hát thất bại")
                    }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "Lỗi kết nối: ${e.message}") }
            }
        }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(successSnackbar = null, errorMessage = null) }
    }
}
