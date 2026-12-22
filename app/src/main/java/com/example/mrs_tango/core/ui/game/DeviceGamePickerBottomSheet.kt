package com.example.mrs_tango.core.ui.game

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
import com.example.mrs_tango.core.data.model.GameModel
import com.example.mrs_tango.databinding.BottomSheetDeviceGamePickerBinding
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

class DeviceGamePickerBottomSheet : BottomSheetDialogFragment() {

    private var _binding: BottomSheetDeviceGamePickerBinding? = null
    private val binding get() = _binding!!

    private val viewModel: GameManagementViewModel by viewModels()
    private lateinit var adapter: GamePickerAdapter

    private var deviceId: String = ""
    private var deviceName: String = "Unit PS"

    /** Callback agar DeviceDetailBottomSheet langsung me-refresh daftar game setelah simpan */
    var onSaved: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        deviceId = arguments?.getString(ARG_DEVICE_ID).orEmpty()
        deviceName = arguments?.getString(ARG_DEVICE_NAME) ?: "Unit PS"
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = BottomSheetDeviceGamePickerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onStart() {
        super.onStart()
        val sheet = (dialog as? BottomSheetDialog)
            ?.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
        sheet?.let {
            it.layoutParams.height = (resources.displayMetrics.heightPixels * 0.90).toInt()
            val behavior = BottomSheetBehavior.from(it)
            behavior.state = BottomSheetBehavior.STATE_EXPANDED
            behavior.skipCollapsed = true
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.tvPickerSubtitle.text = "Centang game terinstal di $deviceName"

        adapter = GamePickerAdapter(
            onToggleCheck = { game, checked ->
                viewModel.toggleSelection(game.id, checked)
            },
            onEditClick = { game ->
                GameFormBottomSheet.newInstance(game)
                    .show(childFragmentManager, "EditGameForm")
            },
            onDeleteClick = { game ->
                showDeleteConfirm(game)
            }
        )

        binding.rvGamePicker.layoutManager = LinearLayoutManager(requireContext())
        binding.rvGamePicker.adapter = adapter

        binding.btnAddMasterGame.setOnClickListener {
            GameFormBottomSheet.newInstance(null)
                .show(childFragmentManager, "AddGameForm")
        }

        binding.etSearchGame.doAfterTextChanged { text ->
            viewModel.setSearchQuery(text?.toString().orEmpty())
        }

        binding.btnSaveDeviceGames.setOnClickListener {
            viewModel.saveDeviceGames(deviceId)
        }

        observeViewModel()
        viewModel.loadForDevice(deviceId)
    }

    private fun showDeleteConfirm(game: GameModel) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Hapus Master Game?")
            .setMessage(
                "Game \"${game.name}\" akan dihapus dari daftar master dan otomatis dilepas dari semua perangkat yang menginstalnya."
            )
            .setNegativeButton("Batal", null)
            .setPositiveButton("Hapus") { _, _ ->
                viewModel.deleteGame(game)
            }
            .show()
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.rows.collect { rows ->
                        adapter.submitList(rows)
                        binding.tvEmptyGames.visibility =
                            if (rows.isEmpty()) View.VISIBLE else View.GONE
                        val selectedCount = viewModel.getSelectedCount()
                        binding.btnSaveDeviceGames.text = "Simpan Daftar Game ($selectedCount dipilih)"
                    }
                }
                launch {
                    viewModel.isLoading.collect { loading ->
                        binding.progressBar.visibility = if (loading) View.VISIBLE else View.GONE
                        binding.btnSaveDeviceGames.isEnabled = !loading
                    }
                }
                launch {
                    viewModel.toastMessage.collect { msg ->
                        Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show()
                    }
                }
                launch {
                    viewModel.deviceGamesSavedEvent.collect {
                        onSaved?.invoke()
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

        fun newInstance(deviceId: String, deviceName: String): DeviceGamePickerBottomSheet {
            return DeviceGamePickerBottomSheet().apply {
                arguments = Bundle().apply {
                    putString(ARG_DEVICE_ID, deviceId)
                    putString(ARG_DEVICE_NAME, deviceName)
                }
            }
        }
    }
}