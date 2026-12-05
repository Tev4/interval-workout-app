package com.example.intervalworkoutapp.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View

/**
 * Circular countdown: a filled disc, a thin track and a progress arc that
 * shrinks clockwise as the current step runs out.
 */
class TimerRingView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val density = resources.displayMetrics.density
    private val strokeWidth = 14f * density
    private val trackInset = 22f * density
    private val discInset = 30f * density

    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = this@TimerRingView.strokeWidth
        strokeCap = Paint.Cap.ROUND
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val arcBounds = RectF()
    private val discBounds = RectF()

    private var progressColor = Color.WHITE
    private var trackColor = Color.DKGRAY
    private var discColor = Color.BLACK
    private var progress = 1f

    fun setColors(progress: Int, track: Int, disc: Int) {
        progressColor = progress
        trackColor = track
        discColor = disc
        invalidate()
    }

    /** Fraction of the current step still remaining, 0..1. */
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
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        fillPaint.color = discColor
        canvas.drawOval(discBounds, fillPaint)

        arcPaint.color = trackColor
        canvas.drawOval(arcBounds, arcPaint)

        if (progress > 0.001f) {
            arcPaint.color = progressColor
            canvas.drawArc(arcBounds, -90f, 360f * progress, false, arcPaint)
        }
    }
}
