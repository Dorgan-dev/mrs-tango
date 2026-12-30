package com.example.mrs_tango.auth

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.example.mrs_tango.R
import com.example.mrs_tango.cashier.CashierActivity
import com.example.mrs_tango.core.notification.IzirepsFirebaseMessagingService
import com.example.mrs_tango.customer.CustomerActivity
import com.example.mrs_tango.owner.OwnerActivity
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

@SuppressLint("CustomSplashScreen")
class SplashScreenActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_splash_screen)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        lifecycleScope.launch {
            val openedFromNotif = hasNotificationExtras(intent)
            if (!openedFromNotif) {
                delay(2000.milliseconds)
            }

            val sharedPref = getSharedPreferences("user_pref", MODE_PRIVATE)
            val isLoggedIn = sharedPref.getBoolean("is_logged_in", false)
            val role = (sharedPref.getString("user_role", null)
                ?: sharedPref.getString("role", null))?.trim()?.lowercase()

            Log.d(
                "SPLASH_CHECK",
                "is_logged_in=$isLoggedIn, role=$role, fromNotif=$openedFromNotif"
            )

            val targetActivity = if (isLoggedIn) {
                when (role) {
                    "owner" -> OwnerActivity::class.java
                    "cashier", "kasir" -> CashierActivity::class.java
                    "customer" -> CustomerActivity::class.java
                    else -> AuthActivity::class.java
                }
            } else {
                AuthActivity::class.java
            }

            val targetIntent = Intent(this@SplashScreenActivity, targetActivity).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }

            // Hanya teruskan payload notifikasi jika user sudah login dan menuju Activity role
            if (isLoggedIn && targetActivity != AuthActivity::class.java) {
                forwardNotificationExtras(intent, targetIntent)
            }

            startActivity(targetIntent)
            finish()
        }
    }

    private fun hasNotificationExtras(source: Intent?): Boolean {
        if (source == null) return false
        return source.getBooleanExtra(IzirepsFirebaseMessagingService.EXTRA_OPEN_NOTIFICATION, false) ||
                !source.getStringExtra(IzirepsFirebaseMessagingService.EXTRA_NOTIF_ID).isNullOrBlank() ||
                !source.getStringExtra(IzirepsFirebaseMessagingService.EXTRA_NOTIF_TYPE).isNullOrBlank() ||
                !source.getStringExtra(IzirepsFirebaseMessagingService.EXTRA_NOTIF_REF_TYPE).isNullOrBlank()
    }

    private fun forwardNotificationExtras(source: Intent?, target: Intent) {
        if (source == null || !hasNotificationExtras(source)) return

        val keys = listOf(
            IzirepsFirebaseMessagingService.EXTRA_NOTIF_ID,
            IzirepsFirebaseMessagingService.EXTRA_NOTIF_TYPE,
            IzirepsFirebaseMessagingService.EXTRA_NOTIF_REF_ID,
            IzirepsFirebaseMessagingService.EXTRA_NOTIF_REF_TYPE
        )

        target.putExtra(IzirepsFirebaseMessagingService.EXTRA_OPEN_NOTIFICATION, true)
        keys.forEach { key ->
            source.getStringExtra(key)?.let { target.putExtra(key, it) }
        }
    }
}