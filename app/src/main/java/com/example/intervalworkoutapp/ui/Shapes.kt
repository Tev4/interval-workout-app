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

    /** A rectangle with a corner radius per corner, for shapes that only meet rounding on one side. */
    fun roundedCorners(
        color: Int,
        topLeftDp: Float,
        topRightDp: Float,
        bottomRightDp: Float,
        bottomLeftDp: Float
    ): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadii = floatArrayOf(
            topLeftDp * density, topLeftDp * density,
            topRightDp * density, topRightDp * density,
            bottomRightDp * density, bottomRightDp * density,
            bottomLeftDp * density, bottomLeftDp * density
        )
        setColor(color)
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
