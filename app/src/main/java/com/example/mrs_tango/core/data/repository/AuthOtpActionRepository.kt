package com.example.mrs_tango.core.data.repository

import android.util.Log
import com.example.mrs_tango.auth.PendingRegistration
import com.example.mrs_tango.core.data.remote.SupabaseClient
import com.example.mrs_tango.core.utils.Result
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
private data class InsertCustomerUserRequest(
    val name: String,
    val email: String,
    val gender: String,
    @SerialName("birth_date")
    val birthDate: String,
    val password: String,
    val role: String = "customer",
    @SerialName("password_set")
    val passwordSet: Int = 1,
    @SerialName("auth_provider")
    val authProvider: String = "email",
    @SerialName("is_active")
    val isActive: Int = 1
)

@Serializable
private data class UpdatePasswordRequest(
    val password: String,
    @SerialName("password_set")
    val passwordSet: Int = 1
)

@Serializable
private data class ActiveUserIdRow(val id: String)

@Serializable
private data class ActiveUserResetRow(
    val id: String,
    val password: String? = null,
    @SerialName("auth_provider")
    val authProvider: String = "email"
)

class AuthOtpActionRepository {

    companion object {
        private const val TAG = "AuthOtpActionRepo"
    }

    suspend fun completeVerifiedRegistration(data: PendingRegistration): Result<Boolean> {
        return withContext(Dispatchers.IO) {
            try {
                val normalizedEmail = data.email.trim().lowercase()

                val existing = SupabaseClient.client.from("users")
                    .select(columns = Columns.raw("id")) {
                        filter {
                            ilike("email", normalizedEmail)
                            exact("deleted_at", null)
                        }
                        limit(1)
                    }
                    .decodeList<ActiveUserIdRow>()

                if (existing.isNotEmpty()) {
                    return@withContext Result.Error("Email sudah terdaftar pada akun aktif.")
                }

                SupabaseClient.client.from("users").insert(
                    InsertCustomerUserRequest(
                        name = data.name.trim(),
                        email = normalizedEmail,
                        gender = data.gender,
                        birthDate = data.birthDate,
                        password = transformPasswordForStorage(data.password),
                        role = "customer",
                        passwordSet = 1,
                        authProvider = "email",
                        isActive = 1
                    )
                )

                Result.Success(true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal completeVerifiedRegistration: ${e.message}", e)
                Result.Error(e.message ?: "Gagal menyimpan data pendaftaran.")
            }
        }
    }

    suspend fun updatePasswordByEmail(email: String, newPassword: String): Result<Boolean> {
        return withContext(Dispatchers.IO) {
            try {
                val normalizedEmail = email.trim().lowercase()

                val targetUser = SupabaseClient.client.from("users")
                    .select(columns = Columns.raw("id, password, auth_provider")) {
                        filter {
                            ilike("email", normalizedEmail)
                            exact("deleted_at", null)
                            eq("is_active", 1)
                        }
                    }
                    .decodeSingleOrNull<ActiveUserResetRow>()
                    ?: return@withContext Result.Error("Akun aktif tidak ditemukan.")

                // Pengaman lapis kedua Opsi A (Strict)
                if (targetUser.authProvider == "google" || targetUser.password.isNullOrBlank()) {
                    return@withContext Result.Error(
                        "Akun ini terdaftar menggunakan Google. Silakan masuk menggunakan tombol Google."
                    )
                }

                SupabaseClient.client.from("users")
                    .update(
                        UpdatePasswordRequest(
                            password = transformPasswordForStorage(newPassword),
                            passwordSet = 1
                        )
                    ) {
                        filter {
                            eq("id", targetUser.id)
                            exact("deleted_at", null)
                        }
                    }

                Result.Success(true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal updatePasswordByEmail: ${e.message}", e)
                Result.Error(e.message ?: "Gagal memperbarui password.")
            }
        }
    }

    private fun transformPasswordForStorage(rawPassword: String): String {
        return rawPassword
    }

    suspend fun changePassword(
        userId: String,
        oldPassword: String,
        newPassword: String
    ): Result<Boolean> {
        return withContext(Dispatchers.IO) {
            try {
                val targetUser = SupabaseClient.client.from("users")
                    .select(columns = Columns.raw("id, password, auth_provider")) {
                        filter {
                            eq("id", userId)
                            exact("deleted_at", null)
                            eq("is_active", 1)
                        }
                    }
                    .decodeSingleOrNull<ActiveUserResetRow>()
                    ?: return@withContext Result.Error("Akun aktif tidak ditemukan.")

                // Pengaman Opsi A: akun Google murni tidak memiliki password lokal
                if (targetUser.authProvider == "google" || targetUser.password.isNullOrBlank()) {
                    return@withContext Result.Error(
                        "Akun ini terdaftar menggunakan Google dan tidak memiliki password lokal."
                    )
                }

                if (targetUser.password != transformPasswordForStorage(oldPassword)) {
                    return@withContext Result.Error("Password lama yang Anda masukkan salah.")
                }

                if (oldPassword == newPassword) {
                    return@withContext Result.Error("Password baru tidak boleh sama dengan password lama.")
                }

                SupabaseClient.client.from("users")
                    .update(
                        UpdatePasswordRequest(
                            password = transformPasswordForStorage(newPassword),
                            passwordSet = 1
                        )
                    ) {
                        filter {
                            eq("id", targetUser.id)
                            exact("deleted_at", null)
                        }
                    }

                Result.Success(true)
            } catch (e: kotlin.coroutines.cancellation.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal changePassword ($userId): ${e.message}", e)
                Result.Error(e.message ?: "Gagal mengubah password.")
            }
        }
    }
}