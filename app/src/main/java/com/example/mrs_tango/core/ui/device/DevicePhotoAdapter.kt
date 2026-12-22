package com.example.mrs_tango.core.ui.device

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.example.mrs_tango.R
import com.example.mrs_tango.core.data.model.DeviceImageModel
import com.example.mrs_tango.databinding.ItemDevicePhotoBinding

class DevicePhotoAdapter(
    private val onPhotoClick: (String) -> Unit
) : ListAdapter<DeviceImageModel, DevicePhotoAdapter.ViewHolder>(DiffCallback) {

    inner class ViewHolder(private val binding: ItemDevicePhotoBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(photo: DeviceImageModel) {
            binding.imgDevicePhoto.load(photo.imageUrl) {
                crossfade(true)
                placeholder(R.drawable.ic_launcher_background)
                error(R.drawable.ic_launcher_background)
            }

            binding.root.setOnClickListener {
                onPhotoClick(photo.imageUrl)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemDevicePhotoBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) =
        holder.bind(getItem(position))

    companion object {
        private val DiffCallback = object : DiffUtil.ItemCallback<DeviceImageModel>() {
            override fun areItemsTheSame(oldItem: DeviceImageModel, newItem: DeviceImageModel) =
                oldItem.id == newItem.id

            override fun areContentsTheSame(oldItem: DeviceImageModel, newItem: DeviceImageModel) =
                oldItem == newItem
        }
    }
}