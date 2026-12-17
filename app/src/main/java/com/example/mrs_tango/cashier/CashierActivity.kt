
package com.example.mrs_tango.cashier

import android.os.Bundle
import android.view.ViewGroup
import androidx.activity.enableEdgeToEdge
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.viewpager2.widget.ViewPager2
import com.example.mrs_tango.R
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

    private val pageChangeCallback =
        object : ViewPager2.OnPageChangeCallback() {

            override fun onPageSelected(position: Int) {
                super.onPageSelected(position)

                with(binding) {
                    navToPageIndex.entries
                        .firstOrNull { it.value == position }
                        ?.key
                        ?.let { bottomNavView.menu.findItem(it)?.isChecked = true }

                    pageTitles.getOrNull(position)?.let {
                        updateToolbar(it)
                    }
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        binding = ActivityCashierBinding.inflate(layoutInflater)
        setContentView(binding.root)

        initDrawer(
            binding.drawerLayout,
            binding.navigationView,
            binding.toolbar
        )
        setupWindowInsets()
        setupViewPagerAndBottomNav()
        unlockDrawer()
        binding.iconMenu.setOnClickListener {
            openDrawer()
        }
    }

    private fun setupWindowInsets() {
        with(binding) {
            val initialPaddingLeft = main.paddingLeft
            val initialPaddingTop = main.paddingTop
            val initialPaddingRight = main.paddingRight
            val drawerParams =navigationView.layoutParams as ViewGroup.MarginLayoutParams
            val initialDrawerTop = drawerParams.topMargin
            val initialDrawerBottom = drawerParams.bottomMargin
            val bottomParams =bottomNavView.layoutParams as ViewGroup.MarginLayoutParams
            val initialBottomMargin = bottomParams.bottomMargin

            ViewCompat.setOnApplyWindowInsetsListener(drawerLayout) { _, insets ->
                val bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars()
                )
                main.setPadding(
                    initialPaddingLeft + bars.left,
                    initialPaddingTop + bars.top,
                    initialPaddingRight + bars.right,
                    0
                )
                drawerParams.topMargin =
                    initialDrawerTop + bars.top

                drawerParams.bottomMargin =
                    initialDrawerBottom + bars.bottom

                navigationView.layoutParams = drawerParams

                bottomParams.bottomMargin =
                    initialBottomMargin + bars.bottom

                bottomNavView.layoutParams = bottomParams

                WindowInsetsCompat.CONSUMED
            }
            ViewCompat.requestApplyInsets(drawerLayout)
        }
    }

    private fun setupViewPagerAndBottomNav() = with(binding) {
        viewPager.adapter = CashierPagerAdapter(this@CashierActivity)
        viewPager.registerOnPageChangeCallback(pageChangeCallback)

        bottomNavView.setOnItemSelectedListener { item ->
            val pageIndex = navToPageIndex[item.itemId]
                ?: return@setOnItemSelectedListener false

            toggleContent(useViewPager = true)

            if (viewPager.currentItem != pageIndex) {
                viewPager.currentItem = pageIndex
            }
            true
        }
    }

    private fun toggleContent(useViewPager: Boolean) = with(binding) {
        viewPager.isVisible = useViewPager
        fragmentContainer.isVisible = !useViewPager
    }

    fun navigateToTab(menuItemId: Int) {
        val pageIndex = navToPageIndex[menuItemId] ?: return
        toggleContent(useViewPager = true)
        binding.bottomNavView.selectedItemId = menuItemId

        if (binding.viewPager.currentItem != pageIndex) {
            binding.viewPager.currentItem = pageIndex
        }
    }

    override fun onDrawerItemSelected(itemId: Int) {
        when (itemId) {
            R.id.drawer_cashier_dashboard,
            R.id.nav_home -> navigateToTab(R.id.cashier_dashboard)
            R.id.drawer_cashier_booking ->
                navigateToTab(R.id.cashier_bookings)
            R.id.drawer_cashier_session ->
                navigateToTab(R.id.cashier_sessions)
            R.id.drawer_cashier_transaction ->
                navigateToTab(R.id.cashier_transactions)
        }
    }

    override fun onDestroy() {
        binding.viewPager.unregisterOnPageChangeCallback(pageChangeCallback)
        binding.viewPager.adapter = null

        super.onDestroy()
    }
}