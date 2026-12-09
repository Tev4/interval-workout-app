package com.example.intervalworkoutapp

import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.PointF
import android.graphics.Rect
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.inputmethod.InputMethodManager
import android.widget.CheckBox
import android.widget.CompoundButton
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnPreDraw
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.intervalworkoutapp.data.WorkoutRepository
import com.example.intervalworkoutapp.databinding.ActivityEditWorkoutBinding
import com.example.intervalworkoutapp.edit.IntervalAdapter
import com.example.intervalworkoutapp.model.Interval
import com.example.intervalworkoutapp.model.IntervalType
import com.example.intervalworkoutapp.model.Workout
import androidx.core.content.ContextCompat
import com.example.intervalworkoutapp.ui.Blur
import com.example.intervalworkoutapp.ui.CardFade
import com.example.intervalworkoutapp.ui.CardLift
import com.example.intervalworkoutapp.ui.ConfirmDialog
import com.example.intervalworkoutapp.ui.Cue
import com.example.intervalworkoutapp.ui.Palette
import com.example.intervalworkoutapp.ui.Popups
import com.example.intervalworkoutapp.ui.RotationFade
import com.example.intervalworkoutapp.ui.RubberBandOverScroll
import com.example.intervalworkoutapp.ui.Shapes
import com.example.intervalworkoutapp.ui.Sounds
import com.example.intervalworkoutapp.ui.addGridSpacing
import com.example.intervalworkoutapp.util.TimeFormat
import kotlin.math.abs

class EditWorkoutActivity : AppCompatActivity(), IntervalAdapter.Listener {

    private lateinit var binding: ActivityEditWorkoutBinding
    private lateinit var adapter: IntervalAdapter
    private lateinit var touchHelper: ItemTouchHelper

    private var workout: Workout? = null
    /** The workout as it was opened, so backing out can tell whether anything changed. */
    private var original: Workout? = null
    /** A workout that has never been stored: saving it creates it, so Save always applies. */
    private var unsavedNewWorkout = false
    private var accent = 0
    private var suppressNameCallback = false

    private var sheetPopup: PopupWindow? = null
    private var pickerPopup: PopupWindow? = null
    /** Whether the gesture in progress has been read as a swipe, and is being dropped. */
    private var pendingSwipe = false
    private var swipeSwallowed = false
    /** Which way the swipe being read points: right leaves, left opens the timer. */
    private var swipeGoesBack = true
    /** The step sheet's name field while the sheet is open, so a tap off it ends the edit. */
    private var sheetNameField: EditText? = null
    /** Applies the sheet's typed name, the way closing the sheet does. */
    private var sheetCommit: (() -> Unit)? = null
    /** The name suggestions under the sheet's name field, and the card they are drawn in. */
    private var namePopup: PopupWindow? = null
    private var namePopupCard: LinearLayout? = null
    /** Centre of the + button, remembered while it is hidden by the add-step overlay. */
    private var addButtonCenter = PointF()
    private val addButtonRect = Rect()

    /** The last duration used for each step type, so a new step starts at its own type's length. */
    private val lastDurations = mutableMapOf<IntervalType, Int>()
    /** The last name given to each step type, so a new step starts with its own type's name. */
    private val lastDescriptions = mutableMapOf<IntervalType, String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        binding = ActivityEditWorkoutBinding.inflate(layoutInflater)
        setContentView(binding.root)
        Sounds.warm(this)
        if (savedInstanceState != null) RotationFade.fadeIn(this) else RotationFade.discard()

        val saveRowBaseTop = binding.saveRow.paddingTop
        val saveRowBasePadding = binding.saveRow.paddingBottom
        // Closing the keyboard also ends the edit: the field gives up focus, so its blinking
        // caret does not stay behind, and a time typed into a step is committed on the way out.
        var imeWasVisible = false
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.statusBarScrim.layoutParams.height = bars.top
            binding.statusBarScrim.requestLayout()
            val landscape =
                resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            if (landscape) {
                binding.content.setPadding(bars.left, bars.top, bars.right, bars.bottom)
                binding.saveRow.setPadding(
                    binding.saveRow.paddingLeft,
                    saveRowBaseTop,
                    binding.saveRow.paddingRight,
                    saveRowBasePadding
                )
            } else {
                // The footer paints behind the navigation bar so the surface reaches the screen edge.
                binding.content.setPadding(bars.left, bars.top, bars.right, 0)
                // Save lands exactly where the home screen's + button sits: the navigation bar's
                // inset plus the footer gap, with the same gap above it.
                val saveBottom = bars.bottom + saveRowBasePadding
                if (binding.saveRow.paddingTop != saveRowBaseTop ||
                    binding.saveRow.paddingBottom != saveBottom
                ) {
                    binding.saveRow.setPadding(
                        binding.saveRow.paddingLeft,
                        saveRowBaseTop,
                        binding.saveRow.paddingRight,
                        saveBottom
                    )
                }
            }
            val imeVisible = insets.isVisible(WindowInsetsCompat.Type.ime())
            if (imeVisible) {
                imeWasVisible = true
            } else if (imeWasVisible) {
                imeWasVisible = false
                (currentFocus as? EditText)?.clearFocus()
            }
            insets
        }

        val newName = intent.getStringExtra(EXTRA_NEW_NAME)
        val loaded = if (newName != null) {
            // A new workout lives only in this screen until Save, so backing out leaves no record.
            unsavedNewWorkout = true
            newWorkout(newName, intent.getStringExtra(EXTRA_NEW_COLOR).orEmpty())
        } else {
            intent.getStringExtra(EXTRA_WORKOUT_ID)
                ?.let { WorkoutRepository.find(this, it) }
        }
        if (loaded == null) {
            finish()
            return
        }
        val color = if (loaded.color.isBlank()) {
            val index = WorkoutRepository.all(this).indexOfFirst { it.id == loaded.id }
            Palette.hex(Palette.colorOf(null, index))
        } else {
            loaded.color
        }
        workout = loaded.copy(color = color)
        original = loaded.copy(color = color)
        accent = Palette.colorOf(color)
        loaded.intervals.forEach {
            lastDurations[it.type] = it.durationSeconds
            lastDescriptions[it.type] = it.description
        }
        lastDurations.putIfAbsent(IntervalType.PREPARE, NEW_PREPARE_SECONDS)
        lastDurations.putIfAbsent(IntervalType.WORKOUT, NEW_WORK_SECONDS)
        lastDurations.putIfAbsent(IntervalType.REST, NEW_REST_SECONDS)

        adapter = IntervalAdapter(this)
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        binding.intervalList.layoutManager = if (landscape) {
            GridLayoutManager(this, 2)
        } else {
            LinearLayoutManager(this)
        }
        if (landscape) addGridSpacing(binding.intervalList, 8)
        binding.intervalList.adapter = adapter
        RubberBandOverScroll.attach(binding.intervalList)
        CardFade.attach(binding.intervalList)
        binding.intervalList.itemAnimator = null
        setUpDragAndDrop()

        binding.backButton.setOnClickListener { leaveEditor() }
        binding.saveButton.setOnClickListener {
            Sounds.play(this, Cue.SAVE_WORKOUT)
            saveAndFinish()
        }
        binding.playButton.setOnClickListener { startWorkout() }
        // A different cue from a tap: the + opens the step types.
        binding.addIntervalButton.setOnClickListener {
            Sounds.play(this, Cue.ADD_STEP)
            openAddStepMenu()
        }
        pressScale(binding.addIntervalButton)
        binding.addStepScrim.setOnClickListener { closeAddStepMenu() }
        binding.editScrim.setOnClickListener {
            // While a step's name is being typed, the first tap off it only ends that edit.
            if (sheetNameField?.hasFocus() == true) {
                endSheetEditing()
            } else {
                sheetPopup?.dismiss()
                pickerPopup?.dismiss()
            }
        }
        binding.swatchLift.setOnClickListener { pickerPopup?.dismiss() }

        binding.addStepPrepare.setOnClickListener {
            playTap()
            closeAddStepMenu()
            addStep(IntervalType.PREPARE, grow = true)
        }
        binding.addStepWork.setOnClickListener {
            playTap()
            closeAddStepMenu()
            addStep(IntervalType.WORKOUT, grow = true)
        }
        binding.addStepRest.setOnClickListener {
            playTap()
            closeAddStepMenu()
            addStep(IntervalType.REST, grow = true)
        }
        binding.addStepWorkRest.setOnClickListener {
            playTap()
            closeAddStepMenu()
            addWorkAndRest()
        }

        binding.swatchButton.setOnClickListener {
            playTap()
            showColorPicker()
        }
        // The back arrow, swatch and name field answer just past their own boxes too.
        widenHeaderTouchAreas()

        binding.nameField.doAfterTextChanged { text ->
            if (suppressNameCallback) return@doAfterTextChanged
            val current = workout ?: return@doAfterTextChanged
            val name = text?.toString().orEmpty()
            if (name == current.name) return@doAfterTextChanged
            workout = current.copy(name = name)
            refreshSaveState()
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (binding.addStepOverlay.isVisible) {
                    closeAddStepMenu()
                } else {
                    confirmDiscard()
                }
            }
        })

        render()
    }

    // region rendering

    private fun render() {
        val current = workout ?: return
        accent = Palette.colorOf(current.color)
        applyEditTheme()

        if (binding.nameField.text?.toString() != current.name) {
            suppressNameCallback = true
            binding.nameField.setText(current.name)
            binding.nameField.setSelection(binding.nameField.text?.length ?: 0)
            suppressNameCallback = false
        }

        binding.metaText.text = getString(
            R.string.intervals_meta,
            current.intervals.size,
            TimeFormat.clock(current.totalSeconds)
        )
        binding.swatchButton.background = Shapes.rounded(accent, 11f, 2f, Palette.outline(accent))
        binding.saveButton.setBackgroundResource(R.drawable.bg_save)
        binding.saveButton.setTextColor(Palette.addInk)
        refreshSaveState()

        adapter.submit(current.intervals)
        binding.emptyState.isVisible = current.intervals.isEmpty()
        // Rows rebind with a plain alpha, so the fades have to be back on before the frame that
        // shows them; a posted update would leave one frame with every card fully solid.
        binding.intervalList.doOnPreDraw { CardFade.update(binding.intervalList) }
    }

    /** Graphite chrome: the workout's colour lives in its cards, not in the screen frame. */
    private fun applyEditTheme() {
        binding.root.setBackgroundColor(Palette.editBackground)
        binding.editScrim.setBackgroundColor(Palette.withAlpha(Palette.editBackground, 0xB3))
        binding.statusBarScrim.setBackgroundColor(Palette.editSurface)
        binding.saveRow.setBackgroundColor(Palette.editSurface)
        binding.root.findViewById<View>(R.id.appbar)?.setBackgroundColor(Palette.editSurface)
        binding.root.findViewById<View>(R.id.headerDivider)?.setBackgroundColor(Palette.editHairline)
        binding.root.findViewById<View>(R.id.footerDivider)?.setBackgroundColor(Palette.editHairline)
        binding.metaText.setTextColor(Palette.editMuted)
        binding.nameField.setHintTextColor(Palette.withAlpha(Palette.editMuted, 0x80))
        binding.root.findViewById<TextView>(R.id.emptyBody)?.setTextColor(Palette.editMuted)
        binding.addStepScrim.setBackgroundColor(Palette.withAlpha(Palette.editBackground, 0xB3))
        listOf(R.id.pillPrepare, R.id.pillWork, R.id.pillRest, R.id.pillWorkRest).forEach { id ->
            binding.root.findViewById<View>(id)?.background =
                Shapes.rounded(Palette.editSurface, 19f, 1f, Palette.editHairline)
        }
        // The Start button keeps Save's shape, painted in the workout's own colour: the swatch's
        // colour at the top-left corner and a shade lighter at the bottom-right, carrying the same
        // play icon as the home cards, in black.
        val startGradient = intArrayOf(accent, Palette.lighten(accent, 0.2f))
        val startInk = Color.BLACK
        binding.playButton.background =
            Shapes.roundedGradient(startGradient[0], startGradient[1], 16f)
        binding.playButton.imageTintList = ColorStateList.valueOf(startInk)
        binding.addIntervalButton.background =
            Shapes.circleGradient(Palette.addStart, Palette.addEnd)
        // The open menu's own + is the same button, so it has to carry the same gradient.
        binding.addStepWorkRestFab.background =
            Shapes.circleGradient(Palette.addStart, Palette.addEnd)
        (binding.addIntervalButton.getChildAt(0) as? ImageView)
            ?.setColorFilter(Palette.addInk)
        if (resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
            binding.nameField.background =
                Shapes.rounded(0xFF141A20.toInt(), 10f, 1f, Palette.editHairline)
            binding.root.findViewById<ImageView>(R.id.backButton)
                ?.setColorFilter(Palette.editMuted)
        }
    }

    /** The list ends where the footer begins; popups must not grow over the footer. */
    private fun listBottomLimit(): Int {
        val location = IntArray(2)
        binding.intervalList.getLocationOnScreen(location)
        return location[1] + binding.intervalList.height
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        RotationFade.capture(this)
    }

    /** The template every new workout starts from: prepare, work, rest. */
    private fun newWorkout(name: String, color: String): Workout = Workout(
        name = name,
        color = color,
        intervals = listOf(
            Interval(type = IntervalType.PREPARE, durationSeconds = NEW_PREPARE_SECONDS),
            Interval(type = IntervalType.WORKOUT, durationSeconds = NEW_WORK_SECONDS),
            Interval(type = IntervalType.REST, durationSeconds = NEW_REST_SECONDS)
        )
    )

    private fun updateMeta() {
        val current = workout ?: return
        binding.metaText.text = getString(
            R.string.intervals_meta,
            current.intervals.size,
            TimeFormat.clock(current.totalSeconds)
        )
    }

    /**
     * A right swipe leaves the screen exactly as Back does and a left swipe opens the timer as the
     * Play button does, wherever the swipe starts. It has to be mostly sideways, so scrolling the
     * steps never counts.
     */
    private val swipeDetector by lazy {
        val density = resources.displayMetrics.density
        val minDistance = SWIPE_MIN_DISTANCE_DP * density
        val minVelocity = SWIPE_MIN_VELOCITY_DP * density
        GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean {
                pendingSwipe = false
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
                if (abs(dx) < minDistance) return false
                if (abs(dx) <= abs(dy)) return false
                if (abs(velocityX) < minVelocity) return false
                // The step types are modal over the footer, so nothing is live to swipe at there.
                if (binding.addStepOverlay.isVisible) return false
                swipeGoesBack = dx > 0
                pendingSwipe = true
                return true
            }
        })
    }

    /**
     * A tap anywhere off the field being typed in ends that edit: the field drops its focus and
     * caret and the keyboard goes away, instead of staying open behind whatever was tapped.
     */
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        // The rest of a swipe's gesture is dropped, so the control it started on cannot also act.
        if (swipeSwallowed) {
            val ends = ev.actionMasked == MotionEvent.ACTION_UP ||
                ev.actionMasked == MotionEvent.ACTION_CANCEL
            if (ends) swipeSwallowed = false
            return true
        }
        pendingSwipe = false
        swipeDetector.onTouchEvent(ev)
        if (pendingSwipe) {
            pendingSwipe = false
            // Whatever the swipe crossed is cancelled, so no card, header or button fires a tap.
            val cancel = MotionEvent.obtain(ev)
            cancel.action = MotionEvent.ACTION_CANCEL
            super.dispatchTouchEvent(cancel)
            cancel.recycle()
            // The swipe is reported on the lift, so only a gesture still in progress is swallowed.
            swipeSwallowed = ev.actionMasked != MotionEvent.ACTION_UP &&
                ev.actionMasked != MotionEvent.ACTION_CANCEL
            // The same calls the two controls make, cues included.
            if (swipeGoesBack) leaveEditor() else startWorkout()
            return true
        }
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
            val focused = currentFocus
            if (focused is EditText && !isInside(ev, focused)) {
                focused.clearFocus()
                hideKeyboard(focused)
            }
        }
        return super.dispatchTouchEvent(ev)
    }

    private fun isInside(event: MotionEvent, view: View): Boolean {
        val location = IntArray(2)
        view.getLocationOnScreen(location)
        return event.rawX >= location[0] && event.rawX < location[0] + view.width &&
            event.rawY >= location[1] && event.rawY < location[1] + view.height
    }

    private fun hideKeyboard(view: View) {
        val keyboard = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        keyboard?.hideSoftInputFromWindow(view.windowToken, 0)
    }

    /**
     * Save only lights up when there is something to keep: a new workout always, an existing one
     * only once it has been changed. A workout with no steps is never saved, so both footer
     * buttons stay off until it has at least one step.
     */
    private fun refreshSaveState() {
        val hasSteps = workout?.intervals?.isNotEmpty() == true
        val savable = hasSteps && (unsavedNewWorkout || hasUnsavedChanges())
        binding.saveButton.isEnabled = savable
        binding.saveButton.alpha = if (savable) 1f else SAVE_DISABLED_ALPHA
        // The timer cannot run an empty workout either, so Play follows the same rule.
        binding.playButton.isEnabled = hasSteps
        binding.playButton.alpha = if (hasSteps) 1f else SAVE_DISABLED_ALPHA
    }

    private fun update(transform: (Workout) -> Workout) {
        val current = workout ?: return
        val updated = transform(current)
        if (updated == current) return
        workout = updated
        render()
    }

    // endregion

    // region steps

    private fun addStep(type: IntervalType, at: Int? = null, grow: Boolean = false) {
        val current = workout ?: return
        val position = at ?: current.intervals.size
        // A new step takes its name and length from the last step of its own type, so each kind
        // keeps its own values instead of borrowing the step in front of it.
        val step = Interval(
            type = type,
            durationSeconds = lastDurations[type] ?: Interval.DEFAULT_DURATION_SECONDS,
            description = lastDescriptions[type].orEmpty()
        )
        if (grow) adapter.growFrom(addButtonCenter, step.id)
        update { it.insertInterval(position, step) }
        binding.intervalList.post { binding.intervalList.scrollToPosition(position) }
    }

    private fun addWorkAndRest() {
        val current = workout ?: return
        val at = current.intervals.size
        val work = Interval(
            type = IntervalType.WORKOUT,
            durationSeconds = lastDurations[IntervalType.WORKOUT] ?: Interval.DEFAULT_DURATION_SECONDS,
            description = lastDescriptions[IntervalType.WORKOUT].orEmpty()
        )
        val rest = Interval(
            type = IntervalType.REST,
            durationSeconds = lastDurations[IntervalType.REST] ?: Interval.DEFAULT_DURATION_SECONDS,
            description = lastDescriptions[IntervalType.REST].orEmpty()
        )
        adapter.growFrom(addButtonCenter, work.id, rest.id)
        update { it.insertInterval(at, work).insertInterval(at + 1, rest) }
        binding.intervalList.post { binding.intervalList.scrollToPosition(at + 1) }
    }

    override fun onEditStep(index: Int, anchor: View) {
        showStepSheet(index, anchor)
    }

    override fun onStepMenu(index: Int, anchor: View) {
        showStepMenu(index, anchor)
    }

    override fun onDurationChanged(index: Int, seconds: Int) {
        val current = workout ?: return
        val interval = current.intervals.getOrNull(index) ?: return
        val value = seconds.coerceIn(MIN_STEP_SECONDS, MAX_STEP_SECONDS)
        lastDurations[interval.type] = value
        update { it.withInterval(index) { step -> step.withDuration(value) } }
        // The change rebinds the row, so the flash has to start on the button that replaces it.
        binding.intervalList.post {
            (binding.intervalList.findViewHolderForAdapterPosition(index) as? IntervalAdapter.Holder)
                ?.flashStepButton(increase = value > interval.durationSeconds)
        }
    }

    override fun onDragStart(holder: RecyclerView.ViewHolder) {
        touchHelper.startDrag(holder)
    }

    // endregion

    // region popups

    private fun showStepSheet(index: Int, anchor: View) {
        val current = workout ?: return
        val interval = current.intervals.getOrNull(index) ?: return

        val view = layoutInflater.inflate(R.layout.popup_edit_step, null)
        val nameLabel = view.findViewById<TextView>(R.id.sheetNameLabel)
        val typeLabel = view.findViewById<TextView>(R.id.sheetTypeLabel)
        val nameField = view.findViewById<EditText>(R.id.sheetName)
        val typeButton = view.findViewById<View>(R.id.sheetTypeButton)
        val typeIcon = view.findViewById<ImageView>(R.id.sheetTypeIcon)
        val typeText = view.findViewById<TextView>(R.id.sheetTypeText)
        val chevron = view.findViewById<ImageView>(R.id.sheetTypeChevron)

        var selected = interval.type
        nameField.setText(interval.description)

        // Fixed once the field is shown: typing rebuilds the rows inside the same card.
        nameField.doAfterTextChanged { refreshNameSuggestions(nameField) }
        nameField.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) refreshNameSuggestions(nameField) else hideNameSuggestions()
        }

        fun paint() {
            val card = Palette.base(selected)
            view.background = Shapes.rounded(card, 16f, 1f, Palette.stroke(selected))
            nameField.background = Shapes.rounded(
                Palette.darken(card, 0.30f),
                12f,
                1.5f,
                Palette.stroke(selected)
            )
            // An emptied name falls back to the step's type, so show that as the placeholder.
            nameField.hint = getString(selected.labelRes)
            nameField.setHintTextColor(Palette.withAlpha(Palette.lighten(card, 0.55f), 0x99))
            val labelColor = Palette.lighten(card, 0.55f)
            nameLabel.setTextColor(labelColor)
            typeLabel.setTextColor(labelColor)
            typeButton.background = Shapes.rounded(card, 12f, 1f, Palette.stroke(selected))
            typeIcon.setImageResource(selected.iconRes)
            typeIcon.setColorFilter(Color.WHITE)
            typeText.text = getString(selected.labelRes)
            typeText.setTextColor(Color.WHITE)
            chevron.setColorFilter(Color.WHITE)
        }
        paint()

        fun commit() {
            val name = nameField.text?.toString()?.trim().orEmpty()
            lastDescriptions[selected] = name
            update { workout ->
                workout.withInterval(index) { step ->
                    step.copy(description = name, type = selected)
                }
            }
        }

        typeButton.setOnClickListener {
            playTap()
            showTypeDropdown(typeButton, selected) { type ->
                selected = type
                paint()
                commit()
            }
        }
        nameField.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_DONE) {
                sheetPopup?.dismiss()
                true
            } else {
                false
            }
        }

        // The sheet sits on the card it edits; the scrim dims the blurred list once.
        CardLift.show(binding.root, binding.content, anchor, ContextCompat.getColor(this, R.color.scrim))
        sheetNameField = nameField
        sheetCommit = { commit() }
        sheetPopup = Popups.showBelow(
            anchor,
            view,
            anchor.width,
            bottomLimitPx = listBottomLimit()
        ) {
            // The sheet edits a step as it is typed; closing it keeps the new name.
            hideNameSuggestions()
            commit()
            sheetPopup = null
            sheetNameField = null
            sheetCommit = null
            CardLift.hide(binding.root, binding.content)
        }.also { popup ->
            // The first tap outside ends the edit and keeps the sheet; the next one closes it.
            popup.setTouchInterceptor { _, event ->
                val firstTouch = event.actionMasked == MotionEvent.ACTION_DOWN ||
                    event.actionMasked == MotionEvent.ACTION_OUTSIDE
                // A tap off the sheet reaches this window as a down at negative or over-size
                // coordinates, so the popup's own "outside" test is what would dismiss it.
                val outside = event.actionMasked == MotionEvent.ACTION_OUTSIDE ||
                    event.x < 0f || event.y < 0f ||
                    event.x >= popup.width || event.y >= popup.height
                if (firstTouch && outside && sheetNameField?.hasFocus() == true) {
                    endSheetEditing()
                    true
                } else {
                    false
                }
            }
        }
        commit()
    }

    /** Ends the step sheet's name edit without closing the sheet: focus, caret and keyboard. */
    private fun endSheetEditing() {
        val field = sheetNameField ?: return
        if (!field.hasFocus()) return
        field.clearFocus()
        hideKeyboard(field)
        sheetCommit?.invoke()
    }

    /**
     * Names already used by the workout's steps, minus the type labels (Prepare/Work/Rest),
     * drawn as a list under the name field while it is being edited. Typing narrows the list.
     */
    private fun refreshNameSuggestions(anchor: EditText) {
        val current = workout ?: return
        val query = anchor.text?.toString()?.trim().orEmpty()
        val typeNames = IntervalType.entries
            .map { getString(it.labelRes).lowercase() }
            .toHashSet()
        val names = current.intervals
            .map { it.description.trim() }
            .filter { it.isNotEmpty() && it.lowercase() !in typeNames }
            .distinct()
            .filter { query.isEmpty() || it.contains(query, ignoreCase = true) }

        if (names.isEmpty()) {
            hideNameSuggestions()
            return
        }

        val density = resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()

        val card = namePopupCard ?: LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(4), dp(4), dp(4), dp(4))
            background = Shapes.rounded(0xFF16191D.toInt(), 14f, 1f, Palette.editHairline)
        }.also { namePopupCard = it }

        card.removeAllViews()
        names.take(MAX_NAME_SUGGESTIONS).forEachIndexed { index, name ->
            card.addView(TextView(this).apply {
                text = name
                setTextColor(0xFFFAFCFD.toInt())
                setTextSize(15f)
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), 0, dp(12), 0)
                isClickable = true
                background = Shapes.rounded(0xFF232A31.toInt(), 9f)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    dp(40)
                ).apply { topMargin = if (index == 0) 0 else dp(2) }
                setOnClickListener {
                    playTap()
                    anchor.setText(name)
                    anchor.setSelection(name.length)
                    hideNameSuggestions()
                }
            })
        }

        val widthPx = anchor.width
        card.measure(
            View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val heightPx = card.measuredHeight
        val location = IntArray(2)
        anchor.getLocationOnScreen(location)
        val metrics = resources.displayMetrics
        val gap = dp(4)
        // Keep the list above the keyboard, which is open while the name is typed.
        val ime = ViewCompat.getRootWindowInsets(binding.root)
            ?.getInsets(WindowInsetsCompat.Type.ime())?.bottom ?: 0
        val bottomLimit = metrics.heightPixels - ime - dp(8)
        var y = location[1] + anchor.height + gap
        if (y + heightPx > bottomLimit) {
            val above = location[1] - gap - heightPx
            y = if (above >= 0) above else (bottomLimit - heightPx).coerceAtLeast(0)
        }
        val x = location[0].coerceIn(0, (metrics.widthPixels - widthPx).coerceAtLeast(0))

        val popup = namePopup
        if (popup == null) {
            namePopup = PopupWindow(card, widthPx, heightPx, false).apply {
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                // Does not take focus, so the field keeps it and the keyboard stays open.
                inputMethodMode = PopupWindow.INPUT_METHOD_NOT_NEEDED
                elevation = dp(12).toFloat()
                showAtLocation(this@EditWorkoutActivity.window.decorView, Gravity.NO_GRAVITY, x, y)
            }
        } else {
            popup.update(x, y, widthPx, heightPx)
        }
    }

    private fun hideNameSuggestions() {
        namePopup?.dismiss()
        namePopup = null
        namePopupCard = null
    }

    /** A small picker under the type button; each row is painted in its own step-type colour. */
    private fun showTypeDropdown(
        anchor: View,
        selected: IntervalType,
        onPick: (IntervalType) -> Unit
    ) {
        val density = resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(6), dp(6), dp(6), dp(6))
            background = Shapes.rounded(0xFF16191D.toInt(), 14f, 1f, Palette.editHairline)
        }
        var popup: PopupWindow? = null
        IntervalType.entries.forEachIndexed { index, type ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), 0, dp(14), 0)
                // Every option keeps its full type colour; the selected one is marked by
                // a brighter, thicker edge rather than by dimming the others.
                background = Shapes.rounded(
                    Palette.base(type),
                    10f,
                    if (type == selected) 2f else 1f,
                    if (type == selected) 0xFFFAFCFD.toInt() else Palette.stroke(type)
                )
                isClickable = true
                isFocusable = true
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    dp(46)
                ).apply { topMargin = if (index == 0) 0 else dp(6) }
            }
            row.addView(ImageView(this).apply {
                setImageResource(type.iconRes)
                setColorFilter(Color.WHITE)
                layoutParams = LinearLayout.LayoutParams(dp(18), dp(18))
            })
            row.addView(TextView(this).apply {
                text = getString(type.labelRes)
                setTextColor(Color.WHITE)
                setTextSize(15f)
                setPadding(dp(10), 0, 0, 0)
            })
            row.setOnClickListener {
                playTap()
                popup?.dismiss()
                onPick(type)
            }
            card.addView(row)
        }
        popup = Popups.showBelow(
            anchor,
            card,
            maxOf(anchor.width, dp(136)),
            gapDp = 6,
            bottomLimitPx = listBottomLimit()
        )
    }

    private fun showStepMenu(index: Int, anchor: View) {
        val current = workout ?: return
        val interval = current.intervals.getOrNull(index) ?: return
        val type = interval.type

        val view = layoutInflater.inflate(R.layout.popup_step_menu, null)
        view.background = Shapes.rounded(Palette.base(type), 14f, 1f, Palette.stroke(type))
        val tint = Color.WHITE
        (view as ViewGroup).let { group ->
            for (childIndex in 0 until group.childCount) {
                val row = group.getChildAt(childIndex) as ViewGroup
                (row.getChildAt(0) as? ImageView)?.setColorFilter(tint)
                (row.getChildAt(1) as? TextView)?.setTextColor(tint)
            }
        }

        var popup: PopupWindow? = null
        view.findViewById<View>(R.id.menuAddAbove).setOnClickListener {
            playTap()
            popup?.dismiss()
            addStep(IntervalType.WORKOUT, index)
        }
        view.findViewById<View>(R.id.menuAddBelow).setOnClickListener {
            playTap()
            popup?.dismiss()
            addStep(IntervalType.WORKOUT, index + 1)
        }
        view.findViewById<View>(R.id.menuDuplicate).setOnClickListener {
            playTap()
            popup?.dismiss()
            showDuplicateValues(index, anchor)
        }
        view.findViewById<View>(R.id.menuDelete).setOnClickListener {
            playTap()
            popup?.dismiss()
            update { it.removeInterval(index) }
        }

        CardLift.show(binding.root, binding.content, anchor, ContextCompat.getColor(this, R.color.scrim))
        popup = Popups.showAtCardBottomRight(anchor, view, 236, listBottomLimit()) {
            CardLift.hide(binding.root, binding.content)
        }
    }

    /**
     * "Duplicate values": copies the step's name and/or duration onto the other steps, either
     * every step of the same type or every step in the workout.
     */
    private fun showDuplicateValues(index: Int, anchor: View) {
        val current = workout ?: return
        val interval = current.intervals.getOrNull(index) ?: return
        val type = interval.type

        val view = layoutInflater.inflate(R.layout.popup_duplicate_values, null)
        view.background = Shapes.rounded(Palette.base(type), 16f, 1f, Palette.stroke(type))
        view.findViewById<TextView>(R.id.dupTitle).setTextColor(Color.WHITE)

        val nameBox = view.findViewById<CheckBox>(R.id.dupName)
        val durationBox = view.findViewById<CheckBox>(R.id.dupDuration)
        val scope = view.findViewById<RadioGroup>(R.id.dupScope)
        val sameType = view.findViewById<RadioButton>(R.id.dupSameType)
        val apply = view.findViewById<TextView>(R.id.dupApply)

        val tint = ColorStateList.valueOf(Palette.text(type))
        listOf<CompoundButton>(nameBox, durationBox, sameType, view.findViewById(R.id.dupAll))
            .forEach { option ->
                option.buttonTintList = tint
                option.setTextColor(Color.WHITE)
            }
        nameBox.isChecked = true
        durationBox.isChecked = true
        sameType.isChecked = true

        fun refreshApply() {
            val any = nameBox.isChecked || durationBox.isChecked
            apply.isEnabled = any
            apply.alpha = if (any) 1f else 0.4f
        }
        nameBox.setOnCheckedChangeListener { _, _ -> refreshApply() }
        durationBox.setOnCheckedChangeListener { _, _ -> refreshApply() }
        refreshApply()

        CardLift.show(binding.root, binding.content, anchor, ContextCompat.getColor(this, R.color.scrim))
        var popup: PopupWindow? = null
        apply.setOnClickListener {
            playTap()
            popup?.dismiss()
            duplicateValuesInto(
                index = index,
                includeName = nameBox.isChecked,
                includeDuration = durationBox.isChecked,
                sameTypeOnly = scope.checkedRadioButtonId == R.id.dupSameType
            )
        }
        view.findViewById<View>(R.id.dupCancel).setOnClickListener {
            playTap()
            popup?.dismiss()
        }
        popup = Popups.showBelow(
            anchor,
            view,
            anchor.width,
            bottomLimitPx = listBottomLimit()
        ) {
            CardLift.hide(binding.root, binding.content)
        }
    }

    private fun duplicateValuesInto(
        index: Int,
        includeName: Boolean,
        includeDuration: Boolean,
        sameTypeOnly: Boolean
    ) {
        val current = workout ?: return
        val source = current.intervals.getOrNull(index) ?: return
        if (!includeName && !includeDuration) return
        update { workout ->
            workout.copy(
                intervals = workout.intervals.map { step ->
                    when {
                        step.id == source.id -> step
                        sameTypeOnly && step.type != source.type -> step
                        else -> step.copy(
                            description = if (includeName) source.description else step.description,
                            durationSeconds = if (includeDuration) {
                                source.durationSeconds
                            } else {
                                step.durationSeconds
                            }
                        )
                    }
                }
            )
        }
        // A bulk rename changes names, so each type's remembered name follows the list again.
        if (includeName) {
            workout?.intervals?.forEach { lastDescriptions[it.type] = it.description }
        }
    }

    private fun showColorPicker() {
        val current = workout ?: return
        val view = layoutInflater.inflate(R.layout.popup_color_picker, null)
        view.background = Shapes.rounded(0xFF16191D.toInt(), 16f, 1f, Palette.editHairline)
        val selectedColor = Palette.colorOf(current.color)
        val cellIds = intArrayOf(
            R.id.swatch0, R.id.swatch1, R.id.swatch2, R.id.swatch3,
            R.id.swatch4, R.id.swatch5, R.id.swatch6, R.id.swatch7,
            R.id.swatch8, R.id.swatch9, R.id.swatch10, R.id.swatch11
        )
        val checkIds = intArrayOf(
            R.id.swatch0Check, R.id.swatch1Check, R.id.swatch2Check, R.id.swatch3Check,
            R.id.swatch4Check, R.id.swatch5Check, R.id.swatch6Check, R.id.swatch7Check,
            R.id.swatch8Check, R.id.swatch9Check, R.id.swatch10Check, R.id.swatch11Check
        )

        var selected = selectedColor
        val paintSelection = {
            cellIds.forEachIndexed { index, cellId ->
                val color = Palette.swatches[index]
                val selectedSwatch = color == selected
                view.findViewById<View>(cellId).background = Shapes.rounded(
                    color,
                    11f,
                    if (selectedSwatch) 2f else 0f,
                    SWATCH_SELECTED_STROKE
                )
                view.findViewById<View>(checkIds[index]).isVisible = selectedSwatch
            }
        }
        paintSelection()

        cellIds.forEachIndexed { index, cellId ->
            val color = Palette.swatches[index]
            view.findViewById<View>(cellId).setOnClickListener {
                playTap()
                // The picker stays open, so another colour can be tried without reopening it;
                // an outside tap or the swatch closes it.
                if (color != selected) {
                    selected = color
                    paintSelection()
                    update { it.copy(color = Palette.hex(color)) }
                    // The header swatch follows the new colour under the scrim.
                    showSwatchLift()
                }
            }
        }

        // The space between two swatches belongs to the nearer one, so the 40dp cells answer
        // over their gaps as well and the whole grid is live.
        val cells = cellIds.map { view.findViewById<View>(it) }
        val pickerOrigin = IntArray(2)
        var nearestCell: View? = null
        view.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    view.getLocationOnScreen(pickerOrigin)
                    nearestCell = cells.minByOrNull { cell ->
                        val location = IntArray(2)
                        cell.getLocationOnScreen(location)
                        val dx = location[0] - pickerOrigin[0] + cell.width / 2f - event.x
                        val dy = location[1] - pickerOrigin[1] + cell.height / 2f - event.y
                        dx * dx + dy * dy
                    }
                    nearestCell != null
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val cell = nearestCell
                    nearestCell = null
                    if (cell == null) {
                        false
                    } else {
                        if (event.actionMasked == MotionEvent.ACTION_UP) cell.performClick()
                        true
                    }
                }

                else -> nearestCell != null
            }
        }

        showSwatchLift()
        binding.editScrim.isVisible = true
        binding.editScrim.alpha = 0f
        Blur.level(binding.content, 0f)
        Blur.ramp(binding.content, 0f, 1f) { t ->
            binding.editScrim.alpha = t
            Blur.level(binding.content, t)
        }
        pickerPopup = Popups.show(
            anchor = binding.swatchButton,
            content = view,
            widthDp = 224,
            gravity = Gravity.END
        ) {
            pickerPopup = null
            binding.swatchLift.isVisible = false
            Blur.ramp(binding.content, 1f, 0f, onFrame = { t ->
                binding.editScrim.alpha = t
                Blur.level(binding.content, t)
            }, onEnd = {
                binding.editScrim.isVisible = false
                binding.editScrim.alpha = 1f
                Blur.clear(binding.content)
            })
        }
    }

    /**
     * The header's controls answer in the padding around their own boxes too: the back arrow, the
     * swatch and the name field each take the band beside them, so a tap that lands just off a
     * control still reaches it. Nothing on screen changes size.
     */
    private fun widenHeaderTouchAreas() {
        val row = binding.nameField.parent as? View ?: return
        val appbar = row.parent as? View ?: return
        val swatchReach = SWATCH_TOUCH_REACH_DP * resources.displayMetrics.density
        var tap: (() -> Unit)? = null
        appbar.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    val backRight = row.left + binding.backButton.right
                    val swatchX = row.left + (binding.swatchButton.left + binding.swatchButton.right) / 2f
                    val swatchY = row.top + (binding.swatchButton.top + binding.swatchButton.bottom) / 2f
                    tap = when {
                        // The swatch takes a square around itself: the gap before it, the margin
                        // past it and the space above and below, right out to the header's edges.
                        event.x in (swatchX - swatchReach)..(swatchX + swatchReach) &&
                            event.y in (swatchY - swatchReach)..(swatchY + swatchReach) ->
                            ({ binding.swatchButton.performClick() })

                        // The meta line under the header keeps its own space.
                        event.y > row.bottom -> null
                        event.x <= backRight -> ({ binding.backButton.performClick() })
                        else -> ({ focusNameField() })
                    }
                    tap != null
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val action = tap
                    tap = null
                    if (action == null) {
                        false
                    } else {
                        if (event.actionMasked == MotionEvent.ACTION_UP) action()
                        true
                    }
                }

                else -> tap != null
            }
        }
    }

    /** Puts the caret at the end of the name and opens the keyboard, as a tap inside it does. */
    private fun focusNameField() {
        val field = binding.nameField
        field.requestFocus()
        field.setSelection(field.text?.length ?: 0)
        val keyboard = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        keyboard?.showSoftInput(field, InputMethodManager.SHOW_IMPLICIT)
    }

    /** Design's `sw-swatch-lit`: a copy of the header swatch drawn above the picker scrim. */
    private fun showSwatchLift() {
        val button = binding.swatchButton
        val lift = binding.swatchLift
        val buttonLocation = IntArray(2)
        val rootLocation = IntArray(2)
        button.getLocationOnScreen(buttonLocation)
        binding.root.getLocationOnScreen(rootLocation)
        val params = lift.layoutParams as FrameLayout.LayoutParams
        params.width = button.width
        params.height = button.height
        params.leftMargin = buttonLocation[0] - rootLocation[0]
        params.topMargin = buttonLocation[1] - rootLocation[1]
        lift.layoutParams = params
        lift.background = Shapes.rounded(accent, 11f, 2f, Palette.outline(accent))
        lift.isVisible = true
    }

    // endregion

    // region add-step overlay

    /** Press feedback for the round add button: a small dip on touch-down, back on release. */
    private fun pressScale(view: View) {
        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> if (v.isEnabled) {
                    v.animate().cancel()
                    v.animate()
                        .scaleX(PRESS_SCALE)
                        .scaleY(PRESS_SCALE)
                        .setDuration(PRESS_IN_MS)
                        .setInterpolator(DecelerateInterpolator())
                        .start()
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.animate().cancel()
                    v.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(PRESS_OUT_MS)
                        .setInterpolator(DecelerateInterpolator())
                        .start()
                }
            }
            false
        }
    }

    private fun openAddStepMenu() {
        // The press dip is still easing back when the click arrives, and the + on-screen rect
        // includes that scale, so settle it first or the overlay's + lands a few dp off.
        binding.addIntervalButton.animate().cancel()
        binding.addIntervalButton.scaleX = 1f
        binding.addIntervalButton.scaleY = 1f
        val location = IntArray(2)
        binding.addIntervalButton.getLocationOnScreen(location)
        addButtonCenter.set(
            location[0] + binding.addIntervalButton.width / 2f,
            location[1] + binding.addIntervalButton.height / 2f
        )
        // Hidden until they have been laid out, so the pills cannot flash at full size first.
        addStepOptions().forEach { pill ->
            pill.animate().cancel()
            pill.alpha = 0f
        }
        // Remember where the + sits before hiding it: the Work & Rest option has to land on it.
        addButtonRect.set(
            location[0],
            location[1],
            location[0] + binding.addIntervalButton.width,
            location[1] + binding.addIntervalButton.height
        )
        binding.addStepOverlay.isVisible = true
        binding.addIntervalButton.isVisible = false
        binding.addStepMenu.alpha = 1f
        binding.addStepScrim.alpha = 0f
        Blur.level(binding.content, 0f)
        Blur.ramp(binding.content, 0f, 1f) { t ->
            binding.addStepScrim.alpha = t
            Blur.level(binding.content, t)
        }
        // Wait for the overlay's own layout pass: animating before it moves the pills again
        // mid-tween, which read as the animation playing twice.
        binding.addStepMenu.doOnPreDraw {
            alignWorkRestWithAddButton()
            growOptionsFromAddButton()
        }
    }

    /** Shifts the option column so the Work & Rest button covers the + button exactly. */
    private fun alignWorkRestWithAddButton() {
        val row = binding.addStepWorkRest
        if (row.width == 0 || addButtonRect.isEmpty()) return
        val location = IntArray(2)
        row.getLocationOnScreen(location)
        // Accumulate: the row's measured position already includes any earlier shift.
        binding.addStepMenu.translationX +=
            (addButtonRect.right - (location[0] + row.width)).toFloat()
        binding.addStepMenu.translationY +=
            (addButtonRect.bottom - (location[1] + row.height)).toFloat()
    }

    private fun addStepOptions(): List<View> = listOf(
        R.id.addStepPrepare,
        R.id.addStepWork,
        R.id.addStepRest,
        R.id.addStepWorkRest
    ).mapNotNull { id -> binding.root.findViewById<View>(id) }

    /** Each option pill unfolds out of the + button, expanding up and to the left. */
    private fun growOptionsFromAddButton() {
        if (!binding.addStepOverlay.isVisible) return
        // The Work & Rest row sits exactly on the + and carries the + itself, so scaling it read as
        // the + shrinking and regrowing; it stays full size and only its label unfurls to the left.
        binding.addStepWorkRest.animate().cancel()
        binding.addStepWorkRest.alpha = 1f
        val anchorLabel = binding.pillWorkRest
        anchorLabel.animate().cancel()
        if (anchorLabel.width > 0) {
            anchorLabel.pivotX = anchorLabel.width.toFloat()
            anchorLabel.pivotY = anchorLabel.height / 2f
            anchorLabel.scaleX = ANCHOR_LABEL_START_SCALE
            anchorLabel.animate()
                .scaleX(1f)
                .setDuration(ANCHOR_LABEL_GROW_MS)
                .setInterpolator(DecelerateInterpolator(1.6f))
                .start()
        }
        // Bottom row first: the options unfold upwards from the + itself.
        val pills = addStepOptions().filterNot { it.id == R.id.addStepWorkRest }
        pills.forEachIndexed { index, pill ->
            pill.animate().cancel()
            if (pill.width == 0) {
                pill.alpha = 1f
                return@forEachIndexed
            }
            val location = IntArray(2)
            pill.getLocationOnScreen(location)
            pill.pivotX = pill.width.toFloat()
            pill.pivotY = pill.height.toFloat()
            pill.scaleX = OPTION_START_SCALE
            pill.scaleY = OPTION_START_SCALE
            pill.translationX = addButtonCenter.x - (location[0] + pill.width)
            pill.translationY = addButtonCenter.y - (location[1] + pill.height)
            pill.animate()
                .scaleX(1f)
                .scaleY(1f)
                .translationX(0f)
                .translationY(0f)
                .alpha(1f)
                .setStartDelay((pills.lastIndex - index) * OPTION_STAGGER_MS)
                .setDuration(OPTION_GROW_MS)
                .setInterpolator(DecelerateInterpolator(1.6f))
                .start()
        }
    }

    private fun closeAddStepMenu() {
        addStepOptions().forEach { pill ->
            pill.animate().cancel()
            pill.scaleX = 1f
            pill.scaleY = 1f
            pill.translationX = 0f
            pill.translationY = 0f
            pill.alpha = 1f
        }
        binding.pillWorkRest.animate().cancel()
        binding.pillWorkRest.scaleX = 1f
        binding.addIntervalButton.isVisible = true
        Blur.ramp(binding.content, 1f, 0f, onFrame = { t ->
            binding.addStepScrim.alpha = t
            binding.addStepMenu.alpha = t
            Blur.level(binding.content, t)
        }, onEnd = {
            binding.addStepOverlay.isVisible = false
            binding.addStepScrim.alpha = 1f
            binding.addStepMenu.alpha = 1f
            Blur.clear(binding.content)
        })
    }

    // endregion

    // region drag and drop

    private fun setUpDragAndDrop() {
        val callback = object : ItemTouchHelper.SimpleCallback(
            ItemTouchHelper.UP or ItemTouchHelper.DOWN or
                ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT,
            0
        ) {
            override fun isLongPressDragEnabled(): Boolean = false

            override fun onMove(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder
            ): Boolean {
                val from = viewHolder.bindingAdapterPosition
                val to = target.bindingAdapterPosition
                if (from == RecyclerView.NO_POSITION || to == RecyclerView.NO_POSITION) return false
                val current = workout ?: return false
                val updated = current.moved(from, to)
                if (updated === current) return false
                workout = updated
                adapter.move(from, to)
                updateMeta()
                return true
            }

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) = Unit

            override fun onSelectedChanged(viewHolder: RecyclerView.ViewHolder?, actionState: Int) {
                super.onSelectedChanged(viewHolder, actionState)
                if (actionState == ItemTouchHelper.ACTION_STATE_DRAG) {
                    // While a card is dragged its finger must not turn into an overscroll pull.
                    RubberBandOverScroll.hold(binding.intervalList)
                }
            }

            override fun clearView(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder
            ) {
                super.clearView(recyclerView, viewHolder)
                RubberBandOverScroll.release(binding.intervalList)
                binding.intervalList.post { render() }
            }
        }
        touchHelper = ItemTouchHelper(callback)
        touchHelper.attachToRecyclerView(binding.intervalList)
    }

    // endregion

    private fun saveAndFinish() {
        // An empty workout is never stored, but the screen still closes.
        storeEdits()
        finish()
    }

    /**
     * Opens the timer on the workout as it stands. The edits are stored first, so what plays is
     * exactly what the editor was showing, and a new workout exists on the home screen after.
     */
    private fun saveAndPlay() {
        val updated = storeEdits() ?: return
        // Nothing is left to save now, and the screen the timer returns to must show that.
        refreshSaveState()
        // The editor stays underneath, so closing the timer — the cross, the system back gesture
        // or the completion screen's Done — lands back in the workout that was being edited.
        startActivity(PlayWorkoutActivity.intent(this, updated.id))
    }

    /** Writes what is on screen to storage, typed name included, and returns the stored copy. */
    private fun storeEdits(): Workout? {
        val current = workout ?: return null
        // A workout with no steps has nothing to play and must not be saved.
        if (current.intervals.isEmpty()) return null
        val updated = current.copy(name = typedName())
        workout = updated
        // What has just been written is the new baseline: the screen is clean, so leaving it
        // needs no discard prompt when the timer sends the user back here.
        original = updated
        unsavedNewWorkout = false
        WorkoutRepository.update(this, updated)
        return updated
    }

    /**
     * The back arrow never saves: it only leaves after the changes are discarded. The discard
     * prompt carries its own cue, so the tap stays silent when one will appear.
     */
    private fun leaveEditor() {
        if (!hasUnsavedChanges()) playTap()
        confirmDiscard()
    }

    /** The Start button's trip, taken by the control and the left swipe alike. */
    private fun startWorkout() {
        // The disabled button does not fire, but the left swipe still reaches this call.
        if (workout?.intervals.isNullOrEmpty()) return
        playTap()
        saveAndPlay()
    }

    /** Every tap sounds the same; the + and the prompts have cues of their own. */
    private fun playTap() = Sounds.play(this, Cue.CLICK)

    private fun confirmDiscard() {
        if (!hasUnsavedChanges()) {
            finish()
            return
        }
        Sounds.play(this, Cue.PROMPT)
        ConfirmDialog.show(
            context = this,
            message = getString(R.string.unsaved_message),
            confirmLabel = getString(R.string.discard),
            topLabel = getString(R.string.keep_editing),
            wideLabel = getString(R.string.save),
            // An empty workout has nothing to save, so the prompt's Save stays off.
            wideEnabled = workout?.intervals?.isNotEmpty() == true,
            onWide = {
                Sounds.play(this, Cue.SAVE_WORKOUT)
                saveAndFinish()
            }
        ) {
            Sounds.play(this, Cue.CONFIRM_DESTRUCTIVE)
            finish()
        }
    }

    private fun hasUnsavedChanges(): Boolean {
        val current = workout ?: return false
        val base = original ?: return false
        return current.intervals != base.intervals ||
            current.color != base.color ||
            typedName() != base.name.trim().ifBlank { getString(R.string.new_workout_default) }
    }

    private fun typedName(): String =
        binding.nameField.text?.toString()?.trim().orEmpty()
            .ifBlank { getString(R.string.new_workout_default) }

    companion object {
        private const val EXTRA_WORKOUT_ID = "com.example.intervalworkoutapp.extra.WORKOUT_ID"
        private const val EXTRA_NEW_NAME = "com.example.intervalworkoutapp.extra.NEW_NAME"
        private const val EXTRA_NEW_COLOR = "com.example.intervalworkoutapp.extra.NEW_COLOR"
        private const val SAVE_DISABLED_ALPHA = 0.45f

        private const val NEW_PREPARE_SECONDS = 10
        private const val NEW_WORK_SECONDS = 30
        private const val NEW_REST_SECONDS = 30
        private const val MIN_STEP_SECONDS = 1
        private const val MAX_STEP_SECONDS = 99 * 60 + 59

        private const val SWATCH_SELECTED_STROKE = 0xFFFAFCFD.toInt()
        /** The swatch's tap square: 34dp each way covers its 44dp box and the header around it. */
        private const val SWATCH_TOUCH_REACH_DP = 34f

        private const val MAX_NAME_SUGGESTIONS = 6

        private const val OPTION_START_SCALE = 0.25f
        private const val OPTION_GROW_MS = 280L
        private const val OPTION_STAGGER_MS = 45L
        private const val ANCHOR_LABEL_START_SCALE = 0f
        private const val ANCHOR_LABEL_GROW_MS = 200L

        /** A swipe counts at 48 dp of travel, 200 dp a second, and must be mostly sideways. */
        private const val SWIPE_MIN_DISTANCE_DP = 48f
        private const val SWIPE_MIN_VELOCITY_DP = 200f

        private const val PRESS_SCALE = 0.92f
        private const val PRESS_IN_MS = 90L
        private const val PRESS_OUT_MS = 160L

        fun intent(context: Context, workoutId: String): Intent =
            Intent(context, EditWorkoutActivity::class.java)
                .putExtra(EXTRA_WORKOUT_ID, workoutId)

        /** Opens the editor on a new workout that is only saved when the person taps Save. */
        fun newWorkoutIntent(context: Context, name: String, color: String): Intent =
            Intent(context, EditWorkoutActivity::class.java)
                .putExtra(EXTRA_NEW_NAME, name)
                .putExtra(EXTRA_NEW_COLOR, color)
    }
}
