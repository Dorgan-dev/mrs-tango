package com.example.mrs_tango.core.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ChatRoomSummaryModel(
    @SerialName("room_id")
    val roomId: String = "",
    @SerialName("room_type")
    val roomType: String = "",
    @SerialName("partner_id")
    val partnerId: String? = null,
    @SerialName("partner_name")
    val partnerName: String = "",
    @SerialName("partner_role")
    val partnerRole: String = "",
    @SerialName("partner_avatar")
    val partnerAvatar: String? = null,
    @SerialName("last_message")
    val lastMessage: String? = null,
    @SerialName("last_message_at")
    val lastMessageAt: String? = null,
    @SerialName("last_sender_name")
    val lastSenderName: String? = null,
    @SerialName("unread_count")
    val unreadCount: Int = 0
)

@Serializable
data class ChatMessageModel(
    val id: String = "",
    @SerialName("room_id")
    val roomId: String = "",
    @SerialName("sender_id")
    val senderId: String = "",
    @SerialName("sender_role")
    val senderRole: String = "",
    @SerialName("sender_name")
    val senderName: String = "",
    val message: String = "",
    @SerialName("is_read")
    val isRead: Boolean = false,
    @SerialName("read_at")
    val readAt: String? = null,
    @SerialName("created_at")
    val createdAt: String = ""
)

@Serializable
data class ChatContactModel(
    val id: String = "",
    val name: String? = null,
    val email: String = "",
    val role: String = "",
    val avatar: String? = null
) {
    val displayName: String
        get() = name?.trim()?.takeIf { it.isNotEmpty() }
            ?: email.ifBlank { "Pengguna" }

    val normalizedRole: String
        get() = when (role.trim().lowercase()) {
            "kasir" -> "cashier"
            else -> role.trim().lowercase()
        }
}

@Serializable
data class SendChatMessageRequest(
    @SerialName("room_id")
    val roomId: String,
    @SerialName("sender_id")
    val senderId: String,
    val message: String
)