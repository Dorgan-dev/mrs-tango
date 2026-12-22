package com.example.mrs_tango.core.ui.device

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.example.mrs_tango.R
import com.example.mrs_tango.core.data.model.GameModel
import com.example.mrs_tango.databinding.ItemDeviceGameBinding

class DeviceGameAdapter :
    ListAdapter<GameModel, DeviceGameAdapter.ViewHolder>(DiffCallback) {

    inner class ViewHolder(private val binding: ItemDeviceGameBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(game: GameModel) {
            binding.tvGameName.text = game.name
            binding.tvGameGenre.text = game.genre.ifBlank { "Umum" }
            binding.tvGameDescription.text =
                game.description?.ifBlank { null } ?: "Tidak ada deskripsi singkat."

            binding.imgGameCover.load(game.coverUrl) {
                crossfade(true)
                placeholder(R.drawable.ic_launcher_background)
                error(R.drawable.ic_launcher_background)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemDeviceGameBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) =
        holder.bind(getItem(position))

    companion object {
        private val DiffCallback = object : DiffUtil.ItemCallback<GameModel>() {
            override fun areItemsTheSame(oldItem: GameModel, newItem: GameModel) =
                oldItem.id == newItem.id

            override fun areContentsTheSame(oldItem: GameModel, newItem: GameModel) =
                oldItem == newItem
        }
    }
}