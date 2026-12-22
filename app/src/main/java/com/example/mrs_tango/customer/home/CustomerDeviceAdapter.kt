package com.example.mrs_tango.customer.home

import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.example.mrs_tango.R
import com.example.mrs_tango.core.data.model.DeviceDetailsModel
import com.example.mrs_tango.databinding.ConsoleCardBinding

class CustomerDeviceAdapter(
    private val deviceList: List<DeviceDetailsModel>,
    private val onItemClick: (DeviceDetailsModel) -> Unit
) : RecyclerView.Adapter<CustomerDeviceAdapter.ViewHolder>() {

    inner class ViewHolder(private val binding: ConsoleCardBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(device: DeviceDetailsModel) {
            binding.tvConsoleName.text = device.displayName
            binding.tvConsolePrice.text = device.formattedPrice

            binding.imgConsole.load(device.primaryImageUrl) {
                crossfade(true)
                placeholder(R.drawable.ic_launcher_background)
                error(R.drawable.ic_launcher_background)
                fallback(R.drawable.ic_launcher_background)
            }

            val status = device.status?.lowercase()
            val isAvailable = status == "available"

            // Unit selain "available" dibuat sedikit redup, tetapi tetap tampil & bisa diklik
            binding.root.alpha = if (isAvailable) 1.0f else 0.78f

            val (statusText, statusColor) = when (status) {
                "available" -> "Tersedia" to "#1B5E20"
                "maintenance" -> "Perbaikan" to "#C62828"
                "booked" -> "Dibooking" to "#E65100"
                "in_use" -> "Dipakai" to "#1565C0"
                else -> status?.uppercase() to "#616161"
            }
            binding.status.text = statusText
            binding.status.setTextColor(Color.parseColor(statusColor))

            binding.root.setOnClickListener {
                onItemClick(device)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ConsoleCardBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(deviceList[position])
    }

    override fun getItemCount(): Int = deviceList.size
}