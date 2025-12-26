package com.example.chatcircuit

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.view.View
import android.widget.Toast
import androidx.activity.addCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.ActionBarDrawerToggle
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.GravityCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.chatcircuit.databinding.ActivityMainBinding
import kotlinx.coroutines.launch
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val viewModel: MainViewModel by viewModels()
    private lateinit var chatAdapter: ChatAdapter
    private lateinit var chatHistoryAdapter: ChatHistoryAdapter

    private val speechRecognizerLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        result ->
        if (result.resultCode == RESULT_OK) {
            val data = result.data
            val spokenText: String? = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.let { results ->
                results[0]
            }
            binding.appBarMain.contentMain.promptInput.setText(spokenText)
        }
    }

    private val requestPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        isGranted: Boolean ->
        if (isGranted) {
            startSpeechToText()
        } else {
            Toast.makeText(this, "Permission to record audio is required for voice input.", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.appBarMain.toolbar)

        val toggle = ActionBarDrawerToggle(this, binding.drawerLayout, binding.appBarMain.toolbar, R.string.navigation_drawer_open, R.string.navigation_drawer_close)
        binding.drawerLayout.addDrawerListener(toggle)
        toggle.syncState()

        // Handle back button presses correctly
        onBackPressedDispatcher.addCallback(this, true) {
            if (binding.drawerLayout.isDrawerOpen(GravityCompat.START)) {
                binding.drawerLayout.closeDrawer(GravityCompat.START)
            } else {
                finish()
            }
        }

        setupNavDrawer()
        setupChatUi()
        observeViewModel()
    }

    private fun setupNavDrawer() {
        chatHistoryAdapter = ChatHistoryAdapter(
            onItemClicked = { chatHistory ->
                viewModel.loadChatHistory(chatHistory.id)
                binding.drawerLayout.closeDrawer(GravityCompat.START)
            },
            onDeleteClicked = { chatHistory ->
                showDeleteConfirmationDialog(chatHistory)
            }
        )

        binding.navView.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.chat_history_list).apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = chatHistoryAdapter
        }

        binding.navView.findViewById<View>(R.id.nav_new_chat).setOnClickListener {
            viewModel.newChat()
            binding.drawerLayout.closeDrawer(GravityCompat.START)
        }

        binding.navView.findViewById<View>(R.id.nav_clear_history).setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Clear All History")
                .setMessage("Are you sure you want to delete all chat sessions?")
                .setPositiveButton("Delete All") { _, _ ->
                    viewModel.deleteAllChatHistory()
                }
                .setNegativeButton("Cancel", null)
                .show()
            binding.drawerLayout.closeDrawer(GravityCompat.START)
        }
    }

    private fun setupChatUi() {
        binding.appBarMain.contentMain.sendPromptButton.setOnClickListener {
            val prompt = binding.appBarMain.contentMain.promptInput.text.toString()
            if (prompt.isNotEmpty()) {
                binding.appBarMain.contentMain.promptInput.text.clear()
                viewModel.generateResponse(prompt)
            }
        }

        binding.appBarMain.contentMain.voiceInputButton.setOnClickListener {
            when (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)) {
                PackageManager.PERMISSION_GRANTED -> startSpeechToText()
                else -> requestPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            viewModel.uiState.collect { state ->
                when (state) {
                    is UiState.Loading -> {
                        binding.appBarMain.contentMain.loadingText.visibility = View.VISIBLE
                        binding.appBarMain.contentMain.chatHistory.visibility = View.GONE
                        binding.appBarMain.contentMain.promptInput.isEnabled = false
                        binding.appBarMain.contentMain.sendPromptButton.isEnabled = false
                        binding.appBarMain.contentMain.voiceInputButton.isEnabled = false
                    }
                    is UiState.Ready -> {
                        binding.appBarMain.contentMain.loadingText.visibility = View.GONE
                        binding.appBarMain.contentMain.chatHistory.visibility = View.VISIBLE
                        binding.appBarMain.contentMain.promptInput.isEnabled = true
                        binding.appBarMain.contentMain.sendPromptButton.isEnabled = true
                        binding.appBarMain.contentMain.voiceInputButton.isEnabled = true

                        chatAdapter = ChatAdapter(state.messages)
                        binding.appBarMain.contentMain.chatHistory.adapter = chatAdapter
                        binding.appBarMain.contentMain.chatHistory.layoutManager = LinearLayoutManager(this@MainActivity)
                        if (state.messages.isNotEmpty()) {
                            binding.appBarMain.contentMain.chatHistory.scrollToPosition(state.messages.size - 1)
                        }
                    }
                    is UiState.Error -> {
                        binding.appBarMain.contentMain.loadingText.text = state.message
                        binding.appBarMain.contentMain.loadingText.visibility = View.VISIBLE
                        binding.appBarMain.contentMain.chatHistory.visibility = View.GONE
                        binding.appBarMain.contentMain.promptInput.isEnabled = false
                        binding.appBarMain.contentMain.sendPromptButton.isEnabled = false
                        binding.appBarMain.contentMain.voiceInputButton.isEnabled = false
                    }
                }
            }
        }

        lifecycleScope.launch {
            viewModel.allChatHistory.collect {
                chatHistoryAdapter.submitList(it)
            }
        }
    }

    private fun showDeleteConfirmationDialog(chat: ChatHistory) {
        AlertDialog.Builder(this)
            .setTitle("Delete Chat")
            .setMessage("Are you sure you want to delete this chat session?")
            .setPositiveButton("Delete") { _, _ ->
                viewModel.deleteChatHistory(chat.id)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun startSpeechToText() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak now...")
        }
        try {
            speechRecognizerLauncher.launch(intent)
        } catch (e: Exception) {
            Toast.makeText(this, "Speech recognition is not available on this device.", Toast.LENGTH_SHORT).show()
        }
    }
}