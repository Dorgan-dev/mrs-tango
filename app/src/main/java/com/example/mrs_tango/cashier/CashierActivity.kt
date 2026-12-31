package com.example.mrs_tango.cashier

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
import com.example.mrs_tango.databinding.ActivityCashierBinding
import com.example.mrs_tango.core.ui.chat.ChatListFragment
import com.example.mrs_tango.core.ui.chat.ChatRoomFragment

class CashierActivity : BaseDrawerActivity() {
    private lateinit var binding: ActivityCashierBinding

    private var isUsingViewPager = true
    private var currentOverlayTitle = "Profil Saya"

    private val navToPageIndex = mapOf(
        R.id.cashier_dashboard to 0,
        R.id.cashier_bookings to 1,
        R.id.cashier_devices to 2,
        R.id.cashier_sessions to 3,
        R.id.cashier_transactions to 4
    )

    private val pageTitles = arrayOf(
        "Dasbor Kasir",
        "Verifikasi Booking",
        "Daftar Perangkat",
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
                    if (isUsingViewPager && supportFragmentManager.backStackEntryCount == 0) {
                        pageTitles.getOrNull(position)?.let {
                            updateToolbar(it)
                        }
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
        viewPager.adapter = CashierPagerAdapter(this@CashierActivity)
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
                toggleContent(useViewPager = false)
                when (topName) {
                    "Notification" -> setToolbarBackMode("Notifikasi")
                    "ChatList" -> setToolbarBackMode("Chat")
                    "ChatRoom" -> {
                        // Judul nama lawan bicara diatur langsung oleh ChatRoomFragment.onResume()
                    }
                    else -> setToolbarBackMode("Detail")
                }
                binding.iconNotif.isVisible = false
                binding.iconChat.isVisible = false
                binding.bottomNavView.isVisible = false
            } else {
                binding.iconNotif.isVisible = true
                binding.iconChat.isVisible = true
                binding.bottomNavView.isVisible = true
                if (isUsingViewPager) {
                    toggleContent(useViewPager = true)
                    val defaultTitle = pageTitles.getOrElse(binding.viewPager.currentItem) {
                        pageTitles.first()
                    }
                    setToolbarDrawerMode(defaultTitle)
                } else {
                    toggleContent(useViewPager = false)
                    setToolbarDrawerMode(currentOverlayTitle)
                }
                refreshUnreadNotificationBadge()
                refreshUnreadChatBadge()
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

    fun navigateToTab(menuItemId: Int) {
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
            R.id.drawer_cashier_profile     -> replaceFragment(ProfileFragment(), "Profil Saya")
            R.id.drawer_cashier_dashboard   -> navigateToTab(R.id.cashier_dashboard)
            R.id.drawer_cashier_booking     -> navigateToTab(R.id.cashier_bookings)
            R.id.drawer_cashier_session     -> navigateToTab(R.id.cashier_sessions)
            R.id.drawer_cashier_transaction -> navigateToTab(R.id.cashier_transactions)
        }
    }

    override fun onProfileMenuItemSelected(itemId: Int) {
        when (itemId) {
            R.id.cashier_profile_booking     -> navigateToTab(R.id.cashier_bookings)
            R.id.cashier_profile_session     -> navigateToTab(R.id.cashier_sessions)
            R.id.cashier_profile_transaction -> navigateToTab(R.id.cashier_transactions)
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
            "booking" -> navigateToTab(R.id.cashier_bookings)
            "session" -> navigateToTab(R.id.cashier_sessions)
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