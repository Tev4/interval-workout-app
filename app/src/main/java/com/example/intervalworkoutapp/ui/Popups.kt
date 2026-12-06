package com.example.intervalworkoutapp.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.PopupWindow
import com.example.intervalworkoutapp.R
import kotlin.math.roundToInt

/** Small anchored cards. They open below the trigger and flip above when they would not fit. */
object Popups {

    fun show(
        anchor: View,
        content: View,
        widthDp: Int,
        gravity: Int = Gravity.START,
        dim: Boolean = false,
        onDismiss: (() -> Unit)? = null
    ): PopupWindow {
        val context = anchor.context
        val widthPx = dp(context, widthDp)
        content.measure(
            View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val heightPx = content.measuredHeight
        val location = IntArray(2)
        anchor.getLocationOnScreen(location)
        val screenHeight = context.resources.displayMetrics.heightPixels
        val gap = dp(context, 6)
        val spaceBelow = screenHeight - (location[1] + anchor.height)
        val spaceAbove = location[1]
        val offsetY = if (spaceBelow < heightPx + gap && spaceAbove > heightPx + gap) {
            -(heightPx + anchor.height + gap)
        } else {
            gap
        }

        val popup = PopupWindow(content, widthPx, heightPx, true)
        popup.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        popup.isOutsideTouchable = true
        popup.elevation = dp(context, 12).toFloat()

        val activity = context.findActivity()
        if (dim && activity != null) {
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            activity.window.setDimAmount(0.45f)
        }
        popup.setOnDismissListener {
            if (dim && activity != null) {
                activity.window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            }
            onDismiss?.invoke()
        }

        popup.showAsDropDown(anchor, 0, offsetY, gravity)
        return popup
    }

    /**
     * Opens [content] directly under [anchor], left edges lined up and [widthPx] wide,
     * flipping above the anchor when there is no room below. Used by the step sheet.
     */
    fun showBelow(
        anchor: View,
        content: View,
        widthPx: Int,
        gapDp: Int = 8,
        bottomLimitPx: Int = 0,
        onDismiss: (() -> Unit)? = null
    ): PopupWindow {
        val context = anchor.context
        content.measure(
            View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val heightPx = content.measuredHeight
        val location = IntArray(2)
        anchor.getLocationOnScreen(location)
        val metrics = context.resources.displayMetrics
        val bottomLimit = if (bottomLimitPx > 0) bottomLimitPx else metrics.heightPixels
        val gap = dp(context, gapDp)
        var x = location[0]
        var y = location[1] + anchor.height + gap
        if (y + heightPx > bottomLimit) {
            y = location[1] - gap - heightPx
        }
        x = x.coerceIn(0, (metrics.widthPixels - widthPx).coerceAtLeast(0))
        y = y.coerceIn(0, (bottomLimit - heightPx).coerceAtLeast(0))

        val popup = PopupWindow(content, widthPx, heightPx, true)
        popup.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        popup.isOutsideTouchable = true
        popup.elevation = dp(context, 12).toFloat()
        // The step sheet opens like the card menus: a short grow and a quicker fade out.
        popup.setAnimationStyle(R.style.Animation_IntervalWorkoutApp_PopupMenu)
        popup.setOnDismissListener { onDismiss?.invoke() }
        // An anchor inside another popup has a window token that cannot host a new window,
        // so attach to the activity's window whenever the anchor lives in this activity.
        val token = context.findActivity()?.window?.decorView ?: anchor.rootView
        popup.showAtLocation(token, Gravity.NO_GRAVITY, x, y)
        return popup
    }

    /**
     * Opens [content] under the bottom-right corner of [card], flipped above it when there is
     * no room below. Used by the card and step menus.
     */
    fun showAtCardBottomRight(
        card: View,
        content: View,
        widthDp: Int,
        bottomLimitPx: Int = 0,
        dim: Boolean = false,
        onDismiss: (() -> Unit)? = null
    ): PopupWindow {
        val context = card.context
        val widthPx = dp(context, widthDp)
        content.measure(
            View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val heightPx = content.measuredHeight
        val location = IntArray(2)
        card.getLocationOnScreen(location)
        val metrics = context.resources.displayMetrics
        val bottomLimit = if (bottomLimitPx > 0) bottomLimitPx else metrics.heightPixels
        val gap = dp(context, 6)
        val margin = dp(context, 8)

        var x = location[0] + card.width - widthPx
        var y = location[1] + card.height + gap
        if (y + heightPx > bottomLimit - margin) {
            val above = location[1] - gap - heightPx
            y = if (above >= margin) above else margin
        }
        x = x.coerceIn(margin, (metrics.widthPixels - widthPx - margin).coerceAtLeast(margin))
        y = y.coerceIn(margin, (bottomLimit - heightPx - margin).coerceAtLeast(margin))

        val popup = PopupWindow(content, widthPx, heightPx, true)
        popup.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        popup.isOutsideTouchable = true
        popup.elevation = dp(context, 12).toFloat()
        popup.setAnimationStyle(R.style.Animation_IntervalWorkoutApp_PopupMenu)

        val activity = context.findActivity()
        if (dim && activity != null) {
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            activity.window.setDimAmount(0.45f)
        }
        popup.setOnDismissListener {
            if (dim && activity != null) {
                activity.window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            }
            onDismiss?.invoke()
        }

        popup.showAtLocation(card.rootView, Gravity.NO_GRAVITY, x, y)
        return popup
    }

    fun dp(context: Context, value: Int): Int =
        (value * context.resources.displayMetrics.density).roundToInt()

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
