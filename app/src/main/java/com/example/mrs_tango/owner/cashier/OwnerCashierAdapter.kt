package com.example.mrs_tango.owner.cashier

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.mrs_tango.core.data.model.UserProfileModel
import com.example.mrs_tango.databinding.ItemOwnerCashierBinding

class OwnerCashierAdapter(
    private val onToggleActive: (UserProfileModel, Boolean) -> Unit,
    private val onEditClick: (UserProfileModel) -> Unit,
    private val onDeleteClick: (UserProfileModel) -> Unit
) : ListAdapter<UserProfileModel, OwnerCashierAdapter.ViewHolder>(DiffCallback) {

    inner class ViewHolder(private val binding: ItemOwnerCashierBinding) :
        RecyclerView.ViewHolder(binding.root) {

        // Mengisi data pengguna ke tampilan item serta memasang listener switch aktif dan tombol edit.
        fun bind(user: UserProfileModel) = with(binding) {
            tvUserRole.text = user.role?.uppercase().orEmpty()
            tvUserName.text = user.name?.ifBlank { "-" } ?: "-"
            tvUserEmail.text = user.email
            tvUserPhone.text = user.phone?.ifBlank { "-" } ?: "-"

            switchActive.setOnCheckedChangeListener(null)
            switchActive.isChecked = user.isActiveBool
            switchActive.setOnCheckedChangeListener { _, isChecked ->
                onToggleActive(user, isChecked)
            }

            btnEditUser.setOnClickListener { onEditClick(user) }
            binding.btnDeleteUser.setOnClickListener { onDeleteClick(user) }
        }
    }

    // Menginflasi binding item layout dan membuat instance ViewHolder baru.
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemOwnerCashierBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    // Menghubungkan data item pada posisi tertentu ke ViewHolder.
    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(getItem(position))

    companion object {
        private val DiffCallback = object : DiffUtil.ItemCallback<UserProfileModel>() {
            // Memeriksa apakah dua item mewakili data pengguna yang sama berdasarkan ID.
            override fun areItemsTheSame(oldItem: UserProfileModel, newItem: UserProfileModel) =
                oldItem.id == newItem.id

            // Memeriksa apakah isi data item berubah untuk menentukan pembaruan tampilan.
            override fun areContentsTheSame(oldItem: UserProfileModel, newItem: UserProfileModel) =
                oldItem == newItem
        }
    }
}