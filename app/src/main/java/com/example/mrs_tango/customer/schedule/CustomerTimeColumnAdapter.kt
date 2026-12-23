package com.example.mrs_tango.customer.schedule

import android.graphics.Color
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.mrs_tango.R

class CustomerTimeColumnAdapter(
    private var timeLabels: List<String> = emptyList()
) : RecyclerView.Adapter<CustomerTimeColumnAdapter.ViewHolder>() {

    fun submitList(newLabels: List<String>) {
        timeLabels = newLabels
        notifyDataSetChanged()
    }

    inner class ViewHolder(val tvTime: TextView) : RecyclerView.ViewHolder(tvTime)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val ctx = parent.context
        val rowHeightPx = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, 52f, ctx.resources.displayMetrics
        ).toInt()

        val tv = TextView(ctx).apply {
            layoutParams = RecyclerView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                rowHeightPx
            )
            setBackgroundResource(R.drawable.bg_table_cell)
            gravity = Gravity.CENTER
            textSize = 12f
            setTextColor(Color.parseColor("#333333"))
            typeface = ResourcesCompat.getFont(ctx, R.font.commissioner_regular)
        }
        return ViewHolder(tv)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.tvTime.text = timeLabels[position]
    }

    override fun getItemCount(): Int = timeLabels.size
}