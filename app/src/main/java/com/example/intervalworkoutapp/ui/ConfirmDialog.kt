package com.example.intervalworkoutapp.ui

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.example.intervalworkoutapp.R

/**
 * The design's generic "Are you sure?" prompt: a charcoal panel over the dimmed screen,
 * with a short warning line and a quiet outlined button beside a red destructive one.
 */
object ConfirmDialog {

    private const val PANEL = 0xFF1A1F24.toInt()
    private const val EDGE = 0xFF2A3138.toInt()
    private const val TITLE = 0xFFEAF0F2.toInt()
    private const val MUTED = 0xFF9AA6B0.toInt()
    private const val DANGER = 0xFFC24136.toInt()
    private const val ON_DANGER = 0xFFFFF3F2.toInt()
    private const val SCRIM = 0xFF0E1013.toInt()
    private const val SCRIM_ALPHA = 0.7f
    /** The widest a prompt gets; a phone-width screen lands exactly here. */
    private const val PROMPT_MAX_WIDTH_DP = 360

    /** Set the typeface once; the platform medium weight matches the design's 500/600 labels. */
    private val buttonFace: Typeface by lazy { Typeface.create("sans-serif-medium", Typeface.NORMAL) }

    fun show(
        context: Context,
        message: String,
        confirmLabel: String,
        cancelLabel: String,
        onDismiss: (() -> Unit)? = null,
        onConfirm: () -> Unit
    ) {
        val density = context.resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()
        fun sp(value: Float) = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP,
            value,
            context.resources.displayMetrics
        )

        val dialog = Dialog(context).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            setCancelable(true)
            setCanceledOnTouchOutside(true)
        }

        val title = TextView(context).apply {
            text = context.getString(R.string.confirm_title)
            setTextColor(TITLE)
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(20f))
            typeface = Typeface.DEFAULT_BOLD
        }

        val body = TextView(context).apply {
            text = message
            setTextColor(MUTED)
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(14f))
            setLineSpacing(0f, 1.5f)
            setPadding(0, dp(12), 0, 0)
        }

        fun button(label: String, filled: Boolean, onClick: () -> Unit): TextView =
            TextView(context).apply {
                text = label
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(16f))
                setTextColor(if (filled) ON_DANGER else TITLE)
                typeface = buttonFace
                setPadding(dp(18), 0, dp(18), 0)
                background = if (filled) {
                    Shapes.rounded(DANGER, 10f)
                } else {
                    Shapes.rounded(Color.TRANSPARENT, 10f, 1f, EDGE)
                }
                isClickable = true
                isFocusable = true
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    dp(44)
                )
                setOnClickListener { onClick() }
            }

        val cancel = button(cancelLabel, filled = false) { dialog.dismiss() }
        val confirm = button(confirmLabel, filled = true) {
            dialog.dismiss()
            onConfirm()
        }
        (cancel.layoutParams as LinearLayout.LayoutParams).rightMargin = dp(8)

        val actions = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            setPadding(0, dp(12), 0, 0)
            addView(cancel)
            addView(confirm)
        }

        val panel = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(24), dp(24), dp(24))
            background = Shapes.rounded(PANEL, 18f, 1f, EDGE)
            elevation = dp(20).toFloat()
            addView(title)
            addView(body)
            addView(actions)
        }

        val root = FrameLayout(context).apply {
            setPadding(dp(24), 0, dp(24), 0)
            addView(panel)
        }

        // Dim and blur from the activity side, so both ease in and out with the panel.
        val activity = context.findActivity()
        val decor = activity?.window?.decorView as? ViewGroup
        val content = activity?.findViewById<ViewGroup>(android.R.id.content)
        val scrim = if (activity != null && decor != null) {
            View(activity).apply {
                setBackgroundColor(SCRIM)
                alpha = 0f
            }.also {
                decor.addView(
                    it,
                    FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                )
            }
        } else {
            null
        }
        if (activity != null && content != null) {
            Blur.level(content, 0f)
            Blur.ramp(content, 0f, 1f) { t ->
                scrim?.alpha = t * SCRIM_ALPHA
                Blur.level(content, t)
            }
            dialog.setOnDismissListener {
                onDismiss?.invoke()
                Blur.ramp(content, 1f, 0f, onFrame = { t ->
                    scrim?.alpha = t * SCRIM_ALPHA
                    Blur.level(content, t)
                }, onEnd = {
                    (scrim?.parent as? ViewGroup)?.removeView(scrim)
                    Blur.clear(content)
                })
            }
        }

        if (activity == null || content == null) {
            dialog.setOnDismissListener { onDismiss?.invoke() }
        }

        dialog.setContentView(root)
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            // The animated activity scrim is the only dim: the window's own dim would stack on it.
            clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setDimAmount(0f)
            setGravity(Gravity.CENTER)
            setWindowAnimations(R.style.Animation_IntervalWorkoutApp_Dialog)
        }
        dialog.show()
        dialog.window?.apply {
            clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setDimAmount(0f)
        }
        // One prompt size on every screen: the portrait width, centred in landscape too, so the
        // panel never stretches across a wide screen.
        val metrics = context.resources.displayMetrics
        val maxWidthPx = (PROMPT_MAX_WIDTH_DP * metrics.density).toInt()
        dialog.window?.setLayout(
            minOf(metrics.widthPixels, maxWidthPx),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
