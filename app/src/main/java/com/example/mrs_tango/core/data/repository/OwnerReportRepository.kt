package com.example.mrs_tango.core.data.repository

import com.example.mrs_tango.core.data.model.TransactionReportModel
import com.example.mrs_tango.core.data.remote.SupabaseClient
import com.example.mrs_tango.core.utils.Result
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class OwnerReportRepository {

    suspend fun getTransactions(startIsoDate: String?): Result<List<TransactionReportModel>> {
        return withContext(Dispatchers.IO) {
            try {
                val columns = Columns.raw("*, users(full_name)")
                val list = SupabaseClient.client.from("transactions")
                    .select(columns = columns) {
                        filter {
                            eq("status", "paid")
                            if (startIsoDate != null) {
                                gte("created_at", startIsoDate)
                            }
                        }
                        order(column = "created_at", order = Order.DESCENDING)
                    }
                    .decodeList<TransactionReportModel>()
                Result.Success(list)
            } catch (e: Exception) {
                Result.Error(e.message ?: "Gagal memuat laporan transaksi")
            }
        }
    }
}