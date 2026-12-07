package com.example.intervalworkoutapp.edit

import android.content.Context
import android.content.res.ColorStateList
import android.text.Editable
import android.text.TextWatcher
import android.content.res.Configuration
import android.animation.ValueAnimator
import android.graphics.PointF
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.example.intervalworkoutapp.databinding.ItemIntervalBinding
import com.example.intervalworkoutapp.model.Interval
import com.example.intervalworkoutapp.model.IntervalType
import com.example.intervalworkoutapp.ui.Cue
import com.example.intervalworkoutapp.ui.Palette
import com.example.intervalworkoutapp.ui.Shapes
import com.example.intervalworkoutapp.ui.Sounds
import com.example.intervalworkoutapp.util.TimeFormat
import kotlin.math.roundToInt

class IntervalAdapter(private val listener: Listener) :
    RecyclerView.Adapter<IntervalAdapter.Holder>() {

    interface Listener {
        fun onEditStep(index: Int, anchor: View)
        fun onStepMenu(index: Int, anchor: View)
        fun onDurationChanged(index: Int, seconds: Int)
        fun onDragStart(holder: RecyclerView.ViewHolder)
    }

    private val items = mutableListOf<Interval>()
    private val growOrder = mutableListOf<String>()
    private var growOrigin: PointF? = null

    /**
     * Grows [ids] out of [origin] (the add button) the next time they are bound,
     * in the order given, so a Work + Rest pair unfolds one after the other.
     */
    fun growFrom(origin: PointF, vararg ids: String) {
        growOrder.clear()
        growOrder.addAll(ids)
        growOrigin = PointF(origin.x, origin.y)
    }

    fun submit(intervals: List<Interval>) {
        items.clear()
        items.addAll(intervals)
        notifyDataSetChanged()
    }

    fun move(from: Int, to: Int) {
        if (from !in items.indices || to !in items.indices) return
        val item = items.removeAt(from)
        items.add(to, item)
        notifyItemMoved(from, to)
    }

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
        Holder(ItemIntervalBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val view = holder.itemView
        // Rows are recycled, so clear a grow that was interrupted before rebinding.
        view.animate().cancel()
        view.scaleX = 1f
        view.scaleY = 1f
        view.translationX = 0f
        view.translationY = 0f
        view.alpha = 1f
        view.visibility = View.VISIBLE
        val item = items[position]
        holder.bind(item, position)
        val order = growOrder.indexOf(item.id)
        if (order >= 0) {
            growOrder.remove(item.id)
            // Hidden before the row is drawn, so it cannot flash at its landing spot
            // for a frame before the grow starts from the add button.
            if (growOrigin != null) view.visibility = View.INVISIBLE
            grow(view, order)
        }
    }

    /** Unfolds [view] from the add button towards its slot, expanding up and to the left. */
    private fun grow(view: View, order: Int) {
        val origin = growOrigin ?: return
        view.post {
            if (view.parent == null) return@post
            if (view.height == 0) {
                view.alpha = 1f
                view.visibility = View.VISIBLE
                return@post
            }
            val location = IntArray(2)
            view.getLocationOnScreen(location)
            view.pivotX = view.width.toFloat()
            view.pivotY = view.height.toFloat()
            view.scaleX = GROW_SCALE
            view.scaleY = GROW_SCALE
            view.translationX = origin.x - (location[0] + view.width)
            view.translationY = origin.y - (location[1] + view.height)
            view.alpha = 0f
            view.visibility = View.VISIBLE
            view.animate()
                .scaleX(1f)
                .scaleY(1f)
                .translationX(0f)
                .translationY(0f)
                .alpha(1f)
                .setStartDelay(order * GROW_STAGGER)
                .setDuration(GROW_DURATION)
                .setInterpolator(DecelerateInterpolator(1.6f))
                .start()
        }
    }

    inner class Holder(private val binding: ItemIntervalBinding) :
        RecyclerView.ViewHolder(binding.root) {

        /** Digits typed so far, so each keypress shifts into minutes and seconds. */
                private var typedDigits = ""
        private var formatting = false
        /** Which column the finger went down in; that button fires when it lifts. */
        private var columnAction: (() -> Unit)? = null

        init {
            // The number keypad has no colon, so the field keeps one as MM:SS while typing.
            binding.durationText.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit

                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    if (formatting) return
                    val field = binding.durationText
                    if (!field.hasFocus()) return
                    val inserted = s?.subSequence(start, start + count)?.toString().orEmpty()
                        .filter { it.isDigit() }
                    typedDigits = when {
                        // A replacement, as when a tap has selected the whole time.
                        count > 0 && before > 0 -> inserted.take(MAX_TYPED_DIGITS)
                        count > 0 -> (typedDigits + inserted).take(MAX_TYPED_DIGITS)
                        before > 0 -> typedDigits.dropLast(before)
                        else -> typedDigits
                    }
                }

                override fun afterTextChanged(editable: Editable?) {
                    val field = binding.durationText
                    if (!field.hasFocus()) return
                    val typed = typedDigits.ifEmpty { "0" }.toIntOrNull() ?: 0
                    val total = (typed / 100 * 60 + typed % 100).coerceAtMost(MAX_TYPED_SECONDS)
                    val formatted = TimeFormat.minutesSeconds(total)
                    if (field.text.toString() != formatted) {
                        formatting = true
                        field.setText(formatted)
                        field.setSelection(formatted.length)
                        formatting = false
                    }
                }
            })
            // A short dip on the +/- buttons, like the play screen's controls. The white flash
            // itself is driven from the duration change, so it can't fire twice for one tap.
            pressDip(binding.decreaseButton, roundLeft = true)
            pressDip(binding.increaseButton, roundLeft = false)
        }

        /**
         * Press feedback for a +/- button: the icon dips slightly while a finger is on it. The
         * flash layer only rounds its outer corners, so it fills the stepper's rounded end cap
         * instead of showing square corners of the stepper inside it.
         */
        private fun pressDip(view: View, roundLeft: Boolean) {
            val radius = FLASH_RADIUS_DP
            view.background = Shapes.roundedCorners(
                0xFFFFFFFF.toInt(),
                if (roundLeft) radius else 0f,
                if (roundLeft) 0f else radius,
                if (roundLeft) 0f else radius,
                if (roundLeft) radius else 0f
            ).apply { alpha = 0 }

            view.setOnTouchListener { v, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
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

        private var flashAnimator: ValueAnimator? = null

        /**
         * Flashes this row's +/- button. Called after a duration change has rebound the list, so
         * the flash runs on the button that is actually on screen.
         */
        fun flashStepButton(increase: Boolean) {
            val view = if (increase) binding.increaseButton else binding.decreaseButton
            val flash = view.background as? GradientDrawable ?: return
            flashAnimator?.cancel()
            flash.alpha = FLASH_ALPHA
            flashAnimator = ValueAnimator.ofInt(FLASH_ALPHA, 0).apply {
                duration = FLASH_OUT_MS
                interpolator = DecelerateInterpolator()
                addUpdateListener { flash.alpha = it.animatedValue as Int }
                start()
            }
        }

        fun bind(interval: Interval, position: Int) {
            val context = binding.root.context
            val type = interval.type

            binding.root.background = Shapes.rounded(
                Palette.base(type),
                12f,
                1f,
                Palette.stroke(type)
            )
            val landscape =
                binding.root.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            binding.stepNumber.isVisible = landscape
            binding.stepNumber.text = (position + 1).toString()
            binding.stepName.text = interval.description.ifBlank {
                context.getString(type.labelRes)
            }

            binding.typeIcon.setImageResource(type.iconRes)
            binding.typeIcon.imageTintList = ColorStateList.valueOf(Palette.text(type))
            val iconDp = when (type) {
                IntervalType.PREPARE, IntervalType.REST -> 14
                IntervalType.WORKOUT -> 16
            }
            val iconPx = (iconDp * context.resources.displayMetrics.density).roundToInt()
            binding.typeIcon.layoutParams = binding.typeIcon.layoutParams.apply {
                width = iconPx
                height = iconPx
            }
            binding.dragHandle.setColorFilter(Palette.text(type))
            binding.intervalMenuButton.setColorFilter(Palette.text(type))
            binding.typeLabel.text = context.getString(type.labelRes)
            binding.typeLabel.setTextColor(Palette.text(type))

            binding.stepper.background = Shapes.rounded(
                Palette.stepper(type),
                10f,
                1f,
                0x73FFFFFF
            )
            binding.durationText.setText(TimeFormat.minutesSeconds(interval.durationSeconds))
            // Editing the time by hand: commit on Done or when the field loses focus.
            binding.durationText.setOnEditorActionListener { view, actionId, _ ->
                // Done on the keyboard, and Enter, both finish the edit.
                if (actionId == EditorInfo.IME_ACTION_DONE || actionId == EditorInfo.IME_NULL) {
                    commitTypedDuration()
                    view.clearFocus()
                    val keyboard = view.context
                        .getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                    keyboard?.hideSoftInputFromWindow(view.windowToken, 0)
                    true
                } else {
                    false
                }
            }
            binding.durationText.setOnFocusChangeListener { _, hasFocus ->
                if (hasFocus) {
                    typedDigits = binding.durationText.text.toString()
                        .filter { it.isDigit() }
                        .take(MAX_TYPED_DIGITS)
                } else {
                    commitTypedDuration()
                }
            }
            // A tap selects the whole time so typing replaces it.
            binding.durationText.setOnClickListener {
                Sounds.play(binding.root.context, Cue.CLICK)
                binding.durationText.selectAll()
            }

            binding.decreaseButton.setOnClickListener { changeDuration(increase = false) }
            binding.increaseButton.setOnClickListener { changeDuration(increase = true) }
            binding.nameBlock.setOnClickListener {
                Sounds.play(binding.root.context, Cue.CLICK)
                listener.onEditStep(position, binding.root)
            }
            binding.intervalMenuButton.setOnClickListener { openStepMenu(position) }
            // Dragging starts anywhere in the handle's column, so the whole height of the card
            // above and below the dots can be grab. The stepper's - and + and the menu answer
            // over their own columns the same way, above and below the icon.
            binding.root.setOnTouchListener { _, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        columnAction = null
                        when {
                            event.x <= binding.dragHandle.right -> {
                                listener.onDragStart(this)
                                false
                            }

                            event.x >= binding.intervalMenuButton.left -> {
                                columnAction = { openStepMenu(position) }
                                true
                            }

                            event.x >= leftInCard(binding.increaseButton) -> {
                                columnAction = { changeDuration(increase = true) }
                                true
                            }

                            // The time column opens the field for typing, like a tap on it does.
                            event.x >= leftInCard(binding.durationText) -> {
                                columnAction = { openDurationField() }
                                true
                            }

                            event.x >= leftInCard(binding.decreaseButton) -> {
                                columnAction = { changeDuration(increase = false) }
                                true
                            }

                            else -> false
                        }
                    }

                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        val action = columnAction
                        columnAction = null
                        if (action == null) {
                            false
                        } else {
                            if (event.actionMasked == MotionEvent.ACTION_UP) action()
                            true
                        }
                    }

                    else -> columnAction != null
                }
            }
        }

        /**
         * A view's left edge in the card's coordinates: the stepper's buttons sit inside it, so
         * their own left is measured from the stepper, not from the card the finger touches.
         */
        private fun leftInCard(view: View): Int {
            val point = IntArray(2)
            view.getLocationOnScreen(point)
            val card = IntArray(2)
            binding.root.getLocationOnScreen(card)
            return point[0] - card[0]
        }

        /** Steps the time by a second; a column press fires this the same as the icon does. */
        private fun changeDuration(increase: Boolean) {
            Sounds.play(binding.root.context, Cue.CLICK)
            val index = absoluteAdapterPosition
            finishTyping()
            val latest = items.getOrNull(index) ?: return
            listener.onDurationChanged(
                index,
                if (increase) {
                    latest.durationSeconds + STEP_SECONDS
                } else {
                    latest.durationSeconds - STEP_SECONDS
                }
            )
        }

        /** Puts the caret in the time field and opens the keypad, as a tap inside it does. */
        private fun openDurationField() {
            Sounds.play(binding.root.context, Cue.CLICK)
            val field = binding.durationText
            field.requestFocus()
            field.selectAll()
            val keyboard = field.context
                .getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            keyboard?.showSoftInput(field, InputMethodManager.SHOW_IMPLICIT)
        }

        private fun openStepMenu(position: Int) {
            Sounds.play(binding.root.context, Cue.CLICK)
            listener.onStepMenu(position, binding.root)
        }

        /** Applies a time typed into the field, so a step builds on it, and closes the keyboard. */
        private fun finishTyping() {
            val field = binding.durationText
            if (!field.hasFocus()) return
            field.clearFocus()
            val keyboard = field.context
                .getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            keyboard?.hideSoftInputFromWindow(field.windowToken, 0)
        }

        /** Applies a typed m:ss time, or restores the shown time when it cannot be read. */
        private fun commitTypedDuration() {
            val index = absoluteAdapterPosition
            val interval = items.getOrNull(index) ?: return
            val seconds = parseDuration(binding.durationText.text.toString())
            if (seconds == null || seconds == interval.durationSeconds) {
                binding.durationText.setText(TimeFormat.minutesSeconds(interval.durationSeconds))
            } else {
                listener.onDurationChanged(index, seconds)
            }
        }
    }

    /** Reads "1:30" as ninety seconds; a bare number counts as seconds. */
    private fun parseDuration(raw: String): Int? {
        val text = raw.trim()
        if (text.isEmpty()) return null
        val parts = text.split(":")
        if (parts.size == 1) return text.toIntOrNull()
        if (parts.size != 2) return null
        val minutes = parts[0].toIntOrNull() ?: return null
        val seconds = parts[1].toIntOrNull() ?: return null
        return minutes * 60 + seconds
    }

    companion object {
        const val STEP_SECONDS = 1
        private const val MAX_TYPED_SECONDS = 99 * 60 + 59
        private const val MAX_TYPED_DIGITS = 4
        private const val GROW_SCALE = 0.35f
        private const val GROW_DURATION = 300L
        private const val GROW_STAGGER = 80L

        private const val PRESS_SCALE = 0.85f
        private const val PRESS_IN_MS = 90L
        private const val PRESS_OUT_MS = 160L

        private const val FLASH_ALPHA = 0x66
        private const val FLASH_RADIUS_DP = 10f
        private const val FLASH_OUT_MS = 320L
    }
}
