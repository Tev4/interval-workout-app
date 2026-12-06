package com.example.intervalworkoutapp.ui

import android.graphics.Color
import com.example.intervalworkoutapp.model.IntervalType
import kotlin.math.roundToInt

/** Colour tokens and derived shades for the dark design. */
object Palette {

    // Home chrome
    val homeSurface = 0xFF1A1F24.toInt()
    val homeHairline = 0xFF2A3138.toInt()

    // Edit chrome
    val editBackground = 0xFF0E1013.toInt()
    val editSurface = 0xFF1A1F24.toInt()
    val editHairline = 0xFF2A3138.toInt()
    val editMuted = 0xFF9AA6B0.toInt()

    // Off-white primary action / add controls
    val addStart = 0xFFE9EEF2.toInt()
    val addEnd = 0xFFA9B6C2.toInt()
    val addInk = 0xFF0E1013.toInt()

    val swatches = intArrayOf(
        0xFF0E9E5A.toInt(),
        0xFF1E73C8.toInt(),
        0xFFB87A0E.toInt(),
        0xFFA63A56.toInt(),
        0xFFD2661A.toInt(),
        0xFFC7242F.toInt(),
        0xFF8EB515.toInt(),
        0xFF4FA81E.toInt(),
        0xFF0E9C8F.toInt(),
        0xFF0E93C9.toInt(),
        0xFFD2452E.toInt(),
        0xFFC43A6A.toInt()
    )

    val pausedBackground = 0xFF1D1503.toInt()
    val pausedProgress = 0xFFF5C443.toInt()

    fun colorOf(value: String?, fallbackIndex: Int = 0): Int {
        val parsed = value
            ?.takeIf { it.isNotBlank() }
            ?.let { runCatching { Color.parseColor(it) }.getOrNull() }
        return parsed ?: swatches[Math.floorMod(fallbackIndex, swatches.size)]
    }

    fun hex(color: Int): String = String.format("#%06X", 0xFFFFFF and color)

    /** Light text that keeps the card's hue, as on the Home cards. */
    fun cardText(cardColor: Int): Int = tintHsv(cardColor, 0.10f, 0.99f)

    /** Softer card text for the duration and interval line. */
    fun cardMuted(cardColor: Int): Int = tintHsv(cardColor, 0.18f, 0.92f)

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

    /** Filled control circle for the current screen (the ring's own colour). */
    fun control(type: IntervalType?): Int =
        if (type == null) pausedProgress else progress(type)

    fun background(type: IntervalType?): Int = when (type) {
        IntervalType.PREPARE -> 0xFF061B0C.toInt()
        IntervalType.REST -> 0xFF07182B.toInt()
        else -> 0xFF2B0D0B.toInt()
    }

    /** Hairline between upcoming steps, a shade above the screen it sits on. */
    fun separator(type: IntervalType?, paused: Boolean): Int = lighten(
        if (paused) pausedBackground else background(type),
        0.16f
    )

    fun lighten(color: Int, fraction: Float): Int {
        val f = fraction.coerceIn(0f, 1f)
        return Color.rgb(
            (Color.red(color) + (255 - Color.red(color)) * f).roundToInt(),
            (Color.green(color) + (255 - Color.green(color)) * f).roundToInt(),
            (Color.blue(color) + (255 - Color.blue(color)) * f).roundToInt()
        )
    }

    /** Muted text tint. */
    fun muted(color: Int): Int = tintHsv(color, 0.16f, 0.91f)

    /** Light outline for themed controls. */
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
