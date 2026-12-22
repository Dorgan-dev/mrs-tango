package com.example.mrs_tango.core.data.repository

import android.util.Log
import com.example.mrs_tango.core.data.model.DeviceFullDetail
import com.example.mrs_tango.core.data.remote.SupabaseClient
import com.example.mrs_tango.core.utils.Result
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class DeviceDetailsRepository {

    companion object {
        private const val TAG = "DeviceDetailRepo"
    }

    suspend fun getDeviceFullDetail(deviceId: String): Result<DeviceFullDetail> {
        return withContext(Dispatchers.IO) {
            try {
                // 1 query mengambil perangkat + foto + tarif + daftar game terinstal
                val columns = Columns.raw(
                    "*, device_images(*), device_rates(*), device_games(id, device_id, game_id, games(*))"
                )
                val detail = SupabaseClient.client.from("devices")
                    .select(columns = columns) {
                        filter { eq("id", deviceId) }
                    }
                    .decodeSingle<DeviceFullDetail>()
                Result.Success(detail)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal getDeviceFullDetail ($deviceId): ${e.message}", e)
                Result.Error(e.message ?: "Gagal memuat detail perangkat")
            }
        }
    }
}