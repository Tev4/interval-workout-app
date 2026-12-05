package com.example.intervalworkoutapp

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.Space
import android.widget.TextView
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.intervalworkoutapp.data.WorkoutRepository
import com.example.intervalworkoutapp.databinding.ActivityPlayWorkoutBinding
import com.example.intervalworkoutapp.model.Interval
import com.example.intervalworkoutapp.model.IntervalType
import com.example.intervalworkoutapp.model.Workout
import com.example.intervalworkoutapp.play.PlaybackSnapshot
import com.example.intervalworkoutapp.play.PlaybackViewModel
import com.example.intervalworkoutapp.ui.Palette
import com.example.intervalworkoutapp.ui.Shapes
import com.example.intervalworkoutapp.util.TimeFormat
import kotlin.math.roundToInt

class PlayWorkoutActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPlayWorkoutBinding
    private val viewModel: PlaybackViewModel by viewModels()

    private var workout: Workout? = null
    private var basePadding: IntArray = intArrayOf(0, 0, 0, 0)
    private var nextStepsKey: Int = Int.MIN_VALUE

    private var renderKey: Long = Long.MIN_VALUE

    private val ticker = object : Runnable {
        override fun run() {
            viewModel.tick(SystemClock.elapsedRealtime())
            renderFrame()
            if (viewModel.isRunning && !viewModel.isPaused) {
                binding.root.postDelayed(this, FRAME_INTERVAL_MS)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        binding = ActivityPlayWorkoutBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val content = binding.playContent
        basePadding = intArrayOf(
            content.paddingStart,
            content.paddingTop,
            content.paddingEnd,
            content.paddingBottom
        )
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.statusBarScrim.layoutParams.height = bars.top
            binding.statusBarScrim.requestLayout()
            content.setPadding(
                basePadding[0] + bars.left,
                basePadding[1] + bars.top,
                basePadding[2] + bars.right,
                basePadding[3] + bars.bottom
            )
            insets
        }

        val loaded = intent.getStringExtra(EXTRA_WORKOUT_ID)
            ?.let { WorkoutRepository.find(this, it) }
        if (loaded == null) {
            finish()
            return
        }
        workout = loaded

        binding.workoutName.text =
            loaded.name.ifBlank { getString(R.string.new_workout_default) }

        viewModel.start(loaded, SystemClock.elapsedRealtime())

        binding.closeButton.setOnClickListener { finish() }
        binding.pauseButton.setOnClickListener {
            viewModel.togglePause()
            renderFrame()
            startTicker()
        }
        binding.skipButton.setOnClickListener {
            viewModel.skip()
            startTicker()
            renderFrame()
        }
        binding.previousButton.setOnClickListener {
            viewModel.previous()
            startTicker()
            renderFrame()
        }

        renderFrame()
    }

    override fun onResume() {
        super.onResume()
        // Keeps the screen awake while the workout screen is in the foreground.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        startTicker()
        renderFrame()
    }

    override fun onPause() {
        binding.root.removeCallbacks(ticker)
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        super.onPause()
    }

    private fun startTicker() {
        binding.root.removeCallbacks(ticker)
        // Re-anchor the clock here: the ticker is stopped while paused, so the
        // first tick after a resume must not bill the time spent paused.
        viewModel.resync(SystemClock.elapsedRealtime())
        if (viewModel.isRunning && !viewModel.isPaused) {
            binding.root.postDelayed(ticker, FRAME_INTERVAL_MS)
        }
    }

    /**
     * Repaints the countdown ring on every frame; the rest of the screen only
     * changes when the step, pause state or whole second changes.
     */
    private fun renderFrame() {
        val key = viewModel.stateKey()
        if (key != renderKey) {
            renderKey = key
            render()
        }
        binding.ringView.setProgress(viewModel.stepFraction())
    }

    private fun render() {
        val state = viewModel.snapshot() ?: return
        val interval = state.current
        val type = interval?.type
        val paused = state.paused
        val finished = state.finished

        val background = if (paused) Palette.pausedBackground else Palette.background(type)
        val surface = if (paused) Palette.pausedSurface else Palette.surface(type)
        val textColor = if (paused) Palette.pausedText else Palette.text(type)
        val ink = if (paused) Palette.pausedInk else Palette.background(type)
        val lightFrom = if (paused) Palette.pausedText else Palette.lighten(Palette.accent(type), 0.45f)
        val lightTo = if (paused) Palette.pausedAccent else Palette.accent(type)
        val darkFrom = if (paused) Palette.pausedControl else Palette.base(type)
        val darkTo = if (paused) Palette.pausedAccent else Palette.stepper(type)
        val progressColor = if (paused) Palette.pausedProgress else Palette.progress(type)

        binding.playRoot.setBackgroundColor(background)
        binding.statusBarScrim.setBackgroundColor(surface)
        binding.closeButton.setColorFilter(textColor)
        binding.workoutName.setTextColor(Color.WHITE)

        binding.stepCount.text = if (state.stepCount == 0) {
            "0/0"
        } else {
            "${(state.index + 1).coerceAtMost(state.stepCount)}/${state.stepCount}"
        }
        binding.stepKind.text = when {
            finished -> getString(R.string.step_complete)
            paused -> getString(R.string.step_paused)
            type != null -> getString(type.upperLabelRes)
            else -> getString(R.string.step_complete)
        }
        binding.stepCount.setTextColor(textColor)
        binding.stepKind.setTextColor(textColor)
        binding.stepName.setTextColor(textColor)

        binding.stepTime.text = TimeFormat.clock(state.stepRemainingSeconds)
        binding.stepName.text = if (finished || interval == null) {
            getString(R.string.workout_complete)
        } else {
            interval.displayLabel(this)
        }

        binding.ringView.setColors(
            progressColor,
            if (paused) Palette.pausedTrack else Palette.track(type),
            if (paused) Palette.pausedDisc else Palette.disc(type)
        )
        binding.ringView.setProgress(viewModel.stepFraction())
        binding.ringView.alpha = if (paused) 0.75f else 1f

        binding.pauseButton.background = Shapes.circleGradient(lightFrom, lightTo)
        binding.previousButton.background = Shapes.circleGradient(darkFrom, darkTo)
        binding.skipButton.background = Shapes.circleGradient(darkFrom, darkTo)
        binding.pauseButton.setColorFilter(ink)
        binding.previousButton.setColorFilter(textColor)
        binding.skipButton.setColorFilter(textColor)

        binding.pauseButton.setImageResource(
            if (paused) R.drawable.ic_play else R.drawable.ic_pause
        )
        binding.pauseButton.contentDescription =
            getString(if (paused) R.string.resume else R.string.pause)
        binding.pauseButton.isEnabled = !finished
        binding.skipButton.isEnabled = !finished
        binding.previousButton.isEnabled = state.stepCount > 0
        binding.pauseButton.alpha = if (finished) 0.35f else 1f
        binding.skipButton.alpha = if (finished) 0.35f else 1f
        binding.previousButton.alpha = if (state.stepCount > 0) 1f else 0.35f

        renderNextSteps(state, type, paused, finished)
    }

    private fun renderNextSteps(
        state: PlaybackSnapshot,
        type: IntervalType?,
        paused: Boolean,
        finished: Boolean
    ) {
        val key = state.index * 31 + state.stepCount * 7 +
            (if (paused) 1 else 0) + (if (finished) 2 else 0)
        if (key == nextStepsKey) return
        nextStepsKey = key

        val container = binding.nextSteps
        container.removeAllViews()

        val textColor = if (paused) Palette.pausedText else Palette.text(type)
        val accentColor = if (paused) Palette.pausedAccent else Palette.accent(type)
        val steps = if (finished || state.current == null) emptyList() else state.upcoming
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

        if (landscape) {
            container.addView(
                nextTextView(
                    text = getString(R.string.next_prefix),
                    color = accentColor,
                    bold = true
                )
            )
            if (steps.isEmpty()) {
                container.addView(
                    nextTextView(
                        text = getString(R.string.no_next_step),
                        color = textColor,
                        bold = false,
                        alpha = 1f
                    )
                )
            } else {
                steps.forEachIndexed { index, step ->
                    container.addView(
                        nextTextView(
                            text = nextStepText(step),
                            color = textColor,
                            bold = index == 0,
                            alpha = nextStepAlpha(index)
                        )
                    )
                }
            }
            return
        }

        if (steps.isEmpty()) {
            container.addView(
                nextRow(
                    label = getString(R.string.next_prefix),
                    text = getString(R.string.no_next_step),
                    color = textColor,
                    accentColor = accentColor,
                    alpha = 1f
                )
            )
        } else {
            steps.forEachIndexed { index, step ->
                container.addView(
                    nextRow(
                        label = if (index == 0) getString(R.string.next_prefix) else "",
                        text = nextStepText(step),
                        color = textColor,
                        accentColor = accentColor,
                        alpha = nextStepAlpha(index)
                    )
                )
            }
        }
    }

    private fun nextStepText(step: Interval): String = getString(
        R.string.next_step_line,
        TimeFormat.clock(step.durationSeconds),
        getString(step.type.labelRes)
    )

    private fun nextStepAlpha(index: Int): Float = when (index) {
        0 -> 1f
        1 -> 0.85f
        else -> 0.45f
    }

    private fun nextRow(
        label: String,
        text: String,
        color: Int,
        accentColor: Int,
        alpha: Float
    ): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            this.alpha = alpha
            setPadding(0, 0, 0, dp(NEXT_ROW_GAP_DP))
        }
        row.addView(
            TextView(this).apply {
                this.text = label
                setTextColor(accentColor)
                textSize = NEXT_TEXT_SIZE_SP
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.START
                layoutParams = LinearLayout.LayoutParams(
                    dp(NEXT_SIDE_DP),
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }
        )
        row.addView(
            TextView(this).apply {
                this.text = text
                setTextColor(color)
                textSize = NEXT_TEXT_SIZE_SP
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(
                    0,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    1f
                )
            }
        )
        row.addView(
            Space(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(NEXT_SIDE_DP), 1)
            }
        )
        return row
    }

    private fun nextTextView(
        text: String,
        color: Int,
        bold: Boolean,
        alpha: Float = 1f
    ): View = TextView(this).apply {
        this.text = text
        setTextColor(color)
        textSize = NEXT_TEXT_SIZE_SP
        gravity = Gravity.START
        if (bold) typeface = Typeface.DEFAULT_BOLD
        this.alpha = alpha
        setPadding(0, 0, 0, dp(NEXT_ROW_GAP_DP))
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).roundToInt()

    companion object {
        private const val EXTRA_WORKOUT_ID = "com.example.intervalworkoutapp.extra.WORKOUT_ID"
        private const val FRAME_INTERVAL_MS = 16L
        private const val NEXT_TEXT_SIZE_SP = 20f
        private const val NEXT_SIDE_DP = 76
        private const val NEXT_ROW_GAP_DP = 6

        fun intent(context: Context, workoutId: String): Intent =
            Intent(context, PlayWorkoutActivity::class.java)
                .putExtra(EXTRA_WORKOUT_ID, workoutId)
    }
}
