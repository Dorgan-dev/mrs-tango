package com.example.mrs_tango.owner.device.rate

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.mrs_tango.core.utils.toRupiah
import com.example.mrs_tango.databinding.ItemRatePresetBinding

class RatePresetAdapter(
    private val onToggleCheck: (String, Boolean) -> Unit
) : ListAdapter<RatePresetRow, RatePresetAdapter.ViewHolder>(DiffCallback) {

    inner class ViewHolder(private val binding: ItemRatePresetBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(row: RatePresetRow) {
            val preset = row.preset
            binding.tvPresetRateName.text = preset.rateName
            binding.tvPresetPrice.text = "${preset.pricePerHour.toRupiah()}/jam"
            binding.tvPresetTimeAndUsage.text =
                "${preset.formattedTimeRange()} • Dipakai di ${preset.usedByDeviceCount} unit"

            binding.cbRateSelected.setOnCheckedChangeListener(null)

            if (preset.alreadyExistsOnDevice) {
                binding.cbRateSelected.isChecked = true
                binding.cbRateSelected.isEnabled = false
                binding.tvPresetAlreadyBadge.visibility = View.VISIBLE
                binding.root.alpha = 0.65f
                binding.root.setOnClickListener(null)
            } else {
                binding.cbRateSelected.isChecked = row.isSelected
                binding.cbRateSelected.isEnabled = true
                binding.tvPresetAlreadyBadge.visibility = View.GONE
                binding.root.alpha = 1.0f

                binding.cbRateSelected.setOnCheckedChangeListener { _, isChecked ->
                    onToggleCheck(preset.key, isChecked)
                }
                binding.root.setOnClickListener {
                    onToggleCheck(preset.key, !row.isSelected)
                }
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemRatePresetBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) =
        holder.bind(getItem(position))

    companion object {
        private val DiffCallback = object : DiffUtil.ItemCallback<RatePresetRow>() {
            override fun areItemsTheSame(oldItem: RatePresetRow, newItem: RatePresetRow) =
                oldItem.preset.key == newItem.preset.key

            override fun areContentsTheSame(oldItem: RatePresetRow, newItem: RatePresetRow) =
                oldItem == newItem
        }
    }
}