package com.example.mrs_tango.core.ui.device

import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.mrs_tango.core.data.model.DeviceRateModel
import com.example.mrs_tango.core.utils.toRupiah
import com.example.mrs_tango.databinding.ItemDeviceRateBinding

class DeviceRateAdapter :
    ListAdapter<DeviceRateModel, DeviceRateAdapter.ViewHolder>(DiffCallback) {

    inner class ViewHolder(private val binding: ItemDeviceRateBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(rate: DeviceRateModel) {
            val timeRange = if (!rate.effectiveFrom.isNullOrBlank() && !rate.effectiveUntil.isNullOrBlank()) {
                " (${rate.effectiveFrom.take(5)} - ${rate.effectiveUntil.take(5)})"
            } else {
                ""
            }
            binding.tvRateName.text = "${rate.rateName}$timeRange"
            binding.tvRatePrice.text = "${rate.pricePerHour.toRupiah()}/jam"

            if (rate.isActive) {
                binding.tvRateStatus.text = "Aktif"
                binding.tvRateStatus.setTextColor(Color.parseColor("#1B5E20"))
                binding.tvRateStatus.setBackgroundColor(Color.parseColor("#E8F5E9"))
            } else {
                binding.tvRateStatus.text = "Nonaktif"
                binding.tvRateStatus.setTextColor(Color.parseColor("#616161"))
                binding.tvRateStatus.setBackgroundColor(Color.parseColor("#EEEEEE"))
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemDeviceRateBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) =
        holder.bind(getItem(position))

    companion object {
        private val DiffCallback = object : DiffUtil.ItemCallback<DeviceRateModel>() {
            override fun areItemsTheSame(oldItem: DeviceRateModel, newItem: DeviceRateModel) =
                oldItem.id == newItem.id

            override fun areContentsTheSame(oldItem: DeviceRateModel, newItem: DeviceRateModel) =
                oldItem == newItem
        }
    }
}