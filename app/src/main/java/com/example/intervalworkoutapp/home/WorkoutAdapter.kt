package com.example.intervalworkoutapp.home

import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import androidx.recyclerview.widget.RecyclerView
import com.example.intervalworkoutapp.R
import com.example.intervalworkoutapp.databinding.ItemWorkoutBinding
import com.example.intervalworkoutapp.model.Workout
import com.example.intervalworkoutapp.ui.Palette
import com.example.intervalworkoutapp.ui.Shapes
import com.example.intervalworkoutapp.util.TimeFormat

class WorkoutAdapter(
    private val onOpen: (Workout) -> Unit,
    private val onPlay: (Workout) -> Unit,
    private val onMenu: (Workout, View, Int) -> Unit,
    private val onDragStart: (RecyclerView.ViewHolder) -> Unit
) : RecyclerView.Adapter<WorkoutAdapter.Holder>() {

    private val items = mutableListOf<Workout>()

    private companion object {
        const val PRESS_SCALE = 0.9f
        const val PRESS_IN_MS = 90L
        const val PRESS_OUT_MS = 160L
    }

    fun submit(workouts: List<Workout>) {
        items.clear()
        items.addAll(workouts)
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
        Holder(ItemWorkoutBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        holder.bind(items[position], position)
    }

    inner class Holder(private val binding: ItemWorkoutBinding) :
        RecyclerView.ViewHolder(binding.root) {

        /** Which column the finger went down in; that button fires when it lifts. */
        private var columnAction: (() -> Unit)? = null

        init {
            // The play button dips while a finger is on it, like the app's other buttons.
            binding.playButton.setOnTouchListener { v, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> dip(v, pressed = true)
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> dip(v, pressed = false)
                }
                false
            }
        }

        private fun dip(view: View, pressed: Boolean) {
            view.animate().cancel()
            view.animate()
                .scaleX(if (pressed) PRESS_SCALE else 1f)
                .scaleY(if (pressed) PRESS_SCALE else 1f)
                .setDuration(if (pressed) PRESS_IN_MS else PRESS_OUT_MS)
                .setInterpolator(DecelerateInterpolator())
                .start()
        }

        fun bind(workout: Workout, position: Int) {
            val context = binding.root.context
            val cardColor = Palette.colorOf(workout.color, position)
            val playGradient = Palette.playGradient(cardColor)
            val text = Palette.cardText(cardColor)
            val muted = Palette.cardMuted(cardColor)

            binding.root.background = Shapes.rounded(cardColor, 16f)
            binding.playButton.background = Shapes.circleGradient(
                playGradient[0],
                playGradient[1]
            )
            binding.playButton.setColorFilter(Palette.playInk(cardColor))

            binding.workoutName.setTextColor(text)
            binding.workoutName.text =
                workout.name.ifBlank { context.getString(R.string.new_workout_default) }
            binding.workoutTotal.setTextColor(muted)
            binding.workoutTotal.text = TimeFormat.clock(workout.totalSeconds)
            binding.workoutCount.setTextColor(text)
            binding.workoutCount.text = context.resources.getQuantityString(
                R.plurals.interval_count,
                workout.intervals.size,
                workout.intervals.size
            )
            binding.dragHandle.setColorFilter(muted)
            binding.moreButton.setColorFilter(muted)


            // Dragging starts anywhere in the handle's column, so the whole height of the card
            // above and below the dots can be grab. The play and more buttons answer over their
            // own columns the same way, above and below the icon.
            binding.root.setOnTouchListener { _, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        columnAction = null
                        when {
                            event.x <= binding.dragHandle.right -> {
                                onDragStart(this)
                                false
                            }

                            event.x >= binding.moreButton.left -> {
                                columnAction = { onMenu(workout, binding.root, cardColor) }
                                true
                            }

                            event.x >= binding.playButton.left -> {
                                columnAction = { onPlay(workout) }
                                dip(binding.playButton, pressed = true)
                                true
                            }

                            else -> false
                        }
                    }

                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        val action = columnAction
                        columnAction = null
                        if (action == null) {
                            false
                        } else {
                            dip(binding.playButton, pressed = false)
                            if (event.actionMasked == MotionEvent.ACTION_UP) action()
                            true
                        }
                    }

                    else -> columnAction != null
                }
            }

            binding.root.setOnClickListener { onOpen(workout) }
            binding.root.setOnLongClickListener {
                onMenu(workout, binding.root, cardColor)
                true
            }
            binding.playButton.setOnClickListener { onPlay(workout) }
            binding.moreButton.setOnClickListener { onMenu(workout, binding.root, cardColor) }
        }
    }

}
