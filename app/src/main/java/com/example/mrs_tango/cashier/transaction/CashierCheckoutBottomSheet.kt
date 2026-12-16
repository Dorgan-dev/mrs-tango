package com.example.mrs_tango.cashier.transaction

import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.mrs_tango.core.data.model.CashierFnbMenuItem
import com.example.mrs_tango.core.data.model.CashierSessionItem
import com.example.mrs_tango.core.data.model.CheckoutCartItem
import com.example.mrs_tango.core.utils.toRupiah
import com.example.mrs_tango.databinding.BottomSheetCashierCheckoutBinding
import com.google.android.material.R
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

class CashierCheckoutBottomSheet(
    private val session: CashierSessionItem,
    private val cashierId: String,
    private val onCheckoutSuccess: () -> Unit
) : BottomSheetDialogFragment() {

    private var _binding: BottomSheetCashierCheckoutBinding? = null
    private val binding get() = _binding!!

    private val viewModel: CashierTransactionViewModel by viewModels()

    private val cartMap = linkedMapOf<String, CheckoutCartItem>()
    private var availableMenus: List<CashierFnbMenuItem> = emptyList()
    private val finalGamingTotal: Int = session.estimatedCurrentGamingCost()
    private val dpPaid: Int = session.booking?.dpAmount ?: 0
    private var selectedMethod: String = "cash"

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = BottomSheetCashierCheckoutBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.tvCheckoutTitle.text = "Checkout — ${session.device?.name ?: "Unit PS"}"
        binding.tvCheckoutMeta.text =
            "Pelanggan: ${session.customer?.name ?: "Walk-In"} • Berjalan: ${session.elapsedMinutesNow()} menit"

        binding.btnAddFnbItem.setOnClickListener { showAddFnbDialog() }

        binding.chipPayCash.setOnClickListener {
            selectedMethod = "cash"
            recalculateSummary()
        }
        binding.chipPayQris.setOnClickListener {
            selectedMethod = "qris"
            autofillExactAmount()
        }
        binding.chipPayTransfer.setOnClickListener {
            selectedMethod = "transfer"
            autofillExactAmount()
        }

        binding.etAmountPaid.doAfterTextChanged {
            updateChangeDisplay()
        }

        binding.btnConfirmCheckout.setOnClickListener {
            val remaining = currentRemainingDue()
            val paid = binding.etAmountPaid.text.toString().toIntOrNull() ?: 0
            if (paid < remaining) {
                binding.etAmountPaid.error = "Nominal kurang (minimal ${remaining.toRupiah()})"
                return@setOnClickListener
            }

            viewModel.submitCheckout(
                session = session,
                cashierId = cashierId,
                finalGamingTotal = finalGamingTotal,
                cartItems = cartMap.values.toList(),
                paymentMethod = selectedMethod,
                amountPaid = paid
            )
        }

        renderCart()
        recalculateSummary()
        autofillExactAmount()
        observeViewModel()
        viewModel.loadFnbMenu()
    }

    private fun showAddFnbDialog() {
        if (availableMenus.isEmpty()) {
            Toast.makeText(requireContext(), "Tidak ada menu FnB tersedia atau stok habis", Toast.LENGTH_SHORT).show()
            return
        }

        val labels = availableMenus.map {
            "${it.name} — ${it.price.toRupiah()} (Stok: ${it.stock})"
        }.toTypedArray()

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Pilih Menu FnB")
            .setItems(labels) { _, which ->
                val chosen = availableMenus[which]
                val existing = cartMap[chosen.id]
                val nextQty = (existing?.quantity ?: 0) + 1
                if (nextQty > chosen.stock) {
                    Toast.makeText(requireContext(), "Stok ${chosen.name} hanya ${chosen.stock}", Toast.LENGTH_SHORT).show()
                    return@setItems
                }
                cartMap[chosen.id] = CheckoutCartItem(chosen, nextQty)
                renderCart()
                recalculateSummary()
                if (selectedMethod != "cash") autofillExactAmount()
            }
            .setNegativeButton("Tutup", null)
            .show()
    }

    private fun renderCart() {
        binding.containerFnbCart.removeAllViews()
        if (cartMap.isEmpty()) {
            val emptyTv = TextView(requireContext()).apply {
                text = "Belum ada pesanan FnB."
                textSize = 12f
                setPadding(0, 4, 0, 4)
            }
            binding.containerFnbCart.addView(emptyTv)
            return
        }

        cartMap.values.forEach { entry ->
            val row = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 6, 0, 6)
            }

            val tvLabel = TextView(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                text = "${entry.item.name}\n${entry.item.price.toRupiah()} x ${entry.quantity} = ${entry.subtotal.toRupiah()}"
                textSize = 13f
            }

            val btnMinus = MaterialButton(
                requireContext(), null, R.attr.materialButtonOutlinedStyle
            ).apply {
                text = "-"
                layoutParams = LinearLayout.LayoutParams(110, ViewGroup.LayoutParams.WRAP_CONTENT)
                setOnClickListener {
                    val newQty = entry.quantity - 1
                    if (newQty <= 0) cartMap.remove(entry.item.id)
                    else cartMap[entry.item.id] = entry.copy(quantity = newQty)
                    renderCart()
                    recalculateSummary()
                    if (selectedMethod != "cash") autofillExactAmount()
                }
            }

            val btnPlus = MaterialButton(
                requireContext(), null, R.attr.materialButtonOutlinedStyle
            ).apply {
                text = "+"
                layoutParams = LinearLayout.LayoutParams(110, ViewGroup.LayoutParams.WRAP_CONTENT)
                setOnClickListener {
                    if (entry.quantity + 1 > entry.item.stock) {
                        Toast.makeText(requireContext(), "Melebihi stok (${entry.item.stock})", Toast.LENGTH_SHORT).show()
                        return@setOnClickListener
                    }
                    cartMap[entry.item.id] = entry.copy(quantity = entry.quantity + 1)
                    renderCart()
                    recalculateSummary()
                    if (selectedMethod != "cash") autofillExactAmount()
                }
            }

            row.addView(tvLabel)
            row.addView(btnMinus)
            row.addView(btnPlus)
            binding.containerFnbCart.addView(row)
        }
    }

    private fun currentFnbTotal(): Int = cartMap.values.sumOf { it.subtotal }

    private fun currentRemainingDue(): Int = (finalGamingTotal + currentFnbTotal() - dpPaid).coerceAtLeast(0)

    private fun recalculateSummary() {
        val fnbTotal = currentFnbTotal()
        val grandTotal = finalGamingTotal + fnbTotal
        val remaining = currentRemainingDue()

        binding.tvSummaryBreakdown.text = buildString {
            appendLine("Biaya Sewa PS: ${finalGamingTotal.toRupiah()}")
            appendLine("Total FnB: ${fnbTotal.toRupiah()}")
            appendLine("Grand Total: ${grandTotal.toRupiah()}")
            append("DP Terbayar: -${dpPaid.toRupiah()}")
        }
        binding.tvRemainingDue.text = "Sisa Tagihan: ${remaining.toRupiah()}"
        updateChangeDisplay()
    }

    private fun autofillExactAmount() {
        binding.etAmountPaid.setText(currentRemainingDue().toString())
    }

    private fun updateChangeDisplay() {
        val remaining = currentRemainingDue()
        val paid = binding.etAmountPaid.text.toString().toIntOrNull() ?: 0
        val change = paid - remaining
        binding.tvChangeAmount.text = if (change >= 0) {
            "Kembalian: ${change.toRupiah()}"
        } else {
            "Kurang: ${(-change).toRupiah()}"
        }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.fnbMenuState.collect { menus ->
                        availableMenus = menus
                    }
                }

                launch {
                    viewModel.checkoutState.collect { state ->
                        when (state) {
                            is CheckoutSubmitState.Loading -> {
                                binding.progressCheckout.visibility = View.VISIBLE
                                binding.btnConfirmCheckout.isEnabled = false
                            }
                            is CheckoutSubmitState.Success -> {
                                binding.progressCheckout.visibility = View.GONE
                                Toast.makeText(
                                    requireContext(),
                                    "Lunas! ${state.invoiceNumber} • Kembalian ${state.changeAmount.toRupiah()}",
                                    Toast.LENGTH_LONG
                                ).show()
                                onCheckoutSuccess()
                                dismiss()
                            }
                            is CheckoutSubmitState.Error -> {
                                binding.progressCheckout.visibility = View.GONE
                                binding.btnConfirmCheckout.isEnabled = true
                            }
                            CheckoutSubmitState.Idle -> {
                                binding.progressCheckout.visibility = View.GONE
                                binding.btnConfirmCheckout.isEnabled = true
                            }
                        }
                    }
                }

                launch {
                    viewModel.toastMessage.collect { msg ->
                        Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}