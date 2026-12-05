package com.example.intervalworkoutapp.home

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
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
    private val onMenu: (Workout, View, Int) -> Unit
) : RecyclerView.Adapter<WorkoutAdapter.Holder>() {

    private val items = mutableListOf<Workout>()
    private var dimmedId: String? = null

    /** Fades every card except [workoutId]; pass null to restore all cards. */
    fun dimAllExcept(workoutId: String?) {
        if (dimmedId == workoutId) return
        dimmedId = workoutId
        notifyDataSetChanged()
    }

    fun submit(workouts: List<Workout>) {
        items.clear()
        items.addAll(workouts)
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
        Holder(ItemWorkoutBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        holder.bind(items[position], position)
    }

    inner class Holder(private val binding: ItemWorkoutBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(workout: Workout, position: Int) {
            val context = binding.root.context
            val cardColor = Palette.colorOf(workout.color, position)
            val playGradient = Palette.playGradient(cardColor)

            binding.root.background = Shapes.rounded(cardColor, 16f)
            binding.playButton.background = Shapes.circleGradient(
                playGradient[0],
                playGradient[1]
            )
            binding.playButton.setColorFilter(Palette.playInk(cardColor))

            binding.workoutName.text =
                workout.name.ifBlank { context.getString(R.string.new_workout_default) }
            binding.workoutTotal.text = TimeFormat.clock(workout.totalSeconds)
            binding.workoutCount.text = context.resources.getQuantityString(
                R.plurals.interval_count,
                workout.intervals.size,
                workout.intervals.size
            )

            binding.root.alpha =
                if (dimmedId == null || workout.id == dimmedId) 1f else DIM_ALPHA

            binding.root.setOnClickListener { onOpen(workout) }
            binding.root.setOnLongClickListener {
                onMenu(workout, binding.root, cardColor)
                true
            }
            binding.playButton.setOnClickListener { onPlay(workout) }
            binding.moreButton.setOnClickListener { onMenu(workout, binding.root, cardColor) }
        }
    }

    companion object {
        private const val DIM_ALPHA = 0.72f
    }
}
