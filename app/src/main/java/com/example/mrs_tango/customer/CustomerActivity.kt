package com.example.mrs_tango.customer

import android.os.Bundle
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import com.example.mrs_tango.R
import com.example.mrs_tango.core.base.BaseDrawerActivity
import com.example.mrs_tango.customer.fnb.CustomerFnbCatalogFragment
import com.example.mrs_tango.customer.home.CustomerHomeFragment
import com.example.mrs_tango.customer.notification.CustomerNotificationFragment
import com.example.mrs_tango.core.ui.profile.ProfileFragment
import com.example.mrs_tango.customer.booking.history.CustomerBookingHistoryFragment
import com.example.mrs_tango.customer.schedule.CustomerScheduleFragment
import com.example.mrs_tango.customer.transaction.CustomerTransactionHistoryFragment
import com.example.mrs_tango.databinding.ActivityCustomerBinding

class CustomerActivity : BaseDrawerActivity() {

    private lateinit var binding: ActivityCustomerBinding

    private var currentMainTitle = "Beranda"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        binding = ActivityCustomerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        initDrawer(binding.drawerLayout, binding.navigationView, binding.toolbar)
        setupWindowInsets()
        unlockDrawer()

        binding.iconMenu.setOnClickListener {
            openDrawer()
        }

        binding.iconChat.setOnClickListener {
            Toast.makeText(this, "Fitur Chat belum tersedia", Toast.LENGTH_SHORT).show()
        }

        binding.iconNotif.setOnClickListener {
            replaceFragment(CustomerNotificationFragment(), "Notifikasi")
        }

        supportFragmentManager.addOnBackStackChangedListener {
            val count = supportFragmentManager.backStackEntryCount
            if (count > 0) {
                setToolbarBackMode("Form Booking")
                binding.iconChat.isVisible = false
                binding.iconNotif.isVisible = false
                binding.bottomNavView.isVisible = false
            } else {
                setToolbarDrawerMode(currentMainTitle)
                binding.iconChat.isVisible = true
                binding.iconNotif.isVisible = true
                binding.bottomNavView.isVisible = true
            }
        }

        binding.bottomNavView.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.home -> {
                    currentMainTitle = "Beranda"
                    replaceFragment(CustomerHomeFragment(), currentMainTitle)
                    true
                }
                R.id.schedule -> {
                    currentMainTitle = "Jadwal"
                    replaceFragment(CustomerScheduleFragment(), currentMainTitle)
                    true
                }
                R.id.profile -> {
                    currentMainTitle = "Profil"
                    replaceFragment(ProfileFragment(), currentMainTitle)
                    true
                }
                else -> false
            }
        }

        if (savedInstanceState == null) {
            currentMainTitle = "Beranda"
            replaceFragment(CustomerHomeFragment(), currentMainTitle)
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

    fun replaceFragment(fragment: Fragment, title: String? = null) {
        supportFragmentManager.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE)
        supportFragmentManager.beginTransaction()
            .replace(binding.fragmentContainer.id, fragment)
            .commit()
        title?.let {
            currentMainTitle = it
            setToolbarDrawerMode(it)
        }
    }

    override fun onProfileMenuItemSelected(itemId: Int) {
        when (itemId) {
            R.id.customer_profile_settings -> Toast.makeText(this, "Fitur Pengaturan segera hadir", Toast.LENGTH_SHORT).show()
            R.id.customer_profile_booking_history -> supportFragmentManager.beginTransaction()
                .replace(binding.fragmentContainer.id, CustomerBookingHistoryFragment())
                .addToBackStack(null)
                .commit()
            R.id.customer_profile_loyalty -> Toast.makeText(this, "Fitur Poin Royalti segera hadir", Toast.LENGTH_SHORT).show()
            else -> super.onProfileMenuItemSelected(itemId)
        }
    }

    override fun onDrawerItemSelected(itemId: Int) {
        when (itemId) {
            R.id.drawer_customer_profile -> {
                binding.bottomNavView.selectedItemId = R.id.profile
            }
            R.id.drawer_customer_home -> {
                binding.bottomNavView.selectedItemId = R.id.home
            }
            R.id.drawer_customer_booking_history -> {
                replaceFragment(CustomerBookingHistoryFragment(), "Riwayat Booking")
            }
            R.id.drawer_customer_fnb_catalog -> {
                replaceFragment(CustomerFnbCatalogFragment(), "Katalog FnB")
            }
            R.id.drawer_customer_transactions -> {
                replaceFragment(CustomerTransactionHistoryFragment(), "Riwayat Transaksi")
            }
        }
    }
}
