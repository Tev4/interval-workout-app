package com.example.intervalworkoutapp

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import com.example.intervalworkoutapp.data.WorkoutRepository
import com.example.intervalworkoutapp.databinding.ActivityPlayWorkoutBinding
import com.example.intervalworkoutapp.play.PlaybackViewModel
import com.example.intervalworkoutapp.util.TimeFormat

class PlayWorkoutActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPlayWorkoutBinding
    private val viewModel: PlaybackViewModel by viewModels()

    private val ticker = object : Runnable {
        override fun run() {
            viewModel.tick(SystemClock.elapsedRealtime())
            render()
            if (viewModel.isRunning) {
                binding.root.postDelayed(this, TICK_INTERVAL_MS)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        binding = ActivityPlayWorkoutBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        val workoutId = intent.getStringExtra(EXTRA_WORKOUT_ID)
        val workout = workoutId?.let { WorkoutRepository.find(this, it) }
        if (workout == null) {
            finish()
            return
        }

        binding.toolbar.title = workout.name
        binding.toolbar.setNavigationOnClickListener { finish() }

        viewModel.start(workout, SystemClock.elapsedRealtime())

        binding.pauseButton.setOnClickListener {
            viewModel.togglePause()
            render()
        }
        binding.skipButton.setOnClickListener {
            viewModel.skip()
            startTicker()
            render()
        }
        binding.previousButton.setOnClickListener {
            viewModel.previous()
            startTicker()
            render()
        }

        render()
    }

    override fun onResume() {
        super.onResume()
        // Keeps the screen awake while the workout screen is in the foreground.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        viewModel.resync(SystemClock.elapsedRealtime())
        startTicker()
        render()
    }

    override fun onPause() {
        binding.root.removeCallbacks(ticker)
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        super.onPause()
    }

    private fun startTicker() {
        binding.root.removeCallbacks(ticker)
        if (viewModel.isRunning) {
            binding.root.postDelayed(ticker, TICK_INTERVAL_MS)
        }
    }

    private fun render() {
        val state = viewModel.snapshot() ?: return

        binding.totalTime.text = TimeFormat.clock(state.totalRemainingSeconds)
        binding.pauseButton.setText(if (state.paused) R.string.resume else R.string.pause)
        binding.pauseButton.setIconResource(
            if (state.paused) R.drawable.ic_play else R.drawable.ic_pause
        )
        binding.pauseButton.isEnabled = !state.finished
        binding.skipButton.isEnabled = !state.finished
        binding.previousButton.isEnabled = state.current != null
        binding.stepTime.text = TimeFormat.clock(state.stepRemainingSeconds)

        val current = state.current
        if (current == null || state.finished) {
            binding.stepTypeBadge.isVisible = false
            binding.stepDescription.text = getString(R.string.workout_complete)
            binding.currentStepText.text = getString(R.string.workout_complete)
            binding.nextStepText.text = getString(R.string.no_next_step)
            return
        }

        binding.stepTypeBadge.isVisible = true
        binding.stepTypeBadge.text = getString(current.type.labelRes)
        binding.stepTypeBadge.backgroundTintList =
            ContextCompat.getColorStateList(this, current.type.colorRes)
        binding.stepDescription.text = current.displayLabel(this)
        binding.currentStepText.text = getString(
            R.string.current_step,
            current.displayLabel(this),
            TimeFormat.seconds(current.durationSeconds)
        )

        val next = state.next
        binding.nextStepText.text = if (next == null) {
            getString(R.string.no_next_step)
        } else {
            getString(
                R.string.next_step,
                next.displayLabel(this),
                TimeFormat.seconds(next.durationSeconds)
            )
        }
    }

    companion object {
        private const val EXTRA_WORKOUT_ID = "com.example.intervalworkoutapp.extra.WORKOUT_ID"
        private const val TICK_INTERVAL_MS = 200L

        fun intent(context: Context, workoutId: String): Intent =
            Intent(context, PlayWorkoutActivity::class.java)
                .putExtra(EXTRA_WORKOUT_ID, workoutId)
    }
}
