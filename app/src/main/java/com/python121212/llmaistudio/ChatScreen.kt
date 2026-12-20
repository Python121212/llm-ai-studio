package com.python121212.llmaistudio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arm.aichat.InferenceEngine

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    uiState: ChatUiState,
    onPickModel: () -> Unit,
    onLoadModel: () -> Unit,
    onUnloadModel: () -> Unit,
    onSend: (String) -> Unit,
    onStop: () -> Unit,
    onSystemPromptChange: (String) -> Unit,
    onMaxTokensChange: (Int) -> Unit,
    onErrorDismiss: () -> Unit,
) {
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var input by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }
    val lastMessageLength = uiState.messages.lastOrNull()?.text?.length ?: 0

    LaunchedEffect(uiState.messages.size, lastMessageLength) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.lastIndex)
        }
    }
    LaunchedEffect(uiState.error) {
        uiState.error?.let { message ->
            snackbarHostState.showSnackbar(
                message = message,
                withDismissAction = true,
            )
            onErrorDismiss()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("LLM AI Studio", fontWeight = FontWeight.Bold)
                        Text(
                            text = "端末内で動くローカルLLM",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Default.Settings, contentDescription = "生成設定")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
        bottomBar = {
            ChatInputBar(
                input = input,
                onInputChange = { input = it },
                onSend = {
                    if (input.isNotBlank() && uiState.canSend) {
                        onSend(input)
                        input = ""
                    }
                },
                onStop = onStop,
                canSend = uiState.canSend,
                isGenerating = uiState.isGenerating,
                isWorking = uiState.isWorking,
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize(),
        ) {
            ModelCard(
                uiState = uiState,
                onPickModel = onPickModel,
                onLoadModel = onLoadModel,
                onUnloadModel = onUnloadModel,
            )
            if (uiState.isWorking) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    if (uiState.importProgress != null) {
                        Text(
                            text = "コピー中: ${(uiState.importProgress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
            if (uiState.messages.isEmpty()) {
                EmptyConversation(modifier = Modifier.weight(1f))
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(items = uiState.messages, key = { it.id }) { message ->
                        MessageBubble(message)
                    }
                }
            }
        }
    }

    if (showSettings) {
        SettingsDialog(
            systemPrompt = uiState.systemPrompt,
            maxTokens = uiState.maxTokens,
            onDismiss = { showSettings = false },
            onSave = { prompt, tokens ->
                onSystemPromptChange(prompt)
                onMaxTokensChange(tokens)
                showSettings = false
            },
        )
    }
}

@Composable
private fun ModelCard(
    uiState: ChatUiState,
    onPickModel: () -> Unit,
    onLoadModel: () -> Unit,
    onUnloadModel: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.FolderOpen,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = uiState.modelName ?: "モデル未選択",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = uiState.statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (uiState.isModelReady) {
                    TextButton(
                        onClick = onUnloadModel,
                        enabled = !uiState.isWorking && !uiState.isGenerating,
                    ) {
                        Text("アンロード")
                    }
                }
            }

            Spacer(modifier = Modifier.size(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (uiState.modelPath == null || !uiState.isModelReady) {
                    Button(
                        onClick = if (uiState.modelPath == null) onPickModel else onLoadModel,
                        enabled = !uiState.isWorking && !uiState.isGenerating,
                    ) {
                        Icon(
                            imageVector = if (uiState.modelPath == null) Icons.Default.Add else Icons.Default.PlayArrow,
                            contentDescription = null,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (uiState.modelPath == null) "GGUFを選択" else "読み込む")
                    }
                }
                if (uiState.modelPath != null) {
                    OutlinedButton(
                        onClick = onPickModel,
                        enabled = !uiState.isWorking && !uiState.isGenerating,
                    ) {
                        Text("別のモデル")
                    }
                }
            }
            Text(
                text = "モデルはインターネットに送信されません",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun EmptyConversation(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Default.Check,
            contentDescription = null,
            modifier = Modifier.size(40.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.size(16.dp))
        Text(
            text = "ローカルチャットを開始",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.size(8.dp))
        Text(
            text = "GGUFモデルを選択して読み込むと、ここに会話が表示されます。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun MessageBubble(message: ChatMessage) {
    val isUser = message.role == MessageRole.USER
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.88f),
            shape = RoundedCornerShape(18.dp),
            color = if (isUser) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Text(
                    text = if (isUser) "あなた" else "Assistant",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.size(4.dp))
                Text(
                    text = if (message.text.isEmpty() && !isUser) "…" else message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isUser) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
            }
        }
    }
}

@Composable
private fun ChatInputBar(
    input: String,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    canSend: Boolean,
    isGenerating: Boolean,
    isWorking: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        OutlinedTextField(
            value = input,
            onValueChange = onInputChange,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 56.dp, max = 144.dp),
            placeholder = { Text("メッセージを入力") },
            enabled = !isWorking && !isGenerating,
            maxLines = 5,
            shape = RoundedCornerShape(24.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        if (isGenerating) {
            Button(
                onClick = onStop,
                modifier = Modifier.size(56.dp),
                contentPadding = PaddingValues(0.dp),
            ) {
                Icon(Icons.Default.Stop, contentDescription = "生成を停止")
            }
        } else {
            Button(
                onClick = onSend,
                enabled = canSend && input.isNotBlank(),
                modifier = Modifier.size(56.dp),
                contentPadding = PaddingValues(0.dp),
            ) {
                Icon(Icons.Default.Send, contentDescription = "送信")
            }
        }
    }
}

@Composable
private fun SettingsDialog(
    systemPrompt: String,
    maxTokens: Int,
    onDismiss: () -> Unit,
    onSave: (String, Int) -> Unit,
) {
    var prompt by rememberSaveable { mutableStateOf(systemPrompt) }
    var tokens by rememberSaveable { mutableStateOf(maxTokens.toFloat()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("生成設定") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text("システムプロンプト", style = MaterialTheme.typography.labelLarge)
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    minLines = 4,
                    maxLines = 8,
                )
                Text(
                    text = "変更はモデルの再読み込み後に適用されます",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.size(20.dp))
                Text(
                    text = "最大トークン数: ${tokens.toInt()}",
                    style = MaterialTheme.typography.labelLarge,
                )
                androidx.compose.material3.Slider(
                    value = tokens,
                    onValueChange = { tokens = it },
                    valueRange = 64f..2048f,
                    steps = 32,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(prompt, tokens.toInt()) },
            ) {
                Icon(Icons.Default.Check, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Icon(Icons.Default.Close, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text("キャンセル")
            }
        },
    )
}

private fun engineStatusLabel(state: InferenceEngine.State): String = when (state) {
    is InferenceEngine.State.Uninitialized -> "未初期化"
    is InferenceEngine.State.Initializing -> "初期化中"
    is InferenceEngine.State.Initialized -> "モデル未読込"
    is InferenceEngine.State.LoadingModel -> "モデル読込中"
    is InferenceEngine.State.UnloadingModel -> "アンロード中"
    is InferenceEngine.State.ModelReady -> "ready"
    is InferenceEngine.State.Benchmarking -> "ベンチマーク中"
    is InferenceEngine.State.ProcessingSystemPrompt -> "システムプロンプト処理中"
    is InferenceEngine.State.ProcessingUserPrompt -> "プロンプト処理中"
    is InferenceEngine.State.Generating -> "生成中"
    is InferenceEngine.State.Error -> "エラー"
}
