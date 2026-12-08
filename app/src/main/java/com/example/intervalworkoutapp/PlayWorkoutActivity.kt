package com.example.intervalworkoutapp

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.FrameLayout
import android.widget.TextView
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import com.example.intervalworkoutapp.data.WorkoutRepository
import com.example.intervalworkoutapp.databinding.ActivityPlayWorkoutBinding
import com.example.intervalworkoutapp.model.Interval
import com.example.intervalworkoutapp.model.IntervalType
import com.example.intervalworkoutapp.model.Workout
import com.example.intervalworkoutapp.play.PlaybackSnapshot
import com.example.intervalworkoutapp.play.PlaybackViewModel
import com.example.intervalworkoutapp.ui.ConfirmDialog
import com.example.intervalworkoutapp.ui.Cue
import com.example.intervalworkoutapp.ui.Palette
import com.example.intervalworkoutapp.ui.RotationFade
import com.example.intervalworkoutapp.ui.Shapes
import com.example.intervalworkoutapp.ui.Sounds
import com.example.intervalworkoutapp.util.TimeFormat
import kotlin.math.abs
import kotlin.math.roundToInt

class PlayWorkoutActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPlayWorkoutBinding
    private val viewModel: PlaybackViewModel by viewModels()

    private var workout: Workout? = null
    private var basePadding: IntArray = intArrayOf(0, 0, 0, 0)
    private var nextStepsKey: Int = Int.MIN_VALUE
    /** Null until the preview has been placed once, so the first frame does not animate. */
    private var nextStepsShown: Boolean? = null
    /** The step the preview was last built from, so a step that passed can be taken off its top. */
    private var filledIndex = -1

    private var renderKey: Long = Long.MIN_VALUE
    private var overlayBasePadding: IntArray = intArrayOf(0, 0, 0, 0)
    /** The palette the next steps were last drawn in, for the gradient fade. */
    private var currentScreen: BrightScreen? = null
    /** The colour the next-steps fade was last painted in. */
    private var fadeColor = 0
    /** Whether the status-bar icons have been asked for in dark ink. */
    private var darkStatusBar = false
    private var darkStatusBarApplied: Boolean? = null
    /** The palette on screen, so a step's theme change can cross-fade instead of snapping. */
    private var themeScreen: BrightScreen? = null
    /** The step whose cue has played, and whether the workout's completion cue has. */
    private var cuedIndex = -1
    private var completionCued = false
    /** Whether the ring reads the step as a percentage instead of a clock; kept between runs. */
    private var showPercent = false
    private val prefs by lazy { getSharedPreferences(PREFS_NAME, MODE_PRIVATE) }
    /** Whether the gesture in progress became a swipe, so the taps it crossed stay quiet. */
    private var swipeHandled = false

    // The completion screen has its own warm green, deliberately apart from the prepare step's.
    private val brightTop = Color.parseColor("#40C25A")
    private val brightBottom = Color.parseColor("#0F7D2E")
    private val brightCard = Color.parseColor("#0D5C2C")
    private val brightCardStroke = Color.parseColor("#268F48")
    private val brightBadgeFrom = Color.parseColor("#127D36")
    private val brightBadgeTo = Color.parseColor("#084D1F")
    private val brightCheck = Color.parseColor("#D6F5D8")
    private val brightLabel = Color.parseColor("#AEE8BB")
    private val brightValue = Color.parseColor("#EFFBF0")
    private val brightRule = Color.parseColor("#33A052")
    private val brightDone = Color.parseColor("#D2F5D3")
    private val brightDoneInk = Color.parseColor("#0B4A22")
    private val brightRepeat = Color.parseColor("#0B5B2B")
    private val brightRepeatStroke = Color.parseColor("#43B060")
    private val cardRadiusDp = 18f
    private val buttonRadiusDp = 16f

    /**
     * One bright play screen, as the bright theme spec gives it: a vivid ground, a recessed
     * ring, one pale ink for the ring and one dark ink for the next steps, and dark controls
     * with pale glyphs.
     */
    private class BrightScreen(
        val top: Int,
        val bottom: Int,
        val disc: Int,
        val track: Int,
        val progress: Int,
        val ink: Int,
        val nextInk: Int,
        val dividerInk: Int,
        val titleInk: Int,
        val closeInk: Int,
        val control: Int,
        val mainControl: Int,
        val glyph: Int,
        val shadow: Int,
        val prepareSegment: Int,
        val workSegment: Int,
        val restSegment: Int
    )

    private val brightWorkScreen = BrightScreen(
        top = Color.parseColor("#E66948"),
        bottom = Color.parseColor("#D44324"),
        disc = Color.parseColor("#B3301A"),
        track = Color.parseColor("#7E1E0C"),
        progress = Color.parseColor("#FF9478"),
        ink = Color.parseColor("#FFD9D0"),
        nextInk = Color.WHITE,
        dividerInk = Color.parseColor("#4E1808"),
        titleInk = Color.WHITE,
        closeInk = Color.WHITE,
        // The controls sit in the ring track's colour, with no shadow of their own.
        control = Color.parseColor("#7E1E0C"),
        mainControl = Color.parseColor("#7E1E0C"),
        glyph = Color.parseColor("#FFD9D0"),
        shadow = 0x406B1808,
        prepareSegment = Color.parseColor("#2ECC8B"),
        workSegment = Color.parseColor("#FF9478"),
        restSegment = Color.parseColor("#63B5F5")
    )

    private val brightRestScreen = BrightScreen(
        top = Color.parseColor("#4396DB"),
        bottom = Color.parseColor("#1864B6"),
        disc = Color.parseColor("#1268C0"),
        // The light blue's ring band was too pale for the controls it also fills, so the rest
        // screen uses the deeper navy the buttons had before.
        track = Color.parseColor("#052E52"),
        progress = Color.parseColor("#7FC4F8"),
        ink = Color.parseColor("#E2F1FF"),
        nextInk = Color.WHITE,
        dividerInk = Color.parseColor("#072A4E"),
        titleInk = Color.WHITE,
        closeInk = Color.WHITE,
        control = Color.parseColor("#052E52"),
        mainControl = Color.parseColor("#052E52"),
        glyph = Color.parseColor("#CFE8FF"),
        shadow = 0x4006233C,
        prepareSegment = Color.parseColor("#2ECC8B"),
        workSegment = Color.parseColor("#FF6B4A"),
        restSegment = Color.parseColor("#7FC4F8")
    )

    private val brightPrepareScreen = BrightScreen(
        top = Color.parseColor("#2BB77C"),
        bottom = Color.parseColor("#148F5E"),
        disc = Color.parseColor("#0B6640"),
        track = Color.parseColor("#0A5233"),
        progress = Color.parseColor("#7FE3B4"),
        ink = Color.parseColor("#C9F2DC"),
        nextInk = Color.WHITE,
        dividerInk = Color.parseColor("#06331F"),
        titleInk = Color.WHITE,
        closeInk = Color.WHITE,
        control = Color.parseColor("#0A5233"),
        mainControl = Color.parseColor("#0A5233"),
        glyph = Color.parseColor("#D8F5E6"),
        shadow = 0x40073D26,
        prepareSegment = Color.parseColor("#7FE3B4"),
        workSegment = Color.parseColor("#FF8E75"),
        restSegment = Color.parseColor("#63B5F5")
    )

    private val brightPausedScreen = BrightScreen(
        top = Color.parseColor("#FFCB4D"),
        bottom = Color.parseColor("#E9A313"),
        disc = Color.parseColor("#C07A00"),
        track = Color.parseColor("#8A5600"),
        progress = Color.parseColor("#FFF0B8"),
        // The paused board keeps the ring white and relies on the text shadow.
        ink = Color.WHITE,
        nextInk = Color.parseColor("#4C3000"),
        dividerInk = Color.parseColor("#4C3000"),
        // Paused stops floating a white title on the amber ground.
        titleInk = Color.parseColor("#4C3000"),
        closeInk = Color.parseColor("#3B2700"),
        control = Color.parseColor("#8A5600"),
        mainControl = Color.parseColor("#8A5600"),
        glyph = Color.parseColor("#FFF0CE"),
        shadow = 0x406B4300,
        prepareSegment = Color.parseColor("#7FE3B4"),
        workSegment = Color.parseColor("#FF8E75"),
        // A rest step behind or under the pause keeps the bright rest tint, so the segments it
        // has already done stay visible on the amber ring.
        restSegment = Color.parseColor("#63B5F5")
    )

    private fun brightScreenFor(type: IntervalType?, paused: Boolean): BrightScreen = when {
        paused -> brightPausedScreen
        type == IntervalType.PREPARE -> brightPrepareScreen
        type == IntervalType.REST -> brightRestScreen
        else -> brightWorkScreen
    }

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
        // A transparent navigation bar still gets the system's contrast scrim on three-button
        // devices, which reads as a strip a shade darker than the screen behind it.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }

        binding = ActivityPlayWorkoutBinding.inflate(layoutInflater)
        setContentView(binding.root)
        Sounds.warm(this)
        if (savedInstanceState != null) RotationFade.fadeIn(this) else RotationFade.discard()

        val content = binding.playContent
        basePadding = intArrayOf(
            content.paddingStart,
            content.paddingTop,
            content.paddingEnd,
            content.paddingBottom
        )
        val overlay = binding.completePanel.root
        overlayBasePadding = intArrayOf(
            overlay.paddingStart,
            overlay.paddingTop,
            overlay.paddingEnd,
            overlay.paddingBottom
        )
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val cutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
            content.setPadding(
                basePadding[0] + bars.left,
                basePadding[1] + bars.top,
                basePadding[2] + bars.right,
                basePadding[3] + bars.bottom
            )
            overlay.setPadding(
                overlayBasePadding[0] + bars.left,
                overlayBasePadding[1] + bars.top,
                overlayBasePadding[2] + bars.right,
                overlayBasePadding[3] + bars.bottom
            )
            // The landscape close X is pinned to the design's screen position, and the content it
            // lives in is already inset by the system bars, so take that inset back out of its
            // margins instead of letting it push the X down onto the ring.
            if (isLandscape()) {
                val closeParams = binding.closeButton.layoutParams as FrameLayout.LayoutParams
                closeParams.marginStart = (dp(CLOSE_START_DP) - bars.left).coerceAtLeast(0)
                closeParams.topMargin = (dp(CLOSE_TOP_DP) - bars.top).coerceAtLeast(0)
                binding.closeButton.layoutParams = closeParams
                // A camera cutout on a short edge lands along the ring's left side, so the ring
                // and the steps after it step clear of it (nothing changes without a cutout).
                val ringFrame = binding.ringView.parent as View
                val ringParams = ringFrame.layoutParams as LinearLayout.LayoutParams
                ringParams.marginStart = (cutout.left - bars.left).coerceAtLeast(0)
                ringFrame.layoutParams = ringParams
            }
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
        // Opening (or rotating into) a run that already moved on must not replay its cues.
        viewModel.snapshot()?.let { state ->
            cuedIndex = state.index
            completionCued = state.finished
        }

        // The cross stays silent: it either opens the prompt (which has its own cue) or closes.
        binding.closeButton.setOnClickListener {
            if (viewModel.isRunning) confirmEndWorkout() else finish()
        }
        binding.pauseButton.setOnClickListener {
            Sounds.play(this, Cue.CLICK)
            viewModel.togglePause()
            renderFrame()
            startTicker()
        }
        binding.skipButton.setOnClickListener { skipStep() }
        binding.nextStepsScroll.setOnScrollChangeListener { _, _, _, _, _ -> updateNextStepsFade() }
        binding.previousButton.setOnClickListener { previousStep() }
        // A short scale dip while a transport control is held, easing back on release.
        listOf(binding.previousButton, binding.pauseButton, binding.skipButton)
            .forEach { pressScale(it) }
        // A finger that lands just beside the X, or in the gap between two circles, still counts.
        widenCloseButton()
        widenTransportHitAreas()
        // Tapping the middle of the ring flips the timer between the clock and a percentage.
        showPercent = prefs.getBoolean(KEY_SHOW_PERCENT, false)
        setUpRingTap()
        // The completion screen's buttons dip too, less deeply because they are wide.
        listOf(binding.completePanel.completeDone, binding.completePanel.completeRepeat)
            .forEach { pressScale(it, WIDE_PRESS_SCALE) }
        binding.completePanel.completeDone.setOnClickListener {
            Sounds.play(this, Cue.CLICK)
            // Done always ends at the home screen, even when this run was started from the editor
            // still sitting underneath: clearing back to home takes that editor with it.
            startActivity(
                Intent(this, MainActivity::class.java).addFlags(
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
            )
            finish()
        }
        binding.completePanel.completeRepeat.setOnClickListener {
            Sounds.play(this, Cue.CLICK)
            val current = workout ?: return@setOnClickListener
            viewModel.restart(current, SystemClock.elapsedRealtime())
            // The new run starts at step 0, which is its own cue-free start.
            cuedIndex = 0
            completionCued = false
            renderKey = Long.MIN_VALUE
            startTicker()
            renderFrame()
        }
        // The ring draws its own halo, which reaches slightly past its frame, so the frame and
        // the column around it must let it paint past its bounds.
        (binding.ringView.parent as? ViewGroup)?.let { frame ->
            frame.clipChildren = false
            (frame.parent as? ViewGroup)?.clipChildren = false
        }
        shadowOval(binding.completePanel.completeBadge, color = Color.parseColor("#073D2680"))

        renderFrame()
    }

    /**
     * The swipe is read on the way down to the children, so one that starts on the ring, the X
     * or a control still counts; those views are told to stay quiet about the taps it crossed.
     */
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        swipeDetector.onTouchEvent(ev)
        return super.dispatchTouchEvent(ev)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        RotationFade.capture(this)
    }

    override fun onResume() {
        super.onResume()
        // Keeps the screen awake while the workout screen is in the foreground.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        startTicker()
        renderFrame()
        applyStatusBarInk(viewModel.isPaused)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // enableEdgeToEdge owns the bar style and can reapply it when the window regains focus,
        // so the paused screen's dark icons are asserted again after that.
        if (hasFocus) window.decorView.post { applyStatusBarInk(darkStatusBar, force = true) }
    }

    override fun onPause() {
        binding.root.removeCallbacks(ticker)
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        super.onPause()
    }

    /**
     * Ends the run only after a yes. Asking puts the workout on hold: the screen turns the paused
     * amber, and it stays paused after the prompt closes until the user starts it again.
     */
    private fun confirmEndWorkout() {
        if (!viewModel.isPaused) {
            viewModel.togglePause()
            renderFrame()
        }
        binding.root.removeCallbacks(ticker)
        // The prompt carries its own cue, so the tap itself stays silent.
        Sounds.play(this, Cue.PROMPT)
        ConfirmDialog.show(
            context = this,
            message = getString(R.string.end_workout_message),
            confirmLabel = getString(R.string.end_workout),
            cancelLabel = getString(R.string.keep_going)
        ) {
            Sounds.play(this, Cue.CLOSE_WORKOUT)
            finish()
        }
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
        val fraction = viewModel.stepFraction()
        binding.ringView.setProgress(fraction)
        // The percentage follows the arc instead of the whole second, so it climbs 1% at a time
        // however long the step is, rather than jumping several points as the clock ticks.
        if (showPercent) {
            val text = percentText(fraction)
            if (binding.stepTime.text.toString() != text) binding.stepTime.text = text
        }
    }

    private fun render() {
        val state = viewModel.snapshot() ?: return
        val interval = state.current
        val type = interval?.type
        val paused = state.paused
        val finished = state.finished

        // A cue as the run moves on, and the completion sound once at the end. The last step
        // into the finish carries only the completion sound.
        if (finished) {
            if (!completionCued && state.stepCount > 0) {
                completionCued = true
                Sounds.play(this, Cue.WORKOUT_DONE)
            }
        } else if (state.index > cuedIndex) {
            cuedIndex = state.index
            Sounds.play(this, Cue.STEP_DONE)
        }

        val screen = brightScreenFor(type, paused)

        // Colour theme changes (a new step type, or pausing) fade the old frame into the new one.
        if (themeScreen != null && themeScreen !== screen) startThemeCrossFade()
        themeScreen = screen

        // The paused ground is amber, so the system status-bar icons switch to dark ink there.
        applyStatusBarInk(paused && !finished)

        binding.playRoot.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(screen.top, screen.bottom)
        )
        // The close icon matches the workout name, not a separate ink.
        binding.closeButton.setColorFilter(screen.closeInk)
        binding.workoutName.setTextColor(screen.titleInk)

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
        binding.stepCount.setTextColor(screen.ink)
        binding.stepKind.setTextColor(screen.ink)
        binding.stepName.setTextColor(screen.ink)

        binding.stepTime.text = if (showPercent) {
            percentText()
        } else {
            TimeFormat.clock(state.stepRemainingSeconds)
        }
        binding.stepName.text = if (finished || interval == null) {
            getString(R.string.workout_complete).uppercase()
        } else {
            interval.displayLabel(this).uppercase()
        }
        // The paused ground is amber and its ring text is pale, so those lines carry a tight
        // shadow; the title and the next-step separators stay unshadowed.
        val pausedShadow = paused && !finished
        listOf(binding.stepCount, binding.stepKind, binding.stepTime, binding.stepName)
            .forEach { applyPausedShadow(it, pausedShadow) }

        binding.ringView.setColors(screen.progress, screen.track, screen.disc)
        val steps = workout?.intervals.orEmpty()
        binding.ringView.setSteps(
            IntArray(steps.size) { index ->
                // A step only counts as done once it has run out.
                val done = finished || index < state.index
                // This step and the ones behind it keep their own type's colour; the rest sink
                // into the track.
                val lit = done || index == state.index
                if (lit) brightSegment(screen, steps[index].type) else screen.track
            }
        )
        binding.ringView.setProgress(viewModel.stepFraction())
        binding.ringView.setRingShadow(screen.shadow)

        binding.pauseButton.background = Shapes.circle(screen.mainControl)
        binding.previousButton.background = Shapes.circle(screen.control)
        binding.skipButton.background = Shapes.circle(screen.control)
        binding.pauseButton.setColorFilter(screen.glyph)
        binding.previousButton.setColorFilter(screen.glyph)
        binding.skipButton.setColorFilter(screen.glyph)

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

        binding.completePanel.root.isVisible = finished
        if (finished) renderComplete()
    }

    /** The completion screen: the summary of what was just done, on the green ground. */
    private fun renderComplete() {
        val current = workout ?: return

        binding.playRoot.setBackgroundColor(brightTop)
        binding.completePanel.root.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(brightTop, brightBottom)
        )

        binding.completePanel.completeBadge.background =
            Shapes.circleGradient(brightBadgeFrom, brightBadgeTo)
        binding.completePanel.completeBadgeCheck.setColorFilter(brightCheck)
        binding.completePanel.completeBadge.elevation = dp(14).toFloat()
        binding.completePanel.completeTitle.setTextColor(Color.WHITE)
        binding.completePanel.completeName.setTextColor(Color.WHITE)

        binding.completePanel.completeCard.background =
            Shapes.rounded(brightCard, cardRadiusDp, 1f, brightCardStroke)
        listOf(
            binding.completePanel.completeTotalLabel,
            binding.completePanel.completeIntervalsLabel,
            binding.completePanel.completeWorkLabel
        ).forEach {
            it.setTextColor(brightLabel)
            it.isAllCaps = false
        }
        listOf(
            binding.completePanel.completeTotalValue,
            binding.completePanel.completeIntervalsValue,
            binding.completePanel.completeWorkValue
        ).forEach { it.setTextColor(brightValue) }
        binding.completePanel.completeRule1.setBackgroundColor(brightRule)
        binding.completePanel.completeRule2.setBackgroundColor(brightRule)

        binding.completePanel.completeDone.background =
            Shapes.rounded(brightDone, buttonRadiusDp)
        binding.completePanel.completeDone.setTextColor(brightDoneInk)
        binding.completePanel.completeRepeat.background =
            Shapes.rounded(brightRepeat, buttonRadiusDp, 1.5f, brightRepeatStroke)
        binding.completePanel.completeRepeat.setTextColor(brightValue)

        val intervals = current.intervals
        val work = intervals.filter { it.type == IntervalType.WORKOUT }.sumOf { it.durationSeconds }
        binding.completePanel.completeName.text =
            current.name.ifBlank { getString(R.string.new_workout_default) }
        binding.completePanel.completeTotalValue.text =
            TimeFormat.clock(intervals.sumOf { it.durationSeconds })
        binding.completePanel.completeIntervalsValue.text = intervals.size.toString()
        binding.completePanel.completeWorkLabel.setText(R.string.complete_work_time)
        binding.completePanel.completeWorkValue.text = TimeFormat.clock(work)
    }

    /** Gives a round view an oval outline so its elevation draws a round shadow. */
    private fun shadowOval(view: View, color: Int? = null) {
        view.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, outline: Outline) {
                outline.setOval(0, 0, v.width, v.height)
            }
        }
        if (color != null) {
            view.outlineSpotShadowColor = color
            view.outlineAmbientShadowColor = color
        }
    }

    /** Fades the frame that was on screen out over the new palette. */
    private fun startThemeCrossFade() {
        val root = binding.playRoot
        if (root.width == 0 || root.height == 0) return
        root.findViewWithTag<View>(TAG_THEME_FADE)?.let { root.removeView(it) }
        // Snapshot the frame that is on screen before the new palette is applied over it.
        val snapshot = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(snapshot))
        val overlay = ImageView(this).apply {
            tag = TAG_THEME_FADE
            setImageBitmap(snapshot)
            scaleType = ImageView.ScaleType.FIT_XY
            isClickable = false
            isFocusable = false
        }
        root.addView(
            overlay,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        overlay.animate()
            .alpha(0f)
            .setDuration(THEME_FADE_MS)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction {
                root.removeView(overlay)
                snapshot.recycle()
            }
            .start()
    }

    /** Switches the system status-bar icons between dark ink and light ink. */
    private fun applyStatusBarInk(dark: Boolean, force: Boolean = false) {
        darkStatusBar = dark
        if (!force && darkStatusBarApplied == dark) return
        darkStatusBarApplied = dark
        WindowCompat.getInsetsController(window, window.decorView)
            .isAppearanceLightStatusBars = dark
    }

    /**
     * A left swipe steps the workout on and a right swipe steps it back, exactly as the two skip
     * controls either side of pause do, and just as capable while paused. Sideways travel has to
     * dominate, so scrolling the next steps never counts.
     */
    private val swipeDetector by lazy {
        GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean {
                swipeHandled = false
                return false
            }

            override fun onFling(
                e1: MotionEvent?,
                e2: MotionEvent,
                velocityX: Float,
                velocityY: Float
            ): Boolean {
                if (e1 == null) return false
                val dx = e2.x - e1.x
                val dy = e2.y - e1.y
                if (abs(dx) < dp(SWIPE_MIN_DISTANCE_DP)) return false
                if (abs(dx) <= abs(dy)) return false
                if (abs(velocityX) < dp(SWIPE_MIN_VELOCITY_DP)) return false
                val state = viewModel.snapshot() ?: return false
                // The same limits as the controls: nothing ahead to skip from once finished, and
                // nothing behind to step back to before the first step.
                if (if (dx < 0) state.finished else state.stepCount == 0) return false
                swipeHandled = true
                // The very same calls the two controls make, cues included.
                if (dx < 0) skipStep() else previousStep()
                return true
            }
        })
    }

    /** One step on, whether from the skip control or a left swipe. */
    private fun skipStep() {
        Sounds.play(this, Cue.CLICK)
        viewModel.skip()
        startTicker()
        renderFrame()
    }

    /** One step back, whether from the previous control or a right swipe. */
    private fun previousStep() {
        Sounds.play(this, Cue.CLICK)
        viewModel.previous()
        startTicker()
        renderFrame()
    }

    /** A tap inside the ring's disc flips the countdown between the clock and a percentage. */
    private fun setUpRingTap() {
        val frame = binding.ringView.parent as? View ?: return
        val reach = RING_MIDDLE_RADIUS_DP * resources.displayMetrics.density
        var inside = false
        frame.setOnTouchListener { _, event ->
            val dx = event.x - frame.width / 2f
            val dy = event.y - frame.height / 2f
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    // Only the middle, so the ring band itself is not a button.
                    inside = dx * dx + dy * dy <= reach * reach
                    inside
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val tapped = inside
                    inside = false
                    if (tapped && event.actionMasked == MotionEvent.ACTION_UP && !swipeHandled) {
                        toggleTimerDisplay()
                    }
                    tapped
                }

                else -> inside
            }
        }
    }

    /** Swaps the clock for the step's percentage and back, remembering the choice. */
    private fun toggleTimerDisplay() {
        Sounds.play(this, Cue.CLICK)
        showPercent = !showPercent
        prefs.edit().putBoolean(KEY_SHOW_PERCENT, showPercent).apply()
        // The text changed without a new second or step, so the whole frame is repainted.
        renderKey = Long.MIN_VALUE
        renderFrame()
    }

    /** How much of the current step has run, in whole percent, from the ring's own fraction. */
    private fun percentText(fraction: Float = viewModel.stepFraction()): String =
        getString(R.string.step_percent, (fraction * 100f).roundToInt().coerceIn(0, 100))

    /** The middle of a control in its parent's coordinates, for hit areas bigger than it is. */
    private fun middleOf(view: View, horizontal: Boolean): Float =
        if (horizontal) (view.left + view.right) / 2f else (view.top + view.bottom) / 2f

    /** Dips a round control while it is held, and eases it back when the finger lifts. */
    private fun press(view: View, pressed: Boolean, scale: Float = PRESS_SCALE) {
        view.animate().cancel()
        view.animate()
            .scaleX(if (pressed) scale else 1f)
            .scaleY(if (pressed) scale else 1f)
            .setDuration(if (pressed) PRESS_IN_MS else PRESS_OUT_MS)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    /** Press feedback for the round controls: a small dip on touch-down, back on release. */
    private fun pressScale(view: View, scale: Float = PRESS_SCALE) {
        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> if (v.isEnabled) press(v, pressed = true, scale = scale)
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    press(v, pressed = false, scale = scale)
            }
            false
        }
    }

    /**
     * The close X answers over a 48 dp square instead of its 34 dp icon, so a tap that lands just
     * beside the cross still closes the workout. Nothing on screen changes size.
     */
    private fun widenCloseButton() {
        val parent = binding.closeButton.parent as? View ?: return
        val reach = dp(CLOSE_TOUCH_DP) / 2f
        var pressed = false
        parent.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    pressed = abs(event.x - middleOf(binding.closeButton, horizontal = true)) <= reach &&
                        abs(event.y - middleOf(binding.closeButton, horizontal = false)) <= reach
                    pressed
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val tapped = pressed
                    pressed = false
                    if (tapped && event.actionMasked == MotionEvent.ACTION_UP && !swipeHandled) {
                        binding.closeButton.performClick()
                    }
                    tapped
                }

                else -> pressed
            }
        }
    }

    /**
     * The transport row answers in the gaps between its circles too: such a tap goes to the
     * nearer control, which dips and fires as if its own circle had been touched.
     */
    private fun widenTransportHitAreas() {
        val row = binding.pauseButton.parent as? View ?: return
        val controls = listOf(binding.previousButton, binding.pauseButton, binding.skipButton)
        var target: View? = null
        row.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    target = controls.minByOrNull { abs(middleOf(it, horizontal = true) - event.x) }
                    target?.let { press(it, pressed = true) }
                    target != null
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val view = target
                    target = null
                    if (view == null) {
                        false
                    } else {
                        press(view, pressed = false)
                        if (event.actionMasked == MotionEvent.ACTION_UP && !swipeHandled) {
                            view.performClick()
                        }
                        true
                    }
                }

                else -> target != null
            }
        }
    }

    /** The paused screen's white lines get the design's 1 dp / 2 dp / 30% `#3A2500` shadow. */
    private fun applyPausedShadow(view: TextView, shadowed: Boolean) {
        if (shadowed) {
            view.setShadowLayer(
                dp(PAUSED_TEXT_SHADOW_RADIUS_DP).toFloat(),
                0f,
                dp(PAUSED_TEXT_SHADOW_DY_DP).toFloat(),
                PAUSED_TEXT_SHADOW
            )
        } else {
            view.setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT)
        }
    }

    /** The ring colour a past or current step keeps on a bright screen. */
    private fun brightSegment(screen: BrightScreen, type: IntervalType?): Int = when (type) {
        IntervalType.PREPARE -> screen.prepareSegment
        IntervalType.REST -> screen.restSegment
        else -> screen.workSegment
    }

    private fun renderNextSteps(
        state: PlaybackSnapshot,
        type: IntervalType?,
        paused: Boolean,
        finished: Boolean
    ) {
        // On the last step nothing is left to preview, so the section folds away until the user
        // steps back.
        val show = !finished && state.current != null && state.upcoming.isNotEmpty()
        val key = state.index * 31 + state.stepCount * 7 +
            (if (paused) 1 else 0) + (if (finished) 2 else 0)
        val rowsChanged = key != nextStepsKey
        if (rowsChanged) {
            nextStepsKey = key
            if (show) fillNextSteps(state, type, paused)
        }
        setNextStepsShown(show)

        val screen = brightScreenFor(type, paused)
        currentScreen = screen
        // Landscape heads the column with "NEXT:" and left-aligns it; portrait centres "NEXT".
        val landscape = isLandscape()
        binding.nextCaption.text = getString(
            if (landscape) R.string.next_prefix_colon else R.string.next_prefix
        )
        binding.nextCaption.gravity = if (landscape) Gravity.START else Gravity.CENTER
        binding.nextCaption.setTextColor(screen.nextInk)
        binding.nextCaption.textSize = NEXT_CAPTION_SP
        applyPausedShadow(binding.nextCaption, paused && !finished && screen.nextInk == Color.WHITE)
        // The fade is painted at the colour of the ground where it sits, once the list is laid
        // out; a stand-in colour here would flash a band on every repaint. Measuring only when
        // the rows change keeps the band from shifting on the once-a-second repaint.
        if (rowsChanged && show) binding.nextSteps.post { sizeNextStepsClip() }
    }

    /** How tall the clip may grow inside its section without pushing the controls down. */
    private fun clipRoom(): Int {
        val area = binding.nextStepsArea
        if (area.height <= 0) return 0
        val caption = binding.nextCaption.height
        val margin = (binding.nextStepsClip.layoutParams as ViewGroup.MarginLayoutParams).topMargin
        return (area.height - caption - margin).coerceAtLeast(0)
    }

    /** The clip is at most four rows tall; anything further down is reached by scrolling. */
    private fun sizeNextStepsClip() {
        val container = binding.nextSteps
        val clip = binding.nextStepsClip
        val width = container.width
        // Before the first layout pass the rows have no width to measure against; try again once
        // they do instead of leaving the clip and the fade at their initial state. A one-shot
        // listener rather than a repost, so a list that never gets a width cannot loop.
        if (width == 0 || clipRoom() <= 0) {
            container.addOnLayoutChangeListener(object : View.OnLayoutChangeListener {
                override fun onLayoutChange(
                    v: View,
                    left: Int,
                    top: Int,
                    right: Int,
                    bottom: Int,
                    oldLeft: Int,
                    oldTop: Int,
                    oldRight: Int,
                    oldBottom: Int
                ) {
                    v.removeOnLayoutChangeListener(this)
                    if (v.width > 0) sizeNextStepsClip()
                }
            })
            return
        }
        // Measure through the container so every child gets the specs its LayoutParams ask for;
        // the 1 dp separators measured 0 px on their own under an UNSPECIFIED height.
        container.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        // Only as many whole rows as the section has room for: a row cut through the middle at
        // the clip's edge reads as a clipped list rather than one that scrolls.
        val room = clipRoom()
        var rows = 0
        var height = 0
        for (index in 0 until container.childCount) {
            val child = container.getChildAt(index)
            val isRow = child.tag != TAG_SEPARATOR
            if (isRow && rows > 0 && room > 0 && height + child.measuredHeight > room) break
            height += child.measuredHeight
            // Separators carry a tag, so they never count as one of the visible rows.
            if (isRow) rows++
            if (rows == NEXT_VISIBLE_ROWS) break
        }
        // A one-pixel measurement wobble would make the clip's bottom edge, and the fade above
        // it, jitter on every repaint.
        if (abs(clip.height - height) > 1) {
            val params = clip.layoutParams
            params.height = height
            clip.layoutParams = params
            // The clip is still the old height until this frame is laid out; judging the fade
            // against it here would show the band on a list that fits.
            clip.post { updateNextStepsFade() }
        } else {
            updateNextStepsFade()
        }
    }

    /** The bottom edge fades while rows remain below it, and clears at the end of the list. */
    private fun updateNextStepsFade() {
        val scroll = binding.nextStepsScroll
        // Measured against the clip, not the scroll view: the scroll view's height is briefly
        // stale while the rows are re-laid out, which made the fade blink.
        val remaining = binding.nextSteps.height - binding.nextStepsClip.height - scroll.scrollY
        // Hysteresis: stay visible until the very end once shown, and only appear when there is
        // more than a sliver below the clip, so a borderline height cannot blink the band.
        val wasVisible = binding.nextStepsFade.isVisible
        binding.nextStepsFade.isVisible = if (wasVisible) remaining > 0 else remaining > dp(1)
        // The fade has to be the colour right where it sits, or its bottom edge reads as a
        // lighter rectangle.
        currentScreen?.let { applyBrightFade(it) }
    }

    private fun applyBrightFade(screen: BrightScreen) {
        val fade = binding.nextStepsFade
        val root = binding.playRoot
        if (root.height == 0 || fade.height == 0) return
        val fadePos = IntArray(2)
        val rootPos = IntArray(2)
        fade.getLocationOnScreen(fadePos)
        root.getLocationOnScreen(rootPos)
        val fraction =
            ((fadePos[1] - rootPos[1] + fade.height).toFloat() / root.height).coerceIn(0f, 1f)
        val color = blend(screen.top, screen.bottom, fraction)
        // Repainting an identical gradient still invalidates the view, so only do it on a change.
        if (color == fadeColor) return
        fadeColor = color
        fade.background = GradientDrawable(
            GradientDrawable.Orientation.BOTTOM_TOP,
            intArrayOf(color, Palette.withAlpha(color, 0))
        )
    }

    private fun blend(from: Int, to: Int, fraction: Float): Int {
        val f = fraction.coerceIn(0f, 1f)
        return Color.rgb(
            (Color.red(from) + (Color.red(to) - Color.red(from)) * f).roundToInt(),
            (Color.green(from) + (Color.green(to) - Color.green(from)) * f).roundToInt(),
            (Color.blue(from) + (Color.blue(to) - Color.blue(from)) * f).roundToInt()
        )
    }

    private fun fillNextSteps(state: PlaybackSnapshot, type: IntervalType?, paused: Boolean) {
        val container = binding.nextSteps
        val scroll = binding.nextStepsScroll
        val offset = scroll.scrollY
        // A step that has passed takes its row off the top, which would shift everything the
        // person is reading; scrolling back by that row keeps the list where they left it.
        val removed = if (filledIndex >= 0) (state.index - filledIndex).coerceAtLeast(0) else 0
        filledIndex = state.index

        container.removeAllViews()

        val textColor = brightScreenFor(type, paused).nextInk
        // Only the paused screen's white preview takes the shadow; dark rows go without it.
        val shadowed = paused && textColor == Color.WHITE

        // Landscape rows are one line, portrait ones are a table of three columns.
        val landscape = isLandscape()
        val durationWidth = if (landscape) 0 else durationColumnWidth(state.upcoming)
        state.upcoming.forEachIndexed { index, step ->
            if (index > 0) container.addView(separator(type, paused))
            val duration = TimeFormat.clock(step.durationSeconds)
            val name = step.displayLabel(this)
            container.addView(
                if (landscape) {
                    nextLine(duration, name, textColor, nextStepAlpha(index), shadowed)
                } else {
                    nextRow(
                        iconRes = step.type.iconRes,
                        duration = duration,
                        name = name,
                        color = textColor,
                        alpha = nextStepAlpha(index),
                        durationWidth = durationWidth,
                        shadowed = shadowed
                    )
                }
            )
        }

        if (removed > 0 && container.width > 0 && container.childCount > 0) {
            // Measured here rather than after a layout pass, so the next frame is already
            // drawn at the kept offset instead of flashing at the old one.
            container.measure(
                View.MeasureSpec.makeMeasureSpec(container.width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            )
            val rowHeight = container.getChildAt(0).measuredHeight
            scroll.scrollTo(0, (offset - removed * (rowHeight + dp(1))).coerceAtLeast(0))
        }
    }

    /** Wide enough for the longest duration in the list, so the column never wraps. */
    private fun durationColumnWidth(steps: List<Interval>): Int {
        val paint = Paint().apply {
            textSize = NEXT_TEXT_SIZE_SP * resources.displayMetrics.scaledDensity
            typeface = Typeface.DEFAULT
        }
        val widest = steps.maxOfOrNull {
            paint.measureText(TimeFormat.clock(it.durationSeconds))
        } ?: 0f
        return maxOf(dp(NEXT_DURATION_WIDTH_DP), widest.roundToInt() + dp(1))
    }

    /** Fades the preview out on the last step and back in when a step is left ahead of it. */
    private fun setNextStepsShown(show: Boolean) {
        // The section keeps its space while hidden, which leaves the controls at the bottom.
        val view = binding.nextStepsArea
        val previous = nextStepsShown
        if (previous == show) return
        nextStepsShown = show
        view.animate().cancel()
        val offset = dp(NEXT_SLIDE_DP).toFloat()
        when {
            // First frame: apply the state without animating so nothing flashes.
            previous == null -> {
                view.visibility = if (show) View.VISIBLE else View.INVISIBLE
                view.alpha = 1f
                view.translationY = 0f
            }

            show -> {
                view.visibility = View.VISIBLE
                view.alpha = 0f
                view.translationY = offset
                view.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(NEXT_SHOW_MS)
                    .setInterpolator(DecelerateInterpolator())
                    .start()
            }

            else -> {
                view.animate()
                    .alpha(0f)
                    .translationY(offset)
                    .setDuration(NEXT_HIDE_MS)
                    .setInterpolator(AccelerateInterpolator())
                    .withEndAction {
                        view.visibility = View.INVISIBLE
                        view.alpha = 1f
                        view.translationY = 0f
                    }
                    .start()
            }
        }
    }

    private fun nextRow(
        iconRes: Int,
        duration: String,
        name: String,
        color: Int,
        alpha: Float,
        durationWidth: Int,
        shadowed: Boolean
    ): View {
        // Fixed columns (icon, duration, name) so every row lines up like a table; the row itself
        // is centred as a block.
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            this.alpha = alpha
            setPadding(0, dp(NEXT_ROW_GAP_DP), 0, dp(NEXT_ROW_GAP_DP))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        row.addView(
            // Even a step without an icon keeps the column's width, so the rest stays aligned.
            ImageView(this).apply {
                if (iconRes != 0) setImageResource(iconRes)
                setColorFilter(color)
                layoutParams = LinearLayout.LayoutParams(dp(NEXT_ICON_DP), dp(NEXT_ICON_DP))
                    .apply { marginEnd = dp(8) }
            }
        )
        row.addView(
            TextView(this).apply {
                text = duration
                setTextColor(color)
                textSize = NEXT_TEXT_SIZE_SP
                typeface = Typeface.create(Typeface.DEFAULT, DURATION_WEIGHT, false)
                includeFontPadding = false
                gravity = Gravity.END
                maxLines = 1
                layoutParams = LinearLayout.LayoutParams(
                    durationWidth,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
                applyPausedShadow(this, shadowed)
            }
        )
        row.addView(
            TextView(this).apply {
                text = name
                setTextColor(color)
                textSize = NEXT_TEXT_SIZE_SP
                typeface = Typeface.create(Typeface.DEFAULT, NAME_WEIGHT, false)
                includeFontPadding = false
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                gravity = Gravity.START
                layoutParams = LinearLayout.LayoutParams(
                    nameColumnWidth(),
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginStart = dp(8) }
                applyPausedShadow(this, shadowed)
            }
        )
        return row
    }

    /** A landscape row: `0:30 · Rest`, one line, no icon and no columns. */
    private fun nextLine(
        duration: String,
        name: String,
        color: Int,
        alpha: Float,
        shadowed: Boolean
    ): View {
        return TextView(this).apply {
            text = getString(R.string.next_step_line, duration, name)
            setTextColor(color)
            textSize = NEXT_TEXT_SIZE_SP
            typeface = Typeface.create(Typeface.DEFAULT, DURATION_WEIGHT, false)
            includeFontPadding = false
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            gravity = Gravity.START
            this.alpha = alpha
            setPadding(0, dp(NEXT_LINE_GAP_DP), 0, dp(NEXT_LINE_GAP_DP))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            applyPausedShadow(this, shadowed)
        }
    }

    private fun isLandscape(): Boolean =
        resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    private fun separator(type: IntervalType?, paused: Boolean): View {
        // The dividers stay dark under the white rows, rising to a solid middle in six slices:
        // nothing, 24, 60, 9C, 9C, 60, 24, nothing across the width.
        return View(this).apply {
            val line = brightScreenFor(type, paused).dividerInk
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(
                    Color.TRANSPARENT,
                    Palette.withAlpha(line, 0x24),
                    Palette.withAlpha(line, 0x60),
                    Palette.withAlpha(line, 0x9C),
                    Palette.withAlpha(line, 0x9C),
                    Palette.withAlpha(line, 0x60),
                    Palette.withAlpha(line, 0x24),
                    Color.TRANSPARENT
                )
            )
            tag = TAG_SEPARATOR
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(1)
            )
        }
    }

    /** Narrower in landscape so the whole table still fits the preview column. */
    private fun nameColumnWidth(): Int = dp(NEXT_NAME_COLUMN_DP)

    private fun nextStepAlpha(index: Int): Float = when (index) {
        0 -> 1f
        1 -> 0.85f
        else -> 0.45f
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).roundToInt()

    companion object {
        private const val EXTRA_WORKOUT_ID = "com.example.intervalworkoutapp.extra.WORKOUT_ID"
        private const val FRAME_INTERVAL_MS = 16L
        private const val NEXT_TEXT_SIZE_SP = 22f
        private const val NEXT_CAPTION_SP = 25f
        private const val CLOSE_START_DP = 26
        private const val CLOSE_TOP_DP = 58
        private const val CLOSE_TOUCH_DP = 48
        /** A swipe counts at 48 dp of travel and 200 dp a second, and must be mostly sideways. */
        private const val SWIPE_MIN_DISTANCE_DP = 48
        private const val SWIPE_MIN_VELOCITY_DP = 200
        /** The ring's disc reaches 118 dp from the middle; taps inside 110 dp belong to it. */
        private const val RING_MIDDLE_RADIUS_DP = 110f
        private const val PREFS_NAME = "playback"
        private const val KEY_SHOW_PERCENT = "show_step_percent"
        private const val NEXT_ICON_DP = 16
        private const val NEXT_DURATION_WIDTH_DP = 52
        private const val NEXT_NAME_COLUMN_DP = 140
        private const val NEXT_ROW_GAP_DP = 14
        private const val NEXT_LINE_GAP_DP = 5
        private const val DURATION_WEIGHT = 500
        private const val NAME_WEIGHT = 600
        private const val TAG_SEPARATOR = "next-steps-separator"
        /** How many upcoming steps the preview shows before the rest scrolls. */
        private const val NEXT_VISIBLE_ROWS = 4
        private const val NEXT_SLIDE_DP = 6
        private const val NEXT_SHOW_MS = 200L
        private const val NEXT_HIDE_MS = 150L
        private const val PAUSED_TEXT_SHADOW = 0x4D3A2500
        private const val PAUSED_TEXT_SHADOW_RADIUS_DP = 2
        private const val PAUSED_TEXT_SHADOW_DY_DP = 1
        private const val PRESS_SCALE = 0.92f
        private const val WIDE_PRESS_SCALE = 0.96f
        private const val PRESS_IN_MS = 90L
        private const val PRESS_OUT_MS = 160L
        private const val THEME_FADE_MS = 140L
        private const val TAG_THEME_FADE = "theme-fade"

        fun intent(context: Context, workoutId: String): Intent =
            Intent(context, PlayWorkoutActivity::class.java)
                .putExtra(EXTRA_WORKOUT_ID, workoutId)
    }
}
