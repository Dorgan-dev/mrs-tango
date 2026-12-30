package com.example.mrs_tango.core.ui.notification

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.mrs_tango.core.data.model.NotificationModel
import com.example.mrs_tango.databinding.ItemNotificationBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class NotificationAdapter(
    private val onItemClick: (NotificationModel) -> Unit
) : ListAdapter<NotificationModel, NotificationAdapter.ViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemNotificationBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding, onItemClick)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class ViewHolder(
        private val binding: ItemNotificationBinding,
        private val onItemClick: (NotificationModel) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: NotificationModel) {
            val style = resolveVisualStyle(item.type)

            binding.tvNotifCategory.text = style.label
            binding.tvNotifCategory.setTextColor(style.accentColor)
            binding.ivNotifIcon.imageTintList = ColorStateList.valueOf(style.accentColor)
            binding.ivNotifIcon.backgroundTintList = ColorStateList.valueOf(style.circleBgColor)

            binding.tvNotifTitle.text = item.title
            binding.tvNotifBody.text = item.body
            binding.tvNotifTime.text = formatRelativeTime(item.createdAt)

            val isUnread = !item.isRead
            binding.viewUnreadDot.visibility = if (isUnread) View.VISIBLE else View.GONE
            binding.tvNotifTitle.setTypeface(null, if (isUnread) Typeface.BOLD else Typeface.NORMAL)
            binding.cardNotifRoot.setCardBackgroundColor(
                if (isUnread) Color.parseColor("#F1F8E9") else Color.WHITE
            )
            binding.cardNotifRoot.strokeColor =
                if (isUnread) Color.parseColor("#C5E1A5") else Color.parseColor("#E0E0E0")

            binding.cardNotifRoot.setOnClickListener {
                onItemClick(item)
            }
        }

        private data class CategoryStyle(
            val label: String,
            val accentColor: Int,
            val circleBgColor: Int
        )

        private fun resolveVisualStyle(type: String): CategoryStyle = when (type) {
            "booking_new", "booking_confirmed" -> CategoryStyle(
                label = "Booking",
                accentColor = Color.parseColor("#1B5E20"),
                circleBgColor = Color.parseColor("#E8F5E9")
            )
            "booking_rejected", "booking_canceled", "booking_canceled_after_confirm" -> CategoryStyle(
                label = "Pembatalan",
                accentColor = Color.parseColor("#C62828"),
                circleBgColor = Color.parseColor("#FFEBEE")
            )
            "booking_refunded" -> CategoryStyle(
                label = "Refund",
                accentColor = Color.parseColor("#EF6C00"),
                circleBgColor = Color.parseColor("#FFF3E0")
            )
            "transaction_paid" -> CategoryStyle(
                label = "Pembayaran",
                accentColor = Color.parseColor("#00695C"),
                circleBgColor = Color.parseColor("#E0F2F1")
            )
            "session_ending_soon", "session_time_up", "session_voided" -> CategoryStyle(
                label = "Sesi Bermain",
                accentColor = Color.parseColor("#1565C0"),
                circleBgColor = Color.parseColor("#E3F2FD")
            )
            "daily_summary" -> CategoryStyle(
                label = "Ringkasan Harian",
                accentColor = Color.parseColor("#4A148C"),
                circleBgColor = Color.parseColor("#F3E5F5")
            )
            else -> CategoryStyle(
                label = "Info",
                accentColor = Color.parseColor("#1B5E20"),
                circleBgColor = Color.parseColor("#E8F5E9")
            )
        }

        private fun formatRelativeTime(isoRaw: String): String {
            val timestampMs = parseIsoToMillis(isoRaw) ?: return "-"
            val diffMs = (System.currentTimeMillis() - timestampMs).coerceAtLeast(0L)
            val minutes = diffMs / 60_000L
            val hours = diffMs / 3_600_000L

            return when {
                minutes < 1 -> "Baru saja"
                minutes < 60 -> "$minutes mnt lalu"
                hours < 24 -> "$hours jam lalu"
                else -> {
                    val out = SimpleDateFormat("dd MMM • HH:mm", Locale("id", "ID"))
                    out.format(Date(timestampMs))
                }
            }
        }

        private fun parseIsoToMillis(raw: String): Long? {
            if (raw.isBlank()) return null
            val normalized = raw.trim()
                .replace(Regex("\\.\\d+"), "")
                .replace("Z", "+0000")
                .replace(Regex("([+-]\\d{2}):(\\d{2})$"), "$1$2")
            return runCatching {
                SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US).parse(normalized)?.time
            }.getOrNull()
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<NotificationModel>() {
        override fun areItemsTheSame(oldItem: NotificationModel, newItem: NotificationModel): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: NotificationModel, newItem: NotificationModel): Boolean {
            return oldItem == newItem
        }
    }
}