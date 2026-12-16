package com.example.mrs_tango.core.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

@Serializable
data class SessionDeviceWithRates(
    val id: String,
    val name: String? = "Unit PS",
    @SerialName("consol_type")
    val consolType: String? = null,
    val status: String? = "available",
    @SerialName("device_rates")
    val rates: List<DeviceRateModel> = emptyList()
) {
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
data class SessionBookingRef(
    val id: String,
    @SerialName("dp_amount")
    val dpAmount: Int? = 0,
    @SerialName("estimated_cost")
    val estimatedCost: Int? = null,
    @SerialName("duration_minutes")
    val durationMinutes: Int? = null,
    @SerialName("time_tipe")
    val timeTipe: String? = null
)

@Serializable
data class CashierSessionItem(
    val id: String,
    @SerialName("device_id")
    val deviceId: String,
    @SerialName("customer_id")
    val customerId: String? = null,
    @SerialName("booking_id")
    val bookingId: String? = null,
    @SerialName("cashier_id")
    val cashierId: String? = null,
    @SerialName("session_type")
    val sessionType: String = "per_hour", // "per_hour" atau "free_play"
    @SerialName("started_at")
    val startedAt: String = "",
    @SerialName("planned_end_at")
    val plannedEndAt: String? = null,
    @SerialName("ended_at")
    val endedAt: String? = null,
    @SerialName("duration_minutes")
    val durationMinutes: Int? = null,
    @SerialName("gaming_cost")
    val gamingCost: Int = 0,
    val status: String = "active",
    @SerialName("devices")
    val device: SessionDeviceWithRates? = null,
    @SerialName("customer")
    val customer: CashierBookingCustomer? = null,
    @SerialName("bookings")
    val booking: SessionBookingRef? = null
) {
    fun elapsedMinutesNow(): Int {
        val startMillis = parseSupabaseIsoToMillis(startedAt) ?: return 0
        val diff = ((System.currentTimeMillis() - startMillis) / 60_000L).toInt()
        return diff.coerceAtLeast(0)
    }

    fun remainingMinutesNow(): Int? {
        val endStr = plannedEndAt ?: return null
        val endMillis = parseSupabaseIsoToMillis(endStr) ?: return null
        return ((endMillis - System.currentTimeMillis()) / 60_000L).toInt()
    }

    fun estimatedCurrentGamingCost(): Int {
        if (sessionType == "per_hour" && gamingCost > 0) return gamingCost
        val hourlyRate = device?.getActiveHourlyRate() ?: 0
        if (hourlyRate <= 0) return gamingCost
        val elapsedMins = elapsedMinutesNow().coerceAtLeast(1)
        val billableHours = ((elapsedMins + 59) / 60).coerceAtLeast(1) // Pembulatan ke atas per jam
        return billableHours * hourlyRate
    }
}

fun parseSupabaseIsoToMillis(iso: String): Long? {
    if (iso.isBlank()) return null
    return try {
        // Normalisasi format "2026-12-16T12:30:00.123456+00:00" -> "2026-12-16T12:30:00" (UTC)
        val clean = iso.substringBefore(".").substringBefore("+").substringBefore("Z")
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        sdf.parse(clean)?.time
    } catch (_: Exception) {
        null
    }
}

// ==================== REQUEST DTOs ====================

@Serializable
data class StartSessionRequest(
    @SerialName("device_id")
    val deviceId: String,
    @SerialName("customer_id")
    val customerId: String? = null,
    @SerialName("booking_id")
    val bookingId: String? = null,
    @SerialName("cashier_id")
    val cashierId: String,
    @SerialName("session_type")
    val sessionType: String = "per_hour",
    @SerialName("started_at")
    val startedAt: String,
    @SerialName("planned_end_at")
    val plannedEndAt: String? = null,
    @SerialName("duration_minutes")
    val durationMinutes: Int? = null,
    @SerialName("gaming_cost")
    val gamingCost: Int = 0,
    val status: String = "active"
)

@Serializable
data class ExtendSessionRequest(
    @SerialName("planned_end_at")
    val plannedEndAt: String,
    @SerialName("duration_minutes")
    val durationMinutes: Int,
    @SerialName("gaming_cost")
    val gamingCost: Int
)

@Serializable
data class CancelSessionRequest(
    val status: String = "cancelled",
    @SerialName("ended_at")
    val endedAt: String
)

@Serializable
data class UpdateBookingStatusRequest(
    val status: String
)