package com.example.mrs_tango.core.utils

import java.util.Locale

data class OperatingHoursConfig(
    val openTime: String = "10:00",
    val closeTime: String = "02:00",
    val cutoffMinutes: Int = 75,
    val isOpen: Boolean = true
)

sealed class BookingTimeValidationResult {
    data class Valid(
        val remainingMinutesUntilClose: Int,
        val maxHoursAllowed: Int
    ) : BookingTimeValidationResult()

    data class Invalid(
        val reason: String,
        val isStoreClosedTemporarily: Boolean = false
    ) : BookingTimeValidationResult()
}

object StoreOperatingHoursValidator {

    private const val MINUTES_PER_DAY = 1440

    fun parseToMinutes(timeStr: String): Int? {
        val parts = timeStr.trim().split(":")
        if (parts.size < 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    fun formatMinutes(totalMinutes: Int): String {
        val normalized = ((totalMinutes % MINUTES_PER_DAY) + MINUTES_PER_DAY) % MINUTES_PER_DAY
        return String.format(Locale.US, "%02d:%02d", normalized / 60, normalized % 60)
    }

    fun isOvernight(openTime: String, closeTime: String): Boolean {
        val openMin = parseToMinutes(openTime) ?: return false
        val closeMin = parseToMinutes(closeTime) ?: return false
        return closeMin <= openMin
    }

    /** Total menit operasional dalam 1 siklus buka -> tutup */
    fun operatingSpanMinutes(openTime: String, closeTime: String): Int {
        val openMin = parseToMinutes(openTime) ?: return 0
        val closeMin = parseToMinutes(closeTime) ?: return 0
        return if (closeMin > openMin) {
            closeMin - openMin
        } else {
            (closeMin + MINUTES_PER_DAY) - openMin
        }
    }

    /** Jam booking terakhir = closeTime - cutoffMinutes (mendukung lewat tengah malam) */
    fun getLastBookingTime(config: OperatingHoursConfig): String {
        val openMin = parseToMinutes(config.openTime) ?: return "--:--"
        val span = operatingSpanMinutes(config.openTime, config.closeTime)
        if (span <= config.cutoffMinutes) return "--:--"
        return formatMinutes(openMin + (span - config.cutoffMinutes))
    }

    /** Ringkasan singkat untuk banner UI Customer & Owner */
    fun buildScheduleSummary(config: OperatingHoursConfig): String {
        if (!config.isOpen) return "Toko sedang tutup sementara"
        val overnightTag = if (isOvernight(config.openTime, config.closeTime)) " (+1 hari)" else ""
        val lastBooking = getLastBookingTime(config)
        return "Buka ${config.openTime} – ${config.closeTime}$overnightTag • Booking terakhir $lastBooking"
    }

    /** Validasi konfigurasi saat Owner menyimpan jam operasional */
    fun validateOwnerConfig(config: OperatingHoursConfig): String? {
        val openMin = parseToMinutes(config.openTime) ?: return "Format jam buka tidak valid."
        val closeMin = parseToMinutes(config.closeTime) ?: return "Format jam tutup tidak valid."
        if (openMin == closeMin) return "Jam buka dan jam tutup tidak boleh sama."
        if (config.cutoffMinutes < 0 || config.cutoffMinutes > 240) {
            return "Batas booking sebelum tutup harus antara 0 hingga 240 menit."
        }
        val span = operatingSpanMinutes(config.openTime, config.closeTime)
        if (span < config.cutoffMinutes + 60) {
            return "Durasi jam buka terlalu singkat untuk batas booking ${config.cutoffMinutes} menit."
        }
        return null
    }

    /** Validasi pilihan jam mulai & durasi pada Form Booking Customer */
    fun validateBookingSelection(
        config: OperatingHoursConfig,
        startHour: Int,
        startMinute: Int,
        timeType: String,
        durationHours: Int
    ): BookingTimeValidationResult {
        if (!config.isOpen) {
            return BookingTimeValidationResult.Invalid(
                reason = "Toko sedang tutup sementara dan belum menerima booking.",
                isStoreClosedTemporarily = true
            )
        }

        val openMin = parseToMinutes(config.openTime)
            ?: return BookingTimeValidationResult.Invalid("Jam buka toko belum diatur dengan benar.")
        val span = operatingSpanMinutes(config.openTime, config.closeTime)
        if (span <= config.cutoffMinutes) {
            return BookingTimeValidationResult.Invalid("Pengaturan jam operasional toko tidak valid.")
        }

        val startMin = startHour * 60 + startMinute
        val startOffset = ((startMin - openMin) % MINUTES_PER_DAY + MINUTES_PER_DAY) % MINUTES_PER_DAY
        val lastOffset = span - config.cutoffMinutes
        val lastBookingStr = getLastBookingTime(config)

        if (startOffset >= span) {
            return BookingTimeValidationResult.Invalid(
                "Di luar jam operasional (${config.openTime} – ${config.closeTime})."
            )
        }

        if (startOffset > lastOffset) {
            return BookingTimeValidationResult.Invalid(
                "Booking terakhir pukul $lastBookingStr (${formatCutoffLabel(config.cutoffMinutes)} sebelum tutup ${config.closeTime})."
            )
        }

        val remainingMinutes = span - startOffset
        val maxHoursAllowed = (remainingMinutes / 60).coerceAtLeast(1)

        if (timeType == "per_hour") {
            val requestedMinutes = durationHours * 60
            if (requestedMinutes > remainingMinutes) {
                val startStr = String.format(Locale.US, "%02d:%02d", startHour, startMinute)
                return BookingTimeValidationResult.Invalid(
                    "Durasi $durationHours jam melebihi jam tutup (${config.closeTime}). Maksimal $maxHoursAllowed jam mulai pukul $startStr."
                )
            }
        }

        return BookingTimeValidationResult.Valid(
            remainingMinutesUntilClose = remainingMinutes,
            maxHoursAllowed = maxHoursAllowed
        )
    }

    private fun formatCutoffLabel(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h > 0 && m > 0 -> "$h jam $m menit"
            h > 0 -> "$h jam"
            else -> "$m menit"
        }
    }
}