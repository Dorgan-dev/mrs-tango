package com.example.mrs_tango.core.data.model

import java.util.Calendar
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ScheduleDeviceRow(
    val id: String,
    val name: String = "",
    @SerialName("consol_type")
    val consolType: String = "",
    val status: String = "available",
    @SerialName("device_rates")
    val rates: List<DeviceRateModel> = emptyList()
) {
    /** Harga tarif per jam yang sedang aktif saat ini */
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

    /** Label status bahasa Indonesia agar ikut cocok saat dicari di kolom search */
    fun statusLabelId(): String = when (status.lowercase()) {
        "available" -> "tersedia"
        "in_use" -> "dipakai"
        "booked" -> "dibooking"
        "maintenance" -> "perbaikan"
        else -> status.lowercase()
    }
}

data class ScheduleFilterState(
    val searchQuery: String = "",
    val consoleType: String? = null, // null = Semua
    val status: String? = null,      // null = Semua
    val minPrice: Int? = null,
    val maxPrice: Int? = null
) {
    fun hasActiveFilters(): Boolean {
        return !consoleType.isNullOrBlank() ||
                !status.isNullOrBlank() ||
                minPrice != null ||
                maxPrice != null
    }
}

@Serializable
data class ScheduleBookingRow(
    val id: String = "",
    @SerialName("device_id")
    val deviceId: String = "",
    @SerialName("usage_date")
    val usageDate: String = "",
    @SerialName("start_time")
    val startTime: String = "",
    @SerialName("end_time")
    val endTime: String? = null,
    @SerialName("time_tipe")
    val timeType: String = "per_hour",
    @SerialName("duration_minutes")
    val durationMinutes: Int? = null,
    val status: String = "pending"
)

@Serializable
data class ScheduleSessionRow(
    val id: String = "",
    @SerialName("device_id")
    val deviceId: String = "",
    @SerialName("started_at")
    val startedAt: String? = null,
    @SerialName("planned_end_at")
    val plannedEndAt: String? = null,
    @SerialName("session_type")
    val sessionType: String = "per_hour",
    val status: String = "active"
)

enum class SlotStatus {
    AVAILABLE,
    PENDING,
    OCCUPIED,
    MAINTENANCE,
    PAST
}

data class ScheduleCell(
    val device: ScheduleDeviceRow,
    val hour: Int,
    val status: SlotStatus
)

data class ScheduleTimeRow(
    val hour: Int,
    val timeLabel: String,
    val cells: List<ScheduleCell>
)

data class ScheduleBoardData(
    val date: String,
    val devices: List<ScheduleDeviceRow>,
    val rows: List<ScheduleTimeRow>
)
