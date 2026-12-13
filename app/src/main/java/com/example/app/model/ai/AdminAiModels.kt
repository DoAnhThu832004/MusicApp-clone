package com.example.app.model.ai

import com.google.gson.annotations.SerializedName
import java.io.Serializable

enum class AdminActionType {
    @SerializedName("CREATE_SONG") CREATE_SONG,
    @SerializedName("UPDATE_SONG") UPDATE_SONG,
    @SerializedName("DELETE_SONG") DELETE_SONG,
    @SerializedName("BATCH_UPDATE_GENRE") BATCH_UPDATE_GENRE,
    @SerializedName("RESTORE_SONG") RESTORE_SONG,
    @SerializedName("AMBIGUOUS_MATCH") AMBIGUOUS_MATCH
}

enum class AdminProposalStatus {
    @SerializedName("PENDING") PENDING,
    @SerializedName("EXECUTING") EXECUTING,
    @SerializedName("EXECUTED") EXECUTED,
    @SerializedName("CANCELLED") CANCELLED,
    @SerializedName("FAILED") FAILED,
    @SerializedName("EXPIRED") EXPIRED
}

data class SongDisambiguationCandidateDto(
    val id: String,
    val name: String,
    val artistNames: List<String>? = emptyList(),
    val genreNames: List<String>? = emptyList(),
    val playCount: Long? = 0L,
    val status: String? = null
) : Serializable

data class AdminActionCardDto(
    val proposalId: String? = null,
    val disambiguationId: String? = null,
    val actionType: String,
    val status: String? = null,
    val title: String? = null,
    val summary: String? = null,
    val requiresUpload: Boolean = false,
    val songId: String? = null,
    val songName: String? = null,
    val artistNames: List<String>? = emptyList(),
    val genreNames: List<String>? = emptyList(),
    val playCount: Long? = 0L,
    val playlistCount: Int? = 0,
    val favoriteCount: Int? = 0,
    val candidates: List<SongDisambiguationCandidateDto>? = emptyList(),
    val expiresAt: String? = null,
    // Thẻ duyệt hàng loạt của Catalog Steward (actionType = CATALOG_CLEANUP_BATCH)
    val batchId: String? = null,
    val batchItems: List<CatalogCleanupItemDto>? = null,
    val warnings: List<String>? = null
) : Serializable

/** Một đề xuất trong lô dọn kho nhạc. */
data class CatalogCleanupItemDto(
    val proposalId: String? = null,
    val actionType: String? = null,   // UPDATE_SONG | DELETE_SONG
    val issue: String? = null,        // MISSING_METADATA | DUPLICATE
    val songId: String? = null,
    val songName: String? = null,
    val change: String? = null,
    val status: String? = null,       // PENDING | EXECUTED | FAILED | CANCELLED | SKIPPED
    val failureReason: String? = null
) : Serializable

data class BatchExecutionResultDto(
    val batchId: String? = null,
    val requested: Int = 0,
    val succeeded: Int = 0,
    val failed: Int = 0,
    val items: List<CatalogCleanupItemDto>? = emptyList()
)

const val CATALOG_CLEANUP_BATCH = "CATALOG_CLEANUP_BATCH"

data class AdminAiChatRequest(
    val message: String,
    // Các lượt cùng conversationId được backend nhớ ngữ cảnh (vd. "đổi thể loại bài vừa rồi")
    val conversationId: String? = null
)

data class AdminAiChatResponse(
    val message: String,
    val actionCard: AdminActionCardDto? = null,
    val disambiguationCard: AdminActionCardDto? = null,
    val readOnlyResult: Any? = null
)

data class PatchProposalRequest(
    val name: String? = null,
    val description: String? = null,
    val genreId: String? = null,
    val artistIds: List<String>? = null,
    val releasedDate: String? = null,
    val status: String? = null
)

data class DisambiguateSelectRequest(
    val selectedSongId: String,
    val disambiguationId: String? = null,
    val intentAction: String,
    val targetUpdates: Map<String, Any>? = null,
    val reason: String? = null
)

data class AdminChatMessage(
    val id: String = java.util.UUID.randomUUID().toString(),
    val text: String,
    val isFromAdmin: Boolean,
    val actionCard: AdminActionCardDto? = null,
    val disambiguationCard: AdminActionCardDto? = null,
    val timestamp: Long = System.currentTimeMillis()
)
