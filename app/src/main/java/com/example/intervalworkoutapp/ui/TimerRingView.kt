package com.example.intervalworkoutapp.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.RadialGradient
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View

/**
 * Circular countdown: a filled disc, a dim track under the progress arc, the
 * segmented step ring inside it, and the arc that fills clockwise as the
 * current step runs.
 */
class TimerRingView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val density = resources.displayMetrics.density
    private val strokeWidth = 14f * density
    private val trackInset = 15f * density
    /** The middle fill reaches the inner edge of the outer ring, with no ground showing between. */
    private val discInset = trackInset + strokeWidth / 2f
    private val segmentInset = 28.5f * density
    private val segmentStroke = 9f * density
    /** Leaves a hairline between neighbouring step segments so each one reads on its own. */
    private val segmentGapDegrees = 2f

    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = this@TimerRingView.strokeWidth
        strokeCap = Paint.Cap.BUTT
    }
    private val segmentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = this@TimerRingView.segmentStroke
        strokeCap = Paint.Cap.BUTT
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val ringShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val arcBounds = RectF()
    private val discBounds = RectF()
    private val segmentBounds = RectF()

    private var progressColor = Color.WHITE
    private var trackColor = Color.DKGRAY
    private var discColor = Color.BLACK
    private var progress = 1f
    private var segmentColors: IntArray = IntArray(0)
    private var ringShadowColor = Color.TRANSPARENT
    private var ringShadowShader: RadialGradient? = null

    fun setColors(progress: Int, track: Int, disc: Int) {
        progressColor = progress
        trackColor = track
        discColor = disc
        invalidate()
    }

    /** One colour per step, in order; an empty array hides the step ring. */
    fun setSteps(colors: IntArray) {
        segmentColors = colors
        invalidate()
    }

    /** A soft halo that starts at the outer ring's edge and fades away from it. */
    fun setRingShadow(color: Int) {
        if (ringShadowColor == color) return
        ringShadowColor = color
        ringShadowShader = null
        invalidate()
    }

    /** Fraction of the current step already run, 0..1. */
    fun setProgress(value: Float) {
        progress = value.coerceIn(0f, 1f)
        invalidate()
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        super.onSizeChanged(width, height, oldWidth, oldHeight)
        arcBounds.set(
            trackInset,
            trackInset,
            width - trackInset,
            height - trackInset
        )
        discBounds.set(
            discInset,
            discInset,
            width - discInset,
            height - discInset
        )
        segmentBounds.set(
            segmentInset,
            segmentInset,
            width - segmentInset,
            height - segmentInset
        )
        ringShadowShader = null
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        if (Color.alpha(ringShadowColor) > 0) drawRingShadow(canvas)

        fillPaint.color = discColor
        canvas.drawOval(discBounds, fillPaint)

        arcPaint.color = trackColor
        canvas.drawOval(arcBounds, arcPaint)

        val segments = segmentColors.size
        if (segments > 0) {
            val sweep = 360f / segments
            // Half the gap on each side keeps the segments centred on their share of the ring.
            val gap = if (segments > 1) segmentGapDegrees else 0f
            val segmentSweep = (sweep - gap).coerceAtLeast(1f)
            for (index in 0 until segments) {
                segmentPaint.color = segmentColors[index]
                canvas.drawArc(
                    segmentBounds,
                    -90f + index * sweep + gap / 2f,
                    segmentSweep,
                    false,
                    segmentPaint
                )
            }
        }

        if (progress > 0.001f) {
            arcPaint.color = progressColor
            canvas.drawArc(arcBounds, -90f, 360f * progress, false, arcPaint)
        }
    }

    /**
     * Halo behind the ring: transparent in the middle, at full shadow colour on the outer
     * ring's edge, then fading out over a short distance. The ring and disc cover the inner
     * part, so only the band outside the biggest ring shows.
     */
    private fun drawRingShadow(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val radius = width / 2f - RING_SHADOW_EDGE_DP * density
        val reach = radius + RING_SHADOW_SPREAD_DP * density
        if (radius <= 0f) return
        val shader = ringShadowShader ?: run {
            val edge = radius / reach
            val shadowAlpha = Color.alpha(ringShadowColor)
            val colors = IntArray(RING_SHADOW_FADE_STOPS + 2)
            val positions = FloatArray(RING_SHADOW_FADE_STOPS + 2)
            colors[0] = Color.TRANSPARENT
            positions[0] = 0f
            colors[1] = ringShadowColor
            positions[1] = edge
            // Ease the outside fade: alpha falls on a curve and reaches zero with a flat
            // slope, so the halo dissolves instead of ending on a faint ring.
            for (step in 1..RING_SHADOW_FADE_STOPS) {
                val t = step / RING_SHADOW_FADE_STOPS.toFloat()
                val alpha = (shadowAlpha * (1f - t) * (1f - t)).toInt()
                colors[step + 1] = (ringShadowColor and 0x00FFFFFF) or (alpha shl 24)
                positions[step + 1] = edge + (1f - edge) * t
            }
            RadialGradient(cx, cy, reach, colors, positions, Shader.TileMode.CLAMP)
                .also { ringShadowShader = it }
        }
        ringShadowPaint.shader = shader
        canvas.drawCircle(cx, cy, reach, ringShadowPaint)
    }

    private companion object {
        /** The biggest ring's outer edge sits 8 dp inside the 280 dp frame. */
        const val RING_SHADOW_EDGE_DP = 8f
        const val RING_SHADOW_SPREAD_DP = 18f
        const val RING_SHADOW_FADE_STOPS = 10
    }
}
