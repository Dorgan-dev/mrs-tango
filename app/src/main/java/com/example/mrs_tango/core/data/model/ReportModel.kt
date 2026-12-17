package com.example.mrs_tango.core.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class TransactionCashierSummary(
    val name: String = "Kasir"
)

@Serializable
data class TransactionReportModel(
    val id: String,
    @SerialName("cashier_id")
    val cashierId: String? = null,
    @SerialName("payment_method")
    val paymentMethod: String = "cash", // "cash" | "qris" | "transfer"
    @SerialName("grand_total")
    val grandTotal: Int = 0,
    val status: String = "paid", // "paid"
    @SerialName("paid_at")
    val paidAt: String = "",
    @SerialName("cashier")
    val cashier: TransactionCashierSummary? = null
)



