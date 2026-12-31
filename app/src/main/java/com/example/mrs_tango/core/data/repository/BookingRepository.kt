package com.example.mrs_tango.core.data.repository

import android.util.Log
import com.example.mrs_tango.core.data.model.BookingDetailsModel
import com.example.mrs_tango.core.data.model.BookingModel
import com.example.mrs_tango.core.data.model.CancelBookingRequest
import com.example.mrs_tango.core.data.model.CreateBookingRequest
import com.example.mrs_tango.core.data.remote.SupabaseClient
import com.example.mrs_tango.core.utils.Result
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class UpdateDpProofRequest(
    @SerialName("dp_proof_file")
    val dpProofFile: String,
    @SerialName("dp_proof_url")
    val dpProofUrl: String
)

class BookingRepository(
    private val storageRepository: StorageRepository = StorageRepository()
) {

    companion object {
        private const val TAG = "BookingRepo"
    }

    suspend fun createBookingWithDp(
        booking: BookingModel,
        dpProofBytes: ByteArray
    ): Result<BookingModel> {
        return withContext(Dispatchers.IO) {
            try {
                val uploadResult = storageRepository.uploadImage(
                    bucketName = "dp-proofs",
                    folderPrefix = "dp_${booking.customerId}",
                    bytes = dpProofBytes
                )

                if (uploadResult is Result.Error) {
                    return@withContext Result.Error(
                        "Gagal unggah bukti DP: ${uploadResult.message}"
                    )
                }

                val proofUrl = (uploadResult as Result.Success).data.publicUrl
                val finalBooking = booking.copy(dpProofUrl = proofUrl)

                val req = CreateBookingRequest(
                    deviceId = finalBooking.deviceId,
                    customerId = finalBooking.customerId,
                    verifiedBy = finalBooking.verifiedBy,
                    usageDate = finalBooking.usageDate,
                    startTime = finalBooking.startTime,
                    timeType = finalBooking.timeType,
                    endTime = finalBooking.endTime,
                    durationMinutes = finalBooking.durationMinutes,
                    estimatedCost = finalBooking.estimatedCost,
                    dpAmount = finalBooking.dpAmount,
                    dpProofUrl = finalBooking.dpProofUrl,
                    status = finalBooking.status ?: "pending",
                    cancelReason = finalBooking.cancelReason,
                    canceledBy = finalBooking.canceledBy,
                    verifyAt = finalBooking.verifiedAt ?: finalBooking.verifyAt,
                    verifiedAt = finalBooking.verifiedAt ?: finalBooking.verifyAt,
                    expireAt = finalBooking.expiresAt ?: finalBooking.expireAt,
                    expiresAt = finalBooking.expiresAt ?: finalBooking.expireAt
                )

                val inserted = SupabaseClient.client.from("bookings")
                    .insert(req) { select() }
                    .decodeSingle<BookingModel>()

                Result.Success(inserted)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal createBookingWithDp: ${e.message}", e)
                Result.Error(e.message ?: "Gagal membuat booking")
            }
        }
    }

    suspend fun getCustomerBookings(customerId: String): Result<List<BookingModel>> {
        return withContext(Dispatchers.IO) {
            try {
                val list = SupabaseClient.client.from("bookings")
                    .select {
                        filter { eq("customer_id", customerId) }
                        order(column = "created_at", order = Order.DESCENDING)
                    }
                    .decodeList<BookingModel>()

                Result.Success(list)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal getCustomerBookings: ${e.message}", e)
                Result.Error(e.message ?: "Gagal memuat riwayat booking")
            }
        }
    }

    suspend fun cancelBooking(
        bookingId: String,
        customerId: String,
        reason: String
    ): Result<Boolean> {
        return withContext(Dispatchers.IO) {
            try {
                val req = CancelBookingRequest(
                    status = "canceled",
                    cancelReason = reason,
                    canceledBy = customerId
                )
                SupabaseClient.client.from("bookings").update(req) {
                    filter { eq("id", bookingId) }
                }

                Result.Success(true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal cancelBooking ($bookingId): ${e.message}", e)
                Result.Error(e.message ?: "Gagal membatalkan booking")
            }
        }
    }

    suspend fun getCustomerBookingsWithDetails(customerId: String): Result<List<BookingDetailsModel>> {
        return withContext(Dispatchers.IO) {
            try {
                val columns = Columns.raw(
                    "*, devices(name, consol_type), refunds(*)"
                )
                val list = SupabaseClient.client.from("bookings")
                    .select(columns = columns) {
                        filter { eq("customer_id", customerId) }
                        order(column = "created_at", order = Order.DESCENDING)
                    }
                    .decodeList<BookingDetailsModel>()
                Result.Success(list)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal getCustomerBookingsWithDetails: ${e.message}", e)
                Result.Error(e.message ?: "Gagal memuat riwayat booking")
            }
        }
    }

    suspend fun updateBookingDpProof(
        bookingId: String,
        customerId: String,
        newProofBytes: ByteArray,
        oldProofUrl: String?
    ): Result<Boolean> {
        return withContext(Dispatchers.IO) {
            try {
                val uploadResult = storageRepository.uploadImage(
                    bucketName = "dp-proofs",
                    folderPrefix = "dp_$customerId",
                    bytes = newProofBytes
                )
                if (uploadResult is Result.Error) {
                    return@withContext Result.Error(uploadResult.message)
                }
                val newUrl = (uploadResult as Result.Success).data.publicUrl
                val req = UpdateDpProofRequest(dpProofFile = newUrl, dpProofUrl = newUrl)
                SupabaseClient.client.from("bookings").update(req) {
                    filter { eq("id", bookingId) }
                }
                if (!oldProofUrl.isNullOrBlank() && oldProofUrl.contains("/dp-proofs/")) {
                    val oldFileName = oldProofUrl.substringAfter("/dp-proofs/")
                    if (oldFileName.isNotBlank()) {
                        storageRepository.deleteImage("dp-proofs", oldFileName)
                    }
                }
                Result.Success(true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal updateBookingDpProof ($bookingId): ${e.message}", e)
                Result.Error(e.message ?: "Gagal memperbarui bukti transfer DP")
            }
        }
    }
}