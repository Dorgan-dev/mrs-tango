package com.example.mrs_tango.core.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class GoogleAuthRequest(
    @SerialName("id_token")
    val idToken: String
)

@Serializable
data class GoogleAuthUserDto(
    val id: String,
    val name: String = "",
    val email: String = "",
    val phone: String? = null,
    val gender: String? = null,
    @SerialName("birth_date")
    val birthDate: String? = null,
    val avatar: String? = null,
    val role: String = "customer",
    @SerialName("is_active")
    val isActive: Int = 1,
    @SerialName("auth_provider")
    val authProvider: String = "google",
    @SerialName("has_password")
    val hasPassword: Boolean = false
)

@Serializable
data class GoogleAuthResponse(
    val success: Boolean = false,
    val message: String = "",
    @SerialName("is_new_user")
    val isNewUser: Boolean = false,
    @SerialName("was_linked")
    val wasLinked: Boolean = false,
    val user: GoogleAuthUserDto? = null
)