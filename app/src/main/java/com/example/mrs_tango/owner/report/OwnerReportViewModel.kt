package com.example.mrs_tango.owner.report

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mrs_tango.core.data.model.TransactionReportModel
import com.example.mrs_tango.core.data.repository.OwnerReportRepository
import com.example.mrs_tango.core.utils.Result
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

enum class ReportPeriod { TODAY, WEEK, MONTH, ALL }

data class ReportSummary(
    val totalRevenue: Int = 0,
    val totalCount: Int = 0,
    val cashRevenue: Int = 0,
    val qrisRevenue: Int = 0,
    val transactions: List<TransactionReportModel> = emptyList(),
    val period: ReportPeriod = ReportPeriod.TODAY
)

sealed class OwnerReportState {
    object Loading : OwnerReportState()
    data class Success(val summary: ReportSummary) : OwnerReportState()
    data class Error(val message: String) : OwnerReportState()
}

class OwnerReportViewModel(
    private val repository: OwnerReportRepository = OwnerReportRepository()
) : ViewModel() {

    private val _state = MutableStateFlow<OwnerReportState>(OwnerReportState.Loading)
    val state: StateFlow<OwnerReportState> = _state.asStateFlow()

    // Memuat transaksi sesuai periode lalu menghitung ringkasan pendapatan dan memperbarui state UI.
    fun loadReport(period: ReportPeriod = ReportPeriod.TODAY) {
        viewModelScope.launch {
            _state.value = OwnerReportState.Loading
            val startIso = buildStartIsoDate(period)

            when (val res = repository.getTransactions(startIso)) {
                is Result.Success -> {
                    val items = res.data
                    _state.value = OwnerReportState.Success(
                        ReportSummary(
                            totalRevenue = items.sumOf { it.totalAmount },
                            totalCount = items.size,
                            cashRevenue = items.filter { it.paymentMethod.equals("cash", true) }.sumOf { it.totalAmount },
                            qrisRevenue = items.filter { it.paymentMethod.equals("qris", true) }.sumOf { it.totalAmount },
                            transactions = items,
                            period = period
                        )
                    )
                }
                is Result.Error -> _state.value = OwnerReportState.Error(res.message)
                else -> Unit
            }
        }
    }

    // Menghasilkan tanggal awal dalam format ISO berdasarkan periode laporan yang dipilih atau null untuk semua waktu.
    private fun buildStartIsoDate(period: ReportPeriod): String? {
        if (period == ReportPeriod.ALL) return null
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            when (period) {
                ReportPeriod.WEEK -> add(Calendar.DAY_OF_YEAR, -6)
                ReportPeriod.MONTH -> set(Calendar.DAY_OF_MONTH, 1)
                else -> Unit
            }
        }
        return SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).format(cal.time)
    }
}