package com.example.intervalworkoutapp.model

import java.util.UUID

data class Workout(
    val id: String = newId(),
    val name: String = "",
    val intervals: List<Interval> = emptyList(),
    val color: String = ""
) {

    val totalSeconds: Int
        get() = intervals.sumOf { it.durationSeconds }

    fun copyWithNewIds(name: String = this.name): Workout =
        copy(
            id = newId(),
            name = name,
            intervals = intervals.map { it.copyWithNewId() }
        )

    fun withInterval(index: Int, transform: (Interval) -> Interval): Workout {
        if (index !in intervals.indices) return this
        val updated = intervals.toMutableList()
        updated[index] = transform(updated[index])
        return copy(intervals = updated)
    }

    fun insertInterval(at: Int, interval: Interval = Interval()): Workout {
        val updated = intervals.toMutableList()
        updated.add(at.coerceIn(0, updated.size), interval)
        return copy(intervals = updated)
    }

    fun removeInterval(at: Int): Workout {
        if (at !in intervals.indices) return this
        val updated = intervals.toMutableList()
        updated.removeAt(at)
        return copy(intervals = updated)
    }

    fun moved(from: Int, to: Int): Workout {
        if (from !in intervals.indices || to !in intervals.indices || from == to) return this
        val updated = intervals.toMutableList()
        val interval = updated.removeAt(from)
        updated.add(to, interval)
        return copy(intervals = updated)
    }

    companion object {
        fun newId(): String = UUID.randomUUID().toString()
    }
}
