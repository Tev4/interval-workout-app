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

    fun start(workout: Workout, now: Long) {
        if (workoutId == workout.id && engine != null) return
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
            upcoming = engine.upcomingSteps(3)
        )
    }
}
