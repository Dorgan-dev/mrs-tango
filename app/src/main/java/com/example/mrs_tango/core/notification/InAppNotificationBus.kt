package com.example.mrs_tango.core.notification

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

data class InAppNotificationEvent(
    val notificationId: String,
    val userId: String,
    val role: String,
    val type: String,
    val title: String,
    val body: String,
    val referenceId: String,
    val referenceType: String
)

object InAppNotificationBus {

    @Volatile
    var isAppInForeground: Boolean = false
    @Volatile
    var activeChatRoomId: String? = null

    private val _events = MutableSharedFlow<InAppNotificationEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<InAppNotificationEvent> = _events.asSharedFlow()

    fun emit(event: InAppNotificationEvent) {
        _events.tryEmit(event)
    }
}