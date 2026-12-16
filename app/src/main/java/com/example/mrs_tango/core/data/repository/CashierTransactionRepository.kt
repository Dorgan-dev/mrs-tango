package com.example.mrs_tango.core.data.repository

import android.util.Log
import com.example.mrs_tango.core.data.model.CashierFnbMenuItem
import com.example.mrs_tango.core.data.model.CashierSessionItem
import com.example.mrs_tango.core.data.model.CashierTransactionDetail
import com.example.mrs_tango.core.data.model.CheckoutCartItem
import com.example.mrs_tango.core.data.model.CompleteSessionRequest
import com.example.mrs_tango.core.data.model.CreateDeviceLogRequest
import com.example.mrs_tango.core.data.model.CreateTransactionItemRequest
import com.example.mrs_tango.core.data.model.CreateTransactionRequest
import com.example.mrs_tango.core.data.model.UpdateDeviceStatusRequest
import com.example.mrs_tango.core.data.model.UpdateFnbStockRequest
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

class CashierTransactionRepository {

    companion object {
        private const val TAG = "CashierTrxRepo"
    }

    suspend fun getAvailableFnbItems(): Result<List<CashierFnbMenuItem>> {
        return withContext(Dispatchers.IO) {
            try {
                val list = SupabaseClient.client.from("fnb_items")
                    .select {
                        filter {
                            eq("is_available", true)
                            gt("stock", 0)
                        }
                        order(column = "name", order = Order.ASCENDING)
                    }
                    .decodeList<CashierFnbMenuItem>()
                Result.Success(list)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal getAvailableFnbItems: ${e.message}", e)
                Result.Error(e.message ?: "Gagal memuat menu FnB")
            }
        }
    }

    suspend fun processCheckout(
        session: CashierSessionItem,
        cashierId: String,
        finalGamingTotal: Int,
        cartItems: List<CheckoutCartItem>,
        paymentMethod: String, // "cash", "qris", "transfer"
        amountPaid: Int
    ): Result<CashierTransactionDetail> {
        return withContext(Dispatchers.IO) {
            try {
                val nowIso = formatUtcIso(System.currentTimeMillis())
                val fnbTotal = cartItems.sumOf { it.subtotal }
                val grandTotal = finalGamingTotal + fnbTotal
                val dpPaid = session.booking?.dpAmount ?: 0
                val remainingAmount = (grandTotal - dpPaid).coerceAtLeast(0)

                if (amountPaid < remainingAmount) {
                    return@withContext Result.Error("Nominal bayar kurang dari sisa tagihan")
                }

                val changeAmount = (amountPaid - remainingAmount).coerceAtLeast(0)
                val invoiceNumber = generateInvoiceNumber()

                // 1. Simpan transaksi utama ke mobile.transactions
                val trxReq = CreateTransactionRequest(
                    sessionId = session.id,
                    cashierId = cashierId,
                    invoiceNumber = invoiceNumber,
                    gamingTotal = finalGamingTotal,
                    fnbTotal = fnbTotal,
                    grandTotal = grandTotal,
                    dpPaid = dpPaid,
                    remainingAmount = remainingAmount,
                    amountPaid = amountPaid,
                    changeAmount = changeAmount,
                    paymentMethod = paymentMethod,
                    status = "paid",
                    paidAt = nowIso
                )

                val savedTrx = SupabaseClient.client.from("transactions")
                    .insert(trxReq) { select() }
                    .decodeSingle<CashierTransactionDetail>()

                // 2. Simpan rincian FnB ke mobile.transaction_items & potong stok mobile.fnb_items
                if (cartItems.isNotEmpty()) {
                    val itemPayloads = cartItems.map { cart ->
                        CreateTransactionItemRequest(
                            transactionId = savedTrx.id,
                            fnbItemId = cart.item.id,
                            itemName = cart.item.name,
                            quantity = cart.quantity,
                            unitPrice = cart.item.price,
                            subtotal = cart.subtotal
                        )
                    }
                    SupabaseClient.client.from("transaction_items").insert(itemPayloads)

                    cartItems.forEach { cart ->
                        val remainingStock = (cart.item.stock - cart.quantity).coerceAtLeast(0)
                        SupabaseClient.client.from("fnb_items")
                            .update(
                                UpdateFnbStockRequest(
                                    stock = remainingStock,
                                    isAvailable = remainingStock > 0
                                )
                            ) {
                                filter { eq("id", cart.item.id) }
                            }
                    }
                }

                // 3. Tutup sesi di mobile.play_sessions
                val actualDuration = session.elapsedMinutesNow().coerceAtLeast(1)
                val finalDuration = if (session.sessionType == "per_hour") {
                    session.durationMinutes ?: actualDuration
                } else {
                    actualDuration
                }

                SupabaseClient.client.from("play_sessions")
                    .update(
                        CompleteSessionRequest(
                            endedAt = nowIso,
                            durationMinutes = finalDuration,
                            gamingCost = finalGamingTotal,
                            status = "completed"
                        )
                    ) {
                        filter { eq("id", session.id) }
                    }

                // 4. Kembalikan status unit PS ke available & catat ke mobile.device_logs
                SupabaseClient.client.from("devices")
                    .update(UpdateDeviceStatusRequest("available")) {
                        filter { eq("id", session.deviceId) }
                    }

                insertDeviceLog(
                    deviceId = session.deviceId,
                    actorId = cashierId,
                    fromStatus = "in_use",
                    toStatus = "available",
                    note = "Checkout selesai ($invoiceNumber)"
                )

                Result.Success(savedTrx)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal processCheckout (${session.id}): ${e.message}", e)
                Result.Error(e.message ?: "Gagal memproses pembayaran checkout")
            }
        }
    }

    suspend fun getTransactions(startIsoDate: String?): Result<List<CashierTransactionDetail>> {
        return withContext(Dispatchers.IO) {
            try {
                // Join eksplisit agar relasi ke mobile.users tidak ambigu
                val columns = Columns.raw(
                    "*, cashier:users!transactions_cashier_id_fkey(name), play_sessions(session_type, duration_minutes, devices(name, consol_type), customer:users!play_sessions_customer_id_fkey(name)), transaction_items(*)"
                )
                val list = SupabaseClient.client.from("transactions")
                    .select(columns = columns) {
                        filter {
                            if (startIsoDate != null) {
                                gte("paid_at", startIsoDate)
                            }
                        }
                        order(column = "paid_at", order = Order.DESCENDING)
                    }
                    .decodeList<CashierTransactionDetail>()
                Result.Success(list)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal getTransactions: ${e.message}", e)
                Result.Error(e.message ?: "Gagal memuat riwayat transaksi")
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

    private fun generateInvoiceNumber(): String {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val suffix = (100..999).random()
        return "INV-$stamp-$suffix"
    }

    private fun formatUtcIso(millis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date(millis))
    }
}