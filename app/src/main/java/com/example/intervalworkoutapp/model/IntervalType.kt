package com.example.intervalworkoutapp.model

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.example.intervalworkoutapp.R

enum class IntervalType(
    @param:StringRes val labelRes: Int,
    @param:StringRes val upperLabelRes: Int,
    @param:DrawableRes val iconRes: Int
) {
    PREPARE(R.string.type_prepare, R.string.type_prepare_upper, R.drawable.ic_type_prepare),
    WORKOUT(R.string.type_workout, R.string.type_work_upper, R.drawable.ic_type_work),
    REST(R.string.type_rest, R.string.type_rest_upper, R.drawable.ic_type_rest);

    companion object {
        fun fromStorage(value: String?): IntervalType =
            entries.firstOrNull { it.name == value } ?: WORKOUT
    }
}
