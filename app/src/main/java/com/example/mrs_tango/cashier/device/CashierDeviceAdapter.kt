package com.example.mrs_tango.cashier.device

import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.example.mrs_tango.R
import com.example.mrs_tango.core.data.model.CashierDeviceItem
import com.example.mrs_tango.core.utils.toRupiah
import com.example.mrs_tango.databinding.ItemCashierDeviceBinding

class CashierDeviceAdapter(
    private val onDetailClick: (CashierDeviceItem) -> Unit,
    private val onToggleStatusClick: (CashierDeviceItem) -> Unit
) : ListAdapter<CashierDeviceItem, CashierDeviceAdapter.ViewHolder>(DiffCallback) {

    inner class ViewHolder(private val binding: ItemCashierDeviceBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(item: CashierDeviceItem) {
            binding.tvDeviceName.text = item.name

            val specs = buildString {
                append(item.consolType.ifBlank { "-" })
                if (!item.tvName.isNullOrBlank()) append(" • ${item.tvName}")
            }
            binding.tvDeviceSpecs.text = specs

            val rate = item.getActiveHourlyRate()
            val rateText = if (rate > 0) "${rate.toRupiah()}/jam" else "Tarif belum diatur"
            binding.tvDeviceMeta.text = "$rateText • ${item.installedGameCount} Game"

            binding.imgDeviceThumb.load(item.getPrimaryImageUrl()) {
                crossfade(true)
                placeholder(R.drawable.ic_launcher_background)
                error(R.drawable.ic_launcher_background)
            }

            val status = item.status.lowercase()
            val (badgeText, badgeBg, badgeColor) = when (status) {
                "available" -> Triple("Tersedia", "#E8F5E9", "#1B5E20")
                "maintenance" -> Triple("Perbaikan", "#FFEBEE", "#C62828")
                "in_use" -> Triple("Dipakai", "#E3F2FD", "#1565C0")
                "booked" -> Triple("Dibooking", "#FFF3E0", "#E65100")
                else -> Triple(status.uppercase(), "#ECEFF1", "#455A64")
            }
            binding.tvDeviceStatusBadge.text = badgeText
            binding.tvDeviceStatusBadge.backgroundTintList = ColorStateList.valueOf(Color.parseColor(badgeBg))
            binding.tvDeviceStatusBadge.setTextColor(Color.parseColor(badgeColor))

            // Tombol aksi status hanya aktif untuk available <-> maintenance
            when (status) {
                "available" -> {
                    binding.btnToggleStatus.isEnabled = true
                    binding.btnToggleStatus.text = "Set Perbaikan"
                    binding.btnToggleStatus.backgroundTintList =
                        ColorStateList.valueOf(Color.parseColor("#C62828"))
                }
                "maintenance" -> {
                    binding.btnToggleStatus.isEnabled = true
                    binding.btnToggleStatus.text = "Set Tersedia"
                    binding.btnToggleStatus.backgroundTintList =
                        ColorStateList.valueOf(Color.parseColor("#1B5E20"))
                }
                "in_use" -> {
                    binding.btnToggleStatus.isEnabled = false
                    binding.btnToggleStatus.text = "Sedang Dipakai"
                    binding.btnToggleStatus.backgroundTintList =
                        ColorStateList.valueOf(Color.parseColor("#9E9E9E"))
                }
                "booked" -> {
                    binding.btnToggleStatus.isEnabled = false
                    binding.btnToggleStatus.text = "Sedang Dibooking"
                    binding.btnToggleStatus.backgroundTintList =
                        ColorStateList.valueOf(Color.parseColor("#9E9E9E"))
                }
                else -> {
                    binding.btnToggleStatus.isEnabled = false
                    binding.btnToggleStatus.text = "Terkunci"
                    binding.btnToggleStatus.backgroundTintList =
                        ColorStateList.valueOf(Color.parseColor("#9E9E9E"))
                }
            }

            binding.root.setOnClickListener { onDetailClick(item) }
            binding.btnDetailAndGames.setOnClickListener { onDetailClick(item) }
            binding.btnToggleStatus.setOnClickListener { onToggleStatusClick(item) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemCashierDeviceBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) =
        holder.bind(getItem(position))

    companion object {
        private val DiffCallback = object : DiffUtil.ItemCallback<CashierDeviceItem>() {
            override fun areItemsTheSame(oldItem: CashierDeviceItem, newItem: CashierDeviceItem) =
                oldItem.id == newItem.id

            override fun areContentsTheSame(oldItem: CashierDeviceItem, newItem: CashierDeviceItem) =
                oldItem == newItem
        }
    }
}