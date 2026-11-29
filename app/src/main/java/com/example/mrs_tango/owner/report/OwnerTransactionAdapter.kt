package com.example.mrs_tango.owner.report

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.mrs_tango.core.data.model.TransactionReportModel
import com.example.mrs_tango.core.utils.toRupiah
import com.example.mrs_tango.databinding.ItemOwnerTransactionBinding

class OwnerTransactionAdapter :
    ListAdapter<TransactionReportModel, OwnerTransactionAdapter.ViewHolder>(DiffCallback) {

    inner class ViewHolder(private val binding: ItemOwnerTransactionBinding) :
        RecyclerView.ViewHolder(binding.root) {

        // Menampilkan metode pembayaran, nama kasir, tanggal transaksi, dan nominal rupiah pada item.
        fun bind(item: TransactionReportModel) = with(binding) {
            val method = item.paymentMethod.uppercase()
            val cashierName = item.cashier?.fullName ?: "Kasir"
            tvTrxMethod.text = "$method • $cashierName"
            tvTrxDate.text = item.createdAt.replace("T", " ").take(16)
            tvTrxAmount.text = item.totalAmount.toRupiah()
        }
    }

    // Menginflasi binding item transaksi dan membuat instance ViewHolder baru.
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemOwnerTransactionBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    // Menghubungkan data transaksi pada posisi tertentu ke ViewHolder.
    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(getItem(position))

    companion object {
        private val DiffCallback = object : DiffUtil.ItemCallback<TransactionReportModel>() {
            // Memeriksa apakah dua item transaksi merujuk ke data yang sama berdasarkan ID.
            override fun areItemsTheSame(oldItem: TransactionReportModel, newItem: TransactionReportModel) =
                oldItem.id == newItem.id

            // Memeriksa apakah isi data transaksi berubah untuk menentukan pembaruan tampilan.
            override fun areContentsTheSame(oldItem: TransactionReportModel, newItem: TransactionReportModel) =
                oldItem == newItem
        }
    }
}