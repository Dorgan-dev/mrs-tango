package com.example.mrs_tango.cashier.session

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.mrs_tango.core.data.model.CashierSessionItem
import com.example.mrs_tango.core.utils.toRupiah
import com.example.mrs_tango.databinding.ItemCashierActiveSessionBinding

class CashierActiveSessionAdapter(
    private val onExtendClick: (CashierSessionItem) -> Unit,
    private val onCancelClick: (CashierSessionItem) -> Unit,
    private val onCheckoutClick: (CashierSessionItem) -> Unit
) : ListAdapter<CashierSessionItem, CashierActiveSessionAdapter.ViewHolder>(DiffCallback) {

    inner class ViewHolder(private val binding: ItemCashierActiveSessionBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(item: CashierSessionItem) {
            val unitLabel = buildString {
                append(item.device?.name ?: "Unit PS")
                if (!item.device?.consolType.isNullOrBlank()) append(" (${item.device?.consolType})")
            }
            binding.tvDeviceName.text = unitLabel

            val isFreePlay = item.sessionType == "free_play"
            binding.tvSessionTypeBadge.text = if (isFreePlay) "OPEN BILL" else "PER JAM"

            val customerName = item.customer?.name ?: "Walk-In (Guest)"
            binding.tvCustomerLabel.text = "Pelanggan: $customerName"

            val elapsed = item.elapsedMinutesNow()
            val remaining = item.remainingMinutesNow()
            if (isFreePlay || remaining == null) {
                binding.tvTimeStatus.text = "Berjalan: $elapsed menit (Open Bill)"
                binding.tvTimeStatus.setTextColor(Color.parseColor("#1565C0"))
            } else if (remaining < 0) {
                binding.tvTimeStatus.text = "WAKTU HABIS (Lewat ${-remaining} menit) • Total $elapsed mnt"
                binding.tvTimeStatus.setTextColor(Color.parseColor("#C62828"))
            } else {
                binding.tvTimeStatus.text = "Berjalan: $elapsed mnt • Sisa: $remaining mnt"
                binding.tvTimeStatus.setTextColor(
                    Color.parseColor(if (remaining <= 10) "#E65100" else "#1565C0")
                )
            }

            val estCost = item.estimatedCurrentGamingCost()
            val dpPaid = item.booking?.dpAmount ?: 0
            binding.tvCostAndDp.text = if (dpPaid > 0) {
                "Sewa: ${estCost.toRupiah()} • DP: ${dpPaid.toRupiah()}"
            } else {
                "Biaya Sewa Sementara: ${estCost.toRupiah()}"
            }

            // Tombol +1 Jam hanya untuk mode per_hour
            binding.btnExtendTime.visibility = if (isFreePlay) View.GONE else View.VISIBLE
            binding.btnExtendTime.setOnClickListener { onExtendClick(item) }
            binding.btnCancelSession.setOnClickListener { onCancelClick(item) }
            binding.btnCheckout.setOnClickListener { onCheckoutClick(item) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemCashierActiveSessionBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(getItem(position))

    companion object {
        private val DiffCallback = object : DiffUtil.ItemCallback<CashierSessionItem>() {
            override fun areItemsTheSame(oldItem: CashierSessionItem, newItem: CashierSessionItem) =
                oldItem.id == newItem.id

            override fun areContentsTheSame(oldItem: CashierSessionItem, newItem: CashierSessionItem) =
                oldItem == newItem
        }
    }
}