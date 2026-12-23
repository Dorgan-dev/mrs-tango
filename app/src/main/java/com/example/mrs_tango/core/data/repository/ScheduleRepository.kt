package com.example.mrs_tango.core.data.repository

import android.util.Log
import com.example.mrs_tango.core.data.model.*
import com.example.mrs_tango.core.data.remote.SupabaseClient
import com.example.mrs_tango.core.utils.Result
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class ScheduleRepository {

    companion object {
        private const val TAG = "ScheduleRepo"
        // Jam operasional default tabel jadwal (09:00 s/d 22:00)
        private const val DEFAULT_OPEN_HOUR = 9
        private const val DEFAULT_CLOSE_HOUR = 23
    }

    suspend fun getScheduleBoard(selectedDate: String): Result<ScheduleBoardData> {
        return withContext(Dispatchers.IO) {
            try {
                val devices = SupabaseClient.client.from("devices")
                    .select(columns = Columns.raw("id, name, consol_type, status, device_rates(*)")) {
                        order(column = "name", order = Order.ASCENDING)
                    }
                    .decodeList<ScheduleDeviceRow>()

                val bookings = SupabaseClient.client.from("bookings")
                    .select(
                        columns = Columns.raw(
                            "id, device_id, usage_date, start_time, end_time, time_tipe, duration_minutes, status"
                        )
                    ) {
                        filter { eq("usage_date", selectedDate) }
                    }
                    .decodeList<ScheduleBookingRow>()
                    .filter {
                        it.status.lowercase() !in setOf("cancelled", "canceled", "rejected", "expired", "completed")
                    }

                val todayStr = todayDateString()
                val isToday = selectedDate == todayStr
                val isPastDate = selectedDate < todayStr

                val activeSessions = if (isToday) {
                    SupabaseClient.client.from("play_sessions")
                        .select(
                            columns = Columns.raw(
                                "id, device_id, started_at, planned_end_at, session_type, status"
                            )
                        ) {
                            filter { eq("status", "active") }
                        }
                        .decodeList<ScheduleSessionRow>()
                } else {
                    emptyList()
                }

                val currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                val bookingsByDevice = bookings.groupBy { it.deviceId }
                val sessionsByDevice = activeSessions.groupBy { it.deviceId }

                val rows = (DEFAULT_OPEN_HOUR until DEFAULT_CLOSE_HOUR).map { hour ->
                    val label = String.format(Locale.US, "%02d:00", hour)
                    val cells = devices.map { device ->
                        val status = resolveSlotStatus(
                            device = device,
                            hour = hour,
                            isToday = isToday,
                            isPastDate = isPastDate,
                            currentHour = currentHour,
                            deviceBookings = bookingsByDevice[device.id].orEmpty(),
                            deviceSessions = sessionsByDevice[device.id].orEmpty()
                        )
                        ScheduleCell(
                            device = device,
                            hour = hour,
                            status = status
                        )
                    }
                    ScheduleTimeRow(
                        hour = hour,
                        timeLabel = label,
                        cells = cells
                    )
                }

                Result.Success(
                    ScheduleBoardData(
                        date = selectedDate,
                        devices = devices,
                        rows = rows
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal getScheduleBoard ($selectedDate): ${e.message}", e)
                Result.Error(e.message ?: "Gagal memuat jadwal perangkat")
            }
        }
    }

    private fun resolveSlotStatus(
        device: ScheduleDeviceRow,
        hour: Int,
        isToday: Boolean,
        isPastDate: Boolean,
        currentHour: Int,
        deviceBookings: List<ScheduleBookingRow>,
        deviceSessions: List<ScheduleSessionRow>
    ): SlotStatus {
        if (device.status.equals("maintenance", ignoreCase = true)) {
            return SlotStatus.MAINTENANCE
        }

        // Cek sesi main aktif hari ini (walk-in atau booking yang sudah mulai)
        if (isToday) {
            val hasActiveSession = deviceSessions.any { session ->
                val startH = parseIsoToLocalHour(session.startedAt) ?: currentHour
                val endH = if (session.sessionType.equals("free_play", true) || session.plannedEndAt.isNullOrBlank()) {
                    maxOf(currentHour + 1, startH + 1)
                } else {
                    parseIsoToLocalHour(session.plannedEndAt) ?: (startH + 1)
                }
                hour in startH until endH
            }
            if (hasActiveSession) return SlotStatus.OCCUPIED
        }

        // Cek booking pada tanggal terpilih
        var hasPending = false
        for (booking in deviceBookings) {
            val startH = parseSqlTimeHour(booking.startTime) ?: continue
            val endH = resolveBookingEndHour(booking, startH)
            val overlaps = if (endH > startH) {
                hour in startH until endH
            } else {
                hour == startH
            }

            if (overlaps) {
                val st = booking.status.lowercase()
                if (st in setOf("confirmed", "approved", "active", "in_use")) {
                    return SlotStatus.OCCUPIED
                }
                if (st in setOf("pending", "waiting_verification", "waiting_payment")) {
                    hasPending = true
                }
            }
        }
        if (hasPending) return SlotStatus.PENDING

        if (isPastDate || (isToday && hour < currentHour)) {
            return SlotStatus.PAST
        }

        return SlotStatus.AVAILABLE
    }

    private fun resolveBookingEndHour(booking: ScheduleBookingRow, startHour: Int): Int {
        val parsedEnd = parseSqlTimeHour(booking.endTime)
        if (parsedEnd != null && parsedEnd > startHour) return parsedEnd

        val mins = booking.durationMinutes
        if (mins != null && mins > 0) {
            val hours = ((mins + 59) / 60).coerceAtLeast(1)
            return (startHour + hours).coerceAtMost(24)
        }

        // Untuk booking Open Bill (free_play), blok minimal 2 jam dari jam mulai
        return (startHour + 2).coerceAtMost(24)
    }

    private fun parseSqlTimeHour(sqlTime: String?): Int? {
        if (sqlTime.isNullOrBlank()) return null
        return sqlTime.trim().split(":").firstOrNull()?.toIntOrNull()
    }

    private fun parseIsoToLocalHour(iso: String?): Int? {
        if (iso.isNullOrBlank()) return null
        val cleaned = iso.trim()
            .replace(Regex("\\.\\d+"), "")
            .replace("+00:00", "Z")
        val patterns = listOf("yyyy-MM-dd'T'HH:mm:ss'Z'", "yyyy-MM-dd'T'HH:mm:ss")
        for (pattern in patterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                    if (pattern.endsWith("'Z'")) timeZone = TimeZone.getTimeZone("UTC")
                }
                val date = sdf.parse(cleaned) ?: continue
                val cal = Calendar.getInstance().apply { time = date }
                return cal.get(Calendar.HOUR_OF_DAY)
            } catch (_: Exception) {
                // Coba pola berikutnya
            }
        }
        return null
    }

    private fun todayDateString(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Calendar.getInstance().time)
    }
}
