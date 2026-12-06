package com.example.intervalworkoutapp.util

import java.util.Locale

object TimeFormat {

    /** Formats a duration as m:ss, or h:mm:ss once it reaches an hour. */
    /** Minutes and seconds only, so a long step reads "99:59" rather than "1:39:59". */
    fun minutesSeconds(totalSeconds: Int): String {
        val seconds = totalSeconds.coerceAtLeast(0)
        return String.format(Locale.US, "%d:%02d", seconds / 60, seconds % 60)
    }

    fun clock(totalSeconds: Int): String {
        val seconds = totalSeconds.coerceAtLeast(0)
        val hours = seconds / 3600
        val minutes = (seconds % 3600) / 60
        val remainingSeconds = seconds % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, remainingSeconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, remainingSeconds)
        }
    }

    /** Formats an interval duration for the edit and play lists, e.g. "30s". */
    fun seconds(value: Int): String = "${value.coerceAtLeast(0)}s"
}
