package com.example.intervalworkoutapp

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.PopupWindow
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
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
import com.example.intervalworkoutapp.ui.Palette
import com.example.intervalworkoutapp.ui.Popups
import com.example.intervalworkoutapp.ui.Shapes
import com.example.intervalworkoutapp.ui.addGridSpacing
import com.example.intervalworkoutapp.util.TimeFormat

class EditWorkoutActivity : AppCompatActivity(), IntervalAdapter.Listener {

    private lateinit var binding: ActivityEditWorkoutBinding
    private lateinit var adapter: IntervalAdapter
    private lateinit var touchHelper: ItemTouchHelper

    private var workout: Workout? = null
    private var accent = 0
    private var suppressNameCallback = false

    private var sheetPopup: PopupWindow? = null
    private var pickerPopup: PopupWindow? = null

    private val lastDurations = mutableMapOf<IntervalType, Int>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        binding = ActivityEditWorkoutBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.statusBarScrim.layoutParams.height = bars.top
            binding.statusBarScrim.requestLayout()
            binding.content.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        val loaded = intent.getStringExtra(EXTRA_WORKOUT_ID)
            ?.let { WorkoutRepository.find(this, it) }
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
        if (color != loaded.color) {
            WorkoutRepository.update(this, workout!!)
        }
        accent = Palette.colorOf(color)
        loaded.intervals.forEach { lastDurations[it.type] = it.durationSeconds }
        lastDurations.putIfAbsent(IntervalType.WORKOUT, Interval.DEFAULT_DURATION_SECONDS)

        adapter = IntervalAdapter(this)
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        binding.intervalList.layoutManager = if (landscape) {
            GridLayoutManager(this, 2)
        } else {
            LinearLayoutManager(this)
        }
        if (landscape) addGridSpacing(binding.intervalList, 8)
        binding.intervalList.adapter = adapter
        binding.intervalList.itemAnimator = null
        setUpDragAndDrop()

        binding.backButton.setOnClickListener { saveAndFinish() }
        binding.saveButton.setOnClickListener { saveAndFinish() }
        binding.addIntervalButton.setOnClickListener { openAddStepMenu() }
        binding.addStepScrim.setOnClickListener { closeAddStepMenu() }
        binding.editScrim.setOnClickListener {
            sheetPopup?.dismiss()
            pickerPopup?.dismiss()
        }

        binding.addStepPrepare.setOnClickListener {
            closeAddStepMenu()
            addStep(IntervalType.PREPARE)
        }
        binding.addStepWork.setOnClickListener {
            closeAddStepMenu()
            addStep(IntervalType.WORKOUT)
        }
        binding.addStepRest.setOnClickListener {
            closeAddStepMenu()
            addStep(IntervalType.REST)
        }
        binding.addStepWorkRest.setOnClickListener {
            closeAddStepMenu()
            addWorkAndRest()
        }

        binding.swatchButton.setOnClickListener { showColorPicker() }

        binding.nameField.doAfterTextChanged { text ->
            if (suppressNameCallback) return@doAfterTextChanged
            val current = workout ?: return@doAfterTextChanged
            val name = text?.toString().orEmpty()
            if (name == current.name) return@doAfterTextChanged
            val updated = current.copy(name = name)
            workout = updated
            WorkoutRepository.update(this, updated)
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (binding.addStepOverlay.isVisible) {
                    closeAddStepMenu()
                } else {
                    saveAndFinish()
                }
            }
        })

        render()
    }

    // region rendering

    private fun render() {
        val current = workout ?: return
        accent = Palette.colorOf(current.color)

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
        binding.swatchButton.background = Shapes.rounded(accent, 11f, 2f, STROKE_COLOR)
        binding.saveButton.background = Shapes.rounded(accent, 16f)

        adapter.submit(current.intervals)
        binding.emptyState.isVisible = current.intervals.isEmpty()
    }

    private fun updateMeta() {
        val current = workout ?: return
        binding.metaText.text = getString(
            R.string.intervals_meta,
            current.intervals.size,
            TimeFormat.clock(current.totalSeconds)
        )
    }

    private fun update(transform: (Workout) -> Workout) {
        val current = workout ?: return
        val updated = transform(current)
        if (updated == current) return
        workout = updated
        WorkoutRepository.update(this, updated)
        render()
    }

    // endregion

    // region steps

    private fun addStep(type: IntervalType, at: Int? = null) {
        val current = workout ?: return
        val position = at ?: current.intervals.size
        val step = Interval(
            type = type,
            durationSeconds = Interval.DEFAULT_DURATION_SECONDS
        )
        update { it.insertInterval(position, step) }
        binding.intervalList.post { binding.intervalList.scrollToPosition(position) }
    }

    private fun addWorkAndRest() {
        val current = workout ?: return
        val at = current.intervals.size
        val work = Interval(
            type = IntervalType.WORKOUT,
            durationSeconds = lastDurations[IntervalType.WORKOUT] ?: Interval.DEFAULT_DURATION_SECONDS
        )
        val rest = Interval(
            type = IntervalType.REST,
            durationSeconds = lastDurations[IntervalType.REST] ?: Interval.DEFAULT_DURATION_SECONDS
        )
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
        val nameField = view.findViewById<EditText>(R.id.sheetName)
        nameField.setText(interval.description)
        nameField.background = Shapes.rounded(FIELD_COLOR, 12f, 1f, accent)

        var selected = interval.type
        val options = listOf(
            Triple(R.id.sheetTypePrepare, IntervalType.PREPARE, R.id.sheetCheckPrepare),
            Triple(R.id.sheetTypeWork, IntervalType.WORKOUT, R.id.sheetCheckWork),
            Triple(R.id.sheetTypeRest, IntervalType.REST, R.id.sheetCheckRest)
        )

        fun paintOptions() {
            options.forEach { (rowId, type, checkId) ->
                val row = view.findViewById<View>(rowId)
                val selectedRow = type == selected
                row.background = Shapes.rounded(
                    POPUP_COLOR,
                    12f,
                    if (selectedRow) 1.5f else 1f,
                    if (selectedRow) accent else UNSELECTED_STROKE
                )
                val label = (row as ViewGroup).getChildAt(1) as TextView
                label.setTextColor(if (selectedRow) Color.WHITE else Palette.text(type))
                view.findViewById<View>(checkId).isVisible = selectedRow
                row.setOnClickListener {
                    selected = type
                    paintOptions()
                }
            }
        }
        paintOptions()

        view.findViewById<View>(R.id.sheetCancel).setOnClickListener {
            sheetPopup?.dismiss()
        }
        view.findViewById<View>(R.id.sheetDone).apply {
            background = Shapes.rounded(accent, 16f)
            setOnClickListener {
                sheetPopup?.dismiss()
                val name = nameField.text?.toString()?.trim().orEmpty()
                update { workout ->
                    workout.withInterval(index) { step ->
                        step.copy(description = name, type = selected)
                    }
                }
            }
        }

        binding.editScrim.isVisible = true
        sheetPopup = Popups.show(
            anchor = anchor,
            content = view,
            widthDp = 350,
            gravity = Gravity.START
        ) {
            sheetPopup = null
            binding.editScrim.isVisible = false
        }
    }

    private fun showStepMenu(index: Int, anchor: View) {
        val current = workout ?: return
        val interval = current.intervals.getOrNull(index) ?: return
        val type = interval.type

        val view = layoutInflater.inflate(R.layout.popup_step_menu, null)
        view.background = Shapes.rounded(Palette.base(type), 14f, 1f, Palette.stroke(type))
        val tint = Color.parseColor("#FBE9F1")
        (view as ViewGroup).let { group ->
            for (childIndex in 0 until group.childCount) {
                val row = group.getChildAt(childIndex) as ViewGroup
                (row.getChildAt(0) as? ImageView)?.setColorFilter(tint)
            }
        }

        var popup: PopupWindow? = null
        view.findViewById<View>(R.id.menuAddAbove).setOnClickListener {
            popup?.dismiss()
            addStep(IntervalType.WORKOUT, index)
        }
        view.findViewById<View>(R.id.menuAddBelow).setOnClickListener {
            popup?.dismiss()
            addStep(IntervalType.WORKOUT, index + 1)
        }
        view.findViewById<View>(R.id.menuDuplicate).setOnClickListener {
            popup?.dismiss()
            update { it.insertInterval(index + 1, interval.copyWithNewId()) }
        }
        view.findViewById<View>(R.id.menuDelete).setOnClickListener {
            popup?.dismiss()
            update { it.removeInterval(index) }
        }

        popup = Popups.show(anchor, view, 236, Gravity.END)
    }

    private fun showColorPicker() {
        val current = workout ?: return
        val view = layoutInflater.inflate(R.layout.popup_color_picker, null)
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

        cellIds.forEachIndexed { index, cellId ->
            val color = Palette.swatches[index]
            val cell = view.findViewById<View>(cellId)
            val selectedSwatch = color == selectedColor
            cell.background = Shapes.rounded(
                color,
                11f,
                if (selectedSwatch) 2f else 0f,
                SWATCH_SELECTED_STROKE
            )
            view.findViewById<View>(checkIds[index]).isVisible = selectedSwatch
            cell.setOnClickListener {
                pickerPopup?.dismiss()
                update { it.copy(color = Palette.hex(color)) }
            }
        }

        binding.editScrim.isVisible = true
        pickerPopup = Popups.show(
            anchor = binding.swatchButton,
            content = view,
            widthDp = 224,
            gravity = Gravity.END
        ) {
            pickerPopup = null
            binding.editScrim.isVisible = false
        }
    }

    // endregion

    // region add-step overlay

    private fun openAddStepMenu() {
        binding.addStepOverlay.isVisible = true
        binding.addIntervalButton.isVisible = false
    }

    private fun closeAddStepMenu() {
        binding.addStepOverlay.isVisible = false
        binding.addIntervalButton.isVisible = true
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
                WorkoutRepository.update(this@EditWorkoutActivity, updated)
                updateMeta()
                return true
            }

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) = Unit

            override fun clearView(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder
            ) {
                super.clearView(recyclerView, viewHolder)
                binding.intervalList.post { render() }
            }
        }
        touchHelper = ItemTouchHelper(callback)
        touchHelper.attachToRecyclerView(binding.intervalList)
    }

    // endregion

    private fun saveAndFinish() {
        val current = workout ?: run {
            finish()
            return
        }
        val name = binding.nameField.text?.toString()?.trim().orEmpty()
            .ifBlank { getString(R.string.new_workout_default) }
        if (name != current.name) {
            val updated = current.copy(name = name)
            workout = updated
            WorkoutRepository.update(this, updated)
        }
        finish()
    }

    companion object {
        private const val EXTRA_WORKOUT_ID = "com.example.intervalworkoutapp.extra.WORKOUT_ID"
        private const val MIN_STEP_SECONDS = 15
        private const val MAX_STEP_SECONDS = 3600

        private const val STROKE_COLOR = 0xFFC68AAC.toInt()
        private const val SWATCH_SELECTED_STROKE = 0xFFFBE9F1.toInt()
        private const val UNSELECTED_STROKE = 0x99C68AAC.toInt()
        private const val FIELD_COLOR = 0xFF2A1420.toInt()
        private const val POPUP_COLOR = 0xFF241320.toInt()

        fun intent(context: Context, workoutId: String): Intent =
            Intent(context, EditWorkoutActivity::class.java)
                .putExtra(EXTRA_WORKOUT_ID, workoutId)
    }
}
