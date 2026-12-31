package com.example.mrs_tango.owner

import android.os.Bundle
import android.view.ViewGroup
import androidx.activity.enableEdgeToEdge
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.viewpager2.widget.ViewPager2
import com.example.mrs_tango.R
import com.example.mrs_tango.core.base.BaseDrawerActivity
import com.example.mrs_tango.core.ui.notification.NotificationFragment
import com.example.mrs_tango.core.ui.profile.ProfileFragment
import com.example.mrs_tango.databinding.ActivityOwnerBinding
import com.example.mrs_tango.owner.device.log.OwnerDeviceLogFragment
import com.example.mrs_tango.owner.settings.OwnerSettingsFragment
import com.example.mrs_tango.core.ui.chat.ChatListFragment
import com.example.mrs_tango.core.ui.chat.ChatRoomFragment

class OwnerActivity : BaseDrawerActivity() {

    private lateinit var binding: ActivityOwnerBinding

    private var isUsingViewPager = true
    private var currentOverlayTitle = "Profil Saya"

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
            navToPageIndex.entries
                .firstOrNull { it.value == position }
                ?.key
                ?.let { binding.bottomNavView.menu.findItem(it)?.isChecked = true }

            if (isUsingViewPager && supportFragmentManager.backStackEntryCount == 0) {
                pageTitles.getOrNull(position)?.let {
                    updateToolbar(it)
                }
            }
        }
    }

    fun selectBottomNavFromProfile(menuItemId: Int) {
        selectBottomNav(menuItemId)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        binding = ActivityOwnerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        initDrawer(binding.drawerLayout, binding.navigationView, binding.toolbar)
        setupWindowInsets()
        setupViewPagerAndBottomNav()
        setupBackStackListener()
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

        pageTitles.getOrNull(0)?.let {
            updateToolbar(it)
        }

        // Proses intent notifikasi dari status bar (cold start / redirect dari SplashScreenActivity)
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

    private fun setupViewPagerAndBottomNav() = with(binding) {
        viewPager.adapter = OwnerPagerAdapter(this@OwnerActivity)
        viewPager.registerOnPageChangeCallback(pageChangeCallback)

        bottomNavView.setOnItemSelectedListener { item ->
            val pageIndex = navToPageIndex[item.itemId]
                ?: return@setOnItemSelectedListener false
            isUsingViewPager = true
            clearBackStackIfNeeded()
            toggleContent(useViewPager = true)
            if (viewPager.currentItem != pageIndex) {
                viewPager.currentItem = pageIndex
            }
            pageTitles.getOrNull(pageIndex)?.let { setToolbarDrawerMode(it) }
            true
        }

        bottomNavView.setOnItemReselectedListener {
            isUsingViewPager = true
            clearBackStackIfNeeded()
            toggleContent(useViewPager = true)
            pageTitles.getOrNull(viewPager.currentItem)?.let { setToolbarDrawerMode(it) }
        }
    }

    private fun setupBackStackListener() {
        supportFragmentManager.addOnBackStackChangedListener {
            val count = supportFragmentManager.backStackEntryCount
            if (count > 0) {
                val topName = supportFragmentManager.getBackStackEntryAt(count - 1).name
                val backTitle = when (topName) {
                    "Notification" -> "Notifikasi"
                    else -> "Detail"
                }
                toggleContent(useViewPager = false)
                setToolbarBackMode(backTitle)
                binding.iconNotif.isVisible = false
                binding.bottomNavView.isVisible = false
            } else {
                binding.iconNotif.isVisible = true
                binding.bottomNavView.isVisible = true
                if (isUsingViewPager) {
                    toggleContent(useViewPager = true)
                    val title = pageTitles.getOrElse(binding.viewPager.currentItem) { "Dasbor Owner" }
                    setToolbarDrawerMode(title)
                } else {
                    toggleContent(useViewPager = false)
                    setToolbarDrawerMode(currentOverlayTitle)
                }
                refreshUnreadNotificationBadge()
            }
        }
    }

    private fun toggleContent(useViewPager: Boolean) = with(binding) {
        viewPager.isVisible = useViewPager
        fragmentContainer.isVisible = !useViewPager
    }

    private fun clearBackStackIfNeeded() {
        if (supportFragmentManager.backStackEntryCount > 0) {
            supportFragmentManager.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE)
        }
    }

    private fun selectBottomNav(menuItemId: Int) {
        val pageIndex = navToPageIndex[menuItemId] ?: return
        isUsingViewPager = true
        clearBackStackIfNeeded()
        toggleContent(useViewPager = true)
        binding.iconNotif.isVisible = true
        binding.iconChat.isVisible = true
        binding.bottomNavView.isVisible = true
        binding.bottomNavView.menu.findItem(menuItemId)?.isChecked = true
        if (binding.viewPager.currentItem != pageIndex) {
            binding.viewPager.setCurrentItem(pageIndex, false)
        }
        pageTitles.getOrNull(pageIndex)?.let { setToolbarDrawerMode(it) }
    }

    private fun replaceFragment(fragment: Fragment, title: String) {
        isUsingViewPager = false
        currentOverlayTitle = title
        clearBackStackIfNeeded()
        toggleContent(useViewPager = false)
        supportFragmentManager.beginTransaction()
            .replace(binding.fragmentContainer.id, fragment)
            .commit()
        setToolbarDrawerMode(title)
    }

    override fun openChatPage() {
        val count = supportFragmentManager.backStackEntryCount
        if (count > 0 && supportFragmentManager.getBackStackEntryAt(count - 1).name == "ChatList") {
            return
        }
        toggleContent(useViewPager = false)
        supportFragmentManager.beginTransaction()
            .replace(binding.fragmentContainer.id, ChatListFragment())
            .addToBackStack("ChatList")
            .commit()
    }

    override fun openChatRoomPage(roomId: String, partnerName: String, partnerRole: String) {
        if (roomId.isBlank()) {
            openChatPage()
            return
        }
        toggleContent(useViewPager = false)
        supportFragmentManager.beginTransaction()
            .replace(
                binding.fragmentContainer.id,
                ChatRoomFragment.newInstance(
                    roomId = roomId,
                    partnerName = partnerName,
                    partnerRole = partnerRole
                )
            )
            .addToBackStack("ChatRoom")
            .commit()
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

    override fun onProfileMenuItemSelected(itemId: Int) {
        when (itemId) {
            R.id.owner_profile_settings   -> replaceFragment(OwnerSettingsFragment(), "Pengaturan Toko")
            R.id.owner_profile_report     -> selectBottomNav(R.id.report)
            R.id.owner_profile_device_log -> replaceFragment(OwnerDeviceLogFragment(), "Log Perangkat")
            else -> super.onProfileMenuItemSelected(itemId)
        }
    }

    override fun openNotificationPage() {
        val count = supportFragmentManager.backStackEntryCount
        if (count > 0 && supportFragmentManager.getBackStackEntryAt(count - 1).name == "Notification") {
            return
        }
        toggleContent(useViewPager = false)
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
            "daily_summary" -> selectBottomNav(R.id.report)
            // Untuk saat ini booking/refund/session langsung buka daftar Notifikasi agar
            // detail audit (nama kasir, alasan, nominal) langsung terbaca.
            // Nanti tinggal ganti ke fragment khusus Owner jika sudah dibuat.
            "booking", "refund", "session" -> openNotificationPage()
            "chat" -> openChatRoomPage(roomId = referenceId)
            else -> openNotificationPage()
        }
    }

    override fun onDestroy() {
        binding.viewPager.unregisterOnPageChangeCallback(pageChangeCallback)
        binding.viewPager.adapter = null
        super.onDestroy()
    }
}