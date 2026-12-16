package com.example.mrs_tango.cashier.booking

import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.mrs_tango.core.data.model.CashierBookingItem
import com.example.mrs_tango.core.utils.toRupiah
import com.example.mrs_tango.databinding.ItemCashierBookingBinding

class CashierBookingAdapter(
    private val onViewProof: (String) -> Unit,
    private val onConfirm: (CashierBookingItem) -> Unit,
    private val onReject: (CashierBookingItem) -> Unit,
    private val onRefund: (CashierBookingItem) -> Unit
) : ListAdapter<CashierBookingItem, CashierBookingAdapter.ViewHolder>(DiffCallback) {

    inner class ViewHolder(private val binding: ItemCashierBookingBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(item: CashierBookingItem) {
            val custName = item.customer?.name ?: "Pelanggan"
            val custPhone = item.customer?.phone?.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
            binding.tvCustomerName.text = "$custName$custPhone"

            val deviceLabel = buildString {
                append(item.device?.name ?: "Unit PS")
                if (!item.device?.consolType.isNullOrBlank()) append(" (${item.device?.consolType})")
            }
            binding.tvDeviceAndSchedule.text = "$deviceLabel\n${item.formattedSchedule}"

            binding.tvCostInfo.text = if (item.estimatedCost != null) {
                "Estimasi: ${item.estimatedCost.toRupiah()}"
            } else {
                "Estimasi: Open Bill"
            }
            binding.tvDpInfo.text = "DP: ${(item.dpAmount ?: 0).toRupiah()}"

            val status = (item.status ?: "pending").lowercase()
            val (label, bgColor, textColor) = when (status) {
                "pending" -> Triple("MENUNGGU", "#FFF8E1", "#F57F17")
                "confirmed" -> Triple("TERKONFIRMASI", "#E8F5E9", "#1B5E20")
                "completed" -> Triple("SELESAI", "#E3F2FD", "#1565C0")
                "rejected" -> Triple("DITOLAK", "#FFEBEE", "#C62828")
                "cancelled" -> Triple("DIBATALKAN", "#FFEBEE", "#C62828")
                else -> Triple(status.uppercase(), "#ECEFF1", "#455A64")
            }
            binding.tvStatusBadge.text = label
            binding.tvStatusBadge.backgroundTintList = ColorStateList.valueOf(Color.parseColor(bgColor))
            binding.tvStatusBadge.setTextColor(Color.parseColor(textColor))

            // Bukti Transfer DP
            val proofUrl = item.resolvedProofUrl
            if (proofUrl != null) {
                binding.btnViewProof.visibility = View.VISIBLE
                binding.btnViewProof.setOnClickListener { onViewProof(proofUrl) }
            } else {
                binding.btnViewProof.visibility = View.GONE
            }

            // Alasan Penolakan / Pembatalan
            if (!item.cancleReason.isNullOrBlank()) {
                binding.tvCancelReason.visibility = View.VISIBLE
                binding.tvCancelReason.text = "Alasan: ${item.cancleReason}"
            } else {
                binding.tvCancelReason.visibility = View.GONE
            }

            // Info Refund
            val refund = item.latestRefund
            if (refund != null) {
                binding.tvRefundInfo.visibility = View.VISIBLE
                binding.tvRefundInfo.text =
                    "Refund Dicatat: ${refund.refundAmount.toRupiah()} (${refund.refundMethod.uppercase()}) — ${refund.reason}"
            } else {
                binding.tvRefundInfo.visibility = View.GONE
            }

            // Aksi Pending
            if (status == "pending") {
                binding.layoutVerifyActions.visibility = View.VISIBLE
                binding.btnConfirm.setOnClickListener { onConfirm(item) }
                binding.btnReject.setOnClickListener { onReject(item) }
            } else {
                binding.layoutVerifyActions.visibility = View.GONE
            }

            // Aksi Catat Refund (muncul jika ditolak/batal, ada DP, dan belum ada data refund)
            val canRefund = status in listOf("rejected", "cancelled") &&
                    (item.dpAmount ?: 0) > 0 &&
                    refund == null
            if (canRefund) {
                binding.btnProcessRefund.visibility = View.VISIBLE
                binding.btnProcessRefund.setOnClickListener { onRefund(item) }
            } else {
                binding.btnProcessRefund.visibility = View.GONE
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemCashierBookingBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(getItem(position))

    companion object {
        private val DiffCallback = object : DiffUtil.ItemCallback<CashierBookingItem>() {
            override fun areItemsTheSame(oldItem: CashierBookingItem, newItem: CashierBookingItem) =
                oldItem.id == newItem.id

            override fun areContentsTheSame(oldItem: CashierBookingItem, newItem: CashierBookingItem) =
                oldItem == newItem
        }
    }
}