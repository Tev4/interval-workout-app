package com.example.intervalworkoutapp

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.PopupMenu
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.intervalworkoutapp.data.WorkoutRepository
import com.example.intervalworkoutapp.databinding.ActivityEditWorkoutBinding
import com.example.intervalworkoutapp.edit.DuplicateValuesDialog
import com.example.intervalworkoutapp.edit.IntervalAdapter
import com.example.intervalworkoutapp.model.IntervalType
import com.example.intervalworkoutapp.model.Workout
import com.example.intervalworkoutapp.ui.WorkoutNameDialog

class EditWorkoutActivity : AppCompatActivity(), IntervalAdapter.Listener {

    private lateinit var binding: ActivityEditWorkoutBinding
    private lateinit var adapter: IntervalAdapter
    private var workout: Workout? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        binding = ActivityEditWorkoutBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        val workoutId = intent.getStringExtra(EXTRA_WORKOUT_ID)
        val loaded = workoutId?.let { WorkoutRepository.find(this, it) }
        if (loaded == null) {
            finish()
            return
        }
        workout = loaded

        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.toolbar.inflateMenu(R.menu.menu_edit_workout)
        binding.toolbar.setOnMenuItemClickListener { item ->
            if (item.itemId == R.id.action_rename) {
                showRenameDialog()
                true
            } else {
                false
            }
        }

        adapter = IntervalAdapter(this)
        binding.intervalList.layoutManager = LinearLayoutManager(this)
        binding.intervalList.adapter = adapter
        binding.addIntervalButton.setOnClickListener { addIntervalAtEnd() }

        render()
    }

    override fun onMove(from: Int, to: Int) {
        updateWorkout { it.moved(from, to) }
    }

    override fun onAddInterval(index: Int, above: Boolean) {
        val insertAt = if (above) index else index + 1
        updateWorkout { it.insertInterval(insertAt) }
    }

    override fun onDuplicateValues(index: Int) {
        val current = workout ?: return
        val source = current.intervals.getOrNull(index) ?: return
        DuplicateValuesDialog.show(this) { copyDuration, copyDescription, allIntervals ->
            updateWorkout { workout ->
                val intervals = workout.intervals.mapIndexed { intervalIndex, interval ->
                    val inScope =
                        intervalIndex != index && (allIntervals || interval.type == source.type)
                    if (!inScope) {
                        interval
                    } else {
                        var result = interval
                        if (copyDuration) result = result.withDuration(source.durationSeconds)
                        if (copyDescription) result = result.copy(description = source.description)
                        result
                    }
                }
                workout.copy(intervals = intervals)
            }
        }
    }

    override fun onDeleteInterval(index: Int) {
        updateWorkout { it.removeInterval(index) }
    }

    override fun onTypeClicked(index: Int, anchor: View) {
        if (workout?.intervals?.getOrNull(index) == null) return
        val popup = PopupMenu(this, anchor)
        popup.menuInflater.inflate(R.menu.menu_interval_type, popup.menu)
        popup.setOnMenuItemClickListener { item ->
            val type = when (item.itemId) {
                R.id.action_type_prepare -> IntervalType.PREPARE
                R.id.action_type_workout -> IntervalType.WORKOUT
                R.id.action_type_rest -> IntervalType.REST
                else -> return@setOnMenuItemClickListener false
            }
            updateWorkout { it.withInterval(index) { interval -> interval.copy(type = type) } }
            true
        }
        popup.show()
    }

    override fun onDurationChanged(index: Int, seconds: Int) {
        updateWorkout { it.withInterval(index) { interval -> interval.withDuration(seconds) } }
    }

    override fun onDescriptionChanged(index: Int, description: String) {
        val current = workout ?: return
        val interval = current.intervals.getOrNull(index) ?: return
        if (interval.description == description) return
        val updated = current.withInterval(index) { it.copy(description = description) }
        workout = updated
        WorkoutRepository.update(this, updated)
    }

    private fun addIntervalAtEnd() {
        val count = workout?.intervals?.size ?: return
        updateWorkout { it.insertInterval(it.intervals.size) }
        binding.intervalList.scrollToPosition(count)
    }

    private fun showRenameDialog() {
        val current = workout ?: return
        WorkoutNameDialog.show(
            context = this,
            titleRes = R.string.rename_workout,
            initialName = current.name,
            positiveRes = R.string.save
        ) { name -> updateWorkout { it.copy(name = name) } }
    }

    private fun updateWorkout(transform: (Workout) -> Workout) {
        val current = workout ?: return
        val updated = transform(current)
        workout = updated
        WorkoutRepository.update(this, updated)
        render()
    }

    private fun render() {
        val current = workout ?: return
        binding.toolbar.title = current.name
        adapter.submit(current.intervals)
        val empty = current.intervals.isEmpty()
        binding.emptyState.isVisible = empty
        binding.intervalList.isVisible = !empty
    }

    companion object {
        private const val EXTRA_WORKOUT_ID = "com.example.intervalworkoutapp.extra.WORKOUT_ID"

        fun intent(context: Context, workoutId: String): Intent =
            Intent(context, EditWorkoutActivity::class.java)
                .putExtra(EXTRA_WORKOUT_ID, workoutId)
    }
}
