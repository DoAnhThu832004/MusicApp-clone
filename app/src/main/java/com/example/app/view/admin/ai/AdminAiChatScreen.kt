package com.example.app.view.admin.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.app.model.ai.AdminChatMessage
import com.example.app.view.admin.ai.cards.*
import com.example.app.viewmodel.AdminAiViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminAiChatScreen(
    viewModel: AdminAiViewModel,
    onNavigateBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }

    var inputPrompt by remember { mutableStateOf("") }

    // Tự động cuộn xuống khi có tin nhắn mới
    LaunchedEffect(uiState.messages.size) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.size - 1)
        }
    }

    // Hiển thị Snackbar khi có thông báo
    LaunchedEffect(uiState.successSnackbar, uiState.errorMessage) {
        uiState.successSnackbar?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearSnackbar()
        }
        uiState.errorMessage?.let {
            snackbarHostState.showSnackbar("Lỗi: $it")
            viewModel.clearSnackbar()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.SmartToy,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "AI Admin Co-pilot",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            Text(
                                text = "Trợ lý Quản trị Âm nhạc Thông minh",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Danh sách tin nhắn
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 12.dp)
            ) {
                items(uiState.messages) { message ->
                    AdminChatBubble(
                        message = message,
                        viewModel = viewModel
                    )
                }

                if (uiState.isLoading) {
                    item {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "AI Admin đang xử lý dữ liệu...",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.outline
                            )
                        }
                    }
                }
            }

            // Quick Prompt Chips
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val chips = listOf(
                    "🧹 Dọn kho nhạc",
                    "🔍 Kiểm toán kho nhạc",
                    "🎵 Thêm bài hát mới",
                    "📊 Xem bài 0 lượt nghe",
                    "📻 Danh sách thể loại"
                )
                items(chips) { chip ->
                    SuggestionChip(
                        onClick = {
                            if (chip == "🧹 Dọn kho nhạc") {
                                viewModel.runCatalogCleanup()
                                return@SuggestionChip
                            }
                            val prompt = when (chip) {
                                "🔍 Kiểm toán kho nhạc" -> "Kiểm toán kho nhạc giúp tôi"
                                "🎵 Thêm bài hát mới" -> "Tôi muốn thêm bài hát mới"
                                "📊 Xem bài 0 lượt nghe" -> "Tìm các bài hát có 0 lượt nghe"
                                else -> "Liệt kê toàn bộ thể loại nhạc hiện có"
                            }
                            viewModel.sendAdminMessage(prompt)
                        },
                        label = { Text(chip, fontSize = 12.sp) }
                    )
                }
            }

            // Input Bar
            Surface(
                tonalElevation = 3.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = inputPrompt,
                        onValueChange = { inputPrompt = it },
                        placeholder = { Text("Nhập yêu cầu quản trị cho AI...", fontSize = 13.sp) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(24.dp),
                        maxLines = 3
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    IconButton(
                        onClick = {
                            if (inputPrompt.isNotBlank()) {
                                viewModel.sendAdminMessage(inputPrompt.trim())
                                inputPrompt = ""
                            }
                        },
                        enabled = inputPrompt.isNotBlank() && !uiState.isLoading,
                        modifier = Modifier
                            .background(
                                color = if (inputPrompt.isNotBlank() && !uiState.isLoading)
                                    MaterialTheme.colorScheme.primary
                                else
                                    MaterialTheme.colorScheme.outlineVariant,
                                shape = CircleShape
                            )
                            .size(46.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Gửi",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminChatBubble(
    message: AdminChatMessage,
    viewModel: AdminAiViewModel
) {
    val context = LocalContext.current
    val isUser = message.isFromAdmin

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        // Text bubble
        if (message.text.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(
                    topStart = 16.dp,
                    topEnd = 16.dp,
                    bottomStart = if (isUser) 16.dp else 4.dp,
                    bottomEnd = if (isUser) 4.dp else 16.dp
                ),
                color = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.widthIn(max = 320.dp)
            ) {
                Text(
                    text = message.text,
                    color = if (isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }

        // Action Card nếu có
        message.actionCard?.let { card ->
            val proposalId = card.proposalId ?: ""
            val isExecuting = viewModel.executingProposalIds.contains(proposalId)

            when (card.actionType) {
                "CREATE_SONG" -> {
                    CreateSongActionCard(
                        card = card,
                        isExecuting = isExecuting,
                        stagedAudioName = viewModel.stagedAudioNames[proposalId],
                        stagedImageName = viewModel.stagedImageNames[proposalId],
                        onPickAudio = { uri -> viewModel.stageAudio(context, proposalId, uri) },
                        onPickImage = { uri -> viewModel.stageImage(context, proposalId, uri) },
                        onConfirm = { viewModel.executeProposal(context, it) },
                        onCancel = { viewModel.cancelProposal(it) },
                        onPatch = { id, patchReq -> viewModel.patchProposal(id, patchReq) }
                    )
                }
                "UPDATE_SONG" -> {
                    UpdateSongActionCard(
                        card = card,
                        isExecuting = isExecuting,
                        onConfirm = { viewModel.executeProposal(context, it) },
                        onCancel = { viewModel.cancelProposal(it) },
                        onPatch = { id, patchReq -> viewModel.patchProposal(id, patchReq) }
                    )
                }
                "DELETE_SONG" -> {
                    DeleteWarningCard(
                        card = card,
                        isExecuting = isExecuting,
                        onConfirm = { viewModel.executeProposal(context, it) },
                        onCancel = { viewModel.cancelProposal(it) }
                    )
                }
                "CATALOG_CLEANUP_BATCH" -> {
                    CatalogCleanupBatchCard(
                        card = card,
                        isProcessing = viewModel.processingBatchIds.contains(card.batchId ?: ""),
                        onExecute = { batchId, actionType -> viewModel.executeBatch(batchId, actionType) },
                        onCancel = { batchId -> viewModel.cancelBatch(batchId) }
                    )
                }
                "BATCH_UPDATE_GENRE" -> {
                    BulkActionCard(
                        card = card,
                        isExecuting = isExecuting,
                        onConfirm = { viewModel.executeProposal(context, it) },
                        onCancel = { viewModel.cancelProposal(it) }
                    )
                }
            }
        }

        // Disambiguation Card nếu phát hiện trùng tên
        message.disambiguationCard?.let { card ->
            DisambiguationCard(
                card = card,
                onSelectCandidate = { selectedId ->
                    viewModel.selectDisambiguation(
                        selectedSongId = selectedId,
                        intentAction = if (card.actionType.isNotBlank() && card.actionType != "AMBIGUOUS_MATCH") card.actionType else "UPDATE_SONG",
                        disambiguationId = card.disambiguationId
                    )
                }
            )
        }
    }
}
