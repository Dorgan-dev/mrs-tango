package com.example.mrs_tango.core.data.repository

import android.util.Log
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Serializable
data class CashierIdStatusRow(
    val id: String,
    val status: String? = null
)

@Serializable
data class CashierRecentTrxRow(
    val id: String,
    @SerialName("invoice_number")
    val invoiceNumber: String = "",
    @SerialName("grand_total")
    val grandTotal: Int = 0,
    @SerialName("payment_method")
    val paymentMethod: String = "cash",
    val status: String = "paid",
    @SerialName("paid_at")
    val paidAt: String = ""
)

data class CashierDashboardSummary(
    val pendingBookingsCount: Int,
    val confirmedBookingsCount: Int,
    val activeSessionsCount: Int,
    val availableDevicesCount: Int,
    val totalDevicesCount: Int,
    val todayRevenue: Int,
    val todayTransactionsCount: Int,
    val recentTransactions: List<CashierRecentTrxRow>
)

class CashierDashboardRepository {

    companion object {
        private const val TAG = "CashierDashboardRepo"
    }

    suspend fun getDashboardSummary(): Result<CashierDashboardSummary> {
        return withContext(Dispatchers.IO) {
            try {
                val bookings = SupabaseClient.client.from("bookings")
                    .select(columns = Columns.raw("id, status"))
                    .decodeList<CashierIdStatusRow>()

                val activeSessions = SupabaseClient.client.from("play_sessions")
                    .select(columns = Columns.raw("id, status")) {
                        filter { eq("status", "active") }
                    }
                    .decodeList<CashierIdStatusRow>()

                val devices = SupabaseClient.client.from("devices")
                    .select(columns = Columns.raw("id, status"))
                    .decodeList<CashierIdStatusRow>()

                val todayPrefix = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                val paidTransactions = SupabaseClient.client.from("transactions")
                    .select(
                        columns = Columns.raw(
                            "id, invoice_number, grand_total, payment_method, status, paid_at"
                        )
                    ) {
                        filter { eq("status", "paid") }
                        order(column = "paid_at", order = Order.DESCENDING)
                        limit(30)
                    }
                    .decodeList<CashierRecentTrxRow>()

                val todayTrx = paidTransactions.filter { it.paidAt.startsWith(todayPrefix) }

                val summary = CashierDashboardSummary(
                    pendingBookingsCount = bookings.count { it.status.equals("pending", true) },
                    confirmedBookingsCount = bookings.count { it.status.equals("confirmed", true) },
                    activeSessionsCount = activeSessions.size,
                    availableDevicesCount = devices.count { it.status.equals("available", true) },
                    totalDevicesCount = devices.size,
                    todayRevenue = todayTrx.sumOf { it.grandTotal },
                    todayTransactionsCount = todayTrx.size,
                    recentTransactions = paidTransactions.take(5)
                )

                Result.Success(summary)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal memuat dashboard kasir: ${e.message}", e)
                Result.Error(e.message ?: "Gagal memuat ringkasan operasional kasir")
            }
        }
    }
}