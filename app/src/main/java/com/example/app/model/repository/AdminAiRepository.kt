package com.example.app.model.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.app.model.ApiService
import com.example.app.model.ai.AdminActionCardDto
import com.example.app.model.ai.AdminAiChatRequest
import com.example.app.model.ai.AdminAiChatResponse
import com.example.app.model.ai.DisambiguateSelectRequest
import com.example.app.model.ai.PatchProposalRequest
import com.example.app.model.response.ApiResponse
import com.example.app.model.response.PageResponse
import com.example.app.model.response.Song
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Response

class AdminAiRepository(
    private val apiService: ApiService
) {

    suspend fun sendAdminAiChat(message: String, conversationId: String? = null): Response<ApiResponse<AdminAiChatResponse>> {
        return apiService.sendAdminAiChat(AdminAiChatRequest(message, conversationId))
    }

    suspend fun patchProposal(
        proposalId: String,
        request: PatchProposalRequest
    ): Response<ApiResponse<AdminActionCardDto>> {
        return apiService.patchProposal(proposalId, request)
    }

    suspend fun cancelProposal(proposalId: String): Response<ApiResponse<String>> {
        return apiService.cancelProposal(proposalId)
    }

    suspend fun disambiguateSong(
        request: DisambiguateSelectRequest
    ): Response<ApiResponse<AdminActionCardDto>> {
        return apiService.disambiguateSong(request)
    }

    suspend fun executeAction(
        context: Context,
        proposalId: String,
        audioUri: Uri?,
        imageUri: Uri?
    ): Response<ApiResponse<Any>> {
        val proposalIdBody = proposalId.toRequestBody("text/plain".toMediaTypeOrNull())

        val audioPart = audioUri?.let { uriToPart(context, it, "audio", "audio/mpeg") }
        val imagePart = imageUri?.let { uriToPart(context, it, "image", "image/jpeg") }

        return apiService.executeAdminAction(proposalIdBody, audioPart, imagePart)
    }

    suspend fun runCatalogCleanup(limit: Int? = null): Response<ApiResponse<AdminActionCardDto>> {
        return apiService.runCatalogCleanup(limit)
    }

    suspend fun executeProposalBatch(batchId: String, actionType: String? = null) =
        apiService.executeProposalBatch(batchId, actionType)

    suspend fun cancelProposalBatch(batchId: String, actionType: String? = null) =
        apiService.cancelProposalBatch(batchId, actionType)

    suspend fun getTrashSongs(page: Int = 1, size: Int = 10): Response<ApiResponse<PageResponse<Song>>> {
        return apiService.getTrashSongs(page, size)
    }

    suspend fun restoreTrashSong(songId: String): Response<ApiResponse<String>> {
        return apiService.restoreTrashSong(songId)
    }

    private fun uriToPart(
        context: Context,
        uri: Uri,
        partName: String,
        fallbackMime: String
    ): MultipartBody.Part? {
        return try {
            val contentResolver = context.contentResolver
            val mimeType = contentResolver.getType(uri) ?: fallbackMime
            val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            val requestBody = bytes.toRequestBody(mimeType.toMediaTypeOrNull())

            var fileName = "upload_${System.currentTimeMillis()}"
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index >= 0) {
                        fileName = cursor.getString(index)
                    }
                }
            }

            MultipartBody.Part.createFormData(partName, fileName, requestBody)
        } catch (e: Exception) {
            null
        }
    }
}
