package com.frost.time.ui.components

import java.util.concurrent.TimeUnit

/** "12 am", "noon", "3 pm": an hour as the record names it. */
internal fun formatHour(hour: Int): String {
    val h = ((hour % 24) + 24) % 24
    return when {
        h == 0 -> "12 am"
        h < 12 -> "$h am"
        h == 12 -> "noon"
        else -> "${h - 12} pm"
    }
}

internal fun formatHourRange(hour: Int): String = "${formatHour(hour)} to ${formatHour((hour + 1) % 24)}"

/** Whole minutes, for a peak or an average where seconds would be noise. */
internal fun formatMinutes(ms: Long): String {
    val m = TimeUnit.MILLISECONDS.toMinutes(ms)
    return if (m > 0) "${m}m" else "<1m"
}

/** Minutes and seconds, for one hour's worth of use. */
internal fun formatExactTime(ms: Long): String {
    val mins = TimeUnit.MILLISECONDS.toMinutes(ms)
    val secs = TimeUnit.MILLISECONDS.toSeconds(ms) % 60
    return when {
        mins > 0 -> "${mins}m ${secs}s"
        secs > 0 -> "${secs}s"
        else -> "0s"
    }
}

/** A total: hours and minutes once it reaches an hour, otherwise minutes and seconds. */
internal fun formatDurationFull(ms: Long): String {
    val hours = TimeUnit.MILLISECONDS.toHours(ms)
    val mins = TimeUnit.MILLISECONDS.toMinutes(ms) % 60
    val secs = TimeUnit.MILLISECONDS.toSeconds(ms) % 60
    return when {
        hours > 0 -> "${hours}h ${mins}m"
        mins > 0 -> "${mins}m ${secs}s"
        secs > 0 -> "${secs}s"
        else -> "0s"
    }
}

internal fun formatHoursMinutes(hours: Long, minutes: Long): String =
    if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
