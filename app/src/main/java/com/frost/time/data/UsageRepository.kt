package com.frost.time.data

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStats
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.Build
import android.os.Process
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar

class UsageRepository(private val context: Context) {

    /** Package metadata is stable for a session; decoding an icon per row per rebuild is not. */
    private class AppMeta(
        val appName: String,
        val icon: android.graphics.drawable.Drawable?,
        val isSystemApp: Boolean,
    )

    private val usageStatsManager =
        context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
    private val packageManager = context.packageManager
    private val appMetaCache = HashMap<String, AppMeta>()


    /**
     * Root is an upgrade, not a requirement: it silently grants usage access and enables
     * app freezing. Without it the dashboard still works off UsageStats.
     */
    suspend fun checkAndElevateRoot(): Boolean = withContext(Dispatchers.IO) {
        try {
            val shell = Shell.getShell()
            if (!shell.isRoot) return@withContext false

            // PACKAGE_USAGE_STATS is appop-backed, so this is the grant that matters.
            // DUMP is signature|privileged and cannot be granted at runtime.
            Shell.cmd("appops set ${context.packageName} GET_USAGE_STATS allow").exec()

            isPermissionGranted()
        } catch (e: Exception) {
            false
        }
    }

    fun isPermissionGranted(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun usageAccessSettingsIntent(): Intent =
        Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun metaFor(pkg: String): AppMeta = appMetaCache.getOrPut(pkg) {
        try {
            val info = packageManager.getApplicationInfo(pkg, 0)
            AppMeta(
                appName = packageManager.getApplicationLabel(info).toString(),
                icon = packageManager.getApplicationIcon(info),
                isSystemApp = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
            )
        } catch (e: Exception) {
            AppMeta(pkg, null, false)
        }
    }

    /**
     * Resolve every package's name and icon at once.
     *
     * A cold start used to walk the list serially, two PackageManager calls per app, and
     * the dashboard waited for all of them before drawing. PackageManager is a binder
     * service, so those calls are independent and can overlap; this does the whole set on
     * a bounded pool and drops the result into the cache the serial path reads.
     */
    private fun preloadMeta(packages: Collection<String>) {
        val missing = packages.filter { it !in appMetaCache }
        if (missing.isEmpty()) return
        val pool = java.util.concurrent.Executors.newFixedThreadPool(4)
        try {
            val futures = missing.map { pkg -> pool.submit { metaFor(pkg) } }
            futures.forEach { it.get() }
        } finally {
            pool.shutdown()
        }
        decodeIcons(packages)
    }

    /**
     * Decode each icon to the bitmap the rows will draw, once per package. A 96px decode is
     * a few milliseconds on a cold cache and the list can hold dozens of apps, so doing it
     * here, off the UI thread, keeps the first frame from decoding while it scrolls.
     */
    private fun decodeIcons(packages: Collection<String>) {
        val pool = java.util.concurrent.Executors.newFixedThreadPool(3)
        try {
            packages.map { pkg ->
                pool.submit {
                    AppIconCache.put(
                        pkg,
                        try {
                            appMetaCache[pkg]?.icon?.let { drawable ->
                                drawable.toBitmap(96, 96).asImageBitmap()
                            }
                        } catch (e: Exception) {
                            null
                        },
                    )
                }
            }.forEach { it.get() }
        } finally {
            pool.shutdown()
        }
    }

    /**
     * One pass over the event stream for the whole range. The previous version re-queried
     * events once per day inside a loop, which is O(days × events).
     */
    private fun collectEvents(queryStart: Long, queryEnd: Long): SessionAccumulator {
        val calendar = Calendar.getInstance()
        val accumulator = SessionAccumulator(queryStart, queryEnd) { instant ->
            calendar.timeInMillis = instant
            calendar[Calendar.HOUR_OF_DAY]
        }

        // Look back so a session that began before midnight is not lost.
        val events = try {
            usageStatsManager.queryEvents(queryStart - 24 * 3_600_000L, queryEnd)
        } catch (e: Exception) {
            null
        }

        if (events != null) {
            val event = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                accumulator.onEvent(
                    type = event.eventType,
                    pkg = event.packageName ?: "",
                    timestamp = event.timeStamp,
                )
            }
        }
        accumulator.finish()
        return accumulator
    }

    /**
     * UsageStats' totals disagree with the event stream on some OEMs. Taking the larger of
     * the two per package, capped at the elapsed time, stops one source's blind spot from
     * erasing an app's usage.
     *
     * `queryUsageStats` returns one entry per package per day, so entries are grouped into
     * day buckets first and summed; keeping only the largest entry would turn a week into
     * its busiest single day.
     */
    private fun systemTotals(startTime: Long, endTime: Long): Map<String, Long> {
        val raw = try {
            usageStatsManager.queryUsageStats(
                UsageStatsManager.INTERVAL_DAILY,
                startTime - 12 * 3_600_000L,
                endTime + 12 * 3_600_000L
            ) ?: emptyList()
        } catch (e: Exception) {
            return emptyMap()
        }

        val singleDay = (endTime - startTime) <= 86_400_000L
        val totals = mutableMapOf<String, Long>()
        val seenBuckets = HashMap<String, MutableSet<Long>>()
        for (stat: UsageStats in raw) {
            val pkg = stat.packageName ?: continue
            if (pkg == SessionAccumulator.SKIP_PACKAGE || pkg == SessionAccumulator.SKIP_SYSTEM_UI) continue
            val duration = stat.totalTimeInForeground
            if (duration <= 0) continue
            if (stat.lastTimeStamp < startTime || stat.firstTimeStamp > endTime) continue

            // One day: entries outside the exact window can still bleed in, so take the best.
            if (singleDay) {
                totals[pkg] = maxOf(totals[pkg] ?: 0L, duration)
            } else {
                // Per-day entries: a repeated bucket must not be counted twice.
                val bucketKey = stat.firstTimeStamp / 86_400_000L
                val seen = seenBuckets.getOrPut(pkg) { mutableSetOf() }
                if (seen.add(bucketKey)) totals[pkg] = (totals[pkg] ?: 0L) + duration
            }
        }
        return totals
    }

    suspend fun fetchDashboardDataForRange(
        startTime: Long,
        endTime: Long,
        isToday: Boolean
    ): UsageDashboardData = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val effectiveEnd = if (isToday) now else endTime
        val maxElapsed = (effectiveEnd - startTime).coerceAtLeast(0L)

        val events = collectEvents(startTime, effectiveEnd)
        val system = systemTotals(startTime, effectiveEnd)
        val packages = events.appDurations.keys + system.keys

        // Overlap the metadata lookup with nothing else that touches PackageManager, but
        // start it before the merge below so the slowest part of a cold start runs first.
        preloadMeta(packages)

        val durations = HashMap<String, Long>(packages.size)
        for (pkg in packages) {
            val merged = maxOf(events.appDurations[pkg] ?: 0L, system[pkg] ?: 0L)
            val capped = minOf(merged, maxElapsed)
            if (capped >= 10_000L) durations[pkg] = capped
        }

        val totalTimeMs = durations.values.sum()

        // Suspension is asked once per package per load, not once per hour bucket: the
        // hourly list below can hold the same package in up to 24 buckets.
        val suspensionCache = HashMap<String, Boolean>()
        fun suspended(pkg: String): Boolean =
            suspensionCache.getOrPut(pkg) { isSuspended(pkg) }

        val appList = durations.entries
            .sortedByDescending { it.value }
            .map { (pkg, timeMs) ->
                val meta = metaFor(pkg)
                AppUsageInfo(
                    packageName = pkg,
                    appName = meta.appName,
                    icon = meta.icon,
                    durationMs = timeMs,
                    percentage = if (totalTimeMs > 0) timeMs.toFloat() / totalTimeMs else 0f,
                    isSystemApp = meta.isSystemApp,
                    isSuspended = suspended(pkg),
                    launchCount = events.appLaunchCounts[pkg] ?: 0,
                )
            }

        val maxHour = events.hourlyDurations.maxOrNull()?.coerceAtLeast(1L) ?: 1L
        val hourlyBuckets = (0..23).map { hour ->
            val hourTotal = events.hourlyDurations[hour]
            val topApps = events.hourlyAppDurations[hour].entries
                .sortedByDescending { it.value }
                .map { (pkg, dur) ->
                    val meta = metaFor(pkg)
                    AppUsageInfo(
                        packageName = pkg,
                        appName = meta.appName,
                        icon = meta.icon,
                        durationMs = dur,
                        percentage = if (hourTotal > 0) dur.toFloat() / hourTotal else 0f,
                        isSystemApp = meta.isSystemApp,
                        isSuspended = suspended(pkg),
                        // Carried through so the detail screen opened from the timeline
                        // shows the app's opens, not a zero the bucket never held.
                        launchCount = events.appLaunchCounts[pkg] ?: 0,
                    )
                }
            HourlyUsage(
                hour = hour,
                durationMs = hourTotal,
                percentage = (hourTotal.toFloat() / maxHour).coerceIn(0f, 1f),
                unlockCount = events.hourlyUnlocks[hour],
                topApps = topApps,
            )
        }

        UsageDashboardData(
            totalScreenTimeMs = totalTimeMs,
            unlockCount = events.unlockCount,
            sessionCount = events.sessionCount,
            mostUsedApp = appList.firstOrNull()?.appName ?: "None",
            hourlyBuckets = hourlyBuckets,
            appList = appList,
            isRootActive = Shell.isAppGrantedRoot() == true,
            insights = InsightCalculator.compute(
                sessionIntervals = events.sessionIntervals,
                hourlyDurations = events.hourlyDurations,
                totalScreenTimeMs = totalTimeMs,
                appList = appList,
                sessionCount = events.sessionCount,
            ),
        )
    }

    private fun isSuspended(pkg: String): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        return try {
            packageManager.isPackageSuspended(pkg)
        } catch (e: Exception) {
            false
        }
    }

    suspend fun freezeApp(packageName: String): Boolean = withContext(Dispatchers.IO) {
        Shell.cmd(
            "pm suspend $packageName",
            "am force-stop $packageName"
        ).exec().isSuccess
    }

    suspend fun unfreezeApp(packageName: String): Boolean = withContext(Dispatchers.IO) {
        Shell.cmd("pm unsuspend $packageName").exec().isSuccess
    }

    fun openApp(packageName: String) {
        try {
            val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
            }
        } catch (e: Exception) {
            // App vanished between listing and tap.
        }
    }
}
