package com.example.app.model.request

/** Tạo playlist kèm bài hát trong MỘT request (thay cho 1 lần tạo + N lần thêm bài). */
data class PlaylistWithSongsRequest(
    val title: String,
    val description: String? = null,
    val songIds: List<String>
)
