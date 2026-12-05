package com.example.intervalworkoutapp.edit

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.intervalworkoutapp.databinding.ItemIntervalBinding
import com.example.intervalworkoutapp.model.Interval
import com.example.intervalworkoutapp.ui.Palette
import com.example.intervalworkoutapp.ui.Shapes
import com.example.intervalworkoutapp.util.TimeFormat

class IntervalAdapter(private val listener: Listener) :
    RecyclerView.Adapter<IntervalAdapter.Holder>() {

    interface Listener {
        fun onEditStep(index: Int, anchor: View)
        fun onStepMenu(index: Int, anchor: View)
        fun onDurationChanged(index: Int, seconds: Int)
        fun onDragStart(holder: RecyclerView.ViewHolder)
    }

    private val items = mutableListOf<Interval>()

    fun submit(intervals: List<Interval>) {
        items.clear()
        items.addAll(intervals)
        notifyDataSetChanged()
    }

    fun move(from: Int, to: Int) {
        if (from !in items.indices || to !in items.indices) return
        val item = items.removeAt(from)
        items.add(to, item)
        notifyItemMoved(from, to)
    }

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
        Holder(ItemIntervalBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        holder.bind(items[position], position)
    }

    inner class Holder(private val binding: ItemIntervalBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(interval: Interval, position: Int) {
            val context = binding.root.context
            val type = interval.type

            binding.root.background = Shapes.rounded(
                Palette.base(type),
                12f,
                1f,
                Palette.stroke(type)
            )
            binding.stepNumber.text = (position + 1).toString()
            binding.stepName.text = interval.description.ifBlank {
                context.getString(type.labelRes)
            }

            binding.typeIcon.setImageResource(type.iconRes)
            binding.typeIcon.imageTintList = ColorStateList.valueOf(Palette.text(type))
            binding.typeLabel.text = context.getString(type.labelRes)
            binding.typeLabel.setTextColor(Palette.text(type))

            binding.stepper.background = Shapes.rounded(
                Palette.stepper(type),
                10f,
                1f,
                0x73FFFFFF
            )
            binding.durationText.text = TimeFormat.clock(interval.durationSeconds)

            binding.decreaseButton.setOnClickListener {
                listener.onDurationChanged(position, interval.durationSeconds - STEP_SECONDS)
            }
            binding.increaseButton.setOnClickListener {
                listener.onDurationChanged(position, interval.durationSeconds + STEP_SECONDS)
            }
            binding.nameBlock.setOnClickListener {
                listener.onEditStep(position, binding.root)
            }
            binding.intervalMenuButton.setOnClickListener {
                listener.onStepMenu(position, it)
            }
            binding.dragHandle.setOnTouchListener { _, event ->
                if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                    listener.onDragStart(this)
                }
                false
            }
        }
    }

    companion object {
        const val STEP_SECONDS = 15
    }
}
