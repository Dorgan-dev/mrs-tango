package com.example.mrs_tango.owner

import android.os.Bundle
import android.view.ViewGroup
import androidx.activity.enableEdgeToEdge
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.get
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.viewpager2.widget.ViewPager2
import com.example.mrs_tango.R
import com.example.mrs_tango.core.base.BaseDrawerActivity
import com.example.mrs_tango.core.ui.profile.ProfileFragment
import com.example.mrs_tango.customer.booking.history.CustomerBookingHistoryFragment
import com.example.mrs_tango.databinding.ActivityOwnerBinding
import com.example.mrs_tango.owner.device.log.OwnerDeviceLogFragment
import com.example.mrs_tango.owner.fnb.OwnerFnbFragment
import com.example.mrs_tango.owner.settings.OwnerSettingsFragment

class OwnerActivity : BaseDrawerActivity() {

    private lateinit var binding: ActivityOwnerBinding

    private val navToPageIndex = mapOf(
        R.id.dashboard to 0,
        R.id.report to 1,
        R.id.device to 2,
        R.id.cashier to 3,
        R.id.fnb to 4
    )

    private val pageTitles = arrayOf(
        "Dasbor Owner",
        "Laporan Pendapatan",
        "Kelola Perangkat",
        "Kelola Kasir",
        "Kelola FnB"
    )

    private val pageChangeCallback = object : ViewPager2.OnPageChangeCallback() {
        override fun onPageSelected(position: Int) {
            super.onPageSelected(position)
            if (position in 0 until bottomNavViewMenuSize()) {
                binding.bottomNavView.menu[position].isChecked = true
            }
            pageTitles.getOrNull(position)?.let {
                updateToolbar(it)
            }
        }
    }

    fun selectBottomNavFromProfile(menuItemId: Int) {
        supportFragmentManager.popBackStack()
        selectBottomNav(menuItemId)
    }

    private fun bottomNavViewMenuSize(): Int {
        return binding.bottomNavView.menu.size()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        binding = ActivityOwnerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        initDrawer(binding.drawerLayout, binding.navigationView, binding.toolbar)
        setupWindowInsets()
        setupViewPagerAndBottomNav()
        unlockDrawer()

        binding.iconMenu.setOnClickListener {
            openDrawer()
        }

        pageTitles.getOrNull(0)?.let {
            updateToolbar(it)
        }
    }

    private fun setupWindowInsets() {
        with(binding) {
            val initialPaddingLeft = main.paddingLeft
            val initialPaddingTop = main.paddingTop
            val initialPaddingRight = main.paddingRight
            val drawerParams = navigationView.layoutParams as ViewGroup.MarginLayoutParams
            val initialDrawerTop = drawerParams.topMargin
            val initialDrawerBottom = drawerParams.bottomMargin
            val bottomParams = bottomNavView.layoutParams as ViewGroup.MarginLayoutParams
            val initialBottomMargin = bottomParams.bottomMargin

            ViewCompat.setOnApplyWindowInsetsListener(drawerLayout) { _, insets ->
                val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
                main.setPadding(
                    initialPaddingLeft + bars.left,
                    initialPaddingTop + bars.top,
                    initialPaddingRight + bars.right,
                    0
                )
                drawerParams.topMargin = initialDrawerTop + bars.top
                drawerParams.bottomMargin = initialDrawerBottom + bars.bottom
                navigationView.layoutParams = drawerParams
                bottomParams.bottomMargin = initialBottomMargin + bars.bottom
                bottomNavView.layoutParams = bottomParams
                WindowInsetsCompat.CONSUMED
            }
            ViewCompat.requestApplyInsets(drawerLayout)
        }
    }

    private fun setupViewPagerAndBottomNav() = with(binding) {
        viewPager.adapter = OwnerPagerAdapter(this@OwnerActivity)
        viewPager.registerOnPageChangeCallback(pageChangeCallback)

        bottomNavView.setOnItemSelectedListener { item ->
            navToPageIndex[item.itemId]?.let { pageIndex ->
                toggleContent(useViewPager = true)
                if (viewPager.currentItem != pageIndex) {
                    viewPager.currentItem = pageIndex
                }
                pageTitles.getOrNull(pageIndex)?.let {
                    setToolbarDrawerMode(it)
                }
                true
            } ?: false
        }
    }

    private fun toggleContent(useViewPager: Boolean) = with(binding) {
        viewPager.isVisible = useViewPager
        fragmentContainer.isVisible = !useViewPager
    }

    private fun replaceFragment(fragment: Fragment, title: String) {
        toggleContent(useViewPager = false)
        supportFragmentManager.beginTransaction()
            .replace(binding.fragmentContainer.id, fragment)
            .commit()
        setToolbarDrawerMode(title)
    }

    override fun onDrawerItemSelected(itemId: Int) {
        when (itemId) {
            R.id.drawer_owner_profile   -> replaceFragment(ProfileFragment(), "Profil Saya")
            R.id.drawer_owner_dashboard -> selectBottomNav(R.id.dashboard)
            R.id.drawer_owner_cashier   -> selectBottomNav(R.id.cashier)
            R.id.drawer_owner_logs      -> replaceFragment(OwnerDeviceLogFragment(), "Log Perangkat")
            R.id.drawer_owner_settings  -> replaceFragment(OwnerSettingsFragment(), "Pengaturan Toko")
        }
    }

    private fun selectBottomNav(menuItemId: Int) {
        toggleContent(useViewPager = true)
        binding.bottomNavView.selectedItemId = menuItemId
        val pageIndex = navToPageIndex[menuItemId] ?: 0
        pageTitles.getOrNull(pageIndex)?.let {
            setToolbarDrawerMode(it)
        }
    }

    override fun onProfileMenuItemSelected(itemId: Int) {
        when (itemId) {
            R.id.owner_profile_settings -> replaceFragment(OwnerSettingsFragment(), "Pengaturan Toko")
            R.id.owner_profile_report -> selectBottomNav(R.id.report)
            R.id.owner_profile_device_log -> replaceFragment(OwnerDeviceLogFragment(), "Log Perangkat")
            else -> super.onProfileMenuItemSelected(itemId)
        }
    }

    override fun onDestroy() {
        binding.viewPager.unregisterOnPageChangeCallback(pageChangeCallback)
        binding.viewPager.adapter = null
        super.onDestroy()
    }
}