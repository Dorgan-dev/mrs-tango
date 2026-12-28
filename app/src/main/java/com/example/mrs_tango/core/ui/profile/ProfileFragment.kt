package com.example.mrs_tango.core.ui.profile

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.PopupMenu
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.MenuRes
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import coil.load
import com.example.mrs_tango.R
import com.example.mrs_tango.core.base.BaseDrawerActivity
import com.example.mrs_tango.core.data.model.UserModel
import com.example.mrs_tango.core.utils.ImageCompressor
import com.example.mrs_tango.databinding.BottomSheetEditProfileBinding
import com.example.mrs_tango.databinding.FragmentProfileBinding
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.navigation.NavigationView
import kotlinx.coroutines.launch

class ProfileFragment : Fragment() {
    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ProfileViewModel by viewModels()
    private var currentUserId = ""
    private var currentUser: UserModel? = null
    private var selectedImageUri: Uri? = null
    private var editDialog: BottomSheetDialog? = null
    private var editSheetBinding: BottomSheetEditProfileBinding? = null
    private var currentMenuRes: Int = R.menu.customer_profile_menu
    private var canChangePassword: Boolean = true

    private val pickAvatarLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedImageUri = uri
            editSheetBinding?.ivEditAvatar?.load(uri) { crossfade(true) }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val prefs = requireContext().getSharedPreferences("user_pref", Context.MODE_PRIVATE)
        currentUserId = prefs.getString("user_id", "") ?: ""
        val role = (prefs.getString("user_role", null) ?: prefs.getString("role", "customer"))
            ?.lowercase() ?: "customer"

        binding.tvName.text = prefs.getString("user_name", null) ?: prefs.getString("name", "Pengguna")
        binding.tvEmail.text = prefs.getString("user_email", "-")
        binding.tvRoleBadge.text = when (role) {
            "owner" -> "OWNER"
            "cashier", "kasir" -> "KASIR"
            else -> "CUSTOMER"
        }

        val menuRes = when (role) {
            "owner"     -> R.menu.owner_profile_menu
            "cashier"   -> R.menu.cashier_profile_menu
            else        -> R.menu.customer_profile_menu
        }

        val authProvider = prefs.getString("auth_provider", "email").orEmpty()
        val hasPassword = prefs.getBoolean("has_password", authProvider != "google")
        canChangePassword = hasPassword && authProvider != "google"

        currentMenuRes = when (role) {
            "owner" -> R.menu.owner_profile_menu
            "cashier", "kasir" -> R.menu.cashier_profile_menu
            else -> R.menu.customer_profile_menu
        }
        renderMenuFromXml(currentMenuRes, canChangePassword)

        binding.btnEditProfile.setOnClickListener { showEditProfileBottomSheet() }
        binding.cvAvatar.setOnClickListener { showEditProfileBottomSheet() }

        observeViewModel()
        if (currentUserId.isNotEmpty()) viewModel.fetchProfile(currentUserId)
    }

    private fun renderMenuFromXml(@MenuRes menuRes: Int, showChangePassword: Boolean) {
        val ctx = requireContext()
        val container = binding.menuListContainer
        container.removeAllViews()

        val popup = PopupMenu(ctx, container)
        requireActivity().menuInflater.inflate(menuRes, popup.menu)
        val chevron = ContextCompat.getDrawable(ctx, R.drawable.ic_chevron_right)

        val items = (0 until popup.menu.size())
            .map { popup.menu.getItem(it) }
            .filter { it.isVisible }
            .filter { !(it.itemId == R.id.profile_change_password && !showChangePassword) }

        items.forEachIndexed { index, item ->
            val row = layoutInflater.inflate(R.layout.item_profile_menu_row, container, false)
            row.findViewById<TextView>(R.id.tvMenuTitle).apply {
                text = item.title
                setCompoundDrawablesRelativeWithIntrinsicBounds(item.icon, null, chevron, null)
                if (item.itemId == R.id.profile_customer_delete_account) {
                    setTextColor(android.graphics.Color.parseColor("#C62828"))
                }
                setOnClickListener {
                    when (item.itemId) {
                        R.id.profile_edit_account -> showEditProfileBottomSheet()
                        R.id.profile_change_password -> {
                            ChangePasswordBottomSheet()
                                .show(parentFragmentManager, "ChangePasswordBottomSheet")
                        }
                        else -> (activity as? BaseDrawerActivity)?.onProfileMenuItemSelected(item.itemId)
                    }
                }
            }
            row.findViewById<View>(R.id.dividerMenu).isVisible = index < items.lastIndex
            container.addView(row)
        }
    }

    private fun showEditProfileBottomSheet() {
        val user = currentUser
        if (user == null && currentUserId.isEmpty()) {
            showToast("Sesi login tidak ditemukan")
            return
        }

        selectedImageUri = null
        val dialog = BottomSheetDialog(requireContext())
        val sheetBinding = BottomSheetEditProfileBinding.inflate(layoutInflater)
        dialog.setContentView(sheetBinding.root)
        editDialog = dialog
        editSheetBinding = sheetBinding

        sheetBinding.etEditName.setText(user?.name ?: binding.tvName.text.toString())
        sheetBinding.etEditPhone.setText(user?.phone ?: "")
        if (!user?.avatar.isNullOrBlank()) {
            sheetBinding.ivEditAvatar.load(user?.avatar) {
                crossfade(true)
                placeholder(android.R.drawable.ic_menu_myplaces)
                error(android.R.drawable.ic_menu_myplaces)
            }
        }

        val pickAction = {
            pickAvatarLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }
        sheetBinding.cvEditAvatar.setOnClickListener { pickAction() }
        sheetBinding.tvPickPhoto.setOnClickListener { pickAction() }

        sheetBinding.btnSimpanProfil.setOnClickListener {
            val newName = sheetBinding.etEditName.text.toString().trim()
            val newPhone = sheetBinding.etEditPhone.text.toString().trim()
            if (newName.isEmpty()) {
                sheetBinding.etEditName.error = "Nama lengkap wajib diisi"
                return@setOnClickListener
            }

            val avatarBytes = selectedImageUri?.let {
                ImageCompressor.compressUri(requireContext(), it, maxDimension = 512, quality = 75)
            }
            viewModel.updateProfile(currentUserId, newName, newPhone, avatarBytes, user?.avatar)
        }

        dialog.setOnDismissListener {
            selectedImageUri = null
            editDialog = null
            editSheetBinding = null
        }
        dialog.show()
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.profileState.collect { state ->
                        when (state) {
                            is ProfileState.Success -> {
                                currentUser = state.user
                                bindUserToHeader(state.user)

                                val freshCanChange = state.user.hasPassword
                                requireContext().getSharedPreferences("user_pref", Context.MODE_PRIVATE).edit {
                                    putString("auth_provider", state.user.authProvider)
                                    putBoolean("has_password", freshCanChange)
                                }
                                if (freshCanChange != canChangePassword) {
                                    canChangePassword = freshCanChange
                                    renderMenuFromXml(currentMenuRes, canChangePassword)
                                }
                            }
                            else -> {}
                        }
                    }
                }
                launch {
                    viewModel.updateState.collect { state ->
                        when (state) {
                            is ProfileUpdateState.Loading -> {
                                editSheetBinding?.progressEdit?.isVisible = true
                                editSheetBinding?.btnSimpanProfil?.isEnabled = false
                            }
                            is ProfileUpdateState.Success -> {
                                editSheetBinding?.progressEdit?.isVisible = false
                                editSheetBinding?.btnSimpanProfil?.isEnabled = true
                                currentUser = state.user
                                selectedImageUri = null
                                bindUserToHeader(state.user)

                                requireContext().getSharedPreferences("user_pref", Context.MODE_PRIVATE)
                                    .edit { putString("user_name", state.user.name) }

                                activity?.findViewById<NavigationView>(R.id.navigationView)
                                    ?.getHeaderView(0)
                                    ?.findViewById<TextView>(R.id.tvHeaderName)
                                    ?.text = state.user.name

                                editDialog?.dismiss()
                                showToast(state.message)
                                viewModel.resetUpdateState()
                            }
                            is ProfileUpdateState.Error -> {
                                editSheetBinding?.progressEdit?.isVisible = false
                                editSheetBinding?.btnSimpanProfil?.isEnabled = true
                                showToast(state.message, long = true)
                                viewModel.resetUpdateState()
                            }
                            is ProfileUpdateState.Idle -> Unit
                        }
                    }
                }
            }
        }
    }

    private fun bindUserToHeader(user: UserModel) {
        binding.tvName.text = user.name
        binding.tvEmail.text = user.email
        if (!user.avatar.isNullOrBlank()) {
            binding.ivAvatar.load(user.avatar) {
                crossfade(true)
                placeholder(android.R.drawable.ic_menu_myplaces)
                error(android.R.drawable.ic_menu_myplaces)
            }
        }
    }

    private fun showToast(message: String, long: Boolean = false) {
        Toast.makeText(
            requireContext(), message,
            if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT
        ).show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        editDialog?.dismiss()
        _binding = null
    }
}