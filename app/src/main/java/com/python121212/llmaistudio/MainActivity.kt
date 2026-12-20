package com.python121212.llmaistudio

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.python121212.llmaistudio.ui.theme.LLMStudioTheme

class MainActivity : ComponentActivity() {
    private val chatViewModel: ChatViewModel by viewModels {
        ChatViewModelFactory(application)
    }

    private val openModel = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            chatViewModel.importModel(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val uiState = chatViewModel.uiState.collectAsState().value
            LLMStudioTheme {
                ChatScreen(
                    uiState = uiState,
                    onPickModel = { openModel.launch(arrayOf("*/*")) },
                    onLoadModel = chatViewModel::loadSavedModel,
                    onUnloadModel = chatViewModel::unloadModel,
                    onSend = chatViewModel::sendMessage,
                    onStop = chatViewModel::stopGeneration,
                    onSystemPromptChange = chatViewModel::updateSystemPrompt,
                    onMaxTokensChange = chatViewModel::updateMaxTokens,
                    onErrorDismiss = chatViewModel::dismissError,
                )
            }
        }
    }
}

class ChatViewModelFactory(
    private val application: Application,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        require(modelClass.isAssignableFrom(ChatViewModel::class.java)) {
            "Unknown ViewModel class: ${modelClass.name}"
        }
        return ChatViewModel(application) as T
    }
}
