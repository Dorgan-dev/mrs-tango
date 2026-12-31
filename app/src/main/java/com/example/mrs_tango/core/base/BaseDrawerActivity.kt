package com.example.mrs_tango.core.base

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.ActionBarDrawerToggle
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.content.ContextCompat
import androidx.core.view.GravityCompat
import androidx.drawerlayout.widget.DrawerLayout
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.mrs_tango.R
import com.example.mrs_tango.core.data.repository.ChatRepository
import com.example.mrs_tango.auth.AuthActivity
import com.example.mrs_tango.core.auth.GoogleSignInHelper
import com.example.mrs_tango.core.data.repository.NotificationRepository
import com.example.mrs_tango.core.notification.FcmTokenManager
import com.example.mrs_tango.core.notification.InAppNotificationBus
import com.example.mrs_tango.core.notification.InAppNotificationEvent
import com.example.mrs_tango.core.notification.IzirepsFirebaseMessagingService
import com.example.mrs_tango.core.notification.NotificationChannelHelper
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.navigation.NavigationView
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

abstract class BaseDrawerActivity : AppCompatActivity() {
    protected lateinit var drawerLayout: DrawerLayout
    protected lateinit var navigationView: NavigationView
    private var drawerToggle: ActionBarDrawerToggle? = null
    protected var baseToolbar: Toolbar? = null

    private val requestNotificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            if (isGranted) {
                lifecycleScope.launch { FcmTokenManager.syncCurrentUserToken(this@BaseDrawerActivity) }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NotificationChannelHelper.createChannels(this)
        requestNotificationPermissionIfNeeded()
        lifecycleScope.launch {
            FcmTokenManager.syncCurrentUserToken(this@BaseDrawerActivity)
        }
        observeInAppNotifications()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (::drawerLayout.isInitialized && drawerLayout.isDrawerOpen(GravityCompat.START)) {
                    drawerLayout.closeDrawer(GravityCompat.START)
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                    isEnabled = true
                }
            }
        })
    }

    override fun onResume() {
        super.onResume()
        InAppNotificationBus.isAppInForeground = true
        refreshUnreadNotificationBadge()
        refreshUnreadChatBadge()
    }

    override fun onPause() {
        super.onPause()
        InAppNotificationBus.isAppInForeground = false
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeNotificationIntentIfNeeded(intent)
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                requestNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun observeInAppNotifications() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                InAppNotificationBus.events.collect { event ->
                    if (event.referenceType.equals("chat", ignoreCase = true)) {
                        refreshUnreadChatBadge()
                        // Jangan tampilkan banner jika user sedang membuka room yang sama
                        if (InAppNotificationBus.activeChatRoomId != event.referenceId) {
                            showInAppNotificationBanner(event)
                        }
                    } else {
                        refreshUnreadNotificationBadge()
                        showInAppNotificationBanner(event)
                    }
                }
            }
        }
    }

    fun refreshUnreadChatBadge() {
        val userId = getSharedPreferences("user_pref", MODE_PRIVATE)
            .getString("user_id", "").orEmpty()
        if (userId.isBlank()) {
            onUnreadChatCountChanged(0)
            return
        }
        lifecycleScope.launch {
            val unread = ChatRepository().fetchUnreadChatCount(userId)
            onUnreadChatCountChanged(unread)
        }
    }

    /** Otomatis memperbarui TextView ber-ID tvChatBadge di toolbar bila sudah dipasang */
    protected open fun onUnreadChatCountChanged(count: Int) {
        val badgeView = baseToolbar?.findViewById<TextView>(R.id.tvChatBadge)
            ?: findViewById(R.id.tvChatBadge)
            ?: return
        if (count > 0) {
            badgeView.visibility = View.VISIBLE
            badgeView.text = if (count > 99) "99+" else count.toString()
        } else {
            badgeView.visibility = View.GONE
        }
    }

    protected open fun openChatPage() = Unit

    protected open fun openChatRoomPage(
        roomId: String,
        partnerName: String = "Chat",
        partnerRole: String = ""
    ) = Unit

    protected open fun showInAppNotificationBanner(event: InAppNotificationEvent) {
        val rootView = findViewById<View>(android.R.id.content) ?: return
        Snackbar.make(rootView, "${event.title}: ${event.body}", Snackbar.LENGTH_LONG)
            .setAction("Lihat") {
                onOpenNotificationFromBanner(event)
            }
            .setBackgroundTint(ContextCompat.getColor(this, R.color.dark_green))
            .setTextColor(Color.WHITE)
            .setActionTextColor(Color.parseColor("#FFE082"))
            .show()
    }

    protected open fun onOpenNotificationFromBanner(event: InAppNotificationEvent) {
        val userId = getSharedPreferences("user_pref", MODE_PRIVATE)
            .getString("user_id", "").orEmpty()

        if (event.notificationId.isNotBlank() && userId.isNotBlank()) {
            lifecycleScope.launch {
                NotificationRepository().markAsRead(event.notificationId, userId)
                refreshUnreadNotificationBadge()
            }
        }

        navigateFromNotification(
            type = event.type,
            referenceType = event.referenceType,
            referenceId = event.referenceId,
            notificationId = event.notificationId
        )
    }

    /** Panggil ulang setelah user membaca notifikasi agar badge langsung berkurang */
    fun refreshUnreadNotificationBadge() {
        val userId = getSharedPreferences("user_pref", MODE_PRIVATE)
            .getString("user_id", "").orEmpty()
        if (userId.isBlank()) {
            onUnreadNotificationCountChanged(0)
            return
        }
        lifecycleScope.launch {
            val unread = FcmTokenManager.fetchUnreadCount(userId)
            onUnreadNotificationCountChanged(unread)
        }
    }

    /** Default: otomatis update TextView ber-ID tvNotifBadge di toolbar bila sudah ditambahkan */
    protected open fun onUnreadNotificationCountChanged(count: Int) {
        val badgeView = baseToolbar?.findViewById<TextView>(R.id.tvNotifBadge)
            ?: findViewById<TextView>(R.id.tvNotifBadge)
            ?: return
        if (count > 0) {
            badgeView.visibility = View.VISIBLE
            badgeView.text = if (count > 99) "99+" else count.toString()
        } else {
            badgeView.visibility = View.GONE
        }
    }

    private var pendingNotificationIntent: Intent? = null

    protected fun consumeNotificationIntentIfNeeded(intent: Intent?) {
        val safeIntent = intent ?: return
        val hasManualFlag = safeIntent.getBooleanExtra(
            IzirepsFirebaseMessagingService.EXTRA_OPEN_NOTIFICATION,
            false
        )
        val notifId = safeIntent.getStringExtra(IzirepsFirebaseMessagingService.EXTRA_NOTIF_ID).orEmpty()
        val type = safeIntent.getStringExtra(IzirepsFirebaseMessagingService.EXTRA_NOTIF_TYPE).orEmpty()
        val refId = safeIntent.getStringExtra(IzirepsFirebaseMessagingService.EXTRA_NOTIF_REF_ID).orEmpty()
        val refType = safeIntent.getStringExtra(IzirepsFirebaseMessagingService.EXTRA_NOTIF_REF_TYPE).orEmpty()

        val hasFcmData = hasManualFlag ||
                notifId.isNotBlank() ||
                type.isNotBlank() ||
                refType.isNotBlank()

        if (!hasFcmData) return

        android.util.Log.d(
            "NotifRoute",
            "Consume intent -> type=$type, refType=$refType, refId=$refId, notifId=$notifId"
        )

        if (supportFragmentManager.isStateSaved) {
            pendingNotificationIntent = Intent(safeIntent)
            clearNotificationExtras(safeIntent)
            return
        }

        clearNotificationExtras(safeIntent)

        val userId = getSharedPreferences("user_pref", MODE_PRIVATE)
            .getString("user_id", "").orEmpty()

        if (notifId.isNotBlank() && userId.isNotBlank()) {
            lifecycleScope.launch {
                NotificationRepository().markAsRead(notifId, userId)
                refreshUnreadNotificationBadge()
            }
        }

        navigateFromNotification(type, refType.trim().lowercase(), refId, notifId)
    }

    override fun onResumeFragments() {
        super.onResumeFragments()
        pendingNotificationIntent?.let { queued ->
            pendingNotificationIntent = null
            consumeNotificationIntentIfNeeded(queued)
        }
    }

    private fun clearNotificationExtras(intent: Intent) {
        intent.removeExtra(IzirepsFirebaseMessagingService.EXTRA_OPEN_NOTIFICATION)
        intent.removeExtra(IzirepsFirebaseMessagingService.EXTRA_NOTIF_ID)
        intent.removeExtra(IzirepsFirebaseMessagingService.EXTRA_NOTIF_TYPE)
        intent.removeExtra(IzirepsFirebaseMessagingService.EXTRA_NOTIF_REF_ID)
        intent.removeExtra(IzirepsFirebaseMessagingService.EXTRA_NOTIF_REF_TYPE)
    }

    open fun navigateFromNotification(
        type: String,
        referenceType: String,
        referenceId: String,
        notificationId: String
    ) {
        openNotificationPage()
    }

    protected open fun openNotificationPage() = Unit

    protected fun initDrawer(drawer: DrawerLayout, navView: NavigationView, toolbar: Toolbar? = null) {
        this.drawerLayout = drawer
        this.navigationView = navView
        this.baseToolbar = toolbar

        toolbar?.let { tb ->
            tb.findViewById<View>(R.id.iconMenu)?.setOnClickListener {
                openDrawer()
            }
            unlockDrawer()
        }

        val prefs = getSharedPreferences("user_pref", MODE_PRIVATE)
        val role = (prefs.getString("user_role", null) ?: prefs.getString("role", "customer"))?.lowercase() ?: "customer"
        val userName = prefs.getString("user_name", null) ?: prefs.getString("name", "Pengguna") ?: "Pengguna"

        val headerView = navigationView.getHeaderView(0)
        headerView.findViewById<TextView>(R.id.tvHeaderName)?.text = userName
        headerView.findViewById<TextView>(R.id.tvHeaderRole)?.text = role.uppercase()

        navigationView.menu.clear()
        when (role) {
            "owner"   -> navigationView.inflateMenu(R.menu.owner_menu_drawer)
            "cashier" -> navigationView.inflateMenu(R.menu.cashier_menu_drawer)
            else      -> navigationView.inflateMenu(R.menu.customer_menu_drawer)
        }

        navigationView.setNavigationItemSelectedListener { menuItem ->
            if (menuItem.itemId == R.id.drawer_logout) {
                performLogout()
            } else {
                onDrawerItemSelected(menuItem.itemId)
            }
            drawerLayout.closeDrawer(GravityCompat.START)
            true
        }
    }

    fun setupToolbarWithDrawer(
        toolbar: Toolbar,
        title: String,
        iconColor: Int = Color.WHITE
    ) {
        setSupportActionBar(toolbar)
        supportActionBar?.title = title

        drawerLayout.setDrawerLockMode(DrawerLayout.LOCK_MODE_UNLOCKED)
        drawerToggle?.let { drawerLayout.removeDrawerListener(it) }

        drawerToggle = ActionBarDrawerToggle(
            this,
            drawerLayout,
            toolbar,
            R.string.drawer_open,
            R.string.drawer_close
        ).apply {
            drawerArrowDrawable.color = iconColor
        }

        drawerLayout.addDrawerListener(drawerToggle!!)
        drawerToggle!!.syncState()
    }

    fun updateToolbar(title: String) {
        baseToolbar?.findViewById<TextView>(R.id.toolbarTitle)?.text = title
    }

    fun openDrawer() {
        if (::drawerLayout.isInitialized) {
            drawerLayout.openDrawer(GravityCompat.START)
        }
    }

    fun unlockDrawer() {
        if (::drawerLayout.isInitialized) {
            drawerLayout.setDrawerLockMode(DrawerLayout.LOCK_MODE_UNLOCKED)
        }
    }

    fun setToolbarDrawerMode(title: String? = null) {
        title?.let { updateToolbar(it) }
        baseToolbar?.let { tb ->
            val iconMenu = tb.findViewById<ImageView>(R.id.iconMenu)
            iconMenu?.setImageResource(R.drawable.ic_menu)
            iconMenu?.imageTintList = ColorStateList.valueOf(Color.WHITE)
            iconMenu?.setOnClickListener {
                openDrawer()
            }
        }
        unlockDrawer()
    }

    fun setToolbarBackMode(title: String) {
        updateToolbar(title)
        baseToolbar?.let { tb ->
            val iconMenu = tb.findViewById<ImageView>(R.id.iconMenu)
            iconMenu?.setImageResource(androidx.appcompat.R.drawable.abc_ic_ab_back_material)
            iconMenu?.imageTintList = ColorStateList.valueOf(Color.WHITE)
            iconMenu?.setOnClickListener {
                onBackPressedDispatcher.onBackPressed()
            }
        }
        if (::drawerLayout.isInitialized) {
            drawerLayout.setDrawerLockMode(DrawerLayout.LOCK_MODE_LOCKED_CLOSED)
        }
    }

    fun setupToolbarWithBack(
        toolbar: Toolbar,
        title: String,
        iconColor: Int = Color.WHITE
    ) {
        setSupportActionBar(toolbar)
        supportActionBar?.apply {
            this.title = title
            setDisplayHomeAsUpEnabled(true)
            setDisplayShowHomeEnabled(true)
        }

        drawerLayout.setDrawerLockMode(DrawerLayout.LOCK_MODE_LOCKED_CLOSED)
        toolbar.navigationIcon?.setTint(iconColor)
        toolbar.setNavigationOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }
    }

    fun performLogout() {
        val sharedPref = getSharedPreferences("user_pref", MODE_PRIVATE)

        MaterialAlertDialogBuilder(this)
            .setTitle("Konfirmasi")
            .setMessage("Apakah anda ingin logout?")
            .setPositiveButton("Ya") { dialog, _ ->
                dialog.dismiss()
                lifecycleScope.launch {
                    FcmTokenManager.removeCurrentDeviceToken(this@BaseDrawerActivity)
                    GoogleSignInHelper(this@BaseDrawerActivity).clearSession()
                    sharedPref.edit().clear().commit()

                    val intent = Intent(this@BaseDrawerActivity, AuthActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    }
                    startActivity(intent)
                    finish()
                }
            }
            .setNegativeButton("Batal") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    open fun onProfileMenuItemSelected(itemId: Int) {
        when (itemId) {
            R.id.profile_terms -> Toast.makeText(
                this, "Syarat & Ketentuan Izireps", Toast.LENGTH_SHORT
            ).show()
            R.id.profile_help -> Toast.makeText(
                this, "Hubungi admin rental untuk bantuan", Toast.LENGTH_SHORT
            ).show()
        }
    }

    protected abstract fun onDrawerItemSelected(itemId: Int)
}