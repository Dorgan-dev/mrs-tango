package com.example.mrs_tango.owner

import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.viewpager2.adapter.FragmentStateAdapter
import com.example.mrs_tango.owner.cashier.OwnerCashierFragment
import com.example.mrs_tango.owner.dashboard.OwnerDashboardFragment
import com.example.mrs_tango.owner.device.OwnerDeviceFragment
import com.example.mrs_tango.owner.fnb.OwnerFnbFragment
import com.example.mrs_tango.owner.report.OwnerReportFragment

class OwnerPagerAdapter(activity: FragmentActivity) : FragmentStateAdapter(activity) {

    override fun getItemCount(): Int = 5

    override fun createFragment(position: Int): Fragment {
        return when (position) { // Urutkan sesuai posisi item di menu/bottom_nav_owner.xml
            0 -> OwnerDashboardFragment()
            1 -> OwnerReportFragment()
            2 -> OwnerDeviceFragment()
            3 -> OwnerCashierFragment()
            4 -> OwnerFnbFragment()
            else -> OwnerDashboardFragment()
        }
    }
}