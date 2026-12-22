package com.example.mrs_tango.core.ui.game

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import coil.load
import com.example.mrs_tango.R
import com.example.mrs_tango.core.data.model.GameModel
import com.example.mrs_tango.databinding.BottomSheetGameFormBinding
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

class GameFormBottomSheet : BottomSheetDialogFragment() {

    private var _binding: BottomSheetGameFormBinding? = null
    private val binding get() = _binding!!

    // Berbagi ViewModel yang sama dengan parent DeviceGamePickerBottomSheet
    private val viewModel: GameManagementViewModel by viewModels(
        ownerProducer = { requireParentFragment() }
    )

    private var existingGame: GameModel? = null
    private var selectedCoverUri: Uri? = null

    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            selectedCoverUri = uri
            binding.imgCoverPreview.setImageURI(uri)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = BottomSheetGameFormBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        existingGame?.let { game ->
            binding.tvFormTitle.text = "Edit Master Game"
            binding.etGameName.setText(game.name)
            binding.etGameGenre.setText(game.genre)
            binding.etGameDescription.setText(game.description.orEmpty())
            binding.imgCoverPreview.load(game.coverUrl) {
                crossfade(true)
                placeholder(R.drawable.ic_launcher_background)
                error(R.drawable.ic_launcher_background)
            }
        }

        binding.btnPickCover.setOnClickListener {
            pickImageLauncher.launch("image/*")
        }

        binding.btnSaveGame.setOnClickListener {
            val name = binding.etGameName.text.toString().trim()
            val genre = binding.etGameGenre.text.toString().trim()
            val description = binding.etGameDescription.text.toString().trim()

            if (name.isEmpty()) {
                binding.etGameName.error = "Nama game wajib diisi"
                return@setOnClickListener
            }
            if (genre.isEmpty()) {
                binding.etGameGenre.error = "Genre wajib diisi"
                return@setOnClickListener
            }

            viewLifecycleOwner.lifecycleScope.launch {
                val coverBytes = selectedCoverUri?.let { uri ->
                    withContext(Dispatchers.IO) { readCompressedImageBytes(uri) }
                }
                if (selectedCoverUri != null && coverBytes == null) {
                    Toast.makeText(requireContext(), "Gagal membaca file gambar cover", Toast.LENGTH_SHORT).show()
                    return@launch
                }
                viewModel.saveGame(
                    existingGame = existingGame,
                    name = name,
                    genre = genre,
                    description = description,
                    coverBytes = coverBytes
                )
            }
        }

        observeViewModel()
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.isFormSubmitting.collect { submitting ->
                        binding.progressBar.visibility = if (submitting) View.VISIBLE else View.GONE
                        binding.btnSaveGame.isEnabled = !submitting
                        binding.btnPickCover.isEnabled = !submitting
                    }
                }
                launch {
                    viewModel.formSavedEvent.collect {
                        dismiss()
                    }
                }
            }
        }
    }

    private fun readCompressedImageBytes(uri: Uri): ByteArray? {
        return try {
            val cr = context?.contentResolver ?: return null

            // Baca dimensi dulu agar tidak OOM untuk foto beresolusi tinggi
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }

            var sampleSize = 1
            val maxTarget = 800
            while (bounds.outWidth / sampleSize > maxTarget * 2 ||
                bounds.outHeight / sampleSize > maxTarget * 2
            ) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bitmap = cr.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return null

            val ratio = minOf(maxTarget.toFloat() / bitmap.width, maxTarget.toFloat() / bitmap.height, 1f)
            val scaled = if (ratio < 1f) {
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * ratio).toInt().coerceAtLeast(1),
                    (bitmap.height * ratio).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                bitmap
            }

            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 80, out)
            if (scaled !== bitmap) scaled.recycle()
            bitmap.recycle()
            out.toByteArray()
        } catch (_: Exception) {
            null
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        fun newInstance(existingGame: GameModel? = null): GameFormBottomSheet {
            return GameFormBottomSheet().apply {
                this.existingGame = existingGame
            }
        }
    }
}