package com.example.mrs_tango.core.data.repository

import android.util.Log
import com.example.mrs_tango.core.data.model.MarkNotificationReadRequest
import com.example.mrs_tango.core.data.model.NotificationModel
import com.example.mrs_tango.core.data.remote.SupabaseClient
import com.example.mrs_tango.core.utils.Result
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class NotificationRepository {

    companion object {
        private const val TAG = "NotificationRepo"
    }

    suspend fun getNotifications(
        userId: String,
        limit: Int = 50
    ): Result<List<NotificationModel>> {
        if (userId.isBlank()) {
            return Result.Error("Sesi login tidak ditemukan.")
        }
        return withContext(Dispatchers.IO) {
            try {
                val items = SupabaseClient.client.from("notifications")
                    .select {
                        filter {
                            eq("user_id", userId)
                        }
                        order(column = "created_at", order = Order.DESCENDING)
                        limit(limit.toLong())
                    }
                    .decodeList<NotificationModel>()

                Result.Success(items)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal getNotifications: ${e.message}", e)
                Result.Error(e.message ?: "Gagal memuat daftar notifikasi.")
            }
        }
    }

    suspend fun markAsRead(notificationId: String, userId: String): Result<Boolean> {
        if (notificationId.isBlank() || userId.isBlank()) {
            return Result.Success(false)
        }
        return withContext(Dispatchers.IO) {
            try {
                SupabaseClient.client.from("notifications")
                    .update(MarkNotificationReadRequest(isRead = true, readAt = nowUtcIso())) {
                        filter {
                            eq("id", notificationId)
                            eq("user_id", userId)
                            eq("is_read", false)
                        }
                    }
                Result.Success(true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal markAsRead ($notificationId): ${e.message}", e)
                Result.Error(e.message ?: "Gagal menandai notifikasi dibaca.")
            }
        }
    }

    suspend fun markAllAsRead(userId: String): Result<Boolean> {
        if (userId.isBlank()) {
            return Result.Error("Sesi login tidak ditemukan.")
        }
        return withContext(Dispatchers.IO) {
            try {
                SupabaseClient.client.from("notifications")
                    .update(MarkNotificationReadRequest(isRead = true, readAt = nowUtcIso())) {
                        filter {
                            eq("user_id", userId)
                            eq("is_read", false)
                        }
                    }
                Result.Success(true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal markAllAsRead: ${e.message}", e)
                Result.Error(e.message ?: "Gagal menandai semua notifikasi dibaca.")
            }
        }
    }

    private fun nowUtcIso(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date())
    }
}