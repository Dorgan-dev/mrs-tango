package com.example.mrs_tango.core.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class SettingModel(
    val id: String? = null,
    val key: String = "",
    val value: String? = null,
    val label: String? = null,
    @SerialName("created_at")
    val createdAt: String? = null
)

@Serializable
data class UpsertSettingRequest(
    val key: String,
    val value: String,
    val label: String? = null
)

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
    val qrisPayload: String = "",
    val openTime: String = "10:00",
    val closeTime: String = "02:00",
    val cutoffMinutes: Int = 75,
    val storeIsOpen: Boolean = true
) {
    fun toOperatingHoursConfig() = com.example.mrs_tango.core.utils.OperatingHoursConfig(
        openTime = openTime,
        closeTime = closeTime,
        cutoffMinutes = cutoffMinutes,
        isOpen = storeIsOpen
    )
}