package com.example.mrs_tango.core.data.repository

import android.util.Log
import com.example.mrs_tango.core.data.model.CreateDeviceImageRequest
import com.example.mrs_tango.core.data.model.CreateDeviceLogRequest
import com.example.mrs_tango.core.data.model.CreateDeviceRateRequest
import com.example.mrs_tango.core.data.model.CreateDeviceRequest
import com.example.mrs_tango.core.data.model.DeviceDetailsModel
import com.example.mrs_tango.core.data.model.DeviceImageModel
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

class DeviceRepository(
    private val storageRepository: StorageRepository = StorageRepository()
) {

    companion object {
        private const val TAG = "DeviceRepo"
    }

    private val devicesTable = "devices"
    private val deviceImagesTable = "device_images"
    private val deviceRatesTable = "device_rates"
    private val deviceImagesBucket = "devices-images"

    suspend fun getAllDevices(): Result<List<DeviceModel>> {
        return withContext(Dispatchers.IO) {
            try {
                val devices = SupabaseClient.client
                    .from(devicesTable)
                    .select {
                        order("created_at", Order.DESCENDING)
                    }
                    .decodeList<DeviceModel>()

                Result.Success(devices)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal getAllDevices: ${e.message}", e)
                Result.Error(e.message ?: "Gagal memuat data perangkat")
            }
        }
    }

    suspend fun getDevicesWithDetails(): Result<List<DeviceDetailsModel>> {
        return withContext(Dispatchers.IO) {
            try {
                val columns = Columns.raw("*, device_images(*), device_rates(*)")
                val data = SupabaseClient.client
                    .from(devicesTable)
                    .select(columns = columns) {
                        order("created_at", Order.DESCENDING)
                    }
                    .decodeList<DeviceDetailsModel>()

                Result.Success(data)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal getDevicesWithDetails: ${e.message}", e)
                Result.Error(e.message ?: "Gagal memuat daftar perangkat")
            }
        }
    }

    suspend fun getDeviceByIdWithDetails(deviceId: String): Result<DeviceDetailsModel> {
        return withContext(Dispatchers.IO) {
            try {
                val columns = Columns.raw("*, device_images(*), device_rates(*)")
                val data = SupabaseClient.client
                    .from(devicesTable)
                    .select(columns = columns) {
                        filter { eq("id", deviceId) }
                    }
                    .decodeSingle<DeviceDetailsModel>()

                Result.Success(data)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal getDeviceByIdWithDetails ($deviceId): ${e.message}", e)
                Result.Error(e.message ?: "Gagal memuat detail perangkat")
            }
        }
    }

    suspend fun addDevice(device: DeviceModel, actorId: String? = null): Result<DeviceModel> {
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
                    insertDeviceLog(
                        deviceId = newId,
                        actorId = actorId,
                        fromStatus = "new",
                        toStatus = inserted.status ?: "available",
                        note = "Unit baru ditambahkan"
                    )
                }
                Result.Success(inserted)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal addDevice: ${e.message}", e)
                val message = if (e.message?.contains("23505") == true || e.message?.contains("unique", true) == true) {
                    "Serial Number konsol atau TV sudah digunakan perangkat lain"
                } else {
                    e.message ?: "Gagal menambahkan perangkat"
                }
                Result.Error(message)
            }
        }
    }

    suspend fun updateDevice(
        deviceId: String,
        device: DeviceModel,
        oldStatus: String,
        actorId: String? = null,
        statusNote: String? = null
    ): Result<DeviceModel> {
        return withContext(Dispatchers.IO) {
            try {
                val newStatus = device.status ?: "available"
                val req = UpdateDeviceRequest(
                    name = device.name,
                    consoleType = device.consoleType,
                    consoleSn = device.consoleSn,
                    tvName = device.tvName,
                    tvSn = device.tvSn,
                    tvIpAddress = device.tvIpAddress,
                    tvMacAddress = device.tvMacAddress,
                    status = newStatus,
                    description = device.description
                )

                val result = SupabaseClient.client
                    .from(devicesTable)
                    .update(req) {
                        filter { eq("id", deviceId) }
                        select()
                    }
                    .decodeSingle<DeviceModel>()

                if (!oldStatus.equals(newStatus, ignoreCase = true)) {
                    insertDeviceLog(
                        deviceId = deviceId,
                        actorId = actorId,
                        fromStatus = oldStatus,
                        toStatus = newStatus,
                        note = statusNote?.ifBlank { null } ?: "Status diubah oleh Owner"
                    )
                }

                Result.Success(result)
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

    suspend fun deleteDevice(deviceId: String?): Result<Boolean> {
        return withContext(Dispatchers.IO) {
            try {
                if (deviceId.isNullOrBlank()) {
                    return@withContext Result.Error("ID perangkat tidak valid")
                }

                runCatching {
                    val images = SupabaseClient.client
                        .from(deviceImagesTable)
                        .select {
                            filter { eq("device_id", deviceId) }
                        }
                        .decodeList<DeviceImageModel>()

                    images.forEach { image ->
                        image.storagePath?.let { path ->
                            storageRepository.deleteImage(deviceImagesBucket, path)
                        }
                    }
                }

                SupabaseClient.client
                    .from(devicesTable)
                    .delete {
                        filter { eq("id", deviceId) }
                    }

                Result.Success(true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal deleteDevice ($deviceId): ${e.message}", e)
                Result.Error(e.message ?: "Gagal menghapus perangkat")
            }
        }
    }

    suspend fun addDeviceImage(
        deviceId: String,
        imageBytes: ByteArray,
        isPrimary: Boolean = true
    ): Result<DeviceImageModel> {
        return withContext(Dispatchers.IO) {
            var uploadedPath: String? = null
            try {
                val uploadResult = storageRepository.uploadImage(
                    bucketName = deviceImagesBucket,
                    folderPrefix = "device_$deviceId",
                    bytes = imageBytes
                )

                if (uploadResult is Result.Error) {
                    return@withContext Result.Error(uploadResult.message)
                }

                val uploaded = (uploadResult as Result.Success).data
                uploadedPath = uploaded.storagePath

                if (isPrimary) {
                    val clearReq = UpdateDeviceImagePrimaryRequest(isPrimary = false)
                    SupabaseClient.client
                        .from(deviceImagesTable)
                        .update(clearReq) {
                            filter { eq("device_id", deviceId) }
                        }
                }

                val newImage = CreateDeviceImageRequest(
                    deviceId = deviceId,
                    imageUrl = uploaded.publicUrl,
                    storagePath = uploaded.storagePath,
                    isPrimary = isPrimary
                )

                val saved = SupabaseClient.client
                    .from(deviceImagesTable)
                    .insert(newImage) { select() }
                    .decodeSingle<DeviceImageModel>()

                Result.Success(saved)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                uploadedPath?.let { path ->
                    runCatching { storageRepository.deleteImage(deviceImagesBucket, path) }
                }
                Log.e(TAG, "Gagal addDeviceImage ($deviceId): ${e.message}", e)
                Result.Error(e.message ?: "Gagal menyimpan foto perangkat")
            }
        }
    }

    suspend fun deleteDeviceImage(
        imageId: String,
        storagePath: String?
    ): Result<Boolean> {
        return withContext(Dispatchers.IO) {
            try {
                if (!storagePath.isNullOrBlank()) {
                    storageRepository.deleteImage(deviceImagesBucket, storagePath)
                }

                SupabaseClient.client
                    .from(deviceImagesTable)
                    .delete {
                        filter { eq("id", imageId) }
                    }

                Result.Success(true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal deleteDeviceImage ($imageId): ${e.message}", e)
                Result.Error(e.message ?: "Gagal menghapus foto perangkat")
            }
        }
    }

    suspend fun addDeviceRate(rate: DeviceRateModel): Result<DeviceRateModel> {
        return withContext(Dispatchers.IO) {
            try {
                val newRate = CreateDeviceRateRequest(
                    deviceId = rate.deviceId,
                    rateName = rate.rateName,
                    pricePerHour = rate.pricePerHour,
                    effectiveFrom = rate.effectiveFrom,
                    effectiveUntil = rate.effectiveUntil,
                    isActive = rate.isActive
                )
                val saved = SupabaseClient.client
                    .from(deviceRatesTable)
                    .insert(newRate) { select() }
                    .decodeSingle<DeviceRateModel>()

                Result.Success(saved)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal addDeviceRate: ${e.message}", e)
                Result.Error(e.message ?: "Gagal menambahkan tarif")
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
            val req = CreateDeviceLogRequest(
                deviceId = deviceId,
                actorId = actorId,
                fromStatus = fromStatus,
                toStatus = toStatus,
                note = note
            )
            SupabaseClient.client.from("device_logs").insert(req)
        } catch (e: Exception) {
            Log.e(TAG, "Gagal insertDeviceLog (non-fatal): ${e.message}", e)
        }
    }

    suspend fun updateDeviceRate(
        rateId: String,
        rate: DeviceRateModel
    ): Result<Boolean> {
        return withContext(Dispatchers.IO) {
            try {
                val req = ToggleDeviceRateActiveRequest(isActive = rate.isActive)
                SupabaseClient.client
                    .from(deviceRatesTable)
                    .update(req) {
                        filter { eq("id", rateId) }
                    }

                Result.Success(true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal updateDeviceRate ($rateId): ${e.message}", e)
                Result.Error(e.message ?: "Gagal memperbarui tarif")
            }
        }
    }

    suspend fun deleteDeviceRate(rateId: String): Result<Boolean> {
        return withContext(Dispatchers.IO) {
            try {
                SupabaseClient.client
                    .from(deviceRatesTable)
                    .delete {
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
}