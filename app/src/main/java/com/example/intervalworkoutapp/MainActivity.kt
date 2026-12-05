package com.example.intervalworkoutapp

import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.PopupWindow
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.intervalworkoutapp.data.WorkoutRepository
import com.example.intervalworkoutapp.databinding.ActivityMainBinding
import com.example.intervalworkoutapp.home.WorkoutAdapter
import com.example.intervalworkoutapp.model.Workout
import com.example.intervalworkoutapp.ui.Palette
import com.example.intervalworkoutapp.ui.Popups
import com.example.intervalworkoutapp.ui.addGridSpacing
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    private val adapter = WorkoutAdapter(
        onPlay = { workout -> startActivity(PlayWorkoutActivity.intent(this, workout.id)) },
        onMenu = { workout, anchor -> showWorkoutMenu(workout, anchor) }
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.statusBarScrim.layoutParams.height = bars.top
            binding.statusBarScrim.requestLayout()
            binding.content.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        binding.workoutList.layoutManager = if (landscape) {
            GridLayoutManager(this, 2)
        } else {
            LinearLayoutManager(this)
        }
        if (landscape) addGridSpacing(binding.workoutList, 8)
        binding.workoutList.adapter = adapter
        binding.newWorkoutButton.setOnClickListener { createWorkout() }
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

    private fun createWorkout() {
        val color = Palette.swatches[WorkoutRepository.all(this).size % Palette.swatches.size]
        val workout = WorkoutRepository.create(
            this,
            getString(R.string.new_workout_default),
            Palette.hex(color)
        )
        startActivity(EditWorkoutActivity.intent(this, workout.id))
    }

    private fun showWorkoutMenu(workout: Workout, anchor: View) {
        val view = layoutInflater.inflate(R.layout.popup_home_menu, null)
        var popup: PopupWindow? = null

        view.findViewById<View>(R.id.menuEdit).setOnClickListener {
            popup?.dismiss()
            startActivity(EditWorkoutActivity.intent(this, workout.id))
        }
        view.findViewById<View>(R.id.menuDuplicate).setOnClickListener {
            popup?.dismiss()
            WorkoutRepository.duplicate(this, workout.id)
            refresh()
        }
        view.findViewById<View>(R.id.menuDelete).setOnClickListener {
            popup?.dismiss()
            confirmDelete(workout)
        }

        popup = Popups.show(anchor, view, 180, Gravity.END)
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
