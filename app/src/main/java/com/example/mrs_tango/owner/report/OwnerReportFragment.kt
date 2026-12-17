
package com.example.mrs_tango.owner.report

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
import com.example.mrs_tango.core.utils.toRupiah
import com.example.mrs_tango.databinding.FragmentOwnerReportBinding
import kotlinx.coroutines.launch

class OwnerReportFragment : Fragment() {

    private var _binding: FragmentOwnerReportBinding? = null
    private val binding get() = _binding!!

    private val viewModel: OwnerReportViewModel by viewModels()
    private val adapter = OwnerTransactionAdapter()

    // Membuat tampilan fragment menggunakan ViewBinding.
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentOwnerReportBinding.inflate(inflater, container, false)
        return binding.root
    }

    // Mengatur RecyclerView, filter laporan, dan mengamati perubahan data laporan.
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.rvTransactions.layoutManager = LinearLayoutManager(requireContext())
        binding.rvTransactions.adapter = adapter

        binding.chipToday.setOnClickListener { viewModel.loadReport(ReportPeriod.TODAY) }
        binding.chipWeek.setOnClickListener { viewModel.loadReport(ReportPeriod.WEEK) }
        binding.chipMonth.setOnClickListener { viewModel.loadReport(ReportPeriod.MONTH) }
        binding.chipAll.setOnClickListener { viewModel.loadReport(ReportPeriod.ALL) }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    when (state) {
                        is OwnerReportState.Loading -> {
                            binding.progressBar.visibility = View.VISIBLE
                        }

                        is OwnerReportState.Success -> {
                            binding.progressBar.visibility = View.GONE
                            val s = state.summary

                            binding.tvTotalRevenue.text = s.totalRevenue.toRupiah()
                            binding.tvTotalCount.text = "${s.totalCount} Transaksi Lunas"
                            binding.tvCashRevenue.text = s.cashRevenue.toRupiah()
                            binding.tvQrisRevenue.text = s.qrisRevenue.toRupiah()

                            adapter.submitList(s.transactions)
                        }

                        is OwnerReportState.Error -> {
                            binding.progressBar.visibility = View.GONE
                            Toast.makeText(
                                requireContext(),
                                state.message,
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }
            }
        }

        viewModel.loadReport(ReportPeriod.TODAY)
    }

    // Membersihkan binding ketika tampilan fragment dihancurkan.
    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}