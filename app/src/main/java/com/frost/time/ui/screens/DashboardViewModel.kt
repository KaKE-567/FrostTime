package com.frost.time.ui.screens

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.frost.time.data.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class DashboardViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = UsageRepository(application)

    private val _uiState = MutableStateFlow<UiState>(UiState.Loading)
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    val currentMonthName: String =
        SimpleDateFormat("MMMM", Locale.getDefault()).format(Calendar.getInstance().time)

    private val _selectedRange = MutableStateFlow(createTodayRange())
    val selectedRange: StateFlow<DashboardRange> = _selectedRange.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private var foregroundTickerJob: Job? = null
    private var loadJob: Job? = null

    /** Set when a freeze or unfreeze command fails, so the screen can say so. */
    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    fun clearActionError() {
        _actionError.value = null
    }

    init {
        loadDataForSelectedRange(showLoadingIndicator = true)
    }

    fun onResume() {
        if (isLiveRange(_selectedRange.value)) {
            loadDataForSelectedRange(showLoadingIndicator = false)
            startForegroundTicker()
        }
    }

    fun onPause() = stopForegroundTicker()

    // The rule lives on DashboardRange so the screen's copy and the ticker cannot drift.
    private fun isLiveRange(range: DashboardRange) = range.isLive

    private fun startForegroundTicker() {
        stopForegroundTicker()
        foregroundTickerJob = viewModelScope.launch {
            while (isActive) {
                delay(10_000L) // Only while the screen is on and the range still moves.
                if (isLiveRange(_selectedRange.value)) {
                    loadDataForSelectedRange(showLoadingIndicator = false)
                }
            }
        }
    }

    private fun stopForegroundTicker() {
        foregroundTickerJob?.cancel()
        foregroundTickerJob = null
    }

    fun selectToday() = select(createTodayRange())

    fun selectYesterday() = select(createYesterdayRange())

    fun selectThisWeek() = select(createThisWeekRange())

    fun selectThisMonth() = select(createThisMonthRange())

    private fun select(range: DashboardRange) {
        if (range == _selectedRange.value) return
        _selectedRange.value = range
        // Live ranges follow the clock; fixed ones do not, so the ticker is pointless.
        if (isLiveRange(range)) startForegroundTicker() else stopForegroundTicker()
        loadDataForSelectedRange(showLoadingIndicator = false)
    }

    fun selectCustomDateFromUtcMillis(utcMillis: Long) {
        // The DatePicker reports a UTC-midnight instant; build the range in local time.
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcMillis }
        val localCal = Calendar.getInstance().apply {
            clear()
            set(
                utcCal.get(Calendar.YEAR),
                utcCal.get(Calendar.MONTH),
                utcCal.get(Calendar.DAY_OF_MONTH),
                0, 0, 0
            )
        }

        val today = Calendar.getInstance()
        val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        when {
            sameDay(localCal, today) -> selectToday()
            sameDay(localCal, yesterday) -> selectYesterday()
            else -> select(
                DashboardRange(
                    type = RangeType.CUSTOM,
                    startTime = localCal.timeInMillis,
                    endTime = localCal.timeInMillis + 86_400_000L - 1L,
                    label = SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(localCal.time),
                    isToday = false
                )
            )
        }
    }

    private fun sameDay(a: Calendar, b: Calendar) =
        a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR) &&
            a.get(Calendar.YEAR) == b.get(Calendar.YEAR)

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
    }

    fun loadDataForSelectedRange(showLoadingIndicator: Boolean = false) {
        // The ticker can fire while a previous load is still reading events; the newest
        // range wins, so cancel the stale one instead of queueing it behind it.
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            if (showLoadingIndicator || _uiState.value !is UiState.Success) {
                _uiState.value = UiState.Loading
            }

            // A usage grant cannot be revoked while the app is open, and the refresh ticker
            // would otherwise run a root shell command every 10 s. Only check when it lapses.
            if (!repository.isPermissionGranted()) {
                repository.checkAndElevateRoot()
            }
            if (!repository.isPermissionGranted()) {
                _uiState.value = UiState.NeedsUsageAccess
                return@launch
            }

            val range = _selectedRange.value
            val queryEnd = if (isLiveRange(range)) System.currentTimeMillis() else range.endTime

            try {
                _uiState.value = UiState.Success(
                    repository.fetchDashboardDataForRange(
                        startTime = range.startTime,
                        endTime = queryEnd,
                        isToday = range.isToday
                    )
                )
            } catch (e: CancellationException) {
                // A newer load cancelled this one; that is the design, not a failure.
                throw e
            } catch (e: Exception) {
                if (_uiState.value !is UiState.Success) {
                    _uiState.value = UiState.Error(e.message ?: "Could not read usage data")
                }
            }
        }
    }

    /** Opens the system Usage Access screen so a non-root device can still use the app. */
    fun requestUsageAccess() {
        viewModelScope.launch {
            getApplication<Application>().startActivity(repository.usageAccessSettingsIntent())
        }
    }

    fun launchApp(packageName: String) = repository.openApp(packageName)

    fun toggleAppFreeze(packageName: String, freeze: Boolean) {
        viewModelScope.launch {
            val ok = if (freeze) repository.freezeApp(packageName) else repository.unfreezeApp(packageName)
            if (!ok) {
                _actionError.value =
                    if (freeze) "Could not freeze $packageName" else "Could not unfreeze $packageName"
            }
            loadDataForSelectedRange(showLoadingIndicator = false)
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopForegroundTicker()
    }

    companion object {
        fun createTodayRange(): DashboardRange {
            val midnight = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            return DashboardRange(RangeType.TODAY, midnight, System.currentTimeMillis(), "Today", isToday = true)
        }

        fun createYesterdayRange(): DashboardRange {
            val midnight = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, -1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            return DashboardRange(RangeType.YESTERDAY, midnight, midnight + 86_400_000L - 1L, "Yesterday")
        }

        fun createThisWeekRange(): DashboardRange {
            val monday = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                val sinceMonday = (get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7
                add(Calendar.DAY_OF_YEAR, -sinceMonday)
            }
            return DashboardRange(
                RangeType.THIS_WEEK,
                monday.timeInMillis,
                System.currentTimeMillis(),
                "This Week Total"
            )
        }

        fun createThisMonthRange(): DashboardRange {
            val first = Calendar.getInstance().apply {
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            return DashboardRange(
                RangeType.THIS_MONTH,
                first.timeInMillis,
                System.currentTimeMillis(),
                "${SimpleDateFormat("MMMM", Locale.getDefault()).format(first.time)} Total"
            )
        }
    }
}
