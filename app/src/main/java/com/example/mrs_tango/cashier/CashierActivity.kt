package com.example.mrs_tango.cashier

import android.os.Bundle
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.get
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.viewpager2.widget.ViewPager2
import com.example.mrs_tango.R
import com.example.mrs_tango.cashier.transaction.CashierTransactionFragment
import com.example.mrs_tango.core.base.BaseDrawerActivity
import com.example.mrs_tango.databinding.ActivityCashierBinding

class CashierActivity : BaseDrawerActivity() {

    private lateinit var binding: ActivityCashierBinding

    private val navToPageIndex = mapOf(
        R.id.cashier_dashboard to 0,
        R.id.cashier_bookings to 1,
        R.id.cashier_sessions to 2,
        R.id.cashier_transactions to 3
    )

    private val pageTitles = arrayOf(
        "Dashboard Kasir",
        "Verifikasi Booking",
        "Sesi Bermain",
        "Riwayat Transaksi"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        binding = ActivityCashierBinding.inflate(layoutInflater)
        setContentView(binding.root)

        initDrawer(binding.drawerLayout, binding.navigationView, binding.toolbar)

        findViewById<View>(R.id.main)?.let { mainView ->
            ViewCompat.setOnApplyWindowInsetsListener(mainView) { v, insets ->
                val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
                v.setPadding(systemBars.left, systemBars.top, systemBars.right, 0)
                insets
            }
        }

        setupViewPagerAndBottomNav()
    }

    private fun setupViewPagerAndBottomNav() = with(binding) {
        viewPager.adapter = CashierPagerAdapter(this@CashierActivity)

        viewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                super.onPageSelected(position)
                if (position in 0 until bottomNavView.menu.size()) {
                    bottomNavView.menu[position].isChecked = true
                }
                if (position in pageTitles.indices) {
                    updateToolbar(pageTitles[position])
                }
            }
        })

        bottomNavView.setOnItemSelectedListener { item ->
            navToPageIndex[item.itemId]?.let { pageIndex ->
                toggleContent(useViewPager = true)
                viewPager.currentItem = pageIndex
                true
            } ?: false
        }
    }

    private fun toggleContent(useViewPager: Boolean) = with(binding) {
        viewPager.isVisible = useViewPager
        fragmentContainer.isVisible = !useViewPager
    }

    fun navigateToTab(menuItemId: Int) {
        toggleContent(useViewPager = true)
        binding.bottomNavView.selectedItemId = menuItemId
    }

    fun replaceFragment(fragment: Fragment) {
        toggleContent(useViewPager = false)
        supportFragmentManager.beginTransaction()
            .replace(binding.fragmentContainer.id, fragment)
            .commit()
    }

    override fun onDrawerItemSelected(itemId: Int) {
        when (itemId) {
            R.id.drawer_cashier_dashboard, R.id.nav_home -> navigateToTab(R.id.cashier_dashboard)
            R.id.drawer_cashier_booking -> navigateToTab(R.id.cashier_bookings)
            R.id.drawer_cashier_session -> navigateToTab(R.id.cashier_sessions)
//            R.id.drawer_cashier_transaction -> navigateToTab(R.id.cashier_transactions)
            R.id.drawer_cashier_transaction -> {
                replaceFragment(CashierTransactionFragment())
                updateToolbar("Riwayat Transaksi")
                true
            }
        }
    }
}