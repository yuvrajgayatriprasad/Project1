package com.example.chatcircuit

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream

// Defines the different states the UI can be in
sealed interface UiState {
    object Loading : UiState
    data class Ready(val messages: List<ChatMessage>) : UiState
    data class Error(val message: String) : UiState
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow<UiState>(UiState.Loading)
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private var llmInference: LlmInference? = null
    private var chatHistory = mutableListOf<ChatMessage>()
    private val chatHistoryDao = AppDatabase.getDatabase(application).chatHistoryDao()
    private var currentChatId: Long? = null

    val allChatHistory: Flow<List<ChatHistory>> = chatHistoryDao.getAll()

    init {
        initializeModel()
    }

    private fun initializeModel() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                // Using the correct Gemma 2B model name
                val modelName = "gemma-2b-quantized.bin"
                val modelFile = File(getApplication<Application>().cacheDir, modelName)
                if (!modelFile.exists()) {
                    getApplication<Application>().assets.open(modelName).use { inputStream ->
                        FileOutputStream(modelFile).use { outputStream ->
                            inputStream.copyTo(outputStream)
                        }
                    }
                }

                val options = LlmInference.LlmInferenceOptions.builder()
                    .setModelPath(modelFile.absolutePath)
                    .build()
                llmInference = LlmInference.createFromOptions(getApplication(), options)

                _uiState.value = UiState.Ready(chatHistory.toList())
            } catch (e: Throwable) { // Catch Throwable to get more critical errors
                _uiState.value = UiState.Error("Fatal Error: ${e.javaClass.simpleName} - ${e.message}")
            }
        }
    }

    fun generateResponse(prompt: String) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                llmInference?.let {
                    // Add user message to history
                    chatHistory.add(ChatMessage(prompt, MessageAuthor.USER))
                    _uiState.value = UiState.Ready(chatHistory.toList()) // Update UI

                    val response = it.generateResponse(prompt)

                    // Add AI response to history
                    chatHistory.add(ChatMessage(response, MessageAuthor.AI))
                    _uiState.value = UiState.Ready(chatHistory.toList()) // Update UI again

                    // Save chat history
                    val id = currentChatId
                    if (id == null) {
                        val newChat = ChatHistory(title = prompt, messages = chatHistory.toList())
                        currentChatId = chatHistoryDao.insert(newChat)
                    } else {
                        val existingChat = chatHistoryDao.getChatHistoryById(id)
                        if (existingChat != null) {
                            chatHistoryDao.update(existingChat.copy(messages = chatHistory.toList()))
                        }
                    }

                } ?: run {
                     _uiState.value = UiState.Error("Model not initialized.")
                }
            } catch (e: Exception) {
                _uiState.value = UiState.Error("Error generating response: ${e.message}")
            }
        }
    }

    fun newChat() {
        chatHistory.clear()
        currentChatId = null
        _uiState.value = UiState.Ready(chatHistory.toList())
    }

    fun loadChatHistory(id: Long) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val history = chatHistoryDao.getChatHistoryById(id)
                if (history != null) {
                    chatHistory = history.messages.toMutableList()
                    currentChatId = id
                    _uiState.value = UiState.Ready(chatHistory.toList())
                }
            } catch (e: Exception) {
                _uiState.value = UiState.Error("Error loading chat history: ${e.message}")
            }
        }
    }

    fun deleteChatHistory(id: Long) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            chatHistoryDao.delete(id)
            if (currentChatId == id) {
                newChat()
            }
        }
    }

    fun deleteAllChatHistory() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            chatHistoryDao.deleteAll()
            newChat()
        }
    }
}