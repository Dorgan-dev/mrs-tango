package com.example.mrs_tango.core.ui.chat

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.mrs_tango.core.data.model.ChatRoomSummaryModel
import com.example.mrs_tango.databinding.ItemChatRoomBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ChatListAdapter(
    private val onRoomClick: (ChatRoomSummaryModel) -> Unit
) : ListAdapter<ChatRoomSummaryModel, ChatListAdapter.ViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemChatRoomBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding, onRoomClick)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class ViewHolder(
        private val binding: ItemChatRoomBinding,
        private val onRoomClick: (ChatRoomSummaryModel) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: ChatRoomSummaryModel) {
            val name = item.partnerName.ifBlank { "Pengguna" }
            binding.tvChatPartnerName.text = name
            binding.tvChatAvatarInitial.text = name.first().uppercaseChar().toString()

            val roleStyle = resolveRoleStyle(item.partnerRole)
            binding.tvChatRoleBadge.text = roleStyle.label
            binding.tvChatRoleBadge.setTextColor(roleStyle.accent)
            binding.tvChatAvatarInitial.setTextColor(roleStyle.accent)
            binding.tvChatAvatarInitial.backgroundTintList = ColorStateList.valueOf(roleStyle.bg)

            val preview = when {
                item.lastMessage.isNullOrBlank() -> "Belum ada pesan"
                !item.lastSenderName.isNullOrBlank() && item.roomType == "customer_support" ->
                    "${item.lastSenderName}: ${item.lastMessage}"
                else -> item.lastMessage
            }
            binding.tvChatLastMessage.text = preview
            binding.tvChatLastMessage.setTypeface(
                null,
                if (item.unreadCount > 0) Typeface.BOLD else Typeface.NORMAL
            )

            binding.tvChatTime.text = formatShortTime(item.lastMessageAt)

            if (item.unreadCount > 0) {
                binding.tvChatUnreadBadge.visibility = View.VISIBLE
                binding.tvChatUnreadBadge.text =
                    if (item.unreadCount > 99) "99+" else item.unreadCount.toString()
                binding.cardChatRoom.strokeColor = Color.parseColor("#C5E1A5")
                binding.cardChatRoom.setCardBackgroundColor(Color.parseColor("#F1F8E9"))
            } else {
                binding.tvChatUnreadBadge.visibility = View.GONE
                binding.cardChatRoom.strokeColor = Color.parseColor("#E0E0E0")
                binding.cardChatRoom.setCardBackgroundColor(Color.WHITE)
            }

            binding.cardChatRoom.setOnClickListener { onRoomClick(item) }
        }

        private data class RoleStyle(val label: String, val accent: Int, val bg: Int)

        private fun resolveRoleStyle(role: String): RoleStyle = when (role.lowercase()) {
            "owner" -> RoleStyle(
                label = "Owner",
                accent = Color.parseColor("#4A148C"),
                bg = Color.parseColor("#F3E5F5")
            )
            "customer" -> RoleStyle(
                label = "Customer",
                accent = Color.parseColor("#1565C0"),
                bg = Color.parseColor("#E3F2FD")
            )
            else -> RoleStyle(
                label = "Kasir",
                accent = Color.parseColor("#1B5E20"),
                bg = Color.parseColor("#E8F5E9")
            )
        }

        private fun formatShortTime(rawIso: String?): String {
            if (rawIso.isNullOrBlank()) return ""
            val normalized = rawIso.trim()
                .replace(Regex("\\.\\d+"), "")
                .replace("Z", "+0000")
                .replace(Regex("([+-]\\d{2}):(\\d{2})$"), "$1$2")
            val ts = runCatching {
                SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US).parse(normalized)?.time
            }.getOrNull() ?: return ""

            val diffMs = (System.currentTimeMillis() - ts).coerceAtLeast(0L)
            return if (diffMs < 86_400_000L) {
                SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ts))
            } else {
                SimpleDateFormat("dd MMM", Locale("id", "ID")).format(Date(ts))
            }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<ChatRoomSummaryModel>() {
        override fun areItemsTheSame(
            oldItem: ChatRoomSummaryModel,
            newItem: ChatRoomSummaryModel
        ): Boolean = oldItem.roomId == newItem.roomId

        override fun areContentsTheSame(
            oldItem: ChatRoomSummaryModel,
            newItem: ChatRoomSummaryModel
        ): Boolean = oldItem == newItem
    }
}