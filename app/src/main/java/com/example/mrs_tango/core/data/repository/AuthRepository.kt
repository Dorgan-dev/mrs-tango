package com.example.mrs_tango.core.data.repository

import com.example.mrs_tango.core.data.model.CreateCustomerRequest
import com.example.mrs_tango.core.data.model.UserModel
import com.example.mrs_tango.core.data.remote.SupabaseClient
import com.example.mrs_tango.core.utils.Result
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AuthRepository {
    suspend fun registerCustomer(user: UserModel): Result<UserModel> {
        return withContext(Dispatchers.IO) {
            try {
                val normalizedEmail = user.email.trim().lowercase()
                val existing = SupabaseClient.client
                    .from("users")
                    .select {
                        filter {
                            ilike("email", normalizedEmail)
                            exact("deleted_at", null)
                        }
                    }
                    .decodeSingleOrNull<UserModel>()

                if (existing != null) {
                    return@withContext Result.Error("Email sudah terdaftar")
                }

                val req = CreateCustomerRequest(
                    name = user.name,
                    email = normalizedEmail,
                    avatar = user.avatar,
                    role = "customer",
                    googleId = user.googleId,
                    passwordSet = 1,
                    isActive = 1,
                    gender = user.gender,
                    birthDate = user.birthDate,
                    password = user.password,
                    phone = user.phone
                )

                val result = SupabaseClient.client
                    .from("users")
                    .insert(req) {
                        select()
                    }
                    .decodeSingle<UserModel>()

                Result.Success(result)
            } catch (e: Exception) {
                Result.Error(e.message ?: "Terjadi kesalahan saat menghubungi server")
            }
        }
    }

    suspend fun loginUser(emailInput: String, passwordInput: String): Result<UserModel> {
        return withContext(Dispatchers.IO) {
            try {
                val normalizedEmail = emailInput.trim().lowercase()
                val user = SupabaseClient.client
                    .from("users")
                    .select {
                        filter {
                            ilike("email", normalizedEmail)
                            exact("deleted_at", null)
                        }
                    }
                    .decodeSingleOrNull<UserModel>()
                    ?: return@withContext Result.Error("Email atau Password salah")

                if (user.isActive == 0) {
                    return@withContext Result.Error("Akun Anda dinonaktifkan. Hubungi Owner.")
                }

                // Opsi A (Strict): akun murni Google tidak memiliki password lokal
                if (user.authProvider == "google" || user.password.isNullOrBlank()) {
                    return@withContext Result.Error(
                        "Akun ini terdaftar menggunakan Google. Silakan masuk menggunakan tombol Google."
                    )
                }

                if (user.password != passwordInput) {
                    return@withContext Result.Error("Email atau Password salah")
                }

                Result.Success(user)
            } catch (e: Exception) {
                Result.Error(e.message ?: "Terjadi kesalahan saat menghubungi server")
            }
        }
    }
}