package com.python121212.llmaistudio

import android.app.Application
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arm.aichat.AiChat
import com.arm.aichat.InferenceEngine
import com.arm.aichat.UnsupportedArchitectureException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

class ChatViewModel(application: Application) : ViewModel() {
    private val app = application.applicationContext
    private val preferences = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val engine: InferenceEngine = AiChat.getInferenceEngine(app)

    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private var generationJob: Job? = null
    private var nextMessageId = 1L

    init {
        viewModelScope.launch {
            engine.state.collect { state ->
                _uiState.update { current ->
                    val nativeError = (state as? InferenceEngine.State.Error)
                        ?.exception
                        ?.let(::errorMessage)
                    current.copy(
                        engineState = state,
                        error = nativeError ?: current.error,
                    )
                }
            }
        }
        restoreLastModel()
    }

    fun importModel(uri: Uri) {
        val current = uiState.value
        if (current.isWorking || current.isGenerating) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isWorking = true,
                    importProgress = 0f,
                    error = null,
                    statusMessage = "モデルを端末内にコピーしています…",
                )
            }
            try {
                val imported = withContext(Dispatchers.IO) {
                    importModelFile(uri) { progress ->
                        _uiState.update { state ->
                            state.copy(importProgress = progress)
                        }
                    }
                }
                preferences.edit()
                    .putString(KEY_MODEL_PATH, imported.file.absolutePath)
                    .putString(KEY_MODEL_NAME, imported.name)
                    .apply()
                _uiState.update {
                    it.copy(
                        isWorking = false,
                        importProgress = null,
                        modelPath = imported.file.absolutePath,
                        modelName = imported.name,
                        statusMessage = "モデルを読み込んでいます…",
                    )
                }
                loadModel(imported.file, imported.name)
            } catch (throwable: Throwable) {
                if (throwable is CancellationException) throw throwable
                handleError(throwable, "モデルのインポートに失敗しました")
            }
        }
    }

    fun loadSavedModel() {
        val state = uiState.value
        val path = state.modelPath ?: return
        val file = File(path)
        if (!file.isFile) {
            _uiState.update {
                it.copy(error = "保存されたモデルが見つかりません。もう一度選択してください。")
            }
            return
        }
        loadModel(file, state.modelName ?: file.name)
    }

    private fun loadModel(file: File, name: String) {
        val current = uiState.value
        if (current.isWorking || current.isGenerating) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isWorking = true,
                    error = null,
                    statusMessage = "モデルを読み込んでいます…（端末の性能により時間がかかります）",
                )
            }
            try {
                // A model can only be replaced after the previous native context is freed.
                when (engine.state.value) {
                    is InferenceEngine.State.ModelReady,
                    is InferenceEngine.State.Error -> {
                        withContext(Dispatchers.IO) { engine.cleanUp() }
                    }
                    else -> Unit
                }
                awaitEngineReady()
                engine.loadModel(file.absolutePath)
                val prompt = uiState.value.systemPrompt.trim()
                if (prompt.isNotEmpty()) {
                    engine.setSystemPrompt(prompt)
                }
                preferences.edit()
                    .putString(KEY_MODEL_PATH, file.absolutePath)
                    .putString(KEY_MODEL_NAME, name)
                    .apply()
                _uiState.update {
                    it.copy(
                        isWorking = false,
                        modelPath = file.absolutePath,
                        modelName = name,
                        statusMessage = "モデルの準備ができました",
                        error = null,
                    )
                }
            } catch (throwable: Throwable) {
                if (throwable is CancellationException) throw throwable
                handleError(throwable, "モデルの読み込みに失敗しました")
            }
        }
    }

    private suspend fun awaitEngineReady() {
        val state = withTimeoutOrNull(ENGING_INIT_TIMEOUT_MS) {
            engine.state.first {
                it is InferenceEngine.State.Initialized ||
                    it is InferenceEngine.State.ModelReady ||
                    it is InferenceEngine.State.Error
            }
        }
        when (state) {
            is InferenceEngine.State.Initialized,
            is InferenceEngine.State.ModelReady -> Unit
            is InferenceEngine.State.Error -> throw state.exception
            else -> throw IOException("ネイティブ推論エンジンの初期化がタイムアウトしました")
        }
    }

    fun unloadModel() {
        val current = uiState.value
        if (current.isWorking || current.isGenerating) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(isWorking = true, error = null, statusMessage = "モデルをアンロードしています…")
            }
            try {
                withContext(Dispatchers.IO) { engine.cleanUp() }
                _uiState.update {
                    it.copy(
                        isWorking = false,
                        statusMessage = "モデルをアンロードしました。再読み込みできます。",
                    )
                }
            } catch (throwable: Throwable) {
                if (throwable is CancellationException) throw throwable
                handleError(throwable, "モデルのアンロードに失敗しました")
            }
        }
    }

    fun sendMessage(text: String) {
        val prompt = text.trim()
        val current = uiState.value
        if (prompt.isEmpty() || !current.canSend) return

        val userMessage = ChatMessage(nextMessageId++, MessageRole.USER, prompt)
        val assistantMessage = ChatMessage(nextMessageId++, MessageRole.ASSISTANT, "")
        _uiState.update {
            it.copy(
                messages = it.messages + userMessage + assistantMessage,
                isGenerating = true,
                error = null,
                statusMessage = "回答を生成しています…",
            )
        }

        generationJob = viewModelScope.launch {
            try {
                engine.sendUserPrompt(prompt, current.maxTokens).collect { token ->
                    if (token.isNotEmpty()) {
                        appendAssistantToken(assistantMessage.id, token)
                    }
                }
                _uiState.update { it.copy(statusMessage = "回答が完了しました") }
            } catch (cancelled: CancellationException) {
                _uiState.update { it.copy(statusMessage = "生成を停止しました") }
                throw cancelled
            } catch (throwable: Throwable) {
                handleError(throwable, "応答の生成に失敗しました")
            } finally {
                _uiState.update { it.copy(isGenerating = false) }
                generationJob = null
            }
        }
    }

    private fun appendAssistantToken(messageId: Long, token: String) {
        _uiState.update { state ->
            val index = state.messages.indexOfFirst { it.id == messageId }
            if (index < 0) return@update state
            val messages = state.messages.toMutableList()
            val message = messages[index]
            messages[index] = message.copy(text = message.text + token)
            state.copy(messages = messages)
        }
    }

    fun stopGeneration() {
        generationJob?.cancel()
        _uiState.update { it.copy(statusMessage = "生成を停止しています…") }
    }

    fun updateSystemPrompt(value: String) {
        preferences.edit().putString(KEY_SYSTEM_PROMPT, value).apply()
        _uiState.update { it.copy(systemPrompt = value) }
    }

    fun updateMaxTokens(value: Int) {
        val clamped = value.coerceIn(MIN_MAX_TOKENS, MAX_MAX_TOKENS)
        preferences.edit().putInt(KEY_MAX_TOKENS, clamped).apply()
        _uiState.update { it.copy(maxTokens = clamped) }
    }

    fun dismissError() {
        _uiState.update { it.copy(error = null) }
    }

    private fun restoreLastModel() {
        val path = preferences.getString(KEY_MODEL_PATH, null)
        val name = preferences.getString(KEY_MODEL_NAME, null)
        val prompt = preferences.getString(KEY_SYSTEM_PROMPT, DEFAULT_SYSTEM_PROMPT)
            ?: DEFAULT_SYSTEM_PROMPT
        val maxTokens = preferences.getInt(KEY_MAX_TOKENS, DEFAULT_MAX_TOKENS)
            .coerceIn(MIN_MAX_TOKENS, MAX_MAX_TOKENS)
        _uiState.update {
            it.copy(
                modelPath = path,
                modelName = name ?: path?.let { File(it).name },
                systemPrompt = prompt,
                maxTokens = maxTokens,
                statusMessage = if (path != null && File(path).isFile) {
                    "前回のモデルを読み込めます"
                } else {
                    DEFAULT_STATUS_MESSAGE
                },
            )
        }
        if (path != null && !File(path).isFile) {
            preferences.edit().remove(KEY_MODEL_PATH).remove(KEY_MODEL_NAME).apply()
        }
    }

    private suspend fun importModelFile(
        uri: Uri,
        onProgress: (Float) -> Unit,
    ): ImportedModel = withContext(Dispatchers.IO) {
        val resolver = app.contentResolver
        val displayName = resolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                cursor.getString(cursor.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME))
            } else {
                null
            }
        } ?: "model.gguf"
        val totalBytes = resolver.query(
            uri,
            arrayOf(OpenableColumns.SIZE),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                cursor.getString(cursor.getColumnIndexOrThrow(OpenableColumns.SIZE)).toLongOrNull()
            } else {
                null
            }
        }

        val baseName = displayName.substringBeforeLast('.')
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .ifBlank { "model" }
        val modelsDir = File(app.filesDir, MODELS_DIRECTORY).apply { mkdirs() }
        if (!modelsDir.isDirectory) throw IOException("モデル保存ディレクトリを作成できません")

        var destination = File(modelsDir, "$baseName.gguf")
        if (destination.exists() && totalBytes != null && destination.length() != totalBytes) {
            destination = File(modelsDir, "$baseName-${System.currentTimeMillis()}.gguf")
        }
        val temporary = File(modelsDir, "${destination.name}.part")
        val input = resolver.openInputStream(uri)
            ?: throw IOException("選択したモデルを開けません")
        var copied = 0L
        var lastPercent = -1
        try {
            input.use { source ->
                FileOutputStream(temporary).use { output ->
                    val buffer = ByteArray(COPY_BUFFER_SIZE)
                    while (true) {
                        val count = source.read(buffer)
                        if (count < 0) break
                        if (count == 0) continue
                        output.write(buffer, 0, count)
                        copied += count
                        if (totalBytes != null && totalBytes > 0) {
                            val progress = (copied.toFloat() / totalBytes).coerceIn(0f, 1f)
                            val percent = (progress * 100).toInt()
                            if (percent != lastPercent) {
                                lastPercent = percent
                                onProgress(progress)
                            }
                        }
                    }
                }
            }
            if (totalBytes != null && totalBytes > 0 && copied != totalBytes) {
                throw IOException("モデルのコピーが不完全です（${copied} / $totalBytes バイト）")
            }
            if (destination.exists() && destination.length() == copied) {
                check(temporary.delete()) { "一時ファイルを削除できません" }
            } else {
                if (destination.exists() && !destination.delete()) {
                    throw IOException("既存のモデルを置き換えできません")
                }
                if (!temporary.renameTo(destination)) {
                    throw IOException("モデルファイルを保存できません")
                }
            }
            onProgress(1f)
            ImportedModel(destination, destination.name)
        } catch (throwable: Throwable) {
            temporary.delete()
            throw throwable
        }
    }

    private fun handleError(throwable: Throwable, prefix: String) {
        Log.e(TAG, prefix, throwable)
        _uiState.update {
            it.copy(
                isWorking = false,
                isGenerating = false,
                importProgress = null,
                error = "${prefix}: ${errorMessage(throwable)}",
                statusMessage = "エラーが発生しました",
            )
        }
    }

    private fun errorMessage(throwable: Throwable): String = when (throwable) {
        is UnsupportedArchitectureException ->
            "このモデルのアーキテクチャはサポートされていません。別のGGUFモデルをお試しください。"
        is IOException -> throwable.message ?: "ファイルまたはネイティブ推論のエラー"
        else -> throwable.message ?: throwable.javaClass.simpleName
    }

    override fun onCleared() {
        generationJob?.cancel()
        try {
            engine.destroy()
        } catch (throwable: Throwable) {
            Log.w(TAG, "Failed to destroy inference engine", throwable)
        }
        super.onCleared()
    }

    private data class ImportedModel(val file: File, val name: String)

    companion object {
        private const val TAG = "ChatViewModel"
        private const val PREFS_NAME = "llm_ai_studio"
        private const val KEY_MODEL_PATH = "model_path"
        private const val KEY_MODEL_NAME = "model_name"
        private const val KEY_SYSTEM_PROMPT = "system_prompt"
        private const val KEY_MAX_TOKENS = "max_tokens"
        private const val MODELS_DIRECTORY = "models"
        private const val COPY_BUFFER_SIZE = 64 * 1024
        private const val ENGING_INIT_TIMEOUT_MS = 60_000L
        private const val MIN_MAX_TOKENS = 64
        private const val MAX_MAX_TOKENS = 2048
        private const val DEFAULT_STATUS_MESSAGE = "GGUFモデルを選択して開始"
    }
}
