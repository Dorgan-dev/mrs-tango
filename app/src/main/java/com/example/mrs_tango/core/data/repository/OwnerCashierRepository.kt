package com.example.mrs_tango.core.data.repository

import android.util.Log
import com.example.mrs_tango.core.data.model.CreateCashierRequest
import com.example.mrs_tango.core.data.model.SoftDeleteUserRequest
import com.example.mrs_tango.core.data.model.ToggleUserActiveRequest
import com.example.mrs_tango.core.data.model.UpdateCashierRequest
import com.example.mrs_tango.core.data.model.UserProfileModel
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

class OwnerCashierRepository {

    companion object {
        private const val TAG = "OwnerCashierRepo"
        private const val ROLE_CASHIER = "cashier"
    }

    // Mengambil daftar kasir terbaru dari Supabase dan mengembalikannya dalam bentuk Result.
    suspend fun getCashiers(): Result<List<UserProfileModel>> = withContext(Dispatchers.IO) {
        try {
            val list = SupabaseClient.client.from("users")
                .select {
                    filter {
                        eq("role", ROLE_CASHIER)
                        exact("deleted_at", null)
                    }
                    order(column = "created_at", order = Order.DESCENDING)
                }
                .decodeList<UserProfileModel>()
            Result.Success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gagal getCashiers: ${e.message}", e)
            Result.Error(e.message ?: "Gagal memuat daftar kasir")
        }
    }

    // Menambahkan data kasir baru ke Supabase dan mengembalikan profil kasir yang tersimpan.
    suspend fun createCashier(
        name: String,
        email: String,
        phone: String?,
        password: String?,
        isActive: Boolean
    ): Result<UserProfileModel> = withContext(Dispatchers.IO) {
        try {
            val cleanPassword = password?.trim()?.ifEmpty { null }
            val payload = CreateCashierRequest(
                name = name.trim(),
                email = email.trim().lowercase(),
                phone = phone?.trim()?.ifEmpty { null },
                password = cleanPassword,
                role = ROLE_CASHIER,
                passwordSet = if (cleanPassword != null) 1 else 0,
                isActive = if (isActive) 1 else 0
            )

            val inserted = SupabaseClient.client.from("users")
                .insert(payload) { select() }
                .decodeSingle<UserProfileModel>()

            Result.Success(inserted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gagal createCashier: ${e.message}", e)
            val pesan = if (e.message?.contains("duplicate key", ignoreCase = true) == true) {
                "Email sudah terdaftar"
            } else {
                e.message ?: "Gagal menambahkan kasir"
            }
            Result.Error(pesan)
        }
    }

    // Memperbarui data kasir di Supabase berdasarkan ID dan mengembalikan status keberhasilan.
    suspend fun updateCashier(
        userId: String,
        name: String,
        phone: String?,
        password: String?,
        isActive: Boolean
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            val cleanPassword = password?.trim()?.ifEmpty { null }
            val payload = UpdateCashierRequest(
                name = name.trim(),
                phone = phone?.trim()?.ifEmpty { null },
                password = cleanPassword.orEmpty(),
                role = ROLE_CASHIER,
                passwordSet = if (cleanPassword != null) 1 else 0,
                isActive = if (isActive) 1 else 0
            )

            SupabaseClient.client.from("users").update(payload) {
                filter {
                    eq("id", userId)
                    eq("role", ROLE_CASHIER)
                }
            }
            Result.Success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gagal updateCashier ($userId): ${e.message}", e)
            Result.Error(e.message ?: "Gagal memperbarui data kasir")
        }
    }

    // Mengubah status aktif kasir di Supabase berdasarkan ID pengguna.
    suspend fun toggleActive(userId: String, isActive: Boolean): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            SupabaseClient.client.from("users")
                .update(ToggleUserActiveRequest(isActive = if (isActive) 1 else 0)) {
                    filter {
                        eq("id", userId)
                        eq("role", ROLE_CASHIER)
                    }
                }
            Result.Success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gagal toggleActive ($userId): ${e.message}", e)
            Result.Error(e.message ?: "Gagal mengubah status kasir")
        }
    }

    suspend fun softDeleteCashier(userId: String): Result<Boolean> {
        return withContext(Dispatchers.IO) {
            try {
                val nowIso = formatUtcIso(System.currentTimeMillis())
                SupabaseClient.client.from("users")
                    .update(SoftDeleteUserRequest(isActive = 0, deletedAt = nowIso)) {
                        filter {
                            eq("id", userId)
                            eq("role", "cashier")
                        }
                    }
                Result.Success(true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal softDeleteCashier ($userId): ${e.message}", e)
                Result.Error(e.message ?: "Gagal menghapus akun kasir")
            }
        }
    }

    private fun formatUtcIso(millis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date(millis))
    }
}