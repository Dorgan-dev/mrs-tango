package com.example.mrs_tango.core.ui.game

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.example.mrs_tango.R
import com.example.mrs_tango.core.data.model.GameModel
import com.example.mrs_tango.databinding.ItemGamePickerBinding

class GamePickerAdapter(
    private val onToggleCheck: (GameModel, Boolean) -> Unit,
    private val onEditClick: (GameModel) -> Unit,
    private val onDeleteClick: (GameModel) -> Unit
) : ListAdapter<GamePickerRow, GamePickerAdapter.ViewHolder>(DiffCallback) {

    inner class ViewHolder(private val binding: ItemGamePickerBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(row: GamePickerRow) {
            val game = row.game
            binding.tvPickerGameName.text = game.name
            binding.tvPickerGameGenre.text = game.genre.ifBlank { "Umum" }

            binding.imgCover.load(game.coverUrl) {
                crossfade(true)
                placeholder(R.drawable.ic_launcher_background)
                error(R.drawable.ic_launcher_background)
            }

            // Lepas listener dulu supaya tidak terpanggil ulang saat RecyclerView di-recycle
            binding.cbGameSelected.setOnCheckedChangeListener(null)
            binding.cbGameSelected.isChecked = row.isSelected
            binding.cbGameSelected.setOnCheckedChangeListener { _, isChecked ->
                onToggleCheck(game, isChecked)
            }

            // Klik area kartu juga ikut toggle centang
            binding.root.setOnClickListener {
                onToggleCheck(game, !row.isSelected)
            }

            binding.btnEditGame.setOnClickListener { onEditClick(game) }
            binding.btnDeleteGame.setOnClickListener { onDeleteClick(game) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemGamePickerBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) =
        holder.bind(getItem(position))

    companion object {
        private val DiffCallback = object : DiffUtil.ItemCallback<GamePickerRow>() {
            override fun areItemsTheSame(oldItem: GamePickerRow, newItem: GamePickerRow) =
                oldItem.game.id == newItem.game.id

            override fun areContentsTheSame(oldItem: GamePickerRow, newItem: GamePickerRow) =
                oldItem == newItem
        }
    }
}