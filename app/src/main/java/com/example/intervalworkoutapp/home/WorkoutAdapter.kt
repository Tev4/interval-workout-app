package com.example.intervalworkoutapp.home

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.PopupMenu
import androidx.recyclerview.widget.RecyclerView
import com.example.intervalworkoutapp.R
import com.example.intervalworkoutapp.databinding.ItemWorkoutBinding
import com.example.intervalworkoutapp.model.Workout
import com.example.intervalworkoutapp.util.TimeFormat

class WorkoutAdapter(
    private val onPlay: (Workout) -> Unit,
    private val onEdit: (Workout) -> Unit,
    private val onDuplicate: (Workout) -> Unit,
    private val onDelete: (Workout) -> Unit
) : RecyclerView.Adapter<WorkoutAdapter.Holder>() {

    private val items = mutableListOf<Workout>()

    fun submit(workouts: List<Workout>) {
        items.clear()
        items.addAll(workouts)
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
        Holder(ItemWorkoutBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        holder.bind(items[position])
    }

    inner class Holder(private val binding: ItemWorkoutBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(workout: Workout) {
            val context = binding.root.context
            binding.workoutName.text = workout.name
            val intervalCount = context.resources.getQuantityString(
                R.plurals.interval_count,
                workout.intervals.size,
                workout.intervals.size
            )
            binding.workoutSummary.text = context.getString(
                R.string.workout_summary,
                TimeFormat.clock(workout.totalSeconds),
                intervalCount
            )
            binding.playButton.setOnClickListener { onPlay(workout) }
            binding.moreButton.setOnClickListener { showMenu(it, workout) }
        }

        private fun showMenu(anchor: View, workout: Workout) {
            val popup = PopupMenu(anchor.context, anchor)
            popup.menuInflater.inflate(R.menu.menu_workout_item, popup.menu)
            popup.setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    R.id.action_edit -> {
                        onEdit(workout)
                        true
                    }

                    R.id.action_duplicate -> {
                        onDuplicate(workout)
                        true
                    }

                    R.id.action_delete -> {
                        onDelete(workout)
                        true
                    }

                    else -> false
                }
            }
            popup.show()
        }
    }
}
