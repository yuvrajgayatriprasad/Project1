package com.example.chatcircuit

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.chatcircuit.databinding.ItemChatHistoryBinding

class ChatHistoryAdapter(
    private val onItemClicked: (ChatHistory) -> Unit,
    private val onDeleteClicked: (ChatHistory) -> Unit
) : ListAdapter<ChatHistory, ChatHistoryAdapter.ChatHistoryViewHolder>(ChatHistoryDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ChatHistoryViewHolder {
        val binding = ItemChatHistoryBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ChatHistoryViewHolder(binding, onItemClicked, onDeleteClicked)
    }

    override fun onBindViewHolder(holder: ChatHistoryViewHolder, position: Int) {
        val chatHistory = getItem(position)
        holder.bind(chatHistory)
    }

    class ChatHistoryViewHolder(
        private val binding: ItemChatHistoryBinding,
        private val onItemClicked: (ChatHistory) -> Unit,
        private val onDeleteClicked: (ChatHistory) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(chatHistory: ChatHistory) {
            binding.chatHistoryTitle.text = chatHistory.title
            binding.root.setOnClickListener {
                onItemClicked(chatHistory)
            }
            binding.deleteChatButton.setOnClickListener {
                onDeleteClicked(chatHistory)
            }
        }
    }
}

class ChatHistoryDiffCallback : DiffUtil.ItemCallback<ChatHistory>() {
    override fun areItemsTheSame(oldItem: ChatHistory, newItem: ChatHistory):
            Boolean {
        return oldItem.id == newItem.id
    }

    override fun areContentsTheSame(oldItem: ChatHistory, newItem: ChatHistory):
            Boolean {
        return oldItem == newItem
    }
}