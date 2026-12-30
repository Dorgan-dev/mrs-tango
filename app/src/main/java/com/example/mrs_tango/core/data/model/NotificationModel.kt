package com.example.mrs_tango.core.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class NotificationModel(
    val id: String = "",
    @SerialName("user_id")
    val userId: String = "",
    val role: String = "",
    val type: String = "general",
    val title: String = "",
    val body: String = "",
    @SerialName("reference_id")
    val referenceId: String? = null,
    @SerialName("reference_type")
    val referenceType: String? = null,
    @SerialName("is_read")
    val isRead: Boolean = false,
    @SerialName("read_at")
    val readAt: String? = null,
    @SerialName("created_at")
    val createdAt: String = ""
)

@Serializable
data class MarkNotificationReadRequest(
    @SerialName("is_read")
    val isRead: Boolean = true,
    @SerialName("read_at")
    val readAt: String
)