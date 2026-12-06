package com.example.intervalworkoutapp.ui

import android.content.res.Resources
import android.graphics.drawable.GradientDrawable

object Shapes {

    private val density: Float
        get() = Resources.getSystem().displayMetrics.density

    fun rounded(
        color: Int,
        radiusDp: Float,
        strokeWidthDp: Float = 0f,
        strokeColor: Int = 0
    ): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = radiusDp * density
        setColor(color)
        if (strokeWidthDp > 0f) {
            setStroke((strokeWidthDp * density).toInt().coerceAtLeast(1), strokeColor)
        }
    }

    fun circle(color: Int): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(color)
    }

    fun circleGradient(from: Int, to: Int): GradientDrawable =
        GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(from, to)
        ).apply {
            shape = GradientDrawable.OVAL
        }
}
