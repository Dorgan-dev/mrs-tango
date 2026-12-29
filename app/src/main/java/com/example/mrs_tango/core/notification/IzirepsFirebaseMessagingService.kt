package com.example.mrs_tango.core.notification

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.mrs_tango.R
import com.example.mrs_tango.cashier.CashierActivity
import com.example.mrs_tango.customer.CustomerActivity
import com.example.mrs_tango.owner.OwnerActivity
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class IzirepsFirebaseMessagingService : FirebaseMessagingService() {

    companion object {
        const val EXTRA_OPEN_NOTIFICATION = "extra_open_notification"
        const val EXTRA_NOTIF_ID = "notification_id"
        const val EXTRA_NOTIF_TYPE = "type"
        const val EXTRA_NOTIF_REF_ID = "reference_id"
        const val EXTRA_NOTIF_REF_TYPE = "reference_type"
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        serviceScope.launch {
            FcmTokenManager.saveTokenForCurrentUser(applicationContext, token)
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)

        val data = message.data
        val prefs = getSharedPreferences("user_pref", Context.MODE_PRIVATE)
        val loggedInUserId = prefs.getString("user_id", "").orEmpty()
        val targetUserId = data["user_id"].orEmpty()

        // Abaikan jika user sudah logout atau notifikasi bukan untuk akun yang sedang login
        if (loggedInUserId.isBlank()) return
        if (targetUserId.isNotBlank() && targetUserId != loggedInUserId) return

        val title = data["title"]?.takeIf { it.isNotBlank() }
            ?: message.notification?.title
            ?: "Notifikasi Izireps"
        val body = data["body"]?.takeIf { it.isNotBlank() }
            ?: message.notification?.body
            ?: return
        val type = data["type"].orEmpty().ifBlank { "general" }
        val role = data["role"].orEmpty().ifBlank {
            prefs.getString("user_role", "customer").orEmpty()
        }
        val notifId = data["notification_id"].orEmpty()
        val refId = data["reference_id"].orEmpty()
        val refType = data["reference_type"].orEmpty()

        if (InAppNotificationBus.isAppInForeground) {
            InAppNotificationBus.emit(
                InAppNotificationEvent(
                    notificationId = notifId,
                    userId = targetUserId.ifBlank { loggedInUserId },
                    role = role,
                    type = type,
                    title = title,
                    body = body,
                    referenceId = refId,
                    referenceType = refType
                )
            )
        } else {
            showSystemNotification(
                role = role,
                type = type,
                title = title,
                body = body,
                notifId = notifId,
                refId = refId,
                refType = refType
            )
        }
    }

    private fun showSystemNotification(
        role: String,
        type: String,
        title: String,
        body: String,
        notifId: String,
        refId: String,
        refType: String
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        NotificationChannelHelper.createChannels(this)
        val channelId = NotificationChannelHelper.resolveChannelId(type)

        val targetActivity = when (role.lowercase()) {
            "owner" -> OwnerActivity::class.java
            "cashier", "kasir" -> CashierActivity::class.java
            else -> CustomerActivity::class.java
        }

        val intent = Intent(this, targetActivity).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_NOTIFICATION, true)
            putExtra(EXTRA_NOTIF_ID, notifId)
            putExtra(EXTRA_NOTIF_TYPE, type)
            putExtra(EXTRA_NOTIF_REF_ID, refId)
            putExtra(EXTRA_NOTIF_REF_TYPE, refType)
        }

        val requestCode = (notifId.ifBlank { "${type}_${System.currentTimeMillis()}" }).hashCode()
        val pendingIntent = PendingIntent.getActivity(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_notification) // sesuaikan jika nama drawable lonceng berbeda
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(this).notify(requestCode, notification)
    }
}