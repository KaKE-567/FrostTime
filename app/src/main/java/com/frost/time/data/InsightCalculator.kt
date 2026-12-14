package com.frost.time.data

import kotlin.math.min

/**
 * Turns raw session evidence into the handful of facts a person would actually act on.
 *
 * Deliberately free of Android types and of any judgement about whether a day was "good":
 * the app reports what the device recorded and lets the reader decide. Everything here is
 * arithmetic over events already in memory, so it costs nothing measurable to compute.
 */
internal object InsightCalculator {

    /** Night starts at 22:00 local, which is when "late" becomes a fair description. */
    const val LATE_HOUR_START = 22

    /** Below this, a stretch is a transition, not a sitting worth reporting. */
    private const val MIN_SITTING_MS = 15_000L

    /**
     * Two foreground stretches closer than this are one sitting. A person opening a link
     * from one app in another has not put the phone down, even though two apps held it.
     */
    private const val SITTING_MERGE_GAP_MS = 60_000L

    /**
     * Package names that are transitions rather than destinations. The launcher is where
     * a person passes through between apps, and a settings page opened by FrostTime itself
     * is not use of the phone.
     */
    private val TRANSITION_PACKAGE_HINTS = listOf(
        "launcher",
        "systemui",
        "permissioncontroller",
    )

    fun compute(
        sessionIntervals: List<SessionInterval>,
        hourlyDurations: LongArray,
        totalScreenTimeMs: Long,
        appList: List<AppUsageInfo>,
        sessionCount: Int,
    ): WellbeingInsights {
        val sittings = sittingsFrom(sessionIntervals)

        val longest = sittings.maxOfOrNull { it.durationMs } ?: 0L
        val typical = medianOf(sittings.map { it.durationMs })

        // The gap between one sitting ending and the next beginning, where the phone was
        // actually put down. Derived from the merged sittings, not from app switches.
        val gaps = sittings.zipWithNext { a, b -> b.start - a.end }
            .filter { it > 0 }
        val typicalGap = medianOf(gaps)

        val lateNightTail = hourlyDurations.getOrElse(LATE_HOUR_START) { 0L } +
            hourlyDurations.getOrElse(LATE_HOUR_START + 1) { 0L }
        val lateNightMs = min(lateNightTail, totalScreenTimeMs)
        val lateNightShare =
            if (totalScreenTimeMs > 0) lateNightMs.toFloat() / totalScreenTimeMs else 0f

        val topAppShare = appList.firstOrNull()?.percentage ?: 0f
        val fleeting = appList.count { it.launchCount == 1 && it.durationMs < 60_000L }

        return WellbeingInsights(
            longestSessionMs = longest,
            typicalSessionMs = typical,
            typicalGapMs = typicalGap,
            lateNightShare = lateNightShare,
            lateNightMs = lateNightMs,
            sessionCount = sittings.size,
            topAppShare = topAppShare,
            fleetingAppCount = fleeting,
        )
    }

    /**
     * Merge raw app-level stretches into sittings.
     *
     * A stretch held by the launcher is treated as continuity: it neither starts a sitting
     * nor counts as one on its own. Everything else merges when the gap from the previous
     * sitting is under [SITTING_MERGE_GAP_MS], and only merged sittings long enough to be a
     * real sitting are kept. The result is what a person would recognise as "the times I
     * picked up my phone", not "the times an activity resumed".
     */
    fun sittingsFrom(intervals: List<SessionInterval>): List<Sitting> {
        if (intervals.isEmpty()) return emptyList()

        val ordered = intervals.sortedBy { it.start }
        val merged = mutableListOf<Sitting>()
        var current: Sitting? = null

        for (interval in ordered) {
            if (isTransitionPackage(interval.packageName)) {
                // The launcher between two apps does not end the sitting. If a sitting is
                // open, extend it to cover the launcher time; otherwise skip.
                val open = current
                if (open != null && interval.start - open.end <= SITTING_MERGE_GAP_MS) {
                    current = open.copy(end = maxOf(open.end, interval.end))
                }
                continue
            }

            val open = current
            when {
                open == null -> current = Sitting(interval.start, interval.end)
                interval.start - open.end <= SITTING_MERGE_GAP_MS ->
                    current = open.copy(end = maxOf(open.end, interval.end))
                else -> {
                    if (open.durationMs >= MIN_SITTING_MS) merged.add(open)
                    current = Sitting(interval.start, interval.end)
                }
            }
        }
        current?.let { if (it.durationMs >= MIN_SITTING_MS) merged.add(it) }

        return merged
    }

    private fun isTransitionPackage(pkg: String): Boolean {
        val lower = pkg.lowercase()
        return TRANSITION_PACKAGE_HINTS.any { lower.contains(it) }
    }

    /** Median of a list, or 0 when empty. Sorts a copy so the caller's list is untouched. */
    fun medianOf(values: List<Long>): Long {
        if (values.isEmpty()) return 0L
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2
    }

    /** A stretch of time the phone was actually in use, as a person would count it. */
    data class Sitting(val start: Long, val end: Long) {
        val durationMs: Long get() = end - start
    }
}
