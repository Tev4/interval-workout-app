package com.example.intervalworkoutapp.play

/** Pure helpers that turn playback time into ring progress. */
object PlaybackMath {

    /**
     * Fraction of the current step still to run, 0..1. A step starts with the ring
     * filled and drains to empty as its timer runs out; sub-second remaining time
     * keeps that motion on every frame instead of once per second. A finished
     * workout (or one without steps) leaves the ring empty.
     */
    fun stepFraction(
        remainingMillis: Long,
        durationMillis: Long,
        finished: Boolean,
        hasStep: Boolean
    ): Float = when {
        finished || !hasStep -> 0f
        durationMillis <= 0L -> 0f
        else -> (remainingMillis.toFloat() / durationMillis).coerceIn(0f, 1f)
    }
}
