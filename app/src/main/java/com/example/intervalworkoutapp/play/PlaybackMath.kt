package com.example.intervalworkoutapp.play

/** Pure helpers that turn playback time into ring progress. */
object PlaybackMath {

    /**
     * Fraction of the current step already run, 0..1. A step starts with the ring
     * empty and fills up as its timer runs out; sub-second remaining time keeps
     * that motion on every frame instead of once per second. A finished workout
     * leaves the ring full, and one without steps leaves it empty.
     */
    fun stepFraction(
        remainingMillis: Long,
        durationMillis: Long,
        finished: Boolean,
        hasStep: Boolean
    ): Float = when {
        finished -> if (hasStep) 1f else 0f
        !hasStep -> 0f
        durationMillis <= 0L -> 0f
        else -> (1f - remainingMillis.toFloat() / durationMillis).coerceIn(0f, 1f)
    }
}
