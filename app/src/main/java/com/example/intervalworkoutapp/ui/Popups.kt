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

    fun dp(context: Context, value: Int): Int =
        (value * context.resources.displayMetrics.density).roundToInt()

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
