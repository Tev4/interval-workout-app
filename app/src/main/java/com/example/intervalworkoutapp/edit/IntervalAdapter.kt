package com.example.intervalworkoutapp.edit

import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.PointF
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import androidx.core.view.isVisible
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
    private var dimmedPosition: Int? = null
    private val growOrder = mutableListOf<String>()
    private var growOrigin: PointF? = null

    /**
     * Grows [ids] out of [origin] (the add button) the next time they are bound,
     * in the order given, so a Work + Rest pair unfolds one after the other.
     */
    fun growFrom(origin: PointF, vararg ids: String) {
        growOrder.clear()
        growOrder.addAll(ids)
        growOrigin = PointF(origin.x, origin.y)
    }

    /** Fades every row except [position]; pass null to restore the list. */
    fun dimAllExcept(position: Int?) {
        if (dimmedPosition == position) return
        dimmedPosition = position
        notifyDataSetChanged()
    }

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
        val view = holder.itemView
        // Rows are recycled, so clear a grow that was interrupted before rebinding.
        view.animate().cancel()
        view.scaleX = 1f
        view.scaleY = 1f
        view.translationX = 0f
        view.translationY = 0f
        val item = items[position]
        holder.bind(item, position)
        val order = growOrder.indexOf(item.id)
        if (order >= 0) {
            growOrder.remove(item.id)
            grow(view, order)
        }
    }

    /** Unfolds [view] from the add button towards its slot, expanding up and to the left. */
    private fun grow(view: View, order: Int) {
        val origin = growOrigin ?: return
        view.post {
            if (view.parent == null || view.height == 0) return@post
            val location = IntArray(2)
            view.getLocationOnScreen(location)
            view.pivotX = view.width.toFloat()
            view.pivotY = view.height.toFloat()
            view.scaleX = GROW_SCALE
            view.scaleY = GROW_SCALE
            view.translationX = origin.x - (location[0] + view.width)
            view.translationY = origin.y - (location[1] + view.height)
            view.alpha = 0f
            view.animate()
                .scaleX(1f)
                .scaleY(1f)
                .translationX(0f)
                .translationY(0f)
                .alpha(1f)
                .setStartDelay(order * GROW_STAGGER)
                .setDuration(GROW_DURATION)
                .setInterpolator(DecelerateInterpolator(1.6f))
                .start()
        }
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
            val landscape =
                binding.root.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            binding.stepNumber.isVisible = landscape
            binding.stepNumber.text = (position + 1).toString()
            binding.root.alpha =
                if (dimmedPosition == null || dimmedPosition == position) 1f else DIM_ALPHA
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
                listener.onStepMenu(position, binding.root)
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
        private const val DIM_ALPHA = 0.4f
        private const val GROW_SCALE = 0.35f
        private const val GROW_DURATION = 300L
        private const val GROW_STAGGER = 80L
    }
}
