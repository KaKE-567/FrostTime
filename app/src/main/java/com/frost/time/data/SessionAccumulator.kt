package com.frost.time.data

import java.util.Calendar

/**
 * One foreground stretch: a package holding the screen from [start] until [end].
 *
 * The home launcher is not a person sitting down with their phone; it is the gap between
 * two apps. Keeping the package lets the insight layer treat a quick hop through the
 * launcher as continuity rather than a new sitting.
 */
internal data class SessionInterval(
    val packageName: String,
    val start: Long,
    val end: Long,
) {
    val durationMs: Long get() = end - start
}

/**
 * Turns UsageEvents into per-app and per-hour foreground time.
 *
 * Kept free of Android types so the arithmetic is unit-testable. The caller feeds
 * events in timestamp order and calls [finish] once the stream is exhausted.
 *
 * Event codes are passed as ints because the `UsageEvents.Event` constants live on
 * an Android class that a JVM unit test cannot load.
 */
internal class SessionAccumulator(
    private val queryStart: Long,
    private val queryEnd: Long,
    private val hourOf: (Long) -> Int,
) {
    companion object {
        const val KEYGUARD_HIDDEN = 18
        const val SCREEN_INTERACTIVE = 15
        const val SCREEN_NON_INTERACTIVE = 16
        const val ACTIVITY_RESUMED = 1
        const val ACTIVITY_PAUSED = 2
        const val ACTIVITY_STOPPED = 23

        const val SKIP_PACKAGE = "android"
        const val SKIP_SYSTEM_UI = "com.android.systemui"
    }

    val appDurations = mutableMapOf<String, Long>()
    val appLaunchCounts = mutableMapOf<String, Int>()
    val hourlyDurations = LongArray(24)
    val hourlyAppDurations = Array(24) { mutableMapOf<String, Long>() }
    val hourlyUnlocks = IntArray(24)

    /**
     * Every foreground stretch, with the package that held it. Raw app-level intervals;
     * [InsightCalculator.sittingsFrom] is what turns them into the sittings a person
     * actually experienced, because an app switch is not a new sitting.
     */
    val sessionIntervals = mutableListOf<SessionInterval>()

    var unlockCount = 0
        private set
    var sessionCount = 0
        private set

    private var foregroundPkg: String? = null
    private var foregroundStart = 0L

    // One reused Calendar: allocating one per session was the hot path.
    private val calendar = Calendar.getInstance()

    fun onEvent(type: Int, pkg: String, timestamp: Long) {
        when (type) {
            KEYGUARD_HIDDEN -> {
                if (timestamp in queryStart..queryEnd) {
                    unlockCount++
                    hourlyUnlocks[hourOf(timestamp).coerceIn(0, 23)]++
                }
                return
            }
            SCREEN_INTERACTIVE -> return
            SCREEN_NON_INTERACTIVE -> {
                // A foreground session cannot outlive the screen, so close it here
                // rather than waiting for an ACTIVITY_PAUSED that may never arrive.
                close(timestamp)
                return
            }
        }

        if (pkg.isEmpty() || pkg == SKIP_PACKAGE || pkg == SKIP_SYSTEM_UI) return

        when (type) {
            ACTIVITY_RESUMED -> {
                close(timestamp)
                foregroundPkg = pkg
                foregroundStart = timestamp
                if (timestamp in queryStart..queryEnd) {
                    sessionCount++
                    appLaunchCounts[pkg] = (appLaunchCounts[pkg] ?: 0) + 1
                }
            }
            ACTIVITY_PAUSED, ACTIVITY_STOPPED -> {
                if (foregroundPkg == pkg) close(timestamp)
            }
        }
    }

    fun finish() = close(queryEnd)

    private fun close(at: Long) {
        val pkg = foregroundPkg ?: return
        foregroundPkg = null
        val from = maxOf(foregroundStart, queryStart)
        val to = minOf(at, queryEnd)
        if (to <= from) return

        val duration = to - from
        appDurations[pkg] = (appDurations[pkg] ?: 0L) + duration

        // Only stretches inside the range are evidence about the range.
        if (from >= queryStart && to <= queryEnd) {
            sessionIntervals.add(SessionInterval(pkg, from, to))
        }

        var cursor = from
        while (cursor < to) {
            val hour = hourOf(cursor).coerceIn(0, 23)
            val chunkEnd = minOf(to, nextHourBoundary(cursor))
            val chunk = chunkEnd - cursor
            if (chunk > 0) {
                hourlyDurations[hour] += chunk
                val perApp = hourlyAppDurations[hour]
                perApp[pkg] = (perApp[pkg] ?: 0L) + chunk
            }
            cursor = chunkEnd
        }
    }

    /** First instant after the hour containing [instant], in the device timezone. */
    private fun nextHourBoundary(instant: Long): Long {
        calendar.timeInMillis = instant
        calendar[Calendar.MINUTE] = 59
        calendar[Calendar.SECOND] = 59
        calendar[Calendar.MILLISECOND] = 999
        return calendar.timeInMillis + 1L
    }
}
