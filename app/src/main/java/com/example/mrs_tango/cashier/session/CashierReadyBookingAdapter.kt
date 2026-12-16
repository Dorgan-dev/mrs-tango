package com.example.mrs_tango.cashier.session

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.mrs_tango.core.data.model.CashierBookingItem
import com.example.mrs_tango.core.utils.toRupiah
import com.example.mrs_tango.databinding.ItemCashierReadyBookingBinding

class CashierReadyBookingAdapter(
    private val onStartClick: (CashierBookingItem) -> Unit
) : ListAdapter<CashierBookingItem, CashierReadyBookingAdapter.ViewHolder>(DiffCallback) {

    inner class ViewHolder(private val binding: ItemCashierReadyBookingBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(item: CashierBookingItem) {
            binding.tvReadyDevice.text = item.device?.name ?: "Unit PS"
            binding.tvReadyCustomer.text = "Pelanggan: ${item.customer?.name ?: "-"}"
            binding.tvReadySchedule.text = item.formattedSchedule
            binding.tvReadyDp.text = "DP Terverifikasi: ${(item.dpAmount ?: 0).toRupiah()}"
            binding.btnStartFromBooking.setOnClickListener { onStartClick(item) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemCashierReadyBookingBinding.inflate(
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