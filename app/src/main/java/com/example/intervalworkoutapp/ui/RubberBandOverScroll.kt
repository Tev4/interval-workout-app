package com.example.intervalworkoutapp.ui

import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.animation.DecelerateInterpolator
import kotlin.math.abs
import androidx.recyclerview.widget.RecyclerView

/**
 * Rubber-band overscroll: dragging past the first or last item pulls the list content with
 * resistance and it eases back on release. Android's own stretch is switched off on the list.
 *
 * Once a pull starts this listener owns the rest of the gesture. The pull begins at rest where
 * the edge is reached, so reaching the end mid-scroll never jumps to the maximum, and dragging
 * back unwinds the band first and then scrolls the list in the same motion.
 */
object RubberBandOverScroll {

    /** Lists that must ignore the band, e.g. while a card is being dragged. */
    private val held = java.util.WeakHashMap<RecyclerView, Unit>()

    fun attach(list: RecyclerView) {
        val wrapper = list.parent as? View ?: return
        list.overScrollMode = View.OVER_SCROLL_NEVER
        list.addOnItemTouchListener(BandTouchListener(list, wrapper))
    }

    /** Stops the band from claiming a gesture, so a drag keeps its own finger. */
    fun hold(list: RecyclerView) {
        held[list] = Unit
    }

    fun release(list: RecyclerView) {
        held.remove(list)
    }

    private class BandTouchListener(
        private val list: RecyclerView,
        private val wrapper: View
    ) : RecyclerView.SimpleOnItemTouchListener() {

        private val maxOffset = list.resources.displayMetrics.density * MAX_DP
        private val touchSlop =
            ViewConfiguration.get(list.context).scaledTouchSlop.toFloat()

        private var startY = 0f
        private var lastY = 0f
        private var tracking = false
        private var pulling = false
        private var offset = 0f
        /** +1 for a pull at the top, -1 for a pull at the end. */
        private var pullSign = 0f
        private var bandSettled = false

        override fun onInterceptTouchEvent(rv: RecyclerView, event: MotionEvent): Boolean {
            if (held.containsKey(list)) {
                tracking = false
                pulling = false
                return false
            }
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startY = event.rawY
                    lastY = event.rawY
                    tracking = event.pointerCount == 1
                    pulling = false
                    pullSign = 0f
                    bandSettled = false
                    wrapper.animate().cancel()
                    wrapper.translationY = 0f
                    offset = 0f
                }

                MotionEvent.ACTION_MOVE -> if (tracking && !pulling) {
                    val dy = event.rawY - startY
                    val beyond = when {
                        !list.canScrollVertically(-1) && dy > 0f -> dy > touchSlop
                        !list.canScrollVertically(1) && dy < 0f -> -dy > touchSlop
                        else -> false
                    }
                    if (beyond) {
                        // The drag up to this point already scrolled the list, so the band
                        // starts at rest instead of jumping to the accumulated distance.
                        pulling = true
                        pullSign = if (dy > 0f) 1f else -1f
                        offset = 0f
                        bandSettled = false
                        wrapper.translationY = 0f
                        lastY = event.rawY
                        return true
                    }
                }

                MotionEvent.ACTION_POINTER_DOWN -> tracking = false

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> tracking = false
            }
            return false
        }

        override fun onTouchEvent(rv: RecyclerView, event: MotionEvent) {
            if (!pulling || held.containsKey(list)) return
            when (event.actionMasked) {
                MotionEvent.ACTION_MOVE -> {
                    val delta = event.rawY - lastY
                    lastY = event.rawY
                    if (delta == 0f) return
                    if (bandSettled) {
                        // Band at rest: scroll, unless the list is already at the edge the finger
                        // is pulling from, in which case a fresh pull starts within this gesture.
                        val canScroll = if (delta > 0f) {
                            list.canScrollVertically(-1)
                        } else {
                            list.canScrollVertically(1)
                        }
                        if (canScroll) {
                            list.scrollBy(0, -delta.toInt())
                            return
                        }
                        bandSettled = false
                        pullSign = if (delta > 0f) 1f else -1f
                        offset = 0f
                    }
                    if (delta * pullSign >= 0f) {
                        // Outward: the band keeps following the finger, with less and less room
                        // as it approaches the limit, so it never freezes under the finger.
                        val drag = RESISTANCE / (1f + abs(offset) / maxOffset)
                        offset = (offset + delta * drag)
                            .coerceIn(-maxOffset * 6f, maxOffset * 6f)
                        wrapper.translationY = offset
                    } else {
                        // Reversed: the band tracks the finger back one-to-one; once it is back
                        // at the edge the same drag scrolls the list.
                        val next = offset + delta
                        if (next * pullSign > 0f) {
                            offset = next
                            wrapper.translationY = offset
                        } else {
                            offset = 0f
                            bandSettled = true
                            wrapper.translationY = 0f
                            list.scrollBy(0, -next.toInt())
                        }
                    }
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    pulling = false
                    settle()
                }
            }
        }

        private fun settle() {
            offset = 0f
            wrapper.animate().cancel()
            wrapper.animate()
                .translationY(0f)
                .setDuration(RETURN_MS)
                .setInterpolator(DecelerateInterpolator(1.8f))
                .start()
        }
    }

    /** Softness of the band: the pull halves its follow rate at this distance. */
    private const val MAX_DP = 80f
    private const val RESISTANCE = 0.5f
    private const val RETURN_MS = 220L
}
