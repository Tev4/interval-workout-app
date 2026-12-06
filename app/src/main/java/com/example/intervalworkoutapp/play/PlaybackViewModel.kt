package com.example.intervalworkoutapp.play

import androidx.lifecycle.ViewModel
import com.example.intervalworkoutapp.model.Interval
import com.example.intervalworkoutapp.model.Workout

data class PlaybackSnapshot(
    val index: Int,
    val stepCount: Int,
    val stepRemainingSeconds: Int,
    val stepDurationSeconds: Int,
    val totalRemainingSeconds: Int,
    val paused: Boolean,
    val finished: Boolean,
    val current: Interval?,
    val next: Interval?,
    val upcoming: List<Interval>
)

/** Keeps the playback state alive across configuration changes. */
class PlaybackViewModel : ViewModel() {

    private var engine: PlaybackEngine? = null
    private var workoutId: String? = null
    private var lastTickAt: Long = 0L

    val isRunning: Boolean
        get() = engine?.let { !it.isFinished } ?: false

    val isPaused: Boolean
        get() = engine?.isPaused ?: false

    fun start(workout: Workout, now: Long) {
        if (workoutId == workout.id && engine != null) return
        workoutId = workout.id
        engine = PlaybackEngine(workout.intervals)
        lastTickAt = now
    }

    /** Runs the same workout again from the top, after it finished. */
    fun restart(workout: Workout, now: Long) {
        workoutId = workout.id
        engine = PlaybackEngine(workout.intervals)
        lastTickAt = now
    }

    /** Re-anchors the clock without counting time spent away from the screen. */
    fun resync(now: Long) {
        lastTickAt = now
    }

    fun tick(now: Long) {
        val engine = engine ?: return
        val delta = (now - lastTickAt).coerceAtLeast(0L)
        lastTickAt = now
        engine.tick(delta)
    }

    fun togglePause() {
        engine?.togglePause()
    }

    fun skip() {
        engine?.skipStep()
    }

    fun previous() {
        engine?.previousStep()
    }

    /**
     * Ring progress for frame-rate repaints, read from the engine's millisecond
     * clock without building a snapshot.
     */
    fun stepFraction(): Float {
        val engine = engine ?: return 0f
        return PlaybackMath.stepFraction(
            remainingMillis = engine.stepRemainingMillis,
            durationMillis = engine.stepDurationSeconds().toLong() * 1_000L,
            finished = engine.isFinished,
            hasStep = engine.currentStep() != null
        )
    }

    /**
     * Allocation-free signature of everything the screen renders. The frame loop
     * compares it each frame and only rebuilds the views when it changes.
     */
    fun stateKey(): Long {
        val engine = engine ?: return NO_STATE_KEY
        return (engine.index.toLong() and INDEX_MASK) shl INDEX_SHIFT or
            (engine.stepCount.toLong() and COUNT_MASK) shl COUNT_SHIFT or
            (engine.stepRemainingSeconds().toLong() and SECONDS_MASK) shl SECONDS_SHIFT or
            (if (engine.isPaused) 1L else 0L) or
            (if (engine.isFinished) 2L else 0L)
    }

    fun snapshot(): PlaybackSnapshot? {
        val engine = engine ?: return null
        return PlaybackSnapshot(
            index = engine.index,
            stepCount = engine.stepCount,
            stepRemainingSeconds = engine.stepRemainingSeconds(),
            stepDurationSeconds = engine.stepDurationSeconds(),
            totalRemainingSeconds = engine.totalRemainingSeconds(),
            paused = engine.isPaused,
            finished = engine.isFinished,
            current = engine.currentStep(),
            next = engine.nextStep(),
            upcoming = engine.upcomingSteps(engine.stepCount)
        )
    }

    private companion object {
        const val NO_STATE_KEY = -1L
        const val SECONDS_SHIFT = 2
        const val SECONDS_MASK = 0xFFFFFL
        const val COUNT_SHIFT = 22
        const val COUNT_MASK = 0xFFFFL
        const val INDEX_SHIFT = 38
        const val INDEX_MASK = 0xFFFFL
    }
}
