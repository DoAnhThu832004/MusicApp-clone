package com.example.app.model.request

/** Gửi tên bài hoặc tên file nhạc để AI gợi ý điền sẵn form "Thêm bài hát". */
data class SongMetadataSuggestRequest(
    val input: String,
    val artistHint: String? = null
)

data class SuggestedArtistRef(
    val id: String,
    val name: String
)

/** AI chỉ gợi ý; Admin xem lại rồi mới bấm tạo bài. */
data class SongMetadataSuggestion(
    val name: String? = null,
    val description: String? = null,
    val genreIds: List<String>? = emptyList(),
    val genreNames: List<String>? = emptyList(),
    val moods: List<String>? = emptyList(),
    val artists: List<SuggestedArtistRef>? = emptyList(),
    val unmatchedArtistNames: List<String>? = emptyList(),
    val aiAvailable: Boolean = false
)
