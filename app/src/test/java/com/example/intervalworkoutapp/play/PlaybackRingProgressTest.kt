package com.example.intervalworkoutapp.play

import com.example.intervalworkoutapp.model.Interval
import com.example.intervalworkoutapp.model.IntervalType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val EPSILON = 0.0001f
private const val FRAME_MS = 16L

private fun fraction(
    remainingMillis: Long,
    durationMillis: Long,
    finished: Boolean = false,
    hasStep: Boolean = true
): Float = PlaybackMath.stepFraction(remainingMillis, durationMillis, finished, hasStep)

/**
 * The ring has to move on every frame rather than once per second, and has to
 * land on its boundary values exactly when a step starts or ends.
 */
class PlaybackMathTest {

    @Test
    fun stepStartRendersAFullRing() {
        assertEquals(1f, fraction(30_000L, 30_000L), EPSILON)
    }

    @Test
    fun stepEndRendersAnEmptyRing() {
        assertEquals(0f, fraction(0L, 30_000L), EPSILON)
    }

    @Test
    fun subSecondOffsetsMapExactly() {
        val duration = 8_000L
        assertEquals(1f, fraction(8_000L, duration), EPSILON)
        assertEquals(0.875f, fraction(7_000L, duration), EPSILON)
        assertEquals(0.5f, fraction(4_000L, duration), EPSILON)
        assertEquals(0.125f, fraction(1_000L, duration), EPSILON)
        assertEquals(0f, fraction(0L, duration), EPSILON)
    }

    @Test
    fun everyFrameWithinASecondChangesTheFraction() {
        val duration = 30_000L
        var previous = fraction(duration, duration)
        var remaining = duration
        var frames = 0
        while (remaining > 0L) {
            remaining = (remaining - FRAME_MS).coerceAtLeast(0L)
            val current = fraction(remaining, duration)
            assertTrue("ring must shrink on frame $frames", current < previous)
            previous = current
            frames++
        }
        assertEquals(0f, previous, EPSILON)
        assertTrue("a 30 s step should take about 1875 frames", frames > 1_800)
    }

    @Test
    fun remainingTimeIsClampedToTheRing() {
        assertEquals(1f, fraction(40_000L, 30_000L), EPSILON)
        assertEquals(0f, fraction(-1L, 30_000L), EPSILON)
    }

    @Test
    fun stepWithoutDurationIsEmpty() {
        assertEquals(0f, fraction(0L, 0L), EPSILON)
    }

    @Test
    fun finishedWorkoutLeavesTheRingEmpty() {
        assertEquals(0f, fraction(0L, 30_000L, finished = true), EPSILON)
    }

    @Test
    fun workoutWithoutStepsLeavesTheRingEmpty() {
        assertEquals(0f, fraction(0L, 30_000L, finished = true, hasStep = false), EPSILON)
    }
}

/** The engine feeds the ring: frames must move it, boundaries must be exact. */
class PlaybackEngineRingTest {

    @Test
    fun everyFrameTickMovesTheRing() {
        val engine = engineOf(2)
        var previous = engine.ringFraction()
        repeat(120) { frame ->
            engine.tick(FRAME_MS)
            val current = engine.ringFraction()
            assertTrue("ring must move on frame $frame", current < previous)
            previous = current
        }
    }

    @Test
    fun pauseFreezesTheRingAndResumeContinues() {
        val engine = engineOf(10)
        engine.tick(2_500L)
        val beforePause = engine.ringFraction()
        assertEquals(0.75f, beforePause, EPSILON)

        engine.togglePause()
        engine.tick(5_000L)
        assertEquals(beforePause, engine.ringFraction(), 0f)

        engine.togglePause()
        engine.tick(500L)
        assertEquals(0.70f, engine.ringFraction(), EPSILON)
    }

    @Test
    fun stepBoundaryLandsOnAFullRingImmediately() {
        val engine = engineOf(4, 3)
        engine.tick(3_990L)
        assertTrue("10 ms left should be nearly empty", engine.ringFraction() < 0.01f)

        engine.tick(10L)
        assertEquals(1, engine.index)
        assertEquals(1f, engine.ringFraction(), EPSILON)
    }

    @Test
    fun completionLandsOnAnEmptyRing() {
        val engine = engineOf(2)
        engine.tick(1_999L)
        assertTrue("1 ms left should be nearly empty", engine.ringFraction() < 0.01f)

        engine.tick(1L)
        assertTrue(engine.isFinished)
        assertEquals(0f, engine.ringFraction(), EPSILON)
    }

    @Test
    fun workoutWithoutStepsIsFinishedWithAnEmptyRing() {
        val engine = PlaybackEngine(emptyList())
        assertTrue(engine.isFinished)
        assertEquals(0f, engine.ringFraction(), EPSILON)
    }

    private fun engineOf(vararg seconds: Int): PlaybackEngine = PlaybackEngine(
        seconds.map { Interval(type = IntervalType.WORKOUT, durationSeconds = it) }
    )

    private fun PlaybackEngine.ringFraction(): Float = fraction(
        remainingMillis = stepRemainingMillis,
        durationMillis = stepDurationSeconds().toLong() * 1_000L,
        finished = isFinished,
        hasStep = currentStep() != null
    )
}
