package com.example.mrs_tango.core.data.repository

import android.util.Log
import com.example.mrs_tango.core.data.model.CashierBookingItem
import com.example.mrs_tango.core.data.model.CashierRefundItem
import com.example.mrs_tango.core.data.model.ConfirmBookingRequest
import com.example.mrs_tango.core.data.model.CreateDeviceLogRequest
import com.example.mrs_tango.core.data.model.CreateRefundRequest
import com.example.mrs_tango.core.data.model.RejectBookingRequest
import com.example.mrs_tango.core.data.model.UpdateDeviceStatusRequest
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

class CashierBookingRepository {

    companion object {
        private const val TAG = "CashierBookingRepo"
    }

    suspend fun getAllBookings(): Result<List<CashierBookingItem>> {
        return withContext(Dispatchers.IO) {
            try {
                // Wajib sebutkan FK bookings_customer_id_fkey agar PostgREST tidak ambigu
                val columns = Columns.raw(
                    "*, devices(id, name, consol_type, status), customer:users!bookings_customer_id_fkey(id, name, phone, email), refunds(*)"
                )
                val list = SupabaseClient.client.from("bookings")
                    .select(columns = columns) {
                        order(column = "created_at", order = Order.DESCENDING)
                    }
                    .decodeList<CashierBookingItem>()
                Result.Success(list)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal getAllBookings: ${e.message}", e)
                Result.Error(e.message ?: "Gagal memuat daftar booking")
            }
        }
    }

    suspend fun confirmBooking(
        bookingId: String,
        deviceId: String?,
        oldDeviceStatus: String,
        cashierId: String
    ): Result<Boolean> {
        return withContext(Dispatchers.IO) {
            try {
                val nowIso = currentUtcIso()
                val req = ConfirmBookingRequest(
                    status = "confirmed",
                    verifiedBy = cashierId,
                    verifiedAt = nowIso,
                    verifyAt = nowIso
                )

                SupabaseClient.client.from("bookings")
                    .update(req) {
                        filter { eq("id", bookingId) }
                    }

                // Ubah status unit ke booked jika saat ini masih available
                if (!deviceId.isNullOrBlank() && oldDeviceStatus.equals("available", true)) {
                    SupabaseClient.client.from("devices")
                        .update(UpdateDeviceStatusRequest("booked")) {
                            filter { eq("id", deviceId) }
                        }
                    insertDeviceLog(
                        deviceId = deviceId,
                        actorId = cashierId,
                        fromStatus = oldDeviceStatus,
                        toStatus = "booked",
                        note = "Booking dikonfirmasi oleh kasir"
                    )
                }

                Result.Success(true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal confirmBooking ($bookingId): ${e.message}", e)
                Result.Error(e.message ?: "Gagal mengonfirmasi booking")
            }
        }
    }

    suspend fun rejectBooking(
        bookingId: String,
        deviceId: String?,
        oldDeviceStatus: String,
        cashierId: String,
        reason: String
    ): Result<Boolean> {
        return withContext(Dispatchers.IO) {
            try {
                val req = RejectBookingRequest(
                    status = "rejected",
                    cancleReason = reason.trim(),
                    canceledBy = cashierId
                )

                SupabaseClient.client.from("bookings")
                    .update(req) {
                        filter { eq("id", bookingId) }
                    }

                // Kembalikan unit ke available jika sebelumnya berstatus booked
                if (!deviceId.isNullOrBlank() && oldDeviceStatus.equals("booked", true)) {
                    SupabaseClient.client.from("devices")
                        .update(UpdateDeviceStatusRequest("available")) {
                            filter { eq("id", deviceId) }
                        }
                    insertDeviceLog(
                        deviceId = deviceId,
                        actorId = cashierId,
                        fromStatus = oldDeviceStatus,
                        toStatus = "available",
                        note = "Booking ditolak kasir: $reason"
                    )
                }

                Result.Success(true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal rejectBooking ($bookingId): ${e.message}", e)
                Result.Error(e.message ?: "Gagal menolak booking")
            }
        }
    }

    suspend fun createRefund(
        bookingId: String,
        cashierId: String?,
        refundAmount: Int,
        refundMethod: String,
        reason: String
    ): Result<CashierRefundItem> {
        return withContext(Dispatchers.IO) {
            try {
                val req = CreateRefundRequest(
                    bookingId = bookingId,
                    processedBy = cashierId?.ifBlank { null },
                    refundAmount = refundAmount,
                    reason = reason.trim(),
                    refundMethod = refundMethod
                )

                val saved = SupabaseClient.client.from("refunds")
                    .insert(req) { select() }
                    .decodeSingle<CashierRefundItem>()

                Result.Success(saved)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal createRefund ($bookingId): ${e.message}", e)
                Result.Error(e.message ?: "Gagal mencatat pengembalian dana")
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

    private fun currentUtcIso(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date())
    }
}