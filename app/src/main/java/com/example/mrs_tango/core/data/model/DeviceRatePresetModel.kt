package com.example.mrs_tango.core.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Baris mentah dari mobile.device_rates untuk dikelompokkan menjadi preset */
@Serializable
data class ExistingDeviceRateRow(
    val id: String = "",
    @SerialName("device_id")
    val deviceId: String = "",
    @SerialName("rate_name")
    val rateName: String = "",
    @SerialName("price_per_hour")
    val pricePerHour: Int = 0,
    @SerialName("effective_from")
    val effectiveFrom: String? = null,
    @SerialName("effective_until")
    val effectiveUntil: String? = null,
    @SerialName("is_active")
    val isActive: Boolean = true
) {
    /** Kunci unik untuk deduplikasi tarif yang identik lintas perangkat */
    fun signatureKey(): String {
        val normName = rateName.trim().lowercase()
        val normFrom = effectiveFrom?.trim()?.take(5).orEmpty()
        val normUntil = effectiveUntil?.trim()?.take(5).orEmpty()
        return "$normName|$pricePerHour|$normFrom|$normUntil"
    }
}

/** Model tampilan preset tarif unik */
data class RatePresetItem(
    val key: String,
    val rateName: String,
    val pricePerHour: Int,
    val effectiveFrom: String?,
    val effectiveUntil: String?,
    val usedByDeviceCount: Int,
    val alreadyExistsOnDevice: Boolean = false
) {
    fun formattedTimeRange(): String {
        val from = effectiveFrom?.take(5)
        val until = effectiveUntil?.take(5)
        return if (!from.isNullOrBlank() && !until.isNullOrBlank()) {
            "$from - $until"
        } else {
            "Berlaku semua jam"
        }
    }
}