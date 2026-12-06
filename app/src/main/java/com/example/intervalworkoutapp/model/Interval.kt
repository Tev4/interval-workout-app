package com.example.intervalworkoutapp.model

import android.content.Context
import java.util.UUID

data class Interval(
    val id: String = newId(),
    val type: IntervalType = IntervalType.WORKOUT,
    val durationSeconds: Int = DEFAULT_DURATION_SECONDS,
    val description: String = ""
) {

    fun withDuration(seconds: Int): Interval =
        copy(durationSeconds = seconds.coerceIn(MIN_DURATION_SECONDS, MAX_DURATION_SECONDS))

    fun copyWithNewId(): Interval = copy(id = newId())

    fun displayLabel(context: Context): String =
        description.ifBlank { context.getString(type.labelRes) }

    companion object {
        const val DEFAULT_DURATION_SECONDS = 30
        const val MIN_DURATION_SECONDS = 1
        const val MAX_DURATION_SECONDS = 99 * 60 + 59

        fun newId(): String = UUID.randomUUID().toString()
    }
}
