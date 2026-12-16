package com.example.mrs_tango.cashier.dashboard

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
import com.example.mrs_tango.R
import com.example.mrs_tango.cashier.CashierActivity
import com.example.mrs_tango.core.utils.toRupiah
import com.example.mrs_tango.databinding.FragmentCashierDashboardBinding
import kotlinx.coroutines.launch

class CashierDashboardFragment : Fragment() {

    private var _binding: FragmentCashierDashboardBinding? = null
    private val binding get() = _binding!!

    private val viewModel: CashierDashboardViewModel by viewModels()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCashierDashboardBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnOpenBookings.setOnClickListener {
            (activity as? CashierActivity)?.selectBottomNav(R.id.cashier_booking)
        }
        binding.cardPendingBookings.setOnClickListener {
            (activity as? CashierActivity)?.selectBottomNav(R.id.cashier_booking)
        }
        binding.btnQuickStartSession.setOnClickListener {
            (activity as? CashierActivity)?.selectBottomNav(R.id.cashier_session)
        }
        binding.cardActiveSessions.setOnClickListener {
            (activity as? CashierActivity)?.selectBottomNav(R.id.cashier_session)
        }
        binding.btnRefreshDashboard.setOnClickListener {
            viewModel.loadSummary()
        }

        observeViewModel()
    }

    override fun onResume() {
        super.onResume()
        viewModel.loadSummary()
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.state.collect { state ->
                        when (state) {
                            is CashierDashboardState.Loading -> {
                                binding.progressBar.visibility = View.VISIBLE
                            }
                            is CashierDashboardState.Success -> {
                                binding.progressBar.visibility = View.GONE
                                val s = state.summary

                                binding.tvPendingBookingCount.text = "${s.pendingBookingsCount} Pesanan Pending"
                                binding.tvConfirmedBookingCount.text = "${s.confirmedBookingsCount} Booking Siap Main (Confirmed)"
                                binding.tvActiveSessionsCount.text = s.activeSessionsCount.toString()
                                binding.tvAvailableDevicesCount.text = "${s.availableDevicesCount} / ${s.totalDevicesCount}"
                                binding.tvTodayRevenue.text = s.todayRevenue.toRupiah()
                                binding.tvTodayTrxCount.text = "${s.todayTransactionsCount} Transaksi Lunas Hari Ini"

                                binding.tvRecentTransactions.text = if (s.recentTransactions.isEmpty()) {
                                    "Belum ada transaksi lunas."
                                } else {
                                    s.recentTransactions.joinToString("\n") { tx ->
                                        "• ${tx.invoiceNumber} (${tx.paymentMethod.uppercase()}) — ${tx.grandTotal.toRupiah()}"
                                    }
                                }
                            }
                            is CashierDashboardState.Error -> {
                                binding.progressBar.visibility = View.GONE
                            }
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