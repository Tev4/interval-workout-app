package com.example.intervalworkoutapp.model

import androidx.annotation.ColorRes
import androidx.annotation.StringRes
import com.example.intervalworkoutapp.R

enum class IntervalType(
    @param:StringRes val labelRes: Int,
    @param:ColorRes val colorRes: Int
) {
    PREPARE(R.string.type_prepare, R.color.interval_prepare),
    WORKOUT(R.string.type_workout, R.color.interval_workout),
    REST(R.string.type_rest, R.color.interval_rest);

    companion object {
        fun fromStorage(value: String?): IntervalType =
            entries.firstOrNull { it.name == value } ?: WORKOUT
    }
}
