package com.example.mrs_tango.core.ui.chat

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.mrs_tango.core.data.model.ChatMessageModel
import com.example.mrs_tango.databinding.ItemChatMessageIncomingBinding
import com.example.mrs_tango.databinding.ItemChatMessageOutgoingBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ChatMessageAdapter(
    private val currentUserId: String,
    private val currentUserRole: String
) : ListAdapter<ChatMessageModel, RecyclerView.ViewHolder>(DiffCallback) {

    companion object {
        private const val VIEW_TYPE_OUTGOING = 1
        private const val VIEW_TYPE_INCOMING = 2
    }

    private val normalizedRole = currentUserRole.trim().lowercase().let {
        if (it == "kasir") "cashier" else it
    }

    private fun isOutgoingMessage(item: ChatMessageModel): Boolean {
        val msgRole = item.senderRole.trim().lowercase().let {
            if (it == "kasir") "cashier" else it
        }
        return item.senderId == currentUserId ||
                (normalizedRole == "cashier" && msgRole == "cashier")
    }

    override fun getItemViewType(position: Int): Int {
        return if (isOutgoingMessage(getItem(position))) {
            VIEW_TYPE_OUTGOING
        } else {
            VIEW_TYPE_INCOMING
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == VIEW_TYPE_OUTGOING) {
            OutgoingViewHolder(ItemChatMessageOutgoingBinding.inflate(inflater, parent, false))
        } else {
            IncomingViewHolder(ItemChatMessageIncomingBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val item = getItem(position)
        when (holder) {
            is OutgoingViewHolder -> holder.bind(item, currentUserId)
            is IncomingViewHolder -> holder.bind(item)
        }
    }

    class OutgoingViewHolder(
        private val binding: ItemChatMessageOutgoingBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: ChatMessageModel, currentUserId: String) {
            // Tampilkan nama kasir jika dibalas oleh kasir shift lain
            if (item.senderId != currentUserId && item.senderName.isNotBlank()) {
                binding.tvOutgoingSender.visibility = View.VISIBLE
                binding.tvOutgoingSender.text = item.senderName
            } else {
                binding.tvOutgoingSender.visibility = View.GONE
            }

            binding.tvOutgoingMessage.text = item.message
            val timeStr = formatBubbleTime(item.createdAt)
            val statusStr = if (item.isRead) "Dibaca" else "Terkirim"
            binding.tvOutgoingMeta.text = if (timeStr.isNotEmpty()) "$timeStr • $statusStr" else statusStr
        }
    }

    class IncomingViewHolder(
        private val binding: ItemChatMessageIncomingBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: ChatMessageModel) {
            val roleLabel = when (item.senderRole.lowercase()) {
                "owner" -> "Owner"
                "cashier", "kasir" -> "Kasir"
                else -> "Customer"
            }
            val senderLabel = if (item.senderName.isNotBlank()) {
                "${item.senderName} • $roleLabel"
            } else {
                roleLabel
            }
            binding.tvIncomingSender.text = senderLabel
            binding.tvIncomingMessage.text = item.message
            binding.tvIncomingTime.text = formatBubbleTime(item.createdAt)
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<ChatMessageModel>() {
        override fun areItemsTheSame(
            oldItem: ChatMessageModel,
            newItem: ChatMessageModel
        ): Boolean = oldItem.id == newItem.id

        override fun areContentsTheSame(
            oldItem: ChatMessageModel,
            newItem: ChatMessageModel
        ): Boolean = oldItem == newItem
    }
}

private fun formatBubbleTime(rawIso: String): String {
    if (rawIso.isBlank()) return ""
    val normalized = rawIso.trim()
        .replace(Regex("\\.\\d+"), "")
        .replace("Z", "+0000")
        .replace(Regex("([+-]\\d{2}):(\\d{2})$"), "$1$2")
    val ts = runCatching {
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US).parse(normalized)?.time
    }.getOrNull() ?: return ""
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ts))
}