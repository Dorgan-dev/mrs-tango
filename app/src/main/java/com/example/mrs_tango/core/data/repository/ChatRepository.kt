package com.example.mrs_tango.core.data.repository

import android.util.Log
import com.example.mrs_tango.core.data.model.ChatContactModel
import com.example.mrs_tango.core.data.model.ChatMessageModel
import com.example.mrs_tango.core.data.model.ChatRoomSummaryModel
import com.example.mrs_tango.core.data.model.SendChatMessageRequest
import com.example.mrs_tango.core.data.remote.SupabaseClient
import com.example.mrs_tango.core.utils.Result
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class ChatRepository {

    companion object {
        private const val TAG = "ChatRepository"
    }

    suspend fun getOrCreateCustomerRoom(customerId: String): Result<String> {
        if (customerId.isBlank()) return Result.Error("Sesi login tidak ditemukan.")
        return withContext(Dispatchers.IO) {
            try {
                val roomId = SupabaseClient.client.postgrest.rpc(
                    function = "get_or_create_customer_chat_room",
                    parameters = buildJsonObject {
                        put("p_customer_id", customerId)
                    }
                ).decodeAs<String>()
                Result.Success(roomId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal getOrCreateCustomerRoom: ${e.message}", e)
                Result.Error(e.message ?: "Gagal membuka ruang chat.")
            }
        }
    }

    suspend fun getOrCreateOwnerCashierRoom(
        ownerId: String,
        cashierId: String
    ): Result<String> {
        if (ownerId.isBlank() || cashierId.isBlank()) {
            return Result.Error("Data peserta chat tidak lengkap.")
        }
        return withContext(Dispatchers.IO) {
            try {
                val roomId = SupabaseClient.client.postgrest.rpc(
                    function = "get_or_create_owner_cashier_room",
                    parameters = buildJsonObject {
                        put("p_owner_id", ownerId)
                        put("p_cashier_id", cashierId)
                    }
                ).decodeAs<String>()
                Result.Success(roomId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal getOrCreateOwnerCashierRoom: ${e.message}", e)
                Result.Error(e.message ?: "Gagal membuka ruang chat.")
            }
        }
    }

    suspend fun getChatRoomsForUser(userId: String): Result<List<ChatRoomSummaryModel>> {
        if (userId.isBlank()) return Result.Error("Sesi login tidak ditemukan.")
        return withContext(Dispatchers.IO) {
            try {
                val rooms = SupabaseClient.client.postgrest.rpc(
                    function = "get_chat_rooms_for_user",
                    parameters = buildJsonObject {
                        put("p_user_id", userId)
                    }
                ).decodeList<ChatRoomSummaryModel>()
                Result.Success(rooms)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal getChatRoomsForUser: ${e.message}", e)
                Result.Error(e.message ?: "Gagal memuat daftar chat.")
            }
        }
    }

    suspend fun getAvailableContacts(currentUserRole: String): Result<List<ChatContactModel>> {
        val role = currentUserRole.trim().lowercase().let { if (it == "kasir") "cashier" else it }
        if (role != "owner" && role != "cashier") {
            return Result.Success(emptyList())
        }
        return withContext(Dispatchers.IO) {
            try {
                val contacts = SupabaseClient.client.from("users")
                    .select(columns = Columns.raw("id, name, email, role, avatar")) {
                        filter {
                            eq("is_active", 1)
                            exact("deleted_at", null)
                            if (role == "owner") {
                                ilike("role", "cashier")
                            } else {
                                or {
                                    ilike("role", "owner")
                                    ilike("role", "customer")
                                }
                            }
                        }
                        order(column = "name", order = Order.ASCENDING)
                    }
                    .decodeList<ChatContactModel>()
                Result.Success(contacts)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal getAvailableContacts: ${e.message}", e)
                Result.Error(e.message ?: "Gagal memuat daftar kontak.")
            }
        }
    }

    suspend fun getMessages(roomId: String, limit: Int = 200): Result<List<ChatMessageModel>> {
        if (roomId.isBlank()) return Result.Error("ID ruang chat tidak ditemukan.")
        return withContext(Dispatchers.IO) {
            try {
                val rows = SupabaseClient.client.from("chat_messages")
                    .select {
                        filter {
                            eq("room_id", roomId)
                        }
                        order(column = "created_at", order = Order.ASCENDING)
                        limit(limit.toLong())
                    }
                    .decodeList<ChatMessageModel>()
                Result.Success(rows)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal getMessages: ${e.message}", e)
                Result.Error(e.message ?: "Gagal memuat pesan.")
            }
        }
    }

    suspend fun sendMessage(
        roomId: String,
        senderId: String,
        text: String
    ): Result<ChatMessageModel> {
        val cleanText = text.trim()
        if (roomId.isBlank() || senderId.isBlank()) {
            return Result.Error("Sesi atau ruang chat tidak valid.")
        }
        if (cleanText.isEmpty()) {
            return Result.Error("Pesan tidak boleh kosong.")
        }
        return withContext(Dispatchers.IO) {
            try {
                val inserted = SupabaseClient.client.from("chat_messages")
                    .insert(
                        SendChatMessageRequest(
                            roomId = roomId,
                            senderId = senderId,
                            message = cleanText
                        )
                    ) {
                        select()
                    }
                    .decodeSingle<ChatMessageModel>()
                Result.Success(inserted)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal sendMessage: ${e.message}", e)
                Result.Error(e.message ?: "Gagal mengirim pesan.")
            }
        }
    }

    suspend fun markRoomRead(roomId: String, userId: String) {
        if (roomId.isBlank() || userId.isBlank()) return
        withContext(Dispatchers.IO) {
            try {
                SupabaseClient.client.postgrest.rpc(
                    function = "mark_chat_room_read",
                    parameters = buildJsonObject {
                        put("p_room_id", roomId)
                        put("p_user_id", userId)
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Gagal markRoomRead: ${e.message}")
            }
        }
    }

    suspend fun fetchUnreadChatCount(userId: String): Int {
        if (userId.isBlank()) return 0
        return withContext(Dispatchers.IO) {
            try {
                SupabaseClient.client.postgrest.rpc(
                    function = "get_unread_chat_count",
                    parameters = buildJsonObject {
                        put("p_user_id", userId)
                    }
                ).decodeAs<Int>()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Gagal fetchUnreadChatCount: ${e.message}")
                0
            }
        }
    }
}