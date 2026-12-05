package com.example.intervalworkoutapp.ui

import android.graphics.Color
import com.example.intervalworkoutapp.model.IntervalType
import kotlin.math.roundToInt

/** Colour tokens and derived shades for the dark berry design. */
object Palette {

    val swatches = intArrayOf(
        0xFF1D5FA8.toInt(),
        0xFF0E6E72.toInt(),
        0xFF2C7A3F.toInt(),
        0xFF8E3D68.toInt(),
        0xFF5C6B1E.toInt(),
        0xFF7A5A0E.toInt(),
        0xFF8F4A12.toInt(),
        0xFFA82F27.toInt(),
        0xFF8A2E78.toInt(),
        0xFF5B3F9E.toInt(),
        0xFF3B4B6B.toInt(),
        0xFF7A4B2A.toInt()
    )

    val pausedBackground = 0xFF1D1503.toInt()
    val pausedSurface = 0xFF3E2F0A.toInt()
    val pausedTrack = 0xFF4A3A10.toInt()
    val pausedDisc = 0xFF1A1303.toInt()
    val pausedProgress = 0xFFF5C443.toInt()
    val pausedText = 0xFFF8ECC9.toInt()
    val pausedAccent = 0xFFDDB866.toInt()
    val pausedControl = 0xFF8A6A14.toInt()
    val pausedInk = 0xFF231A05.toInt()

    fun colorOf(value: String?, fallbackIndex: Int = 0): Int {
        val parsed = value
            ?.takeIf { it.isNotBlank() }
            ?.let { runCatching { Color.parseColor(it) }.getOrNull() }
        return parsed ?: swatches[Math.floorMod(fallbackIndex, swatches.size)]
    }

    fun hex(color: Int): String = String.format("#%06X", 0xFFFFFF and color)

    fun base(type: IntervalType?): Int = when (type) {
        IntervalType.PREPARE -> 0xFF157347.toInt()
        IntervalType.REST -> 0xFF1F5F9E.toInt()
        else -> 0xFFA62A22.toInt()
    }

    fun stepper(type: IntervalType?): Int = when (type) {
        IntervalType.PREPARE -> 0xFF17824F.toInt()
        IntervalType.REST -> 0xFF2670B3.toInt()
        else -> 0xFFB7332A.toInt()
    }

    fun stroke(type: IntervalType?): Int = when (type) {
        IntervalType.PREPARE -> 0xFF2A9560.toInt()
        IntervalType.REST -> 0xFF3D82C4.toInt()
        else -> 0xFFC9453A.toInt()
    }

    fun text(type: IntervalType?): Int = when (type) {
        IntervalType.PREPARE -> 0xFFD8F0E2.toInt()
        IntervalType.REST -> 0xFFD6E7F7.toInt()
        else -> 0xFFFFD9D5.toInt()
    }

    fun accent(type: IntervalType?): Int = when (type) {
        IntervalType.PREPARE -> 0xFF5FC48F.toInt()
        IntervalType.REST -> 0xFF6FAEDD.toInt()
        else -> 0xFFFF8F86.toInt()
    }

    fun track(type: IntervalType?): Int = when (type) {
        IntervalType.PREPARE -> 0xFF123B24.toInt()
        IntervalType.REST -> 0xFF123252.toInt()
        else -> 0xFF5C211C.toInt()
    }

    fun disc(type: IntervalType?): Int = when (type) {
        IntervalType.PREPARE -> 0xFF04170B.toInt()
        IntervalType.REST -> 0xFF05121F.toInt()
        else -> 0xFF1B0807.toInt()
    }

    fun surface(type: IntervalType?): Int = when (type) {
        IntervalType.PREPARE -> 0xFF0F3520.toInt()
        IntervalType.REST -> 0xFF0E2A44.toInt()
        else -> 0xFF4A1512.toInt()
    }

    fun progress(type: IntervalType?): Int = when (type) {
        IntervalType.PREPARE -> 0xFF34C77B.toInt()
        IntervalType.REST -> 0xFF4FA8EE.toInt()
        else -> 0xFFFF6A5C.toInt()
    }

    fun background(type: IntervalType?): Int = when (type) {
        IntervalType.PREPARE -> 0xFF061B0C.toInt()
        IntervalType.REST -> 0xFF07182B.toInt()
        else -> 0xFF2B0D0B.toInt()
    }

    fun lighten(color: Int, fraction: Float): Int {
        val f = fraction.coerceIn(0f, 1f)
        return Color.rgb(
            (Color.red(color) + (255 - Color.red(color)) * f).roundToInt(),
            (Color.green(color) + (255 - Color.green(color)) * f).roundToInt(),
            (Color.blue(color) + (255 - Color.blue(color)) * f).roundToInt()
        )
    }

    /** Muted text tint (design's #E9C4D6 on #8E3D68). */
    fun muted(color: Int): Int = tintHsv(color, 0.16f, 0.91f)

    /** Light outline for themed controls (design's #C68AAC on #8E3D68). */
    fun outline(color: Int): Int = tintHsv(color, 0.30f, 0.78f)

    fun withAlpha(color: Int, alpha: Int): Int =
        (color and 0x00FFFFFF) or (alpha.coerceIn(0, 255) shl 24)

    fun darken(color: Int, fraction: Float): Int {
        val f = 1f - fraction.coerceIn(0f, 1f)
        return Color.rgb(
            (Color.red(color) * f).roundToInt(),
            (Color.green(color) * f).roundToInt(),
            (Color.blue(color) * f).roundToInt()
        )
    }

    fun playGradient(cardColor: Int): IntArray = intArrayOf(
        tintHsv(cardColor, 0.30f, 1f),
        tintHsv(cardColor, 0.55f, 0.93f)
    )

    fun playInk(cardColor: Int): Int = darken(cardColor, 0.12f)

    private fun tintHsv(color: Int, saturation: Float, value: Float): Int {
        val hsv = FloatArray(3)
        Color.colorToHSV(color, hsv)
        hsv[1] = saturation
        hsv[2] = value
        return Color.HSVToColor(hsv)
    }
}
