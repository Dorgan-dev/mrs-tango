package com.example.mrs_tango.core.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class TransactionCashierSummary(
    @SerialName("full_name")
    val fullName: String = "Kasir"
)

@Serializable
data class TransactionReportModel(
    val id: String,
    @SerialName("cashier_id")
    val cashierId: String? = null,
    @SerialName("payment_method")
    val paymentMethod: String = "cash", // "cash" | "qris"
    @SerialName("total_amount")
    val totalAmount: Int = 0,
    val status: String = "paid", // "paid" | "pending" | "cancelled"
    @SerialName("created_at")
    val createdAt: String = "",
    @SerialName("users")
    val cashier: TransactionCashierSummary? = null
)

@Serializable
data class UserProfileModel(
    val id: String? = null,
    val name: String? = null,
    val email: String? = null,
    val avatar: String? = null,
    val role: String? = null,
    @SerialName("google_id")
    val googleId: String? = null,
    @SerialName("password_set")
    val passwordSet: Int? = null,
    @SerialName("is_active")
    val isActive: Int? = null,
    @SerialName("updated_at")
    val updatedAt: String? = null,
    @SerialName("created_at")
    val createdAt: String? = null,
    val gender: String? = null,
    @SerialName("birth_date")
    val birthDate: String? = null,
    val password: String? = null,
    val phone: String? = null
) {
    val isActiveBool: Boolean get() = isActive == 1
}

@Serializable
data class StoreSettingModel(
    val key: String,
    val value: String
)

data class StoreSettingsForm(
    val storeName: String = "",
    val storeAddress: String = "",
    val storePhone: String = "",
    val qrisMerchantName: String = "",
    val qrisImageUrl: String = "",
    val qrisPayload: String = ""
)