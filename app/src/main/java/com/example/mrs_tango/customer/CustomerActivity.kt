package com.example.mrs_tango.customer

import android.content.Intent
import android.os.Bundle
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.lifecycleScope
import com.example.mrs_tango.R
import com.example.mrs_tango.core.ui.chat.ChatRoomFragment
import com.example.mrs_tango.auth.AuthActivity
import com.example.mrs_tango.auth.verification.VerificationFragment
import com.example.mrs_tango.core.auth.GoogleSignInHelper
import com.example.mrs_tango.core.base.BaseDrawerActivity
import com.example.mrs_tango.core.data.model.OtpPurpose
import com.example.mrs_tango.core.data.repository.AccountDeletionRepository
import com.example.mrs_tango.core.notification.FcmTokenManager
import com.example.mrs_tango.core.ui.notification.NotificationFragment
import com.example.mrs_tango.core.ui.profile.DeleteAccountBottomSheet
import com.example.mrs_tango.core.ui.profile.ProfileFragment
import com.example.mrs_tango.core.utils.Result
import com.example.mrs_tango.customer.booking.history.CustomerBookingHistoryFragment
import com.example.mrs_tango.customer.fnb.CustomerFnbCatalogFragment
import com.example.mrs_tango.customer.home.CustomerHomeFragment
import com.example.mrs_tango.customer.schedule.CustomerScheduleFragment
import com.example.mrs_tango.customer.transaction.CustomerTransactionHistoryFragment
import com.example.mrs_tango.databinding.ActivityCustomerBinding
import kotlinx.coroutines.launch

class CustomerActivity : BaseDrawerActivity() {

    private lateinit var binding: ActivityCustomerBinding

    private var currentMainTitle = "Beranda"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        supportFragmentManager.setFragmentResultListener(
            VerificationFragment.RESULT_KEY,
            this
        ) { _, bundle ->
            val purpose = bundle.getString(VerificationFragment.RESULT_PURPOSE)
            if (purpose == OtpPurpose.DELETE_ACCOUNT.value) {
                executeCustomerSoftDelete()
            }
        }

        binding = ActivityCustomerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        initDrawer(binding.drawerLayout, binding.navigationView, binding.toolbar)
        setupWindowInsets()
        unlockDrawer()

        binding.iconMenu.setOnClickListener {
            openDrawer()
        }

        binding.iconChat.setOnClickListener {
            openChatPage()
        }

        binding.iconNotif.setOnClickListener {
            openNotificationPage()
        }

        supportFragmentManager.addOnBackStackChangedListener {
            val count = supportFragmentManager.backStackEntryCount
            if (count > 0) {
                val topName = supportFragmentManager.getBackStackEntryAt(count - 1).name
                val backTitle = when (topName) {
                    "TransactionHistory" -> "Riwayat Transaksi"
                    "OtpDeleteAccount" -> "Konfirmasi Hapus Akun"
                    "BookingHistory" -> "Riwayat Booking"
                    "Notification" -> "Notifikasi"
                    "ChatRoom" -> "Kasir Izireps"
                    else -> "Form Booking"
                }
                setToolbarBackMode(backTitle)
                binding.iconChat.isVisible = false
                binding.iconNotif.isVisible = false
                binding.bottomNavView.isVisible = false
            } else {
                setToolbarDrawerMode(currentMainTitle)
                refreshUnreadChatBadge()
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

        consumeNotificationIntentIfNeeded(intent)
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
                val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
                val bottomPadding = if (bottomNavView.isVisible) {
                    ime.bottom
                } else {
                    maxOf(bars.bottom, ime.bottom)
                }

                main.setPadding(
                    initialPaddingLeft + bars.left,
                    initialPaddingTop + bars.top,
                    initialPaddingRight + bars.right,
                    bottomPadding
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
                .addToBackStack("BookingHistory")
                .commit()
            R.id.customer_profile_loyalty -> Toast.makeText(this, "Fitur Poin Royalti segera hadir", Toast.LENGTH_SHORT).show()
            R.id.profile_customer_delete_account -> {
                val sheet = DeleteAccountBottomSheet()
                sheet.onOtpSent = { email, userId, cooldown ->
                    val otpFragment = VerificationFragment.newInstance(
                        email = email,
                        purpose = OtpPurpose.DELETE_ACCOUNT,
                        userId = userId,
                        cooldownSeconds = cooldown
                    )
                    supportFragmentManager.beginTransaction()
                        .replace(binding.fragmentContainer.id, otpFragment)
                        .addToBackStack("OtpDeleteAccount")
                        .commit()
                }
                sheet.show(supportFragmentManager, "DeleteAccountBottomSheet")
            }
            else -> super.onProfileMenuItemSelected(itemId)
        }
    }

    private fun executeCustomerSoftDelete() {
        val prefs = getSharedPreferences("user_pref", MODE_PRIVATE)
        val userId = prefs.getString("user_id", "").orEmpty()
        if (userId.isBlank()) return

        lifecycleScope.launch {
            when (val res = AccountDeletionRepository().softDeleteCustomer(userId)) {
                is Result.Success -> {
                    FcmTokenManager.removeCurrentDeviceToken(this@CustomerActivity)
                    GoogleSignInHelper(this@CustomerActivity).clearSession()
                    prefs.edit().clear().commit()
                    Toast.makeText(
                        this@CustomerActivity,
                        "Akun Anda berhasil dihapus.",
                        Toast.LENGTH_LONG
                    ).show()
                    val intent = Intent(this@CustomerActivity, AuthActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    }
                    startActivity(intent)
                    finish()
                }
                is Result.Error -> {
                    Toast.makeText(this@CustomerActivity, res.message, Toast.LENGTH_LONG).show()
                }
                else -> {}
            }
        }
    }

    override fun openNotificationPage() {
        supportFragmentManager.beginTransaction()
            .replace(binding.fragmentContainer.id, NotificationFragment())
            .addToBackStack("Notification")
            .commit()
    }

    override fun navigateFromNotification(
        type: String,
        referenceType: String,
        referenceId: String,
        notificationId: String
    ) {
        when (referenceType) {
            "booking", "refund" -> {
                supportFragmentManager.beginTransaction()
                    .replace(binding.fragmentContainer.id, CustomerBookingHistoryFragment())
                    .addToBackStack("BookingHistory")
                    .commit()
            }
            "transaction" -> {
                supportFragmentManager.beginTransaction()
                    .replace(binding.fragmentContainer.id, CustomerTransactionHistoryFragment())
                    .addToBackStack("TransactionHistory")
                    .commit()
            }
            "session" -> {
                supportFragmentManager.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE)
                binding.bottomNavView.selectedItemId = R.id.schedule
            }
            "chat" -> openChatRoomPage(
                roomId = referenceId,
                partnerName = "Kasir Izireps",
                partnerRole = "cashier"
            )
            else -> openNotificationPage()
        }
    }

    override fun openChatPage() {
        val count = supportFragmentManager.backStackEntryCount
        if (count > 0 && supportFragmentManager.getBackStackEntryAt(count - 1).name == "ChatRoom") {
            return
        }
        supportFragmentManager.beginTransaction()
            .replace(binding.fragmentContainer.id, ChatRoomFragment.newCustomerInstance())
            .addToBackStack("ChatRoom")
            .commit()
    }

    override fun openChatRoomPage(roomId: String, partnerName: String, partnerRole: String) {
        val fragment = if (roomId.isNotBlank()) {
            ChatRoomFragment.newInstance(
                roomId = roomId,
                partnerName = "Kasir Izireps",
                partnerRole = "cashier"
            )
        } else {
            ChatRoomFragment.newCustomerInstance()
        }
        supportFragmentManager.beginTransaction()
            .replace(binding.fragmentContainer.id, fragment)
            .addToBackStack("ChatRoom")
            .commit()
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