package com.example.mrs_tango.customer.schedule

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.mrs_tango.R
import com.example.mrs_tango.core.data.model.ScheduleCell
import com.example.mrs_tango.core.data.model.ScheduleTimeRow
import com.example.mrs_tango.core.data.model.SlotStatus

class CustomerStatusGridAdapter(
    private val onEmptySlotClick: (ScheduleCell) -> Unit
) : RecyclerView.Adapter<CustomerStatusGridAdapter.ViewHolder>() {

    private var rows: List<ScheduleTimeRow> = emptyList()

    fun submitList(newRows: List<ScheduleTimeRow>) {
        rows = newRows
        notifyDataSetChanged()
    }

    inner class ViewHolder(val rowContainer: LinearLayout) : RecyclerView.ViewHolder(rowContainer)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val ctx = parent.context
        val rowHeightPx = dpToPx(ctx, 52)
        val container = LinearLayout(ctx).apply {
            layoutParams = RecyclerView.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                rowHeightPx
            )
            orientation = LinearLayout.HORIZONTAL
        }
        return ViewHolder(container)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val row = rows[position]
        val container = holder.rowContainer
        val ctx = container.context
        val cellWidthPx = dpToPx(ctx, 95)
        val font = ResourcesCompat.getFont(ctx, R.font.commissioner_regular)

        container.removeAllViews()

        row.cells.forEach { cell ->
            val (label, bgColor, textColor, isBold) = when (cell.status) {
                SlotStatus.AVAILABLE -> Quad("Kosong", "#E8F5E9", "#1B5E20", true)
                SlotStatus.PENDING -> Quad("Pending", "#FFF3E0", "#E65100", true)
                SlotStatus.OCCUPIED -> Quad("Terisi", "#FFEBEE", "#C62828", true)
                SlotStatus.MAINTENANCE -> Quad("Perbaikan", "#ECEFF1", "#616161", false)
                SlotStatus.PAST -> Quad("Lewat", "#F5F5F5", "#9E9E9E", false)
            }

            val cellBg = GradientDrawable().apply {
                setColor(Color.parseColor(bgColor))
                setStroke(dpToPx(ctx, 1), Color.parseColor("#E0E0E0"))
            }

            val tv = TextView(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(cellWidthPx, ViewGroup.LayoutParams.MATCH_PARENT)
                text = label
                gravity = Gravity.CENTER
                textSize = 11.5f
                setTextColor(Color.parseColor(textColor))
                background = cellBg
                typeface = if (isBold) Typeface.create(font, Typeface.BOLD) else font

                if (cell.status == SlotStatus.AVAILABLE) {
                    isClickable = true
                    isFocusable = true
                    setOnClickListener { onEmptySlotClick(cell) }
                } else {
                    isClickable = false
                    setOnClickListener(null)
                }
            }
            container.addView(tv)
        }
    }

    override fun getItemCount(): Int = rows.size

    private fun dpToPx(ctx: Context, dp: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, dp.toFloat(), ctx.resources.displayMetrics
        ).toInt()
    }

    private data class Quad(val label: String, val bg: String, val text: String, val bold: Boolean)
}
