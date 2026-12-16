package com.example.mrs_tango.core.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// ==================== MODEL BACA (SELECT) ====================

@Serializable
data class CashierFnbMenuItem(
    val id: String,
    @SerialName("category_id")
    val categoryId: String,
    val name: String,
    val price: Int = 0,
    val stock: Int = 0,
    @SerialName("is_available")
    val isAvailable: Boolean = true
)

data class CheckoutCartItem(
    val item: CashierFnbMenuItem,
    val quantity: Int
) {
    val subtotal: Int get() = item.price * quantity
}

@Serializable
data class TransactionItemRow(
    val id: String? = null,
    @SerialName("transaction_id")
    val transactionId: String = "",
    @SerialName("fnb_item_id")
    val fnbItemId: String? = null,
    @SerialName("item_name")
    val itemName: String = "",
    val quantity: Int = 1,
    @SerialName("unit_price")
    val unitPrice: Int = 0,
    val subtotal: Int = 0
)

@Serializable
data class TransactionUserName(
    val name: String? = null
)

@Serializable
data class TransactionDeviceSummary(
    val name: String? = "Unit PS",
    @SerialName("consol_type")
    val consolType: String? = null
)

@Serializable
data class CashierTransactionSessionSummary(
    @SerialName("session_type")
    val sessionType: String? = "per_hour",
    @SerialName("duration_minutes")
    val durationMinutes: Int? = null,
    @SerialName("devices")
    val device: TransactionDeviceSummary? = null,
    @SerialName("customer")
    val customer: TransactionUserName? = null
)

@Serializable
data class CashierTransactionDetail(
    val id: String,
    @SerialName("session_id")
    val sessionId: String,
    @SerialName("cashier_id")
    val cashierId: String? = null,
    @SerialName("invoice_number")
    val invoiceNumber: String = "",
    @SerialName("gaming_total")
    val gamingTotal: Int = 0,
    @SerialName("fnb_total")
    val fnbTotal: Int = 0,
    @SerialName("grand_total")
    val grandTotal: Int = 0,
    @SerialName("dp_paid")
    val dpPaid: Int = 0,
    @SerialName("remaining_amount")
    val remainingAmount: Int = 0,
    @SerialName("amount_paid")
    val amountPaid: Int = 0,
    @SerialName("change_amount")
    val changeAmount: Int = 0,
    @SerialName("payment_method")
    val paymentMethod: String = "cash",
    val status: String = "paid",
    @SerialName("paid_at")
    val paidAt: String = "",
    @SerialName("cashier")
    val cashier: TransactionUserName? = null,
    @SerialName("play_sessions")
    val session: CashierTransactionSessionSummary? = null,
    @SerialName("transaction_items")
    val items: List<TransactionItemRow> = emptyList()
)

// ==================== REQUEST DTOs (INSERT / UPDATE) ====================

@Serializable
data class CreateTransactionRequest(
    @SerialName("session_id")
    val sessionId: String,
    @SerialName("cashier_id")
    val cashierId: String,
    @SerialName("invoice_number")
    val invoiceNumber: String,
    @SerialName("gaming_total")
    val gamingTotal: Int,
    @SerialName("fnb_total")
    val fnbTotal: Int,
    @SerialName("grand_total")
    val grandTotal: Int,
    @SerialName("dp_paid")
    val dpPaid: Int,
    @SerialName("remaining_amount")
    val remainingAmount: Int,
    @SerialName("amount_paid")
    val amountPaid: Int,
    @SerialName("change_amount")
    val changeAmount: Int,
    @SerialName("payment_method")
    val paymentMethod: String,
    val status: String = "paid",
    @SerialName("paid_at")
    val paidAt: String
)

@Serializable
data class CreateTransactionItemRequest(
    @SerialName("transaction_id")
    val transactionId: String,
    @SerialName("fnb_item_id")
    val fnbItemId: String,
    @SerialName("item_name")
    val itemName: String,
    val quantity: Int,
    @SerialName("unit_price")
    val unitPrice: Int,
    val subtotal: Int
)

@Serializable
data class CompleteSessionRequest(
    @SerialName("ended_at")
    val endedAt: String,
    @SerialName("duration_minutes")
    val durationMinutes: Int,
    @SerialName("gaming_cost")
    val gamingCost: Int,
    val status: String = "completed"
)

@Serializable
data class UpdateFnbStockRequest(
    val stock: Int,
    @SerialName("is_available")
    val isAvailable: Boolean
)