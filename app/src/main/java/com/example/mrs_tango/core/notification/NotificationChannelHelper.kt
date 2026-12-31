package com.example.mrs_tango.core.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build

object NotificationChannelHelper {

    const val CHANNEL_BOOKING = "booking_channel"
    const val CHANNEL_SESSION = "session_channel"
    const val CHANNEL_REPORT = "report_channel"
    const val CHANNEL_CHAT = "chat_channel"

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val channels = listOf(
            NotificationChannel(
                CHANNEL_BOOKING,
                "Booking & Transaksi",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifikasi booking baru, konfirmasi, pembatalan, refund, dan pembayaran."
            },
            NotificationChannel(
                CHANNEL_SESSION,
                "Sesi Bermain",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Pengingat sisa waktu bermain hampir habis, selesai, atau pembatalan sesi."
            },
            NotificationChannel(
                CHANNEL_REPORT,
                "Laporan & Ringkasan",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Ringkasan operasional harian tutup toko untuk Owner."
            },
            NotificationChannel(
                CHANNEL_CHAT,
                "Pesan Chat",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifikasi pesan masuk antara Owner, Kasir, dan Customer."
            }
        )

        channels.forEach { manager.createNotificationChannel(it) }
    }

    fun resolveChannelId(type: String): String = when (type) {
        "chat_message" -> CHANNEL_CHAT
        "session_ending_soon", "session_time_up", "session_voided" -> CHANNEL_SESSION
        "daily_summary" -> CHANNEL_REPORT
        else -> CHANNEL_BOOKING
    }
}