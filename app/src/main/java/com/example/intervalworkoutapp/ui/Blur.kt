package com.example.intervalworkoutapp.ui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.graphics.RenderEffect
import android.graphics.Shader
import android.view.View
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.Interpolator
import java.util.WeakHashMap

/**
 * Blurs a view while a scrim dims it, and ramps both together so opening and closing a popup
 * eases the backdrop instead of snapping it.
 */
object Blur {

    const val MAX_RADIUS_DP = 6f
    const val OPEN_MS = 180L
    const val CLOSE_MS = 120L

    private val ramps = WeakHashMap<View, ValueAnimator>()

    fun apply(view: View, radiusDp: Float = MAX_RADIUS_DP) {
        val radiusPx = radiusDp * view.resources.displayMetrics.density
        view.setRenderEffect(
            RenderEffect.createBlurEffect(radiusPx, radiusPx, Shader.TileMode.CLAMP)
        )
    }

    /** Sets the blur to [fraction] of the full radius; zero clears it. */
    fun level(view: View, fraction: Float) {
        if (fraction <= 0.01f) {
            view.setRenderEffect(null)
        } else {
            apply(view, MAX_RADIUS_DP * fraction.coerceIn(0f, 1f))
        }
    }

    fun clear(view: View) {
        ramps.remove(view)?.cancel()
        view.setRenderEffect(null)
    }

    /**
     * Runs [onFrame] with values from [from] to [to], cancelling any ramp already running on
     * [key]. [onEnd] runs only when the ramp finishes, not when it is replaced.
     */
    fun ramp(
        key: View,
        from: Float,
        to: Float,
        duration: Long = if (to > from) OPEN_MS else CLOSE_MS,
        interpolator: Interpolator = if (to > from) DecelerateInterpolator() else AccelerateInterpolator(),
        onEnd: (() -> Unit)? = null,
        onFrame: (Float) -> Unit
    ) {
        ramps.remove(key)?.cancel()
        var cancelled = false
        val animator = ValueAnimator.ofFloat(from, to).apply {
            this.duration = duration
            this.interpolator = interpolator
            addUpdateListener { onFrame(it.animatedValue as Float) }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationCancel(animation: Animator) {
                    cancelled = true
                }

                override fun onAnimationEnd(animation: Animator) {
                    if (!cancelled) onEnd?.invoke()
                }
            })
        }
        ramps[key] = animator
        onFrame(from)
        animator.start()
    }
}
