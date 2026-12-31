package com.example.mrs_tango.core.ui.chat

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.mrs_tango.core.base.BaseDrawerActivity
import com.example.mrs_tango.core.data.model.ChatContactModel
import com.example.mrs_tango.core.data.model.ChatRoomSummaryModel
import com.example.mrs_tango.core.data.repository.ChatRepository
import com.example.mrs_tango.core.notification.InAppNotificationBus
import com.example.mrs_tango.core.utils.Result
import com.example.mrs_tango.databinding.FragmentChatListBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

class ChatListFragment : Fragment() {

    private var _binding: FragmentChatListBinding? = null
    private val binding get() = _binding!!

    private val repo = ChatRepository()
    private lateinit var adapter: ChatListAdapter

    private var currentRooms: List<ChatRoomSummaryModel> = emptyList()
    private var currentUserId = ""
    private var currentUserRole = ""

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentChatListBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val prefs = requireContext().getSharedPreferences("user_pref", Context.MODE_PRIVATE)
        currentUserId = prefs.getString("user_id", "").orEmpty()
        currentUserRole = (prefs.getString("user_role", null) ?: prefs.getString("role", null))
            ?.trim()?.lowercase()
            .let { if (it == "kasir") "cashier" else it.orEmpty() }

        (activity as? BaseDrawerActivity)?.setToolbarBackMode("Chat")

        adapter = ChatListAdapter { room ->
            openChatRoom(
                roomId = room.roomId,
                partnerName = room.partnerName,
                partnerRole = room.partnerRole
            )
        }

        binding.rvChatRooms.layoutManager = LinearLayoutManager(requireContext())
        binding.rvChatRooms.adapter = adapter

        binding.btnRefreshChatList.setOnClickListener {
            loadRooms(showLoading = true)
        }

        binding.fabNewChat.isVisible = currentUserRole == "owner" || currentUserRole == "cashier"
        binding.fabNewChat.setOnClickListener {
            showNewChatContactPicker()
        }

        observeIncomingChat()
    }

    override fun onResume() {
        super.onResume()
        (activity as? BaseDrawerActivity)?.setToolbarBackMode("Chat")
        loadRooms(showLoading = currentRooms.isEmpty())
    }

    private fun observeIncomingChat() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                InAppNotificationBus.events.collect { event ->
                    if (event.referenceType == "chat") {
                        loadRooms(showLoading = false)
                    }
                }
            }
        }
    }

    private fun loadRooms(showLoading: Boolean) {
        viewLifecycleOwner.lifecycleScope.launch {
            if (showLoading) binding.progressChatList.isVisible = true

            when (val res = repo.getChatRoomsForUser(currentUserId)) {
                is Result.Success -> {
                    val b = _binding ?: return@launch
                    b.progressChatList.isVisible = false
                    currentRooms = res.data
                    adapter.submitList(currentRooms)
                    updateHeaderAndEmptyState()
                }
                is Result.Error -> {
                    val b = _binding ?: return@launch
                    b.progressChatList.isVisible = false
                    if (currentRooms.isEmpty()) {
                        b.layoutEmptyChatList.isVisible = true
                        b.tvEmptyChatTitle.text = "Gagal memuat daftar chat"
                        b.tvEmptyChatDesc.text = res.message
                        b.tvChatSummary.text = "Terjadi kendala"
                    } else {
                        Toast.makeText(requireContext(), res.message, Toast.LENGTH_SHORT).show()
                    }
                }
                else -> _binding?.progressChatList?.isVisible = false
            }
        }
    }

    private fun showNewChatContactPicker() {
        viewLifecycleOwner.lifecycleScope.launch {
            binding.progressChatList.isVisible = true
            when (val res = repo.getAvailableContacts(currentUserRole)) {
                is Result.Success -> {
                    _binding?.progressChatList?.isVisible = false
                    val contacts = res.data
                    if (contacts.isEmpty()) {
                        Toast.makeText(
                            requireContext(),
                            "Belum ada kontak tersedia untuk diajak chat.",
                            Toast.LENGTH_SHORT
                        ).show()
                        return@launch
                    }

                    val labels = contacts.map { contact ->
                        val roleTag = when (contact.normalizedRole) {
                            "owner" -> "Owner"
                            "customer" -> "Customer"
                            else -> "Kasir"
                        }
                        "${contact.displayName} ($roleTag)"
                    }.toTypedArray()

                    MaterialAlertDialogBuilder(requireContext())
                        .setTitle("Mulai Chat Baru")
                        .setItems(labels) { _, which ->
                            startChatWithContact(contacts[which])
                        }
                        .setNegativeButton("Batal", null)
                        .show()
                }
                is Result.Error -> {
                    _binding?.progressChatList?.isVisible = false
                    Toast.makeText(requireContext(), res.message, Toast.LENGTH_LONG).show()
                }
                else -> _binding?.progressChatList?.isVisible = false
            }
        }
    }

    private fun startChatWithContact(contact: ChatContactModel) {
        viewLifecycleOwner.lifecycleScope.launch {
            binding.progressChatList.isVisible = true
            val result = when {
                currentUserRole == "owner" && contact.normalizedRole == "cashier" ->
                    repo.getOrCreateOwnerCashierRoom(
                        ownerId = currentUserId,
                        cashierId = contact.id
                    )
                currentUserRole == "cashier" && contact.normalizedRole == "owner" ->
                    repo.getOrCreateOwnerCashierRoom(
                        ownerId = contact.id,
                        cashierId = currentUserId
                    )
                currentUserRole == "cashier" && contact.normalizedRole == "customer" ->
                    repo.getOrCreateCustomerRoom(customerId = contact.id)
                else -> Result.Error("Pasangan role tidak diizinkan untuk chat.")
            }

            _binding?.progressChatList?.isVisible = false
            when (result) {
                is Result.Success -> openChatRoom(
                    roomId = result.data,
                    partnerName = contact.displayName,
                    partnerRole = contact.normalizedRole
                )
                is Result.Error -> Toast.makeText(
                    requireContext(),
                    result.message,
                    Toast.LENGTH_LONG
                ).show()
                else -> Unit
            }
        }
    }

    private fun openChatRoom(roomId: String, partnerName: String, partnerRole: String) {
        val containerId = id.takeIf { it != 0 } ?: return
        parentFragmentManager.beginTransaction()
            .replace(
                containerId,
                ChatRoomFragment.newInstance(
                    roomId = roomId,
                    partnerName = partnerName,
                    partnerRole = partnerRole
                )
            )
            .addToBackStack("ChatRoom")
            .commit()
    }

    private fun updateHeaderAndEmptyState() {
        val b = _binding ?: return
        val totalUnread = currentRooms.sumOf { it.unreadCount }
        b.tvChatSummary.text = when {
            totalUnread > 0 -> "$totalUnread pesan belum dibaca"
            currentRooms.isNotEmpty() -> "Semua pesan sudah dibaca"
            else -> "Belum ada percakapan"
        }
        b.layoutEmptyChatList.isVisible = currentRooms.isEmpty()
        if (currentRooms.isEmpty()) {
            b.tvEmptyChatTitle.text = "Belum ada percakapan"
            b.tvEmptyChatDesc.text = if (currentUserRole == "owner") {
                "Tekan tombol + untuk mulai chat dengan Kasir."
            } else {
                "Chat masuk dari Customer atau Owner akan muncul di sini. Tekan + untuk mulai chat."
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}