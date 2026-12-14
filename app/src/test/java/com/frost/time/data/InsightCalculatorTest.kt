package com.frost.time.data

import org.junit.Assert.assertEquals
import org.junit.Test

class InsightCalculatorTest {

    private val minute = 60_000L
    private val second = 1_000L

    @Test
    fun `median of an even list averages the middle pair`() {
        assertEquals(3L, InsightCalculator.medianOf(listOf(5L, 1L, 2L, 9L)))
    }

    @Test
    fun `median of an odd list is the middle value`() {
        assertEquals(4L, InsightCalculator.medianOf(listOf(9L, 1L, 4L)))
    }

    @Test
    fun `median of an empty list is zero rather than a crash`() {
        assertEquals(0L, InsightCalculator.medianOf(emptyList()))
    }

    @Test
    fun `an app switch inside a minute is one sitting, not two`() {
        val sittings = InsightCalculator.sittingsFrom(
            listOf(
                SessionInterval("a.app", 0L, 30 * second),
                SessionInterval("b.app", 30 * second + 5 * second, 90 * second),
            )
        )
        assertEquals(1, sittings.size)
        assertEquals(90 * second, sittings.first().durationMs)
    }

    @Test
    fun `a launcher hop does not break a sitting`() {
        val sittings = InsightCalculator.sittingsFrom(
            listOf(
                SessionInterval("a.app", 0L, 40 * second),
                SessionInterval("com.google.android.apps.nexuslauncher", 40 * second, 43 * second),
                SessionInterval("b.app", 43 * second, 120 * second),
            )
        )
        assertEquals(1, sittings.size)
        assertEquals(120 * second, sittings.first().durationMs)
    }

    @Test
    fun `a real pause starts a new sitting`() {
        val sittings = InsightCalculator.sittingsFrom(
            listOf(
                SessionInterval("a.app", 0L, 60 * second),
                // Ten minutes later: the phone was put down.
                SessionInterval("b.app", 10 * minute, 11 * minute),
            )
        )
        assertEquals(2, sittings.size)
    }

    @Test
    fun `transitions shorter than fifteen seconds are not sittings`() {
        val sittings = InsightCalculator.sittingsFrom(
            listOf(SessionInterval("a.app", 0L, 3 * second))
        )
        assertEquals(0, sittings.size)
    }

    @Test
    fun `a launcher sitting alone is not counted as use`() {
        val sittings = InsightCalculator.sittingsFrom(
            listOf(SessionInterval("com.android.launcher3", 0L, 5 * minute))
        )
        assertEquals(0, sittings.size)
    }

    @Test
    fun `late night share counts only the 22 and 23 hour buckets`() {
        val hourly = LongArray(24)
        hourly[22] = 30_000L
        hourly[23] = 30_000L
        hourly[10] = 40_000L

        val insights = InsightCalculator.compute(
            sessionIntervals = emptyList(),
            hourlyDurations = hourly,
            totalScreenTimeMs = 100_000L,
            appList = emptyList(),
            sessionCount = 1,
        )

        assertEquals(60_000L, insights.lateNightMs)
        assertEquals(0.6f, insights.lateNightShare, 0.0001f)
    }

    @Test
    fun `late night share never exceeds the total even if buckets disagree`() {
        val hourly = LongArray(24)
        hourly[22] = 90_000L
        hourly[23] = 90_000L

        val insights = InsightCalculator.compute(
            sessionIntervals = emptyList(),
            hourlyDurations = hourly,
            totalScreenTimeMs = 100_000L,
            appList = emptyList(),
            sessionCount = 1,
        )

        assertEquals(1f, insights.lateNightShare, 0.0001f)
    }

    @Test
    fun `fleeting apps are opens that lasted under a minute`() {
        val apps = listOf(
            AppUsageInfo("a", "A", null, durationMs = 5_000L, percentage = 0.1f, launchCount = 1),
            AppUsageInfo("b", "B", null, durationMs = 5_000L, percentage = 0.1f, launchCount = 4),
            AppUsageInfo("c", "C", null, durationMs = 120_000L, percentage = 0.8f, launchCount = 1),
        )

        val insights = InsightCalculator.compute(
            sessionIntervals = emptyList(),
            hourlyDurations = LongArray(24),
            totalScreenTimeMs = 130_000L,
            appList = apps,
            sessionCount = 1,
        )

        assertEquals(1, insights.fleetingAppCount)
    }
}
