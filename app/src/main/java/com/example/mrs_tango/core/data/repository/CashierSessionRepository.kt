package com.example.mrs_tango.core.data.repository

import android.util.Log
import com.example.mrs_tango.core.data.model.CancelSessionRequest
import com.example.mrs_tango.core.data.model.CashierBookingItem
import com.example.mrs_tango.core.data.model.CashierSessionItem
import com.example.mrs_tango.core.data.model.CreateDeviceLogRequest
import com.example.mrs_tango.core.data.model.ExtendSessionRequest
import com.example.mrs_tango.core.data.model.SessionDeviceWithRates
import com.example.mrs_tango.core.data.model.StartSessionRequest
import com.example.mrs_tango.core.data.model.UpdateBookingStatusRequest
import com.example.mrs_tango.core.data.model.UpdateDeviceStatusRequest
import com.example.mrs_tango.core.data.model.parseSupabaseIsoToMillis
import com.example.mrs_tango.core.data.remote.SupabaseClient
import com.example.mrs_tango.core.utils.Result
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class CashierSessionRepository {

    companion object {
        private const val TAG = "CashierSessionRepo"
    }

    suspend fun getActiveSessions(): Result<List<CashierSessionItem>> {
        return withContext(Dispatchers.IO) {
            try {
                // Wajib sebutkan FK play_sessions_customer_id_fkey agar PostgREST tidak ambigu
                val columns = Columns.raw(
                    "*, devices(id, name, consol_type, status, device_rates(*)), customer:users!play_sessions_customer_id_fkey(id, name, phone, email), bookings(id, dp_amount, estimated_cost, duration_minutes, time_tipe)"
                )
                val list = SupabaseClient.client.from("play_sessions")
                    .select(columns = columns) {
                        filter { eq("status", "active") }
                        order(column = "started_at", order = Order.ASCENDING)
                    }
                    .decodeList<CashierSessionItem>()
                Result.Success(list)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal getActiveSessions: ${e.message}", e)
                Result.Error(e.message ?: "Gagal memuat sesi aktif")
            }
        }
    }

    suspend fun getConfirmedBookings(): Result<List<CashierBookingItem>> {
        return withContext(Dispatchers.IO) {
            try {
                val columns = Columns.raw(
                    "*, devices(id, name, consol_type, status), customer:users!bookings_customer_id_fkey(id, name, phone, email)"
                )
                val list = SupabaseClient.client.from("bookings")
                    .select(columns = columns) {
                        filter { eq("status", "confirmed") }
                        order(column = "usage_date", order = Order.ASCENDING)
                    }
                    .decodeList<CashierBookingItem>()
                Result.Success(list)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal getConfirmedBookings: ${e.message}", e)
                Result.Error(e.message ?: "Gagal memuat booking terkonfirmasi")
            }
        }
    }

    suspend fun getAvailableDevicesWithRates(): Result<List<SessionDeviceWithRates>> {
        return withContext(Dispatchers.IO) {
            try {
                val columns = Columns.raw("id, name, consol_type, status, device_rates(*)")
                val list = SupabaseClient.client.from("devices")
                    .select(columns = columns) {
                        filter { eq("status", "available") }
                        order(column = "name", order = Order.ASCENDING)
                    }
                    .decodeList<SessionDeviceWithRates>()
                Result.Success(list)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal getAvailableDevices: ${e.message}", e)
                Result.Error(e.message ?: "Gagal memuat unit tersedia")
            }
        }
    }

    suspend fun startSessionFromBooking(
        booking: CashierBookingItem,
        cashierId: String
    ): Result<Boolean> {
        return withContext(Dispatchers.IO) {
            try {
                val deviceId = booking.deviceId
                    ?: return@withContext Result.Error("ID perangkat pada booking tidak ditemukan")

                val nowMillis = System.currentTimeMillis()
                val sessionType = if (booking.timeTipe == "free_play") "free_play" else "per_hour"
                val durationMins = if (sessionType == "per_hour") {
                    (booking.durationMinutes ?: 60).coerceAtLeast(60)
                } else {
                    null
                }
                val plannedEndIso = durationMins?.let { formatUtcIso(nowMillis + it * 60_000L) }

                val req = StartSessionRequest(
                    deviceId = deviceId,
                    customerId = booking.customerId,
                    bookingId = booking.id,
                    cashierId = cashierId,
                    sessionType = sessionType,
                    startedAt = formatUtcIso(nowMillis),
                    plannedEndAt = plannedEndIso,
                    durationMinutes = durationMins,
                    gamingCost = booking.estimatedCost ?: 0,
                    status = "active"
                )

                SupabaseClient.client.from("play_sessions").insert(req)

                // Tandai booking sudah dipakai (check-in) agar tidak muncul ganda di daftar siap main
                SupabaseClient.client.from("bookings")
                    .update(UpdateBookingStatusRequest("completed")) {
                        filter { eq("id", booking.id) }
                    }

                val oldStatus = booking.device?.status ?: "booked"
                SupabaseClient.client.from("devices")
                    .update(UpdateDeviceStatusRequest("in_use")) {
                        filter { eq("id", deviceId) }
                    }

                insertDeviceLog(
                    deviceId = deviceId,
                    actorId = cashierId,
                    fromStatus = oldStatus,
                    toStatus = "in_use",
                    note = "Sesi dimulai dari booking (${booking.customer?.name ?: "Pelanggan"})"
                )

                Result.Success(true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal startSessionFromBooking (${booking.id}): ${e.message}", e)
                Result.Error(e.message ?: "Gagal memulai sesi dari booking")
            }
        }
    }

    suspend fun startWalkInSession(
        device: SessionDeviceWithRates,
        sessionType: String, // "per_hour" atau "free_play"
        durationHours: Int,
        cashierId: String
    ): Result<Boolean> {
        return withContext(Dispatchers.IO) {
            try {
                val nowMillis = System.currentTimeMillis()
                val hourlyRate = device.getActiveHourlyRate()

                val durationMins = if (sessionType == "per_hour") durationHours * 60 else null
                val plannedEndIso = durationMins?.let { formatUtcIso(nowMillis + it * 60_000L) }
                val initialCost = if (sessionType == "per_hour") hourlyRate * durationHours else 0

                val req = StartSessionRequest(
                    deviceId = device.id,
                    customerId = null,
                    bookingId = null,
                    cashierId = cashierId,
                    sessionType = sessionType,
                    startedAt = formatUtcIso(nowMillis),
                    plannedEndAt = plannedEndIso,
                    durationMinutes = durationMins,
                    gamingCost = initialCost,
                    status = "active"
                )

                SupabaseClient.client.from("play_sessions").insert(req)

                SupabaseClient.client.from("devices")
                    .update(UpdateDeviceStatusRequest("in_use")) {
                        filter { eq("id", device.id) }
                    }

                insertDeviceLog(
                    deviceId = device.id,
                    actorId = cashierId,
                    fromStatus = device.status ?: "available",
                    toStatus = "in_use",
                    note = "Sesi Walk-In dimulai ($sessionType)"
                )

                Result.Success(true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal startWalkInSession (${device.id}): ${e.message}", e)
                Result.Error(e.message ?: "Gagal memulai sesi walk-in")
            }
        }
    }

    suspend fun extendPerHourSession(
        session: CashierSessionItem,
        extraHours: Int
    ): Result<Boolean> {
        return withContext(Dispatchers.IO) {
            try {
                val baseEndMillis = session.plannedEndAt?.let { parseSupabaseIsoToMillis(it) }
                    ?: System.currentTimeMillis()
                val newEndIso = formatUtcIso(baseEndMillis + extraHours * 3_600_000L)
                val newDurationMins = (session.durationMinutes ?: 60) + (extraHours * 60)
                val extraCost = (session.device?.getActiveHourlyRate() ?: 0) * extraHours
                val newGamingCost = session.gamingCost + extraCost

                SupabaseClient.client.from("play_sessions")
                    .update(
                        ExtendSessionRequest(
                            plannedEndAt = newEndIso,
                            durationMinutes = newDurationMins,
                            gamingCost = newGamingCost
                        )
                    ) {
                        filter { eq("id", session.id) }
                    }

                Result.Success(true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal extendPerHourSession (${session.id}): ${e.message}", e)
                Result.Error(e.message ?: "Gagal menambah waktu bermain")
            }
        }
    }

    suspend fun cancelActiveSession(
        session: CashierSessionItem,
        cashierId: String
    ): Result<Boolean> {
        return withContext(Dispatchers.IO) {
            try {
                SupabaseClient.client.from("play_sessions")
                    .update(
                        CancelSessionRequest(
                            status = "cancelled",
                            endedAt = formatUtcIso(System.currentTimeMillis())
                        )
                    ) {
                        filter { eq("id", session.id) }
                    }

                SupabaseClient.client.from("devices")
                    .update(UpdateDeviceStatusRequest("available")) {
                        filter { eq("id", session.deviceId) }
                    }

                insertDeviceLog(
                    deviceId = session.deviceId,
                    actorId = cashierId,
                    fromStatus = "in_use",
                    toStatus = "available",
                    note = "Sesi aktif dibatalkan oleh kasir"
                )

                Result.Success(true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal cancelActiveSession (${session.id}): ${e.message}", e)
                Result.Error(e.message ?: "Gagal membatalkan sesi")
            }
        }
    }

    private suspend fun insertDeviceLog(
        deviceId: String,
        actorId: String?,
        fromStatus: String,
        toStatus: String,
        note: String
    ) {
        try {
            SupabaseClient.client.from("device_logs").insert(
                CreateDeviceLogRequest(
                    deviceId = deviceId,
                    actorId = actorId,
                    fromStatus = fromStatus,
                    toStatus = toStatus,
                    note = note
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Gagal insert device_logs (non-fatal): ${e.message}", e)
        }
    }

    private fun formatUtcIso(millis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date(millis))
    }
}