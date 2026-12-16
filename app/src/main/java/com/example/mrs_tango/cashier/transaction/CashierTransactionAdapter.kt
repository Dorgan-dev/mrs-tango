package com.example.mrs_tango.cashier.transaction

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.mrs_tango.core.data.model.CashierTransactionDetail
import com.example.mrs_tango.core.utils.toRupiah
import com.example.mrs_tango.databinding.ItemCashierTransactionBinding

class CashierTransactionAdapter(
    private val onItemClick: (CashierTransactionDetail) -> Unit
) : ListAdapter<CashierTransactionDetail, CashierTransactionAdapter.ViewHolder>(DiffCallback) {

    inner class ViewHolder(private val binding: ItemCashierTransactionBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(item: CashierTransactionDetail) {
            binding.tvInvoiceNumber.text = item.invoiceNumber
            binding.tvTrxGrandTotal.text = item.grandTotal.toRupiah()

            val deviceName = item.session?.device?.name ?: "Unit PS"
            val customerName = item.session?.customer?.name ?: "Walk-In"
            binding.tvTrxUnitAndCustomer.text = "$deviceName • $customerName"

            val cashierName = item.cashier?.name ?: "Kasir"
            val timeLabel = item.paidAt.replace("T", " ").take(16)
            binding.tvTrxMeta.text = "${item.paymentMethod.uppercase()} • $cashierName • $timeLabel"

            binding.root.setOnClickListener { onItemClick(item) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemCashierTransactionBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(getItem(position))

    companion object {
        private val DiffCallback = object : DiffUtil.ItemCallback<CashierTransactionDetail>() {
            override fun areItemsTheSame(
                oldItem: CashierTransactionDetail,
                newItem: CashierTransactionDetail
            ) = oldItem.id == newItem.id

            override fun areContentsTheSame(
                oldItem: CashierTransactionDetail,
                newItem: CashierTransactionDetail
            ) = oldItem == newItem
        }
    }
}