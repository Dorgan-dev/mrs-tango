package com.example.mrs_tango.owner.fnb

import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.example.mrs_tango.core.data.model.FnbCategoryModel
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.button.MaterialButton
import com.google.android.material.switchmaterial.SwitchMaterial

class OwnerManageCategoryFragment(
    private val categories: List<FnbCategoryModel>,
    private val onAdd: (String) -> Unit,
    private val onUpdate: (id: String, name: String, isActive: Boolean) -> Unit,
    private val onDeleteClick: (FnbCategoryModel) -> Unit
) : BottomSheetDialogFragment() {

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val scrollView = ScrollView(requireContext())
        val root = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
        }

        val title = TextView(requireContext()).apply {
            text = "Kelola Kategori Menu"
            textSize = 18f
            setTypeface(null, android.graphics.Typeface.BOLD)
        }
        root.addView(title)

        // Baris Tambah Kategori Baru
        val addRow = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 24, 0, 24)
        }
        val etNewCat = EditText(requireContext()).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            hint = "Nama kategori baru..."
        }
        val btnAdd = MaterialButton(requireContext()).apply {
            text = "Tambah"
            setOnClickListener {
                val catName = etNewCat.text.toString().trim()
                if (catName.isEmpty()) {
                    Toast.makeText(requireContext(), "Isi nama kategori", Toast.LENGTH_SHORT).show()
                } else {
                    onAdd(catName)
                    dismiss()
                }
            }
        }
        addRow.addView(etNewCat)
        addRow.addView(btnAdd)
        root.addView(addRow)

        // Daftar Kategori Eksisting
        categories.forEach { cat ->
            val row = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 12, 0, 12)
            }
            val tvName = TextView(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                text = cat.name
                textSize = 15f
            }
            val switchActive = SwitchMaterial(requireContext()).apply {
                isChecked = cat.isActive
                setOnCheckedChangeListener { _, checked ->
                    cat.id?.let { onUpdate(it, cat.name, checked) }
                }
            }
            val btnDel = MaterialButton(
                requireContext(),
                null,
                com.google.android.material.R.attr.materialButtonOutlinedStyle
            ).apply {
                text = "Hapus"
                isAllCaps = false
                setTextColor(Color.parseColor("#C62828"))
                strokeColor = ColorStateList.valueOf(Color.parseColor("#C62828"))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    marginStart = 16
                }
                setOnClickListener {
                    dismiss()
                    onDeleteClick(cat) // Kirim objek FnbCategoryModel, bukan String id
                }
            }
            row.addView(tvName)
            row.addView(switchActive)
            row.addView(btnDel)
            root.addView(row)
        }

        scrollView.addView(root)
        return scrollView
    }
}