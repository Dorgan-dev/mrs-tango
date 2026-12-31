package com.example.mrs_tango.core.ui.chat

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.mrs_tango.core.base.BaseDrawerActivity
import com.example.mrs_tango.core.data.model.ChatMessageModel
import com.example.mrs_tango.core.data.repository.ChatRepository
import com.example.mrs_tango.core.notification.InAppNotificationBus
import com.example.mrs_tango.core.utils.Result
import com.example.mrs_tango.databinding.FragmentChatRoomBinding
import kotlinx.coroutines.launch

class ChatRoomFragment : Fragment() {

    companion object {
        private const val ARG_ROOM_ID = "arg_room_id"
        private const val ARG_PARTNER_NAME = "arg_partner_name"
        private const val ARG_PARTNER_ROLE = "arg_partner_role"
        private const val ARG_AUTO_CUSTOMER = "arg_auto_customer"

        fun newInstance(
            roomId: String,
            partnerName: String,
            partnerRole: String = ""
        ): ChatRoomFragment = ChatRoomFragment().apply {
            arguments = Bundle().apply {
                putString(ARG_ROOM_ID, roomId)
                putString(ARG_PARTNER_NAME, partnerName)
                putString(ARG_PARTNER_ROLE, partnerRole)
                putBoolean(ARG_AUTO_CUSTOMER, false)
            }
        }

        fun newCustomerInstance(): ChatRoomFragment = ChatRoomFragment().apply {
            arguments = Bundle().apply {
                putString(ARG_PARTNER_NAME, "Kasir Izireps")
                putString(ARG_PARTNER_ROLE, "cashier")
                putBoolean(ARG_AUTO_CUSTOMER, true)
            }
        }
    }

    private var _binding: FragmentChatRoomBinding? = null
    private val binding get() = _binding!!

    private val repo = ChatRepository()
    private lateinit var adapter: ChatMessageAdapter

    private var currentUserId = ""
    private var currentUserRole = ""
    private var roomId = ""
    private var partnerName = "Chat"
    private var partnerRole = ""
    private var autoOpenCustomer = false
    private var currentMessages: List<ChatMessageModel> = emptyList()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentChatRoomBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val prefs = requireContext().getSharedPreferences("user_pref", Context.MODE_PRIVATE)
        currentUserId = prefs.getString("user_id", "").orEmpty()
        currentUserRole = (prefs.getString("user_role", null) ?: prefs.getString("role", null))
            ?.trim()?.lowercase()
            .let { if (it == "kasir") "cashier" else it.orEmpty() }

        roomId = arguments?.getString(ARG_ROOM_ID).orEmpty()
        partnerName = arguments?.getString(ARG_PARTNER_NAME).orEmpty().ifBlank { "Chat" }
        partnerRole = arguments?.getString(ARG_PARTNER_ROLE).orEmpty()
        autoOpenCustomer = arguments?.getBoolean(ARG_AUTO_CUSTOMER, false) == true

        (activity as? BaseDrawerActivity)?.setToolbarBackMode(partnerName)
        setupSubtitleBanner()

        adapter = ChatMessageAdapter(
            currentUserId = currentUserId,
            currentUserRole = currentUserRole
        )
        binding.rvChatMessages.layoutManager = LinearLayoutManager(requireContext()).apply {
            stackFromEnd = true
        }
        binding.rvChatMessages.adapter = adapter

        binding.btnSendMessage.setOnClickListener { sendCurrentMessage() }
        binding.etMessageInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                sendCurrentMessage()
                true
            } else {
                false
            }
        }

        observeIncomingMessages()
        initializeRoomAndLoad()
    }

    override fun onResume() {
        super.onResume()
        (activity as? BaseDrawerActivity)?.setToolbarBackMode(partnerName)
        if (roomId.isNotBlank()) {
            InAppNotificationBus.activeChatRoomId = roomId
        }
    }

    override fun onPause() {
        super.onPause()
        if (InAppNotificationBus.activeChatRoomId == roomId || roomId.isBlank()) {
            InAppNotificationBus.activeChatRoomId = null
        }
    }

    private fun setupSubtitleBanner() {
        val subtitle = when {
            currentUserRole == "customer" ->
                "Pesan Anda diterima oleh semua kasir aktif yang sedang bertugas."
            partnerRole.lowercase() == "customer" ->
                "Shared Inbox Customer • Semua kasir aktif dapat melihat dan membalas."
            partnerRole.lowercase() == "owner" ->
                "Percakapan privat dengan Owner."
            partnerRole.lowercase() == "cashier" && currentUserRole == "owner" ->
                "Percakapan privat dengan Kasir."
            else -> ""
        }
        binding.tvChatRoomSubtitle.isVisible = subtitle.isNotBlank()
        binding.tvChatRoomSubtitle.text = subtitle
    }

    private fun initializeRoomAndLoad() {
        if (roomId.isNotBlank()) {
            InAppNotificationBus.activeChatRoomId = roomId
            loadMessages(showLoading = true, scrollToBottom = true)
            markRoomAsRead()
            return
        }

        if (autoOpenCustomer && currentUserId.isNotBlank()) {
            viewLifecycleOwner.lifecycleScope.launch {
                binding.progressChatRoom.isVisible = true
                when (val res = repo.getOrCreateCustomerRoom(currentUserId)) {
                    is Result.Success -> {
                        if (_binding == null) return@launch
                        roomId = res.data
                        if (isResumed) InAppNotificationBus.activeChatRoomId = roomId
                        loadMessages(showLoading = false, scrollToBottom = true)
                        markRoomAsRead()
                    }
                    is Result.Error -> {
                        val b = _binding ?: return@launch
                        b.progressChatRoom.isVisible = false
                        b.btnSendMessage.isEnabled = false
                        Toast.makeText(requireContext(), res.message, Toast.LENGTH_LONG).show()
                    }
                    else -> _binding?.progressChatRoom?.isVisible = false
                }
            }
        } else {
            binding.btnSendMessage.isEnabled = false
            Toast.makeText(requireContext(), "Ruang chat tidak valid.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun observeIncomingMessages() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                InAppNotificationBus.events.collect { event ->
                    if (event.referenceType == "chat" &&
                        roomId.isNotBlank() &&
                        event.referenceId == roomId
                    ) {
                        loadMessages(showLoading = false, scrollToBottom = true)
                        markRoomAsRead()
                    }
                }
            }
        }
    }

    private fun loadMessages(showLoading: Boolean, scrollToBottom: Boolean) {
        if (roomId.isBlank()) return
        viewLifecycleOwner.lifecycleScope.launch {
            if (showLoading) binding.progressChatRoom.isVisible = true

            when (val res = repo.getMessages(roomId)) {
                is Result.Success -> {
                    val b = _binding ?: return@launch
                    b.progressChatRoom.isVisible = false
                    currentMessages = res.data
                    if (partnerName == "Chat") {
                        val inferredName = currentMessages.firstOrNull { it.senderId != currentUserId }?.senderName
                        if (!inferredName.isNullOrBlank()) {
                            partnerName = inferredName
                            (activity as? BaseDrawerActivity)?.setToolbarBackMode(partnerName)
                        }
                    }
                    adapter.submitList(currentMessages) {
                        if (scrollToBottom && currentMessages.isNotEmpty()) {
                            _binding?.rvChatMessages?.scrollToPosition(currentMessages.lastIndex)
                        }
                    }
                    b.tvEmptyMessages.isVisible = currentMessages.isEmpty()
                }
                is Result.Error -> {
                    val b = _binding ?: return@launch
                    b.progressChatRoom.isVisible = false
                    Toast.makeText(requireContext(), res.message, Toast.LENGTH_SHORT).show()
                }
                else -> _binding?.progressChatRoom?.isVisible = false
            }
        }
    }

    private fun sendCurrentMessage() {
        if (roomId.isBlank()) {
            Toast.makeText(requireContext(), "Ruang chat belum siap.", Toast.LENGTH_SHORT).show()
            return
        }
        val text = binding.etMessageInput.text?.toString()?.trim().orEmpty()
        if (text.isEmpty()) return

        viewLifecycleOwner.lifecycleScope.launch {
            binding.btnSendMessage.isEnabled = false
            when (val res = repo.sendMessage(roomId, currentUserId, text)) {
                is Result.Success -> {
                    val b = _binding ?: return@launch
                    b.btnSendMessage.isEnabled = true
                    b.etMessageInput.setText("")

                    val inserted = res.data
                    if (currentMessages.none { it.id == inserted.id }) {
                        currentMessages = currentMessages + inserted
                    }
                    adapter.submitList(currentMessages) {
                        _binding?.rvChatMessages?.scrollToPosition(currentMessages.lastIndex)
                    }
                    b.tvEmptyMessages.isVisible = false
                }
                is Result.Error -> {
                    val b = _binding ?: return@launch
                    b.btnSendMessage.isEnabled = true
                    Toast.makeText(requireContext(), res.message, Toast.LENGTH_LONG).show()
                }
                else -> _binding?.btnSendMessage?.isEnabled = true
            }
        }
    }

    private fun markRoomAsRead() {
        if (roomId.isBlank() || currentUserId.isBlank()) return
        viewLifecycleOwner.lifecycleScope.launch {
            repo.markRoomRead(roomId, currentUserId)
            (activity as? BaseDrawerActivity)?.refreshUnreadChatBadge()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        if (InAppNotificationBus.activeChatRoomId == roomId) {
            InAppNotificationBus.activeChatRoomId = null
        }
        _binding = null
    }
}