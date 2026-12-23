package com.example.mrs_tango.customer.notification

import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.example.mrs_tango.core.base.BaseDrawerActivity
import com.example.mrs_tango.databinding.FragmentCustomerNotificationBinding

class CustomerNotificationFragment : Fragment() {
    private var _binding: FragmentCustomerNotificationBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentCustomerNotificationBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        (activity as? BaseDrawerActivity)?.setToolbarBackMode("Notifikasi")
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
