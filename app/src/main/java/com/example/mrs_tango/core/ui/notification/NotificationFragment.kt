package com.example.mrs_tango.core.ui.notification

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
import com.example.mrs_tango.core.data.model.NotificationModel
import com.example.mrs_tango.core.data.repository.NotificationRepository
import com.example.mrs_tango.core.notification.InAppNotificationBus
import com.example.mrs_tango.core.utils.Result
import com.example.mrs_tango.databinding.FragmentNotificationBinding
import kotlinx.coroutines.launch

open class NotificationFragment : Fragment() {

    private var _binding: FragmentNotificationBinding? = null
    private val binding get() = _binding!!

    private val repo = NotificationRepository()
    private lateinit var adapter: NotificationAdapter

    private var currentItems: List<NotificationModel> = emptyList()
    private var currentUserId: String = ""

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentNotificationBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        (activity as? BaseDrawerActivity)?.setToolbarBackMode("Notifikasi")

        currentUserId = requireContext()
            .getSharedPreferences("user_pref", Context.MODE_PRIVATE)
            .getString("user_id", "")
            .orEmpty()

        adapter = NotificationAdapter { item ->
            handleNotificationTap(item)
        }

        binding.rvNotifications.layoutManager = LinearLayoutManager(requireContext())
        binding.rvNotifications.adapter = adapter

        binding.btnRefreshNotif.setOnClickListener {
            loadNotifications(showLoading = true)
        }

        binding.btnMarkAllRead.setOnClickListener {
            markAllNotificationsAsRead()
        }

        observeLiveNotifications()
        loadNotifications(showLoading = true)
    }

    private fun observeLiveNotifications() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                InAppNotificationBus.events.collect {
                    // Refresh otomatis jika notifikasi baru masuk saat halaman sedang terbuka
                    loadNotifications(showLoading = false)
                }
            }
        }
    }

    private fun loadNotifications(showLoading: Boolean) {
        viewLifecycleOwner.lifecycleScope.launch {
            if (showLoading) {
                binding.progressNotif.isVisible = true
            }

            when (val res = repo.getNotifications(currentUserId)) {
                is Result.Success -> {
                    val b = _binding ?: return@launch
                    b.progressNotif.isVisible = false
                    currentItems = res.data
                    adapter.submitList(currentItems)
                    updateHeaderAndEmptyState()
                    (activity as? BaseDrawerActivity)?.refreshUnreadNotificationBadge()
                }
                is Result.Error -> {
                    val b = _binding ?: return@launch
                    b.progressNotif.isVisible = false
                    if (currentItems.isEmpty()) {
                        b.layoutEmptyNotif.isVisible = true
                        b.tvEmptyTitle.text = "Gagal memuat notifikasi"
                        b.tvEmptyDesc.text = res.message
                        b.tvUnreadSummary.text = "Terjadi kendala"
                    } else {
                        Toast.makeText(requireContext(), res.message, Toast.LENGTH_SHORT).show()
                    }
                }
                else -> {
                    _binding?.progressNotif?.isVisible = false
                }
            }
        }
    }

    private fun handleNotificationTap(item: NotificationModel) {
        if (!item.isRead) {
            // Update tampilan langsung agar terasa instan
            currentItems = currentItems.map {
                if (it.id == item.id) it.copy(isRead = true) else it
            }
            adapter.submitList(currentItems)
            updateHeaderAndEmptyState()

            viewLifecycleOwner.lifecycleScope.launch {
                repo.markAsRead(item.id, currentUserId)
                (activity as? BaseDrawerActivity)?.refreshUnreadNotificationBadge()
            }
        }

        (activity as? BaseDrawerActivity)?.navigateFromNotification(
            type = item.type,
            referenceType = item.referenceType.orEmpty(),
            referenceId = item.referenceId.orEmpty(),
            notificationId = item.id
        )
    }

    private fun markAllNotificationsAsRead() {
        val unreadExists = currentItems.any { !it.isRead }
        if (!unreadExists) return

        viewLifecycleOwner.lifecycleScope.launch {
            binding.btnMarkAllRead.isEnabled = false
            when (val res = repo.markAllAsRead(currentUserId)) {
                is Result.Success -> {
                    val b = _binding ?: return@launch
                    currentItems = currentItems.map { it.copy(isRead = true) }
                    adapter.submitList(currentItems)
                    updateHeaderAndEmptyState()
                    (activity as? BaseDrawerActivity)?.refreshUnreadNotificationBadge()
                    b.btnMarkAllRead.isEnabled = true
                    Toast.makeText(
                        requireContext(),
                        "Semua notifikasi ditandai sudah dibaca.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
                is Result.Error -> {
                    val b = _binding ?: return@launch
                    b.btnMarkAllRead.isEnabled = true
                    Toast.makeText(requireContext(), res.message, Toast.LENGTH_SHORT).show()
                }
                else -> {
                    _binding?.btnMarkAllRead?.isEnabled = true
                }
            }
        }
    }

    private fun updateHeaderAndEmptyState() {
        val b = _binding ?: return
        val unreadCount = currentItems.count { !it.isRead }
        b.tvUnreadSummary.text = if (unreadCount > 0) {
            "$unreadCount belum dibaca"
        } else {
            "Semua sudah dibaca"
        }
        b.btnMarkAllRead.isVisible = unreadCount > 0
        b.layoutEmptyNotif.isVisible = currentItems.isEmpty()
        if (currentItems.isEmpty()) {
            b.tvEmptyTitle.text = "Belum ada notifikasi"
            b.tvEmptyDesc.text =
                "Info booking, sesi bermain, transaksi, dan ringkasan toko akan muncul di sini."
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}