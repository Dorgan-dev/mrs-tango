package com.example.mrs_tango.owner.settings

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.mrs_tango.core.data.model.StoreSettingsForm
import com.example.mrs_tango.databinding.FragmentOwnerSettingsBinding
import kotlinx.coroutines.launch

class OwnerSettingsFragment : Fragment() {

    private var _binding: FragmentOwnerSettingsBinding? = null
    private val binding get() = _binding!!

    private val viewModel: OwnerSettingsViewModel by viewModels()

    // Menginflasi layout binding dan mengembalikan root view fragment.
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentOwnerSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    // Memasang aksi simpan pengaturan, mengamati state dari ViewModel, lalu memuat data pengaturan toko.
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnSaveSettings.setOnClickListener {
            val storeName = binding.etStoreName.text.toString().trim()
            if (storeName.isEmpty()) {
                binding.etStoreName.error = "Nama toko wajib diisi"
                return@setOnClickListener
            }

            viewModel.saveSettings(
                StoreSettingsForm(
                    storeName = storeName,
                    storeAddress = binding.etStoreAddress.text.toString().trim(),
                    storePhone = binding.etStorePhone.text.toString().trim(),
                    qrisMerchantName = binding.etQrisMerchant.text.toString().trim(),
                    qrisImageUrl = binding.etQrisImageUrl.text.toString().trim(),
                    qrisPayload = binding.etQrisPayload.text.toString().trim()
                )
            )
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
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

        viewModel.loadSettings()
    }

    // Membersihkan referensi view binding untuk mencegah memory leak saat view dihancurkan.
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}