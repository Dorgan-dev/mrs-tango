package com.example.mrs_tango.core.data.repository

import android.util.Log
import com.example.mrs_tango.core.data.model.CreateDeviceRateRequest
import com.example.mrs_tango.core.data.model.ExistingDeviceRateRow
import com.example.mrs_tango.core.data.model.RatePresetItem
import com.example.mrs_tango.core.data.remote.SupabaseClient
import com.example.mrs_tango.core.utils.Result
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class DeviceRatePresetRepository {

    companion object {
        private const val TAG = "RatePresetRepo"
    }

    /**
     * Mengambil semua tarif unik dari seluruh perangkat di mobile.device_rates
     * dan menandai tarif yang sudah terpasang pada targetDeviceId (jika ada).
     */
    suspend fun getUniqueRatePresets(targetDeviceId: String? = null): Result<List<RatePresetItem>> {
        return withContext(Dispatchers.IO) {
            try {
                val columns = Columns.raw(
                    "id, device_id, rate_name, price_per_hour, effective_from, effective_until, is_active"
                )
                val allRows = SupabaseClient.client.from("device_rates")
                    .select(columns = columns) {
                        order(column = "rate_name", order = Order.ASCENDING)
                    }
                    .decodeList<ExistingDeviceRateRow>()

                val existingKeysOnTarget = if (!targetDeviceId.isNullOrBlank()) {
                    allRows
                        .filter { it.deviceId == targetDeviceId }
                        .map { it.signatureKey() }
                        .toSet()
                } else {
                    emptySet()
                }

                // Kelompokkan berdasarkan nama + harga + jam berlaku
                val grouped = allRows
                    .filter { it.rateName.isNotBlank() && it.pricePerHour > 0 }
                    .groupBy { it.signatureKey() }

                val presets = grouped.map { (key, rows) ->
                    val sample = rows.first()
                    val deviceCount = rows.map { it.deviceId }.distinct().size
                    RatePresetItem(
                        key = key,
                        rateName = sample.rateName.trim(),
                        pricePerHour = sample.pricePerHour,
                        effectiveFrom = sample.effectiveFrom?.takeIf { it.isNotBlank() },
                        effectiveUntil = sample.effectiveUntil?.takeIf { it.isNotBlank() },
                        usedByDeviceCount = deviceCount,
                        alreadyExistsOnDevice = existingKeysOnTarget.contains(key)
                    )
                }.sortedWith(
                    compareBy<RatePresetItem> { it.alreadyExistsOnDevice }
                        .thenByDescending { it.usedByDeviceCount }
                        .thenBy { it.rateName.lowercase() }
                )

                Result.Success(presets)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal getUniqueRatePresets: ${e.message}", e)
                Result.Error(e.message ?: "Gagal memuat daftar tarif yang sudah ada")
            }
        }
    }

    /**
     * Menyalin beberapa tarif preset sekaligus ke satu perangkat (otomatis melewati yang sudah ada).
     */
    suspend fun applyPresetsToDevice(
        deviceId: String,
        presets: List<RatePresetItem>
    ): Result<Int> {
        return withContext(Dispatchers.IO) {
            try {
                if (presets.isEmpty()) return@withContext Result.Success(0)

                // Cek ulang tarif yang sudah ada di perangkat target untuk mencegah duplikat
                val existingRows = SupabaseClient.client.from("device_rates")
                    .select(
                        columns = Columns.raw(
                            "id, device_id, rate_name, price_per_hour, effective_from, effective_until, is_active"
                        )
                    ) {
                        filter { eq("device_id", deviceId) }
                    }
                    .decodeList<ExistingDeviceRateRow>()

                val existingKeys = existingRows.map { it.signatureKey() }.toSet()

                val toInsert = presets
                    .filterNot { existingKeys.contains(it.key) }
                    .map { preset ->
                        CreateDeviceRateRequest(
                            deviceId = deviceId,
                            rateName = preset.rateName,
                            pricePerHour = preset.pricePerHour,
                            effectiveFrom = preset.effectiveFrom,
                            effectiveUntil = preset.effectiveUntil,
                            isActive = true
                        )
                    }

                if (toInsert.isNotEmpty()) {
                    SupabaseClient.client.from("device_rates").insert(toInsert)
                }

                Result.Success(toInsert.size)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal applyPresetsToDevice ($deviceId): ${e.message}", e)
                Result.Error(e.message ?: "Gagal menerapkan tarif ke perangkat")
            }
        }
    }
}