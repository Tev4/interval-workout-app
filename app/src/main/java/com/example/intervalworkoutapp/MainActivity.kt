package com.example.intervalworkoutapp

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.intervalworkoutapp.data.WorkoutRepository
import com.example.intervalworkoutapp.databinding.ActivityMainBinding
import com.example.intervalworkoutapp.home.WorkoutAdapter
import com.example.intervalworkoutapp.model.Workout
import com.example.intervalworkoutapp.ui.WorkoutNameDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    private val adapter = WorkoutAdapter(
        onPlay = { workout -> startActivity(PlayWorkoutActivity.intent(this, workout.id)) },
        onEdit = { workout -> startActivity(EditWorkoutActivity.intent(this, workout.id)) },
        onDuplicate = { workout ->
            WorkoutRepository.duplicate(this, workout.id)
            refresh()
        },
        onDelete = { workout -> confirmDelete(workout) }
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        binding.toolbar.title = getString(R.string.home_title)
        binding.workoutList.layoutManager = LinearLayoutManager(this)
        binding.workoutList.adapter = adapter
        binding.newWorkoutButton.setOnClickListener { showCreateWorkoutDialog() }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val workouts = WorkoutRepository.all(this)
        adapter.submit(workouts)
        binding.emptyState.isVisible = workouts.isEmpty()
        binding.workoutList.isVisible = workouts.isNotEmpty()
    }

    private fun showCreateWorkoutDialog() {
        WorkoutNameDialog.show(
            context = this,
            titleRes = R.string.new_workout,
            initialName = null,
            positiveRes = R.string.create
        ) { name ->
            val workout = WorkoutRepository.create(this, name)
            startActivity(EditWorkoutActivity.intent(this, workout.id))
        }
    }

    private fun confirmDelete(workout: Workout) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.delete_workout_title)
            .setMessage(getString(R.string.delete_workout_message, workout.name))
            .setPositiveButton(R.string.delete) { _, _ ->
                WorkoutRepository.delete(this, workout.id)
                refresh()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}
