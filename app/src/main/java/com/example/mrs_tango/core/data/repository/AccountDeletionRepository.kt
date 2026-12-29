package com.example.mrs_tango.core.data.repository

import android.util.Log
import com.example.mrs_tango.core.data.model.SoftDeleteUserRequest
import com.example.mrs_tango.core.data.remote.SupabaseClient
import com.example.mrs_tango.core.utils.Result
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Serializable
private data class UserAuthCheckRow(
    val id: String,
    val email: String = "",
    val role: String = "",
    val password: String? = null,
    @SerialName("auth_provider")
    val authProvider: String = "email",
    @SerialName("is_active")
    val isActive: Int = 1
)

@Serializable
private data class IdOnlyRow(val id: String)

class AccountDeletionRepository {

    companion object {
        private const val TAG = "AccountDeletionRepo"
    }

    suspend fun validateBeforeDelete(userId: String, inputPassword: String?): Result<String> {
        return withContext(Dispatchers.IO) {
            try {
                val user = SupabaseClient.client.from("users")
                    .select(columns = Columns.raw("id, email, role, password, auth_provider, is_active")) {
                        filter {
                            eq("id", userId)
                            exact("deleted_at", null)
                        }
                    }
                    .decodeSingleOrNull<UserAuthCheckRow>()
                    ?: return@withContext Result.Error("Akun tidak ditemukan atau sudah dihapus.")

                if (!user.role.equals("customer", ignoreCase = true)) {
                    return@withContext Result.Error("Hapus akun mandiri hanya untuk akun Customer.")
                }

                val requiresPassword =
                    user.authProvider != "google" && !user.password.isNullOrBlank()

                if (requiresPassword) {
                    val pwd = inputPassword.orEmpty()
                    if (pwd.isBlank()) {
                        return@withContext Result.Error("Password wajib diisi untuk konfirmasi.")
                    }
                    if (!verifyPasswordMatches(pwd, user.password!!)) {
                        return@withContext Result.Error("Password yang Anda masukkan salah.")
                    }
                }

                // Cek sesi bermain aktif milik customer (berlaku untuk akun email, google, maupun both)
                runCatching {
                    val activeSessions = SupabaseClient.client.from("play_sessions")
                        .select(columns = Columns.raw("id")) {
                            filter {
                                eq("customer_id", userId)
                                eq("status", "active")
                            }
                            limit(1)
                        }
                        .decodeList<IdOnlyRow>()

                    if (activeSessions.isNotEmpty()) {
                        return@withContext Result.Error(
                            "Akun tidak dapat dihapus karena masih ada sesi bermain yang sedang berlangsung."
                        )
                    }
                }

                Result.Success(user.email)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal validateBeforeDelete: ${e.message}", e)
                Result.Error(e.message ?: "Gagal memverifikasi data akun.")
            }
        }
    }

    /** Mengeksekusi soft delete pada mobile.users setelah OTP terverifikasi */
    suspend fun softDeleteCustomer(userId: String): Result<Boolean> {
        return withContext(Dispatchers.IO) {
            try {
                val nowIso = formatUtcIso(System.currentTimeMillis())
                SupabaseClient.client.from("users")
                    .update(SoftDeleteUserRequest(isActive = 0, deletedAt = nowIso)) {
                        filter {
                            eq("id", userId)
                            eq("role", "customer")
                            exact("deleted_at", null)
                        }
                    }
                Result.Success(true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal softDeleteCustomer ($userId): ${e.message}", e)
                Result.Error(e.message ?: "Gagal menghapus akun.")
            }
        }
    }

    private fun verifyPasswordMatches(inputPassword: String, storedPassword: String): Boolean {
        return inputPassword == storedPassword
    }

    private fun formatUtcIso(millis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date(millis))
    }
}