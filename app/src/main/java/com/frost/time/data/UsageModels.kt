package com.frost.time.data

import android.graphics.drawable.Drawable

enum class RangeType {
    TODAY,
    YESTERDAY,
    THIS_WEEK,
    THIS_MONTH,
    CUSTOM
}

data class DashboardRange(
    val type: RangeType,
    val startTime: Long,
    val endTime: Long,
    val label: String,
    val isToday: Boolean = false
) {
    /**
     * A range whose end is still moving: its numbers can grow while the reader watches,
     * so it is refreshed on a ticker and its empty state can say "yet". A closed range
     * (a past day) will never gain time.
     */
    val isLive: Boolean
        get() = isToday || type == RangeType.THIS_WEEK || type == RangeType.THIS_MONTH
}

data class HourlyUsage(
    val hour: Int,
    val durationMs: Long,
    val percentage: Float,
    val unlockCount: Int = 0,
    val topApps: List<AppUsageInfo> = emptyList()
)

data class AppUsageInfo(
    val packageName: String,
    val appName: String,
    val icon: Drawable?,
    val durationMs: Long,
    val percentage: Float,
    val isSystemApp: Boolean = false,
    val isSuspended: Boolean = false,
    val launchCount: Int = 0
)

/**
 * What the record says about how the day was spent, in plain terms.
 *
 * These are all derived from events the device already logged — no model, no inference,
 * no background work. Each one answers a question a person actually asks of a screen
 * time app: "how long was each sitting?", "did I keep coming back?", "am I scrolling
 * late?", "is a single app eating my day?"
 */
data class WellbeingInsights(
    /** How long the longest uninterrupted stretch in front of the screen lasted. */
    val longestSessionMs: Long,
    /** Median uninterrupted session; the typical sitting rather than the worst one. */
    val typicalSessionMs: Long,
    /** Mean gap between one session ending and the next beginning, where a gap exists. */
    val typicalGapMs: Long,
    /** Share of the day's screen time that happened after 22:00 local. */
    val lateNightShare: Float,
    /** Screen minutes after 22:00. */
    val lateNightMs: Long,
    /** How many separate sittings the day held. */
    val sessionCount: Int,
    /** Fraction of screen time held by the single largest app, 0..1. */
    val topAppShare: Float,
    /** Apps opened once and never again in the range — a restlessness signal. */
    val fleetingAppCount: Int,
)

data class UsageDashboardData(
    val totalScreenTimeMs: Long,
    val unlockCount: Int,
    val sessionCount: Int,
    val mostUsedApp: String,
    val hourlyBuckets: List<HourlyUsage>,
    val appList: List<AppUsageInfo>,
    val isRootActive: Boolean = false,
    val insights: WellbeingInsights? = null,
)

sealed interface UiState {
    data object Loading : UiState

    /** Usage access is the only hard requirement: read it, then the dashboard works. */
    data object NeedsUsageAccess : UiState
    data class Success(val data: UsageDashboardData) : UiState
    data class Error(val message: String) : UiState
}
