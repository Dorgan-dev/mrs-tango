package com.example.mrs_tango.owner.device

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.graphics.toColorInt
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.example.mrs_tango.R
import com.example.mrs_tango.core.data.model.DeviceDetailsModel
import com.example.mrs_tango.core.utils.toRupiah
import com.example.mrs_tango.databinding.OwnerItemDeviceBinding

class OwnerDeviceAdapter(
    private val onItemClick: (DeviceDetailsModel) -> Unit,
    private val onPhotosClick: (DeviceDetailsModel) -> Unit,
    private val onRatesClick: (DeviceDetailsModel) -> Unit,
    private val onEditClick: (DeviceDetailsModel) -> Unit,
    private val onDeleteClick: (DeviceDetailsModel) -> Unit
) : ListAdapter<DeviceDetailsModel, OwnerDeviceAdapter.ViewHolder>(DiffCallback) {

    class ViewHolder(
        private val binding: OwnerItemDeviceBinding,
        private val onItemClick: (DeviceDetailsModel) -> Unit,
        private val onPhotosClick: (DeviceDetailsModel) -> Unit,
        private val onRatesClick: (DeviceDetailsModel) -> Unit,
        private val onEditClick: (DeviceDetailsModel) -> Unit,
        private val onDeleteClick: (DeviceDetailsModel) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        // Mengikat seluruh informasi perangkat, foto, tarif aktif,
        // badge status, dan listener tombol aksi ke tampilan item.
        fun bind(device: DeviceDetailsModel) = with(binding) {

            // Informasi perangkat
            deviceName.text = device.name.ifBlank { "-" }

            consoleInfo.text =
                "Konsol: ${device.consoleType ?: "-"} (SN: ${device.consoleSn ?: "-"})"

            tvInfo.text =
                "TV: ${device.tvName ?: "-"} • IP: ${device.tvIpAddress ?: "-"}"

            // Thumbnail perangkat
            ivDeviceThumb.load(device.primaryImageUrl) {
                crossfade(true)
                placeholder(R.drawable.ic_launcher_background)
                error(R.drawable.ic_launcher_background)
            }

            // Ringkasan tarif aktif
            val activeRates = device.rates.orEmpty().filter { it.isActive }

            deviceRatesSummary.text = if (activeRates.isEmpty()) {
                "Belum ada tarif aktif"
            } else {
                activeRates.joinToString(" | ") {
                    "${it.rateName}: ${it.pricePerHour.toRupiah()}"
                }
            }

            root.setOnClickListener {
                onItemClick(device)
            }

            // Status perangkat
            val status = device.status?.lowercase()

            val (bgHex, textHex) = when (status) {
                "available" -> "#E8F5E9" to "#1B5E20"
                "booked" -> "#E3F2FD" to "#1565C0"
                "in_use" -> "#FFF3E0" to "#E65100"
                "maintenance" -> "#FFEBEE" to "#B71C1C"
                else -> "#EEEEEE" to "#424242"
            }

            statusBadge.text = when (status) {
                "available" -> "Available"
                "booked" -> "Booked"
                "in_use" -> "In Use"
                "maintenance" -> "Maintenance"
                else -> "UNKNOWN"
            }

            statusBadge.backgroundTintList =
                ColorStateList.valueOf(bgHex.toColorInt())

            statusBadge.setTextColor(textHex.toColorInt())

            // Jumlah foto dan tarif
            btnManagePhotos.text =
                "Foto (${device.images.orEmpty().size})"

            btnManageRates.text =
                "Tarif (${device.rates.orEmpty().size})"

            // Listener tombol aksi
            btnManagePhotos.setOnClickListener {
                onPhotosClick(device)
            }

            btnManageRates.setOnClickListener {
                onRatesClick(device)
            }

            btnEditDevice.setOnClickListener {
                onEditClick(device)
            }

            btnDeleteDevice.setOnClickListener {
                onDeleteClick(device)
            }
        }
    }

    // Membuat ViewHolder baru.
    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): ViewHolder {
        val binding = OwnerItemDeviceBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )

        return ViewHolder(
            binding,
            onItemClick,
            onPhotosClick,
            onRatesClick,
            onEditClick,
            onDeleteClick
        )
    }

    // Mengikat data perangkat ke ViewHolder.
    override fun onBindViewHolder(
        holder: ViewHolder,
        position: Int
    ) {
        holder.bind(getItem(position))
    }

    companion object {

        private val DiffCallback =
            object : DiffUtil.ItemCallback<DeviceDetailsModel>() {

                override fun areItemsTheSame(
                    oldItem: DeviceDetailsModel,
                    newItem: DeviceDetailsModel
                ): Boolean {
                    return oldItem.id == newItem.id
                }

                override fun areContentsTheSame(
                    oldItem: DeviceDetailsModel,
                    newItem: DeviceDetailsModel
                ): Boolean {
                    return oldItem == newItem
                }
            }
    }
}