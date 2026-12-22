package com.example.mrs_tango.core.data.repository

import android.util.Log
import com.example.mrs_tango.core.data.model.CashierDeviceItem
import com.example.mrs_tango.core.data.model.CreateDeviceLogRequest
import com.example.mrs_tango.core.data.model.DeviceStatusResult
import com.example.mrs_tango.core.data.model.UpdateDeviceStatusRequest
import com.example.mrs_tango.core.data.remote.SupabaseClient
import com.example.mrs_tango.core.utils.Result
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class CashierDeviceRepository {

    companion object {
        private const val TAG = "CashierDeviceRepo"
        private val ALLOWED_CASHIER_STATUS = setOf("available", "maintenance")
    }

    suspend fun getAllDevices(): Result<List<CashierDeviceItem>> {
        return withContext(Dispatchers.IO) {
            try {
                val columns = Columns.raw(
                    "id, name, consol_type, tv_name, status, device_images(*), device_rates(*), device_games(id)"
                )
                val list = SupabaseClient.client.from("devices")
                    .select(columns = columns) {
                        order(column = "name", order = Order.ASCENDING)
                    }
                    .decodeList<CashierDeviceItem>()
                Result.Success(list)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal getAllDevices: ${e.message}", e)
                Result.Error(e.message ?: "Gagal memuat daftar perangkat")
            }
        }
    }

    suspend fun updateStatusByCashier(
        deviceId: String,
        fromStatus: String,
        toStatus: String,
        cashierId: String,
        note: String?
    ): Result<Boolean> {
        return withContext(Dispatchers.IO) {
            val cleanFrom = fromStatus.lowercase()
            val cleanTo = toStatus.lowercase()

            // Validasi aturan role: kasir hanya boleh available <-> maintenance
            if (cleanFrom !in ALLOWED_CASHIER_STATUS || cleanTo !in ALLOWED_CASHIER_STATUS) {
                return@withContext Result.Error(
                    "Status perangkat sedang '$fromStatus'. Kasir hanya dapat mengubah status Tersedia ↔ Perbaikan."
                )
            }
            if (cleanFrom == cleanTo) {
                return@withContext Result.Success(true)
            }

            try {
                // Filter status lama agar tidak menimpa perubahan mendadak (mis. baru dibooking/mulai main)
                val updated = SupabaseClient.client.from("devices")
                    .update(UpdateDeviceStatusRequest(cleanTo)) {
                        filter {
                            eq("id", deviceId)
                            eq("status", cleanFrom)
                        }
                        select(columns = Columns.raw("id, status"))
                    }
                    .decodeList<DeviceStatusResult>()

                if (updated.isEmpty()) {
                    return@withContext Result.Error(
                        "Status unit baru saja berubah oleh transaksi lain. Daftar akan dimuat ulang."
                    )
                }

                val defaultNote = if (cleanTo == "maintenance") {
                    "[Kasir] Unit ditandai perbaikan"
                } else {
                    "[Kasir] Unit selesai diperbaikan dan tersedia"
                }
                val finalNote = note?.trim()?.takeIf { it.isNotEmpty() }
                    ?.let { "[Kasir] $it" }
                    ?: defaultNote

                insertDeviceLog(
                    deviceId = deviceId,
                    actorId = cashierId,
                    fromStatus = cleanFrom,
                    toStatus = cleanTo,
                    note = finalNote
                )

                Result.Success(true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal updateStatusByCashier ($deviceId): ${e.message}", e)
                Result.Error(e.message ?: "Gagal memperbarui status perangkat")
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
                    actorId = actorId?.ifBlank { null },
                    fromStatus = fromStatus,
                    toStatus = toStatus,
                    note = note
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Gagal insert device_logs (non-fatal): ${e.message}", e)
        }
    }
}