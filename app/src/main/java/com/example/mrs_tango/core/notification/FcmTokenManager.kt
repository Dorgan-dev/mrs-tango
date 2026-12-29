package com.example.mrs_tango.core.notification

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings
import android.util.Log
import com.example.mrs_tango.core.data.remote.SupabaseClient
import com.google.firebase.messaging.FirebaseMessaging
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.coroutines.resume

@Serializable
private data class UpsertFcmTokenRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("fcm_token")
    val fcmToken: String,
    @SerialName("device_id")
    val deviceId: String,
    val platform: String = "android",
    @SerialName("updated_at")
    val updatedAt: String
)

@Serializable
private data class NotifIdRow(val id: String)

object FcmTokenManager {

    private const val TAG = "FcmTokenManager"

    /** Sinkronkan token FCM device saat ini ke user yang sedang login */
    suspend fun syncCurrentUserToken(context: Context) {
        val prefs = context.getSharedPreferences("user_pref", Context.MODE_PRIVATE)
        val userId = prefs.getString("user_id", "").orEmpty()
        if (userId.isBlank()) return

        val token = fetchCurrentToken() ?: return
        upsertToken(context, userId, token)
    }

    /** Dipanggil dari FirebaseMessagingService.onNewToken() */
    suspend fun saveTokenForCurrentUser(context: Context, token: String) {
        val prefs = context.getSharedPreferences("user_pref", Context.MODE_PRIVATE)
        val userId = prefs.getString("user_id", "").orEmpty()
        if (userId.isBlank() || token.isBlank()) return

        upsertToken(context, userId, token)
    }

    /** Wajib dipanggil sebelum clear SharedPreferences saat logout / soft-delete */
    suspend fun removeCurrentDeviceToken(context: Context) {
        val token = fetchCurrentToken() ?: return
        withContext(Dispatchers.IO) {
            runCatching {
                SupabaseClient.client.from("user_fcm_tokens").delete {
                    filter {
                        eq("fcm_token", token)
                    }
                }
            }.onFailure { e ->
                Log.w(TAG, "Gagal menghapus token FCM saat logout: ${e.message}")
            }
        }
    }

    /** Hitung jumlah notifikasi belum dibaca untuk badge lonceng */
    suspend fun fetchUnreadCount(userId: String): Int {
        if (userId.isBlank()) return 0
        return withContext(Dispatchers.IO) {
            runCatching {
                SupabaseClient.client.from("notifications")
                    .select(columns = Columns.raw("id")) {
                        filter {
                            eq("user_id", userId)
                            eq("is_read", false)
                        }
                    }
                    .decodeList<NotifIdRow>()
                    .size
            }.getOrDefault(0)
        }
    }

    private suspend fun upsertToken(context: Context, userId: String, token: String) {
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = UpsertFcmTokenRequest(
                    userId = userId,
                    fcmToken = token,
                    deviceId = getDeviceId(context),
                    platform = "android",
                    updatedAt = nowUtcIso()
                )
                SupabaseClient.client.from("user_fcm_tokens").upsert(payload) {
                    onConflict = "fcm_token"
                }
            }.onFailure { e ->
                Log.e(TAG, "Gagal upsert token FCM: ${e.message}", e)
            }
        }
    }

    private suspend fun fetchCurrentToken(): String? = suspendCancellableCoroutine { cont ->
        FirebaseMessaging.getInstance().token
            .addOnSuccessListener { token ->
                if (cont.isActive) cont.resume(token?.takeIf { it.isNotBlank() })
            }
            .addOnFailureListener { e ->
                Log.w(TAG, "Gagal mengambil token FCM: ${e.message}")
                if (cont.isActive) cont.resume(null)
            }
    }

    @SuppressLint("HardwareIds")
    private fun getDeviceId(context: Context): String {
        return runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull().orEmpty().ifBlank { "android_device" }
    }

    private fun nowUtcIso(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date())
    }
}