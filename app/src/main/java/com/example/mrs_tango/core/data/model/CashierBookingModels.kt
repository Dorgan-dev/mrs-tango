package com.example.mrs_tango.core.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CashierBookingDevice(
    val id: String? = null,
    val name: String? = "Unit PS",
    @SerialName("consol_type")
    val consolType: String? = null,
    val status: String? = "available"
)

@Serializable
data class CashierBookingCustomer(
    val id: String? = null,
    val name: String? = "Pelanggan",
    val phone: String? = null,
    val email: String? = null
)

@Serializable
data class CashierRefundItem(
    val id: String? = null,
    @SerialName("booking_id")
    val bookingId: String,
    @SerialName("processed_by")
    val processedBy: String? = null,
    @SerialName("refund_amount")
    val refundAmount: Int = 0,
    val reason: String = "",
    @SerialName("refund_method")
    val refundMethod: String = "transfer",
    @SerialName("processed_at")
    val processedAt: String? = null
)

@Serializable
data class CashierBookingItem(
    val id: String,
    @SerialName("device_id")
    val deviceId: String? = null,
    @SerialName("customer_id")
    val customerId: String? = null,
    @SerialName("verified_by")
    val verifiedBy: String? = null,
    @SerialName("usage_date")
    val usageDate: String? = null,
    @SerialName("start_time")
    val startTime: String? = null,
    @SerialName("time_tipe")
    val timeTipe: String? = "per_hour",
    @SerialName("end_time")
    val endTime: String? = null,
    @SerialName("duration_minutes")
    val durationMinutes: Int? = null,
    @SerialName("estimated_cost")
    val estimatedCost: Int? = null,
    @SerialName("dp_amount")
    val dpAmount: Int? = 0,
    @SerialName("dp_proof_url")
    val dpProofUrl: String? = null,
    @SerialName("dp_proof_file")
    val dpProofFile: String? = null,
    val status: String? = "pending",
    @SerialName("cancle_reason")
    val cancleReason: String? = null,
    @SerialName("canceled_by")
    val canceledBy: String? = null,
    @SerialName("verified_at")
    val verifiedAt: String? = null,
    @SerialName("created_at")
    val createdAt: String? = null,
    @SerialName("devices")
    val device: CashierBookingDevice? = null,
    @SerialName("customer")
    val customer: CashierBookingCustomer? = null,
    @SerialName("refunds")
    val refunds: List<CashierRefundItem> = emptyList()
) {
    val resolvedProofUrl: String?
        get() = dpProofFile?.takeIf { it.isNotBlank() } ?: dpProofUrl?.takeIf { it.isNotBlank() }

    val latestRefund: CashierRefundItem?
        get() = refunds.firstOrNull()

    val formattedSchedule: String
        get() {
            val date = usageDate ?: "-"
            val start = startTime?.take(5) ?: "--:--"
            val end = endTime?.take(5)
            return if (timeTipe == "per_hour" && end != null) {
                "$date • $start - $end (${(durationMinutes ?: 60) / 60} Jam)"
            } else {
                "$date • Mulai $start (Open Bill)"
            }
        }
}

// ==================== REQUEST DTOs ====================

@Serializable
data class ConfirmBookingRequest(
    val status: String = "confirmed",
    @SerialName("verified_by")
    val verifiedBy: String,
    @SerialName("verified_at")
    val verifiedAt: String,
    @SerialName("verify_at")
    val verifyAt: String
)

@Serializable
data class RejectBookingRequest(
    val status: String = "rejected",
    @SerialName("cancle_reason")
    val cancleReason: String,
    @SerialName("canceled_by")
    val canceledBy: String
)

@Serializable
data class UpdateDeviceStatusRequest(
    val status: String
)

@Serializable
data class CreateDeviceLogRequest(
    @SerialName("device_id")
    val deviceId: String,
    @SerialName("actor_id")
    val actorId: String?,
    @SerialName("from_status")
    val fromStatus: String,
    @SerialName("to_status")
    val toStatus: String,
    val note: String? = null
)

@Serializable
data class CreateRefundRequest(
    @SerialName("booking_id")
    val bookingId: String,
    @SerialName("processed_by")
    val processedBy: String?,
    @SerialName("refund_amount")
    val refundAmount: Int,
    val reason: String,
    @SerialName("refund_method")
    val refundMethod: String = "transfer"
)