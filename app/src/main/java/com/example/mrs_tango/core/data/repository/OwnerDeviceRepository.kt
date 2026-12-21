package com.example.mrs_tango.core.data.repository

import android.util.Log
import com.example.mrs_tango.core.data.model.CreateDeviceImageRequest
import com.example.mrs_tango.core.data.model.CreateDeviceLogRequest
import com.example.mrs_tango.core.data.model.CreateDeviceRateRequest
import com.example.mrs_tango.core.data.model.CreateDeviceRequest
import com.example.mrs_tango.core.data.model.DeviceDetailsModel
import com.example.mrs_tango.core.data.model.DeviceImageModel
import com.example.mrs_tango.core.data.model.DeviceLogModel
import com.example.mrs_tango.core.data.model.DeviceModel
import com.example.mrs_tango.core.data.model.DeviceRateModel
import com.example.mrs_tango.core.data.model.ToggleDeviceRateActiveRequest
import com.example.mrs_tango.core.data.model.UpdateDeviceImagePrimaryRequest
import com.example.mrs_tango.core.data.model.UpdateDeviceRequest
import com.example.mrs_tango.core.data.remote.SupabaseClient
import com.example.mrs_tango.core.utils.Result
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class OwnerDeviceRepository(
    private val storageRepository: StorageRepository = StorageRepository()
) {

    companion object {
        private const val TAG = "OwnerDeviceRepo"
    }

    suspend fun getAllDevices(): Result<List<DeviceDetailsModel>> {
        return withContext(Dispatchers.IO) {
            try {
                val columns = Columns.raw("*, device_images(*), device_rates(*)")
                val data = SupabaseClient.client.from("devices")
                    .select(columns = columns) {
                        order(column = "created_at", order = Order.ASCENDING)
                    }
                    .decodeList<DeviceDetailsModel>()
                Result.Success(data)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal getAllDevices: ${e.message}", e)
                Result.Error(e.message ?: "Gagal memuat daftar perangkat")
            }
        }
    }

    suspend fun createDevice(device: DeviceModel, actorId: String?): Result<DeviceModel> {
        return withContext(Dispatchers.IO) {
            try {
                val req = CreateDeviceRequest(
                    name = device.name,
                    consoleType = device.consoleType,
                    consoleSn = device.consoleSn,
                    tvName = device.tvName,
                    tvSn = device.tvSn,
                    tvIpAddress = device.tvIpAddress,
                    tvMacAddress = device.tvMacAddress,
                    status = device.status ?: "available",
                    description = device.description
                )
                val inserted = SupabaseClient.client.from("devices")
                    .insert(req) { select() }
                    .decodeSingle<DeviceModel>()

                inserted.id?.let { newId ->
                    insertLog(
                        deviceId = newId,
                        actorId = actorId,
                        fromStatus = "new",
                        toStatus = inserted.status.toString(),
                        note = "Unit baru ditambahkan oleh Owner"
                    )
                }

                Result.Success(inserted)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal createDevice: ${e.message}", e)
                val msg = if (e.message?.contains("23505") == true || e.message?.contains("unique", true) == true) {
                    "Serial Number Konsol atau TV sudah terdaftar pada unit lain"
                } else {
                    e.message ?: "Gagal menambahkan perangkat"
                }
                Result.Error(msg)
            }
        }
    }

    suspend fun updateDevice(
        deviceId: String,
        device: DeviceModel,
        oldStatus: String,
        actorId: String?,
        statusNote: String? = null
    ): Result<Boolean> {
        return withContext(Dispatchers.IO) {
            try {
                val req = UpdateDeviceRequest(
                    name = device.name,
                    consoleType = device.consoleType,
                    consoleSn = device.consoleSn,
                    tvName = device.tvName,
                    tvSn = device.tvSn,
                    tvIpAddress = device.tvIpAddress,
                    tvMacAddress = device.tvMacAddress,
                    status = device.status,
                    description = device.description
                )
                SupabaseClient.client.from("devices").update(req) {
                    filter { eq("id", deviceId) }
                }

                if (!oldStatus.equals(device.status, ignoreCase = true)) {
                    insertLog(
                        deviceId = deviceId,
                        actorId = actorId,
                        fromStatus = oldStatus,
                        toStatus = device.status.toString(),
                        note = statusNote?.ifBlank { null } ?: "Perubahan status oleh Owner"
                    )
                }

                Result.Success(true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal updateDevice ($deviceId): ${e.message}", e)
                val msg = if (e.message?.contains("23505") == true || e.message?.contains("unique", true) == true) {
                    "Serial Number Konsol atau TV bentrok dengan unit lain"
                } else {
                    e.message ?: "Gagal memperbarui perangkat"
                }
                Result.Error(msg)
            }
        }
    }

    suspend fun deleteDevice(deviceId: String, storagePaths: List<String>?): Result<Boolean> {
        return withContext(Dispatchers.IO) {
            try {
                storagePaths?.forEach { path ->
                    if (path.isNotBlank()) {
                        storageRepository.deleteImage("devices-images", path)
                    }
                }
                SupabaseClient.client.from("devices").delete {
                    filter { eq("id", deviceId) }
                }
                Result.Success(true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal deleteDevice ($deviceId): ${e.message}", e)
                Result.Error("Gagal menghapus perangkat (pastikan tidak ada riwayat booking/sesi aktif): ${e.message}")
            }
        }
    }

    // --- GALERI MULTI-FOTO ---

    suspend fun addDeviceImage(
        deviceId: String,
        imageBytes: ByteArray,
        setAsPrimary: Boolean,
        nextSortOrder: Int
    ): Result<DeviceImageModel> {
        return withContext(Dispatchers.IO) {
            try {
                val upload = storageRepository.uploadImage(
                    bucketName = "devices-images",
                    folderPrefix = "device_$deviceId",
                    bytes = imageBytes
                )
                if (upload is Result.Error) return@withContext Result.Error(upload.message)
                val uploaded = (upload as Result.Success).data

                if (setAsPrimary) {
                    val clearReq = UpdateDeviceImagePrimaryRequest(isPrimary = false)
                    SupabaseClient.client.from("device_images").update(clearReq) {
                        filter { eq("device_id", deviceId) }
                    }
                }

                val payload = CreateDeviceImageRequest(
                    deviceId = deviceId,
                    imageUrl = uploaded.publicUrl,
                    storagePath = uploaded.storagePath,
                    isPrimary = setAsPrimary,
                    sortOrder = nextSortOrder
                )

                val saved = SupabaseClient.client.from("device_images")
                    .insert(payload) { select() }
                    .decodeSingle<DeviceImageModel>()

                Result.Success(saved)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal addDeviceImage ($deviceId): ${e.message}", e)
                Result.Error(e.message ?: "Gagal mengunggah foto perangkat")
            }
        }
    }

    suspend fun setPrimaryImage(deviceId: String, imageId: String): Result<Boolean> {
        return withContext(Dispatchers.IO) {
            try {
                val clearReq = UpdateDeviceImagePrimaryRequest(isPrimary = false)
                SupabaseClient.client.from("device_images").update(clearReq) {
                    filter { eq("device_id", deviceId) }
                }
                val setReq = UpdateDeviceImagePrimaryRequest(isPrimary = true)
                SupabaseClient.client.from("device_images").update(setReq) {
                    filter { eq("id", imageId) }
                }
                Result.Success(true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal setPrimaryImage ($imageId): ${e.message}", e)
                Result.Error(e.message ?: "Gagal mengubah foto utama")
            }
        }
    }

    suspend fun deleteDeviceImage(imageId: String, storagePath: String): Result<Boolean> {
        return withContext(Dispatchers.IO) {
            try {
                if (storagePath.isNotBlank()) {
                    storageRepository.deleteImage("devices-images", storagePath)
                }
                SupabaseClient.client.from("device_images").delete {
                    filter { eq("id", imageId) }
                }
                Result.Success(true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal deleteDeviceImage ($imageId): ${e.message}", e)
                Result.Error(e.message ?: "Gagal menghapus foto")
            }
        }
    }

    // --- SHIFT TARIF ---

    suspend fun addDeviceRate(rate: DeviceRateModel): Result<DeviceRateModel> {
        return withContext(Dispatchers.IO) {
            try {
                val req = CreateDeviceRateRequest(
                    deviceId = rate.deviceId,
                    rateName = rate.rateName,
                    pricePerHour = rate.pricePerHour,
                    effectiveFrom = rate.effectiveFrom,
                    effectiveUntil = rate.effectiveUntil,
                    isActive = rate.isActive
                )
                val saved = SupabaseClient.client.from("device_rates")
                    .insert(req) { select() }
                    .decodeSingle<DeviceRateModel>()
                Result.Success(saved)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal addDeviceRate: ${e.message}", e)
                Result.Error(e.message ?: "Gagal menambah shift tarif")
            }
        }
    }

    suspend fun toggleRateActive(rateId: String, isActive: Boolean): Result<Boolean> {
        return withContext(Dispatchers.IO) {
            try {
                val req = ToggleDeviceRateActiveRequest(isActive = isActive)
                SupabaseClient.client.from("device_rates").update(req) {
                    filter { eq("id", rateId) }
                }
                Result.Success(true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal toggleRateActive ($rateId): ${e.message}", e)
                Result.Error(e.message ?: "Gagal mengubah status tarif")
            }
        }
    }

    suspend fun deleteDeviceRate(rateId: String): Result<Boolean> {
        return withContext(Dispatchers.IO) {
            try {
                SupabaseClient.client.from("device_rates").delete {
                    filter { eq("id", rateId) }
                }
                Result.Success(true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal deleteDeviceRate ($rateId): ${e.message}", e)
                Result.Error(e.message ?: "Gagal menghapus tarif")
            }
        }
    }

    // --- AUDIT LOG ---

    suspend fun getRecentDeviceLogs(): Result<List<DeviceLogModel>> {
        return withContext(Dispatchers.IO) {
            try {
                val columns = Columns.raw("*, devices(name), users(name)")
                val logs = SupabaseClient.client.from("device_logs")
                    .select(columns = columns) {
                        order(column = "changed_at", order = Order.DESCENDING)
                        limit(50)
                    }
                    .decodeList<DeviceLogModel>()
                Result.Success(logs)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal getRecentDeviceLogs: ${e.message}", e)
                Result.Error(e.message ?: "Gagal memuat log perangkat")
            }
        }
    }

    private suspend fun insertLog(
        deviceId: String,
        actorId: String?,
        fromStatus: String,
        toStatus: String,
        note: String?
    ) {
        try {
            val req = CreateDeviceLogRequest(
                deviceId = deviceId,
                actorId = actorId,
                fromStatus = fromStatus,
                toStatus = toStatus,
                note = note ?: ""
            )
            SupabaseClient.client.from("device_logs").insert(req)
        } catch (e: Exception) {
            Log.e(TAG, "Gagal insertLog (non-fatal): ${e.message}", e)
        }
    }
}