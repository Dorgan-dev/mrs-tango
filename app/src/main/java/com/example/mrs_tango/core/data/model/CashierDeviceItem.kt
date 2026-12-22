package com.example.mrs_tango.core.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.Calendar

@Serializable
data class CashierDeviceItem(
    val id: String,
    val name: String = "",
    @SerialName("consol_type")
    val consolType: String = "",
    @SerialName("tv_name")
    val tvName: String? = null,
    val status: String = "available",
    @SerialName("device_images")
    val images: List<DeviceImageModel> = emptyList(),
    @SerialName("device_rates")
    val rates: List<DeviceRateModel> = emptyList(),
    @SerialName("device_games")
    val deviceGames: List<DeviceGameLink> = emptyList()
) {
    val installedGameCount: Int
        get() = deviceGames.size

    fun getPrimaryImageUrl(): String? {
        return images.firstOrNull { it.isPrimary }?.imageUrl
            ?: images.sortedBy { it.sortOrder }.firstOrNull()?.imageUrl
    }

    fun getActiveHourlyRate(): Int {
        val now = Calendar.getInstance()
        val nowMinutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val activeRates = rates.filter { it.isActive }
        val matched = activeRates.firstOrNull {
            it.effectiveFrom != null && it.effectiveUntil != null && it.isApplicableAt(nowMinutes)
        } ?: activeRates.firstOrNull { it.effectiveFrom == null && it.effectiveUntil == null }
        ?: activeRates.firstOrNull()
        return matched?.pricePerHour ?: 0
    }
}

@Serializable
data class DeviceStatusResult(
    val id: String,
    val status: String = ""
)