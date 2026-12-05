package com.example.intervalworkoutapp.play

import com.example.intervalworkoutapp.model.Interval
import kotlin.math.ceil

/**
 * Pure state machine for a workout playback: which step is current, how long it
 * has left, and how much time remains overall. Time is fed in as elapsed
 * milliseconds so the caller decides where the clock comes from.
 */
class PlaybackEngine(private val intervals: List<Interval>) {

    var index: Int = 0
        private set

    var stepRemainingMillis: Long = intervals.firstOrNull()?.durationSeconds?.times(1_000L) ?: 0L
        private set

    var isPaused: Boolean = false
        private set

    var isFinished: Boolean = intervals.isEmpty()
        private set

    val stepCount: Int
        get() = intervals.size

    fun currentStep(): Interval? = intervals.getOrNull(index)

    fun nextStep(): Interval? = intervals.getOrNull(index + 1)

    fun stepDurationSeconds(): Int = currentStep()?.durationSeconds ?: 0

    fun upcomingSteps(limit: Int): List<Interval> =
        intervals.drop(index + 1).take(limit.coerceAtLeast(0))

    fun stepRemainingSeconds(): Int = ceilToSeconds(stepRemainingMillis)

    fun totalRemainingSeconds(): Int {
        val laterStepsMillis = intervals.drop(index + 1).sumOf { it.durationSeconds * 1_000L }
        return ceilToSeconds(stepRemainingMillis + laterStepsMillis)
    }

    fun tick(elapsedMillis: Long) {
        if (isFinished || isPaused || elapsedMillis <= 0L) return
        var remaining = elapsedMillis
        while (!isFinished && remaining >= stepRemainingMillis) {
            remaining -= stepRemainingMillis
            stepRemainingMillis = 0L
            advanceToNextStep()
            if (remaining == 0L) break
        }
        if (!isFinished && remaining > 0L) {
            stepRemainingMillis -= remaining
        }
    }

    fun togglePause() {
        if (isFinished) return
        isPaused = !isPaused
    }

    fun skipStep() {
        if (isFinished) return
        advanceToNextStep()
    }

    fun previousStep() {
        if (intervals.isEmpty()) return
        val target = if (isFinished) intervals.lastIndex else (index - 1).coerceAtLeast(0)
        index = target
        stepRemainingMillis = intervals[target].durationSeconds * 1_000L
        isFinished = false
    }

    private fun advanceToNextStep() {
        val nextIndex = index + 1
        if (nextIndex >= intervals.size) {
            isFinished = true
            stepRemainingMillis = 0L
        } else {
            index = nextIndex
            stepRemainingMillis = intervals[nextIndex].durationSeconds * 1_000L
        }
    }

    private fun ceilToSeconds(millis: Long): Int =
        ceil(millis / 1000.0).toInt().coerceAtLeast(0)
}
