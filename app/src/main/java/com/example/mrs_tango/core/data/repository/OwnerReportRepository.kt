package com.example.mrs_tango.core.data.repository

import android.util.Log
import com.example.mrs_tango.core.data.model.TransactionReportModel
import com.example.mrs_tango.core.data.remote.SupabaseClient
import com.example.mrs_tango.core.utils.Result
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class OwnerReportRepository {

    companion object {
        private const val TAG = "OwnerReportRepo"
    }

    suspend fun getTransactions(startIsoDate: String?): Result<List<TransactionReportModel>> {
        return withContext(Dispatchers.IO) {
            try {
                val columns = Columns.raw("*, cashier:users!transactions_cashier_id_fkey(name)")
                val list = SupabaseClient.client.from("transactions")
                    .select(columns = columns) {
                        filter {
                            eq("status", "paid")
                            if (startIsoDate != null) {
                                gte("paid_at", startIsoDate)
                            }
                        }
                        order(column = "paid_at", order = Order.DESCENDING)
                    }
                    .decodeList<TransactionReportModel>()
                Result.Success(list)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal memuat laporan transaksi: ${e.message}", e)
                Result.Error(e.message ?: "Gagal memuat laporan transaksi")
            }
        }
    }
}