package com.example.mrs_tango.owner.settings

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.mrs_tango.R
import com.example.mrs_tango.core.data.model.StoreSettingsForm
import com.example.mrs_tango.core.utils.OperatingHoursConfig
import com.example.mrs_tango.core.utils.StoreOperatingHoursValidator
import com.example.mrs_tango.databinding.FragmentOwnerSettingsBinding
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import kotlinx.coroutines.launch
import java.util.Locale

class OwnerSettingsFragment : Fragment() {
    private var _binding: FragmentOwnerSettingsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: OwnerSettingsViewModel by viewModels()

    private var openTimeStr: String = "10:00"
    private var closeTimeStr: String = "02:00"
    private var cutoffMinutes: Int = 75
    private var isStoreOpen: Boolean = true

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentOwnerSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupOperatingHoursListeners()
        setupSaveButton()
        observeViewModel()

        updateOperatingHoursPreview()
        viewModel.loadSettings()
    }

    private fun setupOperatingHoursListeners() {
        binding.switchStoreOpen.setOnCheckedChangeListener { _, checked ->
            isStoreOpen = checked
            binding.tvStoreStatusSubtitle.text =
                if (checked) "Menerima booking customer" else "Tutup sementara (booking diblokir)"
            updateOperatingHoursPreview()
        }

        binding.etOpenTime.setOnClickListener {
            showTimePicker("Pilih Jam Buka", openTimeStr) { formatted ->
                openTimeStr = formatted
                binding.etOpenTime.setText(formatted)
                updateOperatingHoursPreview()
            }
        }

        binding.etCloseTime.setOnClickListener {
            showTimePicker("Pilih Jam Tutup", closeTimeStr) { formatted ->
                closeTimeStr = formatted
                binding.etCloseTime.setText(formatted)
                updateOperatingHoursPreview()
            }
        }

        binding.etCutoffMinutes.doAfterTextChanged { editable ->
            cutoffMinutes = editable?.toString()?.trim()?.toIntOrNull() ?: 0
            binding.tilCutoffMinutes.error = null
            updateOperatingHoursPreview()
        }
    }

    private fun setupSaveButton() {
        binding.btnSaveSettings.setOnClickListener {
            val storeName = binding.etStoreName.text.toString().trim()
            if (storeName.isEmpty()) {
                binding.etStoreName.error = "Nama toko wajib diisi"
                return@setOnClickListener
            }

            val rawCutoff = binding.etCutoffMinutes.text?.toString()?.trim()?.toIntOrNull()
            if (rawCutoff == null) {
                binding.tilCutoffMinutes.error = "Masukkan angka menit yang valid"
                return@setOnClickListener
            }
            cutoffMinutes = rawCutoff

            val opConfig = OperatingHoursConfig(
                openTime = openTimeStr,
                closeTime = closeTimeStr,
                cutoffMinutes = cutoffMinutes,
                isOpen = isStoreOpen
            )
            val opError = StoreOperatingHoursValidator.validateOwnerConfig(opConfig)
            if (opError != null) {
                Toast.makeText(requireContext(), opError, Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }

            viewModel.saveSettings(
                StoreSettingsForm(
                    storeName = storeName,
                    storeAddress = binding.etStoreAddress.text.toString().trim(),
                    storePhone = binding.etStorePhone.text.toString().trim(),
                    qrisMerchantName = binding.etQrisMerchant.text.toString().trim(),
                    qrisImageUrl = binding.etQrisImageUrl.text.toString().trim(),
                    qrisPayload = binding.etQrisPayload.text.toString().trim(),
                    openTime = openTimeStr,
                    closeTime = closeTimeStr,
                    cutoffMinutes = cutoffMinutes,
                    storeIsOpen = isStoreOpen
                )
            )
        }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.toastMessage.collect { message ->
                        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
                    }
                }

                launch {
                    viewModel.state.collect { state ->
                        when (state) {
                            is OwnerSettingsState.Loading -> {
                                binding.progressBar.visibility = View.VISIBLE
                                binding.btnSaveSettings.isEnabled = false
                            }
                            is OwnerSettingsState.Loaded -> {
                                binding.progressBar.visibility = View.GONE
                                binding.btnSaveSettings.isEnabled = true
                                val f = state.form

                                binding.etStoreName.setText(f.storeName)
                                binding.etStoreAddress.setText(f.storeAddress)
                                binding.etStorePhone.setText(f.storePhone)
                                binding.etQrisMerchant.setText(f.qrisMerchantName)
                                binding.etQrisImageUrl.setText(f.qrisImageUrl)
                                binding.etQrisPayload.setText(f.qrisPayload)

                                openTimeStr = f.openTime
                                closeTimeStr = f.closeTime
                                cutoffMinutes = f.cutoffMinutes
                                isStoreOpen = f.storeIsOpen

                                binding.etOpenTime.setText(openTimeStr)
                                binding.etCloseTime.setText(closeTimeStr)
                                binding.etCutoffMinutes.setText(cutoffMinutes.toString())
                                binding.switchStoreOpen.isChecked = isStoreOpen
                                binding.tvStoreStatusSubtitle.text = if (isStoreOpen) {
                                    "Menerima booking customer"
                                } else {
                                    "Tutup sementara (booking diblokir)"
                                }
                                updateOperatingHoursPreview()
                            }
                            is OwnerSettingsState.Saved -> {
                                binding.progressBar.visibility = View.GONE
                                binding.btnSaveSettings.isEnabled = true
                                Toast.makeText(requireContext(), state.message, Toast.LENGTH_SHORT).show()
                            }
                            is OwnerSettingsState.Error -> {
                                binding.progressBar.visibility = View.GONE
                                binding.btnSaveSettings.isEnabled = true
                                Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                }
            }
        }
    }

    private fun showTimePicker(title: String, current: String, onPicked: (String) -> Unit) {
        val totalMin = StoreOperatingHoursValidator.parseToMinutes(current) ?: 600
        val picker = MaterialTimePicker.Builder()
            .setTimeFormat(TimeFormat.CLOCK_24H)
            .setInputMode(MaterialTimePicker.INPUT_MODE_CLOCK)
            .setHour(totalMin / 60)
            .setMinute(totalMin % 60)
            .setTitleText(title)
            .build()

        picker.addOnPositiveButtonClickListener {
            onPicked(String.format(Locale.US, "%02d:%02d", picker.hour, picker.minute))
        }
        picker.show(parentFragmentManager, title)
    }

    private fun updateOperatingHoursPreview() {
        val config = OperatingHoursConfig(openTimeStr, closeTimeStr, cutoffMinutes, isStoreOpen)
        val err = StoreOperatingHoursValidator.validateOwnerConfig(config)
        if (err != null) {
            binding.tvOperatingHoursPreview.text = "⚠ $err"
            binding.tvOperatingHoursPreview.setBackgroundColor(Color.parseColor("#FFEBEE"))
            binding.tvOperatingHoursPreview.setTextColor(Color.parseColor("#C62828"))
        } else {
            binding.tvOperatingHoursPreview.text =
                StoreOperatingHoursValidator.buildScheduleSummary(config)
            binding.tvOperatingHoursPreview.setBackgroundColor(Color.parseColor("#E8F5E9"))
            binding.tvOperatingHoursPreview.setTextColor(
                requireContext().getColor(R.color.dark_green)
            )
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}