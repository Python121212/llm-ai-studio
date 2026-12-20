package com.python121212.llmaistudio

import com.arm.aichat.InferenceEngine

data class ChatMessage(
    val id: Long,
    val role: MessageRole,
    val text: String,
)

enum class MessageRole {
    USER,
    ASSISTANT,
}

data class ChatUiState(
    val messages: List<ChatMessage> = emptyList(),
    val modelName: String? = null,
    val modelPath: String? = null,
    val engineState: InferenceEngine.State = InferenceEngine.State.Uninitialized,
    val isWorking: Boolean = false,
    val isGenerating: Boolean = false,
    val importProgress: Float? = null,
    val statusMessage: String = "GGUFモデルを選択して開始",
    val error: String? = null,
    val systemPrompt: String = DEFAULT_SYSTEM_PROMPT,
    val maxTokens: Int = DEFAULT_MAX_TOKENS,
) {
    val isModelReady: Boolean
        get() = engineState is InferenceEngine.State.ModelReady

    val canSend: Boolean
        get() = isModelReady && !isWorking && !isGenerating
}

const val DEFAULT_SYSTEM_PROMPT =
    "あなたは親切で正確なアシスタントです。回答は分かりやすく、必要なときだけ詳しく説明してください。"
const val DEFAULT_MAX_TOKENS = 512
