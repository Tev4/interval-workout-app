package com.example.intervalworkoutapp

import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.ImageView
import android.widget.PopupWindow
import android.widget.TextView
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.intervalworkoutapp.data.WorkoutRepository
import com.example.intervalworkoutapp.databinding.ActivityMainBinding
import com.example.intervalworkoutapp.home.WorkoutAdapter
import com.example.intervalworkoutapp.model.Workout
import com.example.intervalworkoutapp.ui.CardFade
import com.example.intervalworkoutapp.ui.CardLift
import com.example.intervalworkoutapp.ui.ConfirmDialog
import com.example.intervalworkoutapp.ui.Palette
import com.example.intervalworkoutapp.ui.Popups
import com.example.intervalworkoutapp.ui.RotationFade
import com.example.intervalworkoutapp.ui.Cue
import com.example.intervalworkoutapp.ui.RubberBandOverScroll
import com.example.intervalworkoutapp.ui.Shapes
import com.example.intervalworkoutapp.ui.Sounds
import com.example.intervalworkoutapp.ui.addGridSpacing

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var touchHelper: ItemTouchHelper
    private var cardsAnimated = false

    private val adapter = WorkoutAdapter(
        onOpen = { workout ->
            Sounds.play(this, Cue.CLICK)
            startActivity(EditWorkoutActivity.intent(this, workout.id))
        },
        onPlay = { workout ->
            Sounds.play(this, Cue.CLICK)
            startActivity(PlayWorkoutActivity.intent(this, workout.id))
        },
        onMenu = { workout, anchor, cardColor ->
            Sounds.play(this, Cue.CLICK)
            showWorkoutMenu(workout, anchor, cardColor)
        },
        onDragStart = { holder -> touchHelper.startDrag(holder) }
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        Sounds.warm(this)
        if (savedInstanceState != null) {
            // A turn must not replay the opening animation under the cross-fade.
            cardsAnimated = savedInstanceState.getBoolean(KEY_CARDS_ANIMATED)
            RotationFade.fadeIn(this)
        } else {
            RotationFade.discard()
        }

        val footerPadTop = binding.footerBar.paddingTop
        val footerPadBottom = binding.footerBar.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.statusBarScrim.layoutParams.height = bars.top
            binding.statusBarScrim.requestLayout()
            // The footer paints behind the navigation bar, exactly like the edit screen's Save
            // band, so the surface reaches the bottom edge.
            binding.content.setPadding(bars.left, bars.top, bars.right, 0)
            binding.footerBar.setPadding(
                binding.footerBar.paddingLeft,
                footerPadTop,
                binding.footerBar.paddingRight,
                bars.bottom + footerPadBottom
            )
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
        RubberBandOverScroll.attach(binding.workoutList)
        CardFade.attach(binding.workoutList)
        setUpDragAndDrop()
        binding.newWorkoutButton.background = Shapes.rounded(
            Palette.homeSurface,
            16f,
            1f,
            Palette.homeHairline
        )
        binding.newWorkoutButton.setOnClickListener {
            Sounds.play(this, Cue.NEW_WORKOUT)
            createWorkout()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_CARDS_ANIMATED, cardsAnimated)
        RotationFade.capture(this)
    }

    override fun onResume() {
        super.onResume()
        refresh()
        // The cards rise into place once, when the app opens.
        if (!cardsAnimated) {
            cardsAnimated = true
            binding.workoutList.post { animateCardsIn() }
        }
    }

    /** Each card fades up into place, one after the other. */
    private fun animateCardsIn() {
        val list = binding.workoutList
        val offset = resources.displayMetrics.density * CARD_RISE_DP
        for (index in 0 until list.childCount) {
            val card = list.getChildAt(index) ?: continue
            card.alpha = 0f
            card.translationY = offset
            card.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(index * CARD_STAGGER_MS)
                .setDuration(CARD_ENTER_MS)
                .setInterpolator(DecelerateInterpolator(1.6f))
                .start()
        }
    }

    /** The six-dot handle reorders the list; the new order is saved when the card is dropped. */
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
                if (from == to) return false
                WorkoutRepository.move(from, to)
                adapter.move(from, to)
                return true
            }

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) = Unit

            override fun onSelectedChanged(viewHolder: RecyclerView.ViewHolder?, actionState: Int) {
                super.onSelectedChanged(viewHolder, actionState)
                if (actionState == ItemTouchHelper.ACTION_STATE_DRAG) {
                    RubberBandOverScroll.hold(binding.workoutList)
                }
            }

            override fun clearView(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder
            ) {
                super.clearView(recyclerView, viewHolder)
                RubberBandOverScroll.release(binding.workoutList)
                WorkoutRepository.save(this@MainActivity)
                // Cards take their colours from their position, so repaint the new order.
                binding.workoutList.post { refresh() }
            }
        }
        touchHelper = ItemTouchHelper(callback)
        touchHelper.attachToRecyclerView(binding.workoutList)
    }

    private fun refresh() {
        val workouts = WorkoutRepository.all(this)
        adapter.submit(workouts)
        binding.emptyState.isVisible = workouts.isEmpty()
        binding.workoutList.isVisible = workouts.isNotEmpty()
        binding.workoutList.post { CardFade.update(binding.workoutList) }
    }

    private fun createWorkout() {
        val color = Palette.swatches[WorkoutRepository.all(this).size % Palette.swatches.size]
        // Nothing is stored yet: the workout only exists once the editor's Save is pressed.
        startActivity(
            EditWorkoutActivity.newWorkoutIntent(this, nextDefaultName(), Palette.hex(color))
        )
    }

    /** The list ends where the footer begins; popups must not grow over the footer. */
    private fun listBottomLimit(): Int {
        val location = IntArray(2)
        binding.workoutList.getLocationOnScreen(location)
        return location[1] + binding.workoutList.height
    }

    /** "New workout", then "New workout 2", "New workout 3", ... without reusing a name. */
    private fun nextDefaultName(): String {
        val base = getString(R.string.new_workout_default)
        val names = WorkoutRepository.all(this).mapTo(mutableSetOf()) { it.name }
        val numbered = Regex("^" + Regex.escape(base) + "( \\d+)?$")
        val existing = names.count { numbered.matches(it) }
        if (existing == 0) return base
        var number = existing + 1
        while (names.contains("$base $number")) number++
        return "$base $number"
    }

    private fun showWorkoutMenu(workout: Workout, anchor: View, cardColor: Int) {
        val view = layoutInflater.inflate(R.layout.popup_home_menu, null)
        // Follow the workout card's colour so the menu matches the workout it acts on.
        view.background = Shapes.rounded(cardColor, 14f)
        val tint = Palette.cardText(cardColor)
        val rows = view as ViewGroup
        for (index in 0 until rows.childCount) {
            val child = rows.getChildAt(index) as ViewGroup
            val colour = if (index == rows.childCount - 1) Color.WHITE else tint
            (child.getChildAt(0) as? ImageView)?.setColorFilter(colour)
            (child.getChildAt(1) as? TextView)?.setTextColor(colour)
        }
        var popup: PopupWindow? = null

        view.findViewById<View>(R.id.menuEdit).setOnClickListener {
            Sounds.play(this, Cue.CLICK)
            popup?.dismiss()
            startActivity(EditWorkoutActivity.intent(this, workout.id))
        }
        view.findViewById<View>(R.id.menuDuplicate).setOnClickListener {
            Sounds.play(this, Cue.CLICK)
            popup?.dismiss()
            WorkoutRepository.duplicate(this, workout.id)
            refresh()
        }
        // A prompt carries its own cue, so the row itself stays silent for Delete.
        view.findViewById<View>(R.id.menuDelete).setOnClickListener {
            popup?.dismiss()
            confirmDelete(workout)
        }

        // The scrim dims the blurred list once; the active card stays sharp above it.
        CardLift.show(binding.root, binding.content, anchor, ContextCompat.getColor(this, R.color.scrim))
        popup = Popups.showAtCardBottomRight(anchor, view, 180, listBottomLimit()) {
            CardLift.hide(binding.root, binding.content)
        }
    }

    private companion object {
        const val KEY_CARDS_ANIMATED = "com.example.intervalworkoutapp.CARDS_ANIMATED"
        const val CARD_RISE_DP = 18f
        const val CARD_ENTER_MS = 260L
        const val CARD_STAGGER_MS = 40L
    }

    private fun confirmDelete(workout: Workout) {
        Sounds.play(this, Cue.PROMPT)
        ConfirmDialog.show(
            context = this,
            message = getString(R.string.delete_workout_message),
            confirmLabel = getString(R.string.delete),
            cancelLabel = getString(R.string.cancel)
        ) {
            Sounds.play(this, Cue.CONFIRM_DESTRUCTIVE)
            WorkoutRepository.delete(this, workout.id)
            refresh()
        }
    }
}
