package com.example.mrs_tango.core.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// Dipakai untuk SELECT (membaca data dari mobile.users)
@Serializable
data class UserModel(
    val id: String = "",
    val name: String? = null,
    val email: String = "",
    val avatar: String? = null,
    val role: String = "customer",
    @SerialName("google_id")
    val googleId: String? = null,
    @SerialName("password_set")
    val passwordSet: Int = 0, // smallint di DB
    @SerialName("is_active")
    val isActive: Int = 1,    // smallint di DB: 1 = aktif, 0 = nonaktif
    @SerialName("updated_at")
    val updatedAt: String? = null,
    @SerialName("created_at")
    val createdAt: String? = null,
    val gender: String? = null,
    @SerialName("birth_date")
    val birthDate: String? = null,
    val password: String? = null,
    @SerialName("auth_provider")
    val authProvider: String = "email",
    @SerialName("google_sub")
    val googleSub: String? = null,
    val phone: String? = null
) {
    val isActiveBool: Boolean get() = isActive == 1
    val hasPassword: Boolean get() = !password.isNullOrBlank() && authProvider != "google"
}

typealias UserProfileModel = UserModel

// Dipakai khusus untuk INSERT customer baru (tanpa id, created_at, dsb)
@Serializable
data class CreateCustomerRequest(
    val name: String? = null,
    val email: String,
    val avatar: String? = null,
    val role: String = "customer",
    @SerialName("google_id")
    val googleId: String? = null,
    @SerialName("password_set")
    val passwordSet: Int = 1,
    @SerialName("is_active")
    val isActive: Int = 1,
    val gender: String? = null,
    @SerialName("birth_date")
    val birthDate: String? = null,
    val password: String? = null,
    val phone: String? = null,
    @SerialName("deleted_at")
    val deletedAt: String? = null)

// Dipakai khusus untuk UPDATE profil customer
@Serializable
data class UpdateUserProfileRequest(
    val name: String,
    val phone: String? = null,
    val avatar: String? = null
)

// Dipakai khusus untuk INSERT kasir baru (tanpa id & created_at, role dikunci "cashier")
@Serializable
data class CreateCashierRequest(
    val name: String,
    val email: String,
    val phone: String? = null,
    val password: String? = null,
    val role: String,
    @SerialName("password_set")
    val passwordSet: Int,
    @SerialName("is_active")
    val isActive: Int
)

// Dipakai khusus untuk UPDATE data kasir (role tetap dikunci "cashier")
@Serializable
data class UpdateCashierRequest(
    val name: String,
    val phone: String?,
    val password: String,
    val role: String,
    @SerialName("password_set")
    val passwordSet: Int,
    @SerialName("is_active")
    val isActive: Int
)

// Dipakai untuk toggle aktif/nonaktif
@Serializable
data class ToggleUserActiveRequest(
    @SerialName("is_active")
    val isActive: Int
)

@Serializable
data class SoftDeleteUserRequest(
    @SerialName("is_active")
    val isActive: Int = 0,
    @SerialName("deleted_at")
    val deletedAt: String
)