package com.example.intervalworkoutapp.ui

import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.recyclerview.widget.RecyclerView
import kotlin.math.abs

/**
 * Gentle rubber-band overscroll: dragging past the first or last item pulls the list content
 * with resistance and it eases back on release. The Android platform stretch stays off so a
 * quick drag never stretches-and-snaps.
 *
 * The pull translates the dedicated wrapper around the list, not the list itself, so the
 * RecyclerView's own touch coordinates, scroll offset and edge detection stay untouched.
 */
object RubberBandOverScroll {

    fun attach(list: RecyclerView) {
        val wrapper = list.parent as? View ?: return
        list.overScrollMode = View.OVER_SCROLL_NEVER
        list.addOnItemTouchListener(BandTouchListener(list, wrapper))
    }

    private class BandTouchListener(
        private val list: RecyclerView,
        private val wrapper: View
    ) : RecyclerView.SimpleOnItemTouchListener() {

        private val maxOffset = list.resources.displayMetrics.density * MAX_DP
        private var startY = 0f
        private var tracking = false
        private var offset = 0f

        override fun onInterceptTouchEvent(rv: RecyclerView, event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startY = event.rawY
                    tracking = event.pointerCount == 1
                    wrapper.animate().cancel()
                    wrapper.translationY = 0f
                    offset = 0f
                }

                MotionEvent.ACTION_MOVE -> if (tracking) {
                    val dy = event.rawY - startY
                    val atTop = !list.canScrollVertically(-1)
                    val atBottom = !list.canScrollVertically(1)
                    val beyond = when {
                        atTop && dy > 0f -> dy
                        atBottom && dy < 0f -> dy
                        else -> 0f
                    }
                    if (beyond != 0f) {
                        val sign = if (beyond > 0f) 1f else -1f
                        val eased = maxOffset * (1f - 1f / (1f + abs(beyond) * RESISTANCE / maxOffset))
                        offset = sign * eased
                        wrapper.translationY = offset
                    } else if (offset != 0f) {
                        settle()
                    }
                }

                MotionEvent.ACTION_POINTER_DOWN -> tracking = false

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    tracking = false
                    if (offset != 0f) settle()
                }
            }
            return false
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

    private const val MAX_DP = 56f
    private const val RESISTANCE = 0.9f
    private const val RETURN_MS = 220L
}
