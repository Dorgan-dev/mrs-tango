package com.example.mrs_tango.owner.device.rate

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.mrs_tango.core.data.model.RatePresetItem
import com.example.mrs_tango.databinding.BottomSheetRatePresetPickerBinding
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import kotlinx.coroutines.launch

class RatePresetPickerBottomSheet : BottomSheetDialogFragment() {

    private var _binding: BottomSheetRatePresetPickerBinding? = null
    private val binding get() = _binding!!

    private val viewModel: RatePresetViewModel by viewModels()
    private lateinit var adapter: RatePresetAdapter

    private var targetDeviceId: String? = null
    private var targetDeviceName: String? = null

    /**
     * - Jika targetDeviceId terisi: dipanggil setelah tarif selesai disimpan ke DB.
     * - Jika targetDeviceId kosong/null (form tambah perangkat baru): membawa daftar tarif terpilih
     *   untuk disimpan setelah perangkat baru selesai dibuat.
     */
    var onPresetsApplied: ((List<RatePresetItem>) -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        targetDeviceId = arguments?.getString(ARG_DEVICE_ID)
        targetDeviceName = arguments?.getString(ARG_DEVICE_NAME)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = BottomSheetRatePresetPickerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onStart() {
        super.onStart()
        val sheet = (dialog as? BottomSheetDialog)
            ?.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
        sheet?.let {
            it.layoutParams.height = (resources.displayMetrics.heightPixels * 0.85).toInt()
            val behavior = BottomSheetBehavior.from(it)
            behavior.state = BottomSheetBehavior.STATE_EXPANDED
            behavior.skipCollapsed = true
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        targetDeviceName?.takeIf { it.isNotBlank() }?.let { name ->
            binding.tvRatePickerSubtitle.text = "Centang tarif yang ingin diterapkan ke $name"
        }

        adapter = RatePresetAdapter { key, checked ->
            viewModel.toggleSelection(key, checked)
        }
        binding.rvRatePresets.layoutManager = LinearLayoutManager(requireContext())
        binding.rvRatePresets.adapter = adapter

        binding.etSearchRate.doAfterTextChanged { text ->
            viewModel.setSearchQuery(text?.toString().orEmpty())
        }

        binding.btnApplyPresets.setOnClickListener {
            viewModel.applySelected(targetDeviceId)
        }

        observeViewModel()
        viewModel.loadPresets(targetDeviceId)
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.rows.collect { rows ->
                        adapter.submitList(rows)
                        binding.tvEmptyRates.visibility =
                            if (rows.isEmpty()) View.VISIBLE else View.GONE

                        val selectedCount = viewModel.getSelectedCount()
                        binding.btnApplyPresets.text = "Terapkan Tarif Terpilih ($selectedCount)"
                        binding.btnApplyPresets.isEnabled =
                            selectedCount > 0 && !viewModel.isLoading.value
                    }
                }
                launch {
                    viewModel.isLoading.collect { loading ->
                        binding.progressBar.visibility = if (loading) View.VISIBLE else View.GONE
                        binding.btnApplyPresets.isEnabled =
                            !loading && viewModel.getSelectedCount() > 0
                    }
                }
                launch {
                    viewModel.toastMessage.collect { msg ->
                        Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show()
                    }
                }
                launch {
                    viewModel.appliedEvent.collect { chosenPresets ->
                        onPresetsApplied?.invoke(chosenPresets)
                        dismiss()
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val ARG_DEVICE_ID = "arg_device_id"
        private const val ARG_DEVICE_NAME = "arg_device_name"

        fun newInstance(
            deviceId: String? = null,
            deviceName: String? = null
        ): RatePresetPickerBottomSheet {
            return RatePresetPickerBottomSheet().apply {
                arguments = Bundle().apply {
                    if (!deviceId.isNullOrBlank()) putString(ARG_DEVICE_ID, deviceId)
                    if (!deviceName.isNullOrBlank()) putString(ARG_DEVICE_NAME, deviceName)
                }
            }
        }
    }
}