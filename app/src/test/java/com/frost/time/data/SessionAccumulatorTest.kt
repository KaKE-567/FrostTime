package com.frost.time.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SessionAccumulatorTest {

    /** Fixed "device timezone" so hour bucketing is deterministic in CI. */
    private val hourOfMillis = 3_600_000L
    private val hourOf: (Long) -> Int = { (it / hourOfMillis % 24).toInt() }

    private fun accumulator(start: Long = 0L, end: Long = 24 * hourOfMillis) =
        SessionAccumulator(start, end, hourOf)

    @Test
    fun `foreground time is attributed once, not once per closing event`() {
        val acc = accumulator()
        val t0 = hourOfMillis + 100
        acc.onEvent(SessionAccumulator.ACTIVITY_RESUMED, "a.app", t0)
        acc.onEvent(SessionAccumulator.ACTIVITY_PAUSED, "a.app", t0 + 60_000)
        acc.onEvent(SessionAccumulator.ACTIVITY_STOPPED, "a.app", t0 + 61_000)
        acc.finish()

        assertEquals(60_000L, acc.appDurations["a.app"])
    }

    @Test
    fun `screen off closes the session so it cannot span the lock`() {
        val acc = accumulator()
        val t0 = hourOfMillis + 100
        acc.onEvent(SessionAccumulator.ACTIVITY_RESUMED, "a.app", t0)
        acc.onEvent(SessionAccumulator.SCREEN_NON_INTERACTIVE, "", t0 + 30_000)
        // A stray pause after the screen turned off must not add time again.
        acc.onEvent(SessionAccumulator.ACTIVITY_PAUSED, "a.app", t0 + 300_000)
        acc.finish()

        assertEquals(30_000L, acc.appDurations["a.app"])
    }

    @Test
    fun `switching apps closes the previous session`() {
        val acc = accumulator()
        acc.onEvent(SessionAccumulator.ACTIVITY_RESUMED, "a.app", 1_000)
        acc.onEvent(SessionAccumulator.ACTIVITY_RESUMED, "b.app", 3_000)
        acc.onEvent(SessionAccumulator.ACTIVITY_PAUSED, "b.app", 8_000)
        acc.finish()

        assertEquals(2_000L, acc.appDurations["a.app"])
        assertEquals(5_000L, acc.appDurations["b.app"])
    }

    @Test
    fun `a session crossing an hour boundary is split across buckets`() {
        val acc = accumulator()
        // 10 ms before the 01:00 boundary, then 50 ms into the next hour.
        val start = hourOfMillis - 10
        acc.onEvent(SessionAccumulator.ACTIVITY_RESUMED, "a.app", start)
        acc.onEvent(SessionAccumulator.ACTIVITY_PAUSED, "a.app", start + 60)
        acc.finish()

        assertEquals(10L, acc.hourlyDurations[0])
        assertEquals(50L, acc.hourlyDurations[1])
        assertEquals(10L, acc.hourlyAppDurations[0]["a.app"])
        assertEquals(50L, acc.hourlyAppDurations[1]["a.app"])
    }

    @Test
    fun `system ui is ignored`() {
        val acc = accumulator()
        acc.onEvent(SessionAccumulator.ACTIVITY_RESUMED, SessionAccumulator.SKIP_SYSTEM_UI, 1_000)
        acc.onEvent(SessionAccumulator.ACTIVITY_PAUSED, SessionAccumulator.SKIP_SYSTEM_UI, 5_000)
        acc.finish()

        assertEquals(0, acc.appDurations.size)
        assertEquals(0L, acc.hourlyDurations.sum())
    }

    @Test
    fun `unlocks outside the query window are not counted`() {
        val acc = SessionAccumulator(10_000, 20_000, hourOf)
        acc.onEvent(SessionAccumulator.KEYGUARD_HIDDEN, "", 5_000)
        acc.onEvent(SessionAccumulator.KEYGUARD_HIDDEN, "", 15_000)
        acc.finish()

        assertEquals(1, acc.unlockCount)
    }

    @Test
    fun `session open at the end of the range is clipped to queryEnd`() {
        val acc = SessionAccumulator(0L, 10_000L, hourOf)
        acc.onEvent(SessionAccumulator.ACTIVITY_RESUMED, "a.app", 4_000)
        acc.finish()

        assertEquals(6_000L, acc.appDurations["a.app"])
    }
}
