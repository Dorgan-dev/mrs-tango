package com.example.mrs_tango.cashier

import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.viewpager2.adapter.FragmentStateAdapter
import com.example.mrs_tango.cashier.booking.CashierBookingFragment
import com.example.mrs_tango.cashier.dashboard.CashierDashboardFragment
import com.example.mrs_tango.cashier.session.CashierSessionFragment
import com.example.mrs_tango.cashier.transaction.CashierTransactionFragment

class CashierPagerAdapter(fragmentActivity: FragmentActivity) : FragmentStateAdapter(fragmentActivity) {

    override fun getItemCount(): Int = 4

    override fun createFragment(position: Int): Fragment {
        return when (position) {
            0 -> CashierDashboardFragment()
            1 -> CashierBookingFragment()
            2 -> CashierSessionFragment()
            3 -> CashierTransactionFragment()
            else -> CashierDashboardFragment()
        }
    }
}