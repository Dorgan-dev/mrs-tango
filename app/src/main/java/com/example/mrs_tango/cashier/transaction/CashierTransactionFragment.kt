package com.example.mrs_tango.cashier.transaction

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.mrs_tango.core.data.model.CashierTransactionDetail
import com.example.mrs_tango.core.utils.toRupiah
import com.example.mrs_tango.databinding.FragmentCashierTransactionBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

class CashierTransactionFragment : Fragment() {

    private var _binding: FragmentCashierTransactionBinding? = null
    private val binding get() = _binding!!

    private val viewModel: CashierTransactionViewModel by viewModels()
    private lateinit var adapter: CashierTransactionAdapter
    private var currentPeriod = CashierTrxPeriod.TODAY

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCashierTransactionBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = CashierTransactionAdapter { trx -> showReceiptDialog(trx) }
        binding.rvCashierTransactions.layoutManager = LinearLayoutManager(requireContext())
        binding.rvCashierTransactions.adapter = adapter

        binding.chipTrxToday.setOnClickListener {
            currentPeriod = CashierTrxPeriod.TODAY
            viewModel.loadTransactions(currentPeriod)
        }
        binding.chipTrxWeek.setOnClickListener {
            currentPeriod = CashierTrxPeriod.WEEK
            viewModel.loadTransactions(currentPeriod)
        }
        binding.chipTrxAll.setOnClickListener {
            currentPeriod = CashierTrxPeriod.ALL
            viewModel.loadTransactions(currentPeriod)
        }

        observeViewModel()
    }

    override fun onResume() {
        super.onResume()
        viewModel.loadTransactions(currentPeriod)
    }

    private fun showReceiptDialog(trx: CashierTransactionDetail) {
        val detailText = buildString {
            appendLine("No. Invoice : ${trx.invoiceNumber}")
            appendLine("Tanggal     : ${trx.paidAt.replace("T", " ").take(16)}")
            appendLine("Unit PS     : ${trx.session?.device?.name ?: "-"}")
            appendLine("Pelanggan   : ${trx.session?.customer?.name ?: "Walk-In"}")
            appendLine("Kasir       : ${trx.cashier?.name ?: "-"}")
            appendLine("--------------------------------")
            appendLine("Sewa PS     : ${trx.gamingTotal.toRupiah()}")
            if (trx.items.isNotEmpty()) {
                appendLine("Pesanan FnB :")
                trx.items.forEach { item ->
                    appendLine("  • ${item.itemName} x${item.quantity} = ${item.subtotal.toRupiah()}")
                }
            }
            appendLine("Total FnB   : ${trx.fnbTotal.toRupiah()}")
            appendLine("--------------------------------")
            appendLine("Grand Total : ${trx.grandTotal.toRupiah()}")
            appendLine("DP Terbayar : -${trx.dpPaid.toRupiah()}")
            appendLine("Sisa Tagihan: ${trx.remainingAmount.toRupiah()}")
            appendLine("Dibayar     : ${trx.amountPaid.toRupiah()} (${trx.paymentMethod.uppercase()})")
            append("Kembalian   : ${trx.changeAmount.toRupiah()}")
        }

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Detail Struk Transaksi")
            .setMessage(detailText)
            .setPositiveButton("Tutup", null)
            .show()
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.trxListState.collect { state ->
                        when (state) {
                            is CashierTrxListState.Loading -> binding.progressBar.visibility = View.VISIBLE
                            is CashierTrxListState.Success -> {
                                binding.progressBar.visibility = View.GONE
                                binding.tvPeriodRevenue.text = state.totalRevenue.toRupiah()
                                binding.tvPeriodCount.text = "${state.transactions.size} Transaksi"
                                adapter.submitList(state.transactions)
                                binding.tvEmptyTrx.visibility =
                                    if (state.transactions.isEmpty()) View.VISIBLE else View.GONE
                            }
                            is CashierTrxListState.Error -> binding.progressBar.visibility = View.GONE
                        }
                    }
                }

                launch {
                    viewModel.toastMessage.collect { msg ->
                        Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}