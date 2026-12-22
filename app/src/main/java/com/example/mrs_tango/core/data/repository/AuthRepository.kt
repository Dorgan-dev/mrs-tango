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
                val existing = SupabaseClient.client
                    .from("users")
                    .select {
                        filter { eq("email", user.email) }
                    }
                    .decodeSingleOrNull<UserModel>()

                if (existing != null) {
                    return@withContext Result.Error("Email sudah terdaftar")
                }

                // 1. Buat DTO Request untuk insert tanpa membawa properti 'id'
                val req = CreateCustomerRequest(
                    name = user.name,
                    email = user.email,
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

                // 2. Insert menggunakan DTO request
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
                val user = SupabaseClient.client // 1. Cari user berdasarkan email
                    .from("users")
                    .select {
                        filter {
                            eq("email", emailInput)
                            exact("deleted_at", null) // Wajib agar hanya membaca akun yang belum dihapus
                        }
                    }
                    .decodeSingleOrNull<UserModel>()

                if (user == null || user.password != passwordInput) { // 3. Validasi kecocokan password (plain text sementara)
                    return@withContext Result.Error("Email atau Password salah")
                }

                if (user.isActive == 0) { // 4. Validasi status akun aktif (opsional tapi disarankan)
                    return@withContext Result.Error("Akun Anda dinonaktifkan. Hubungi Owner.")
                }

                Result.Success(user) // 5. Kembalikan objek UserModel lengkap (termasuk informasi role)

            } catch (e: Exception) {
                Result.Error(e.message ?: "Terjadi kesalahan saat menghubungi server")
            }
        }
    }
}