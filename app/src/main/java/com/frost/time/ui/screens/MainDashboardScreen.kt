package com.frost.time.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.frost.time.data.AppUsageInfo
import com.frost.time.data.DashboardRange
import com.frost.time.data.RangeType
import com.frost.time.data.UiState
import com.frost.time.ui.components.*
import com.frost.time.ui.theme.Console
import com.frost.time.ui.theme.ConsoleMotion
import com.frost.time.ui.theme.ConsoleShape
import com.frost.time.ui.theme.MeasuredStyle
import java.util.Calendar
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainDashboardScreen(
    viewModel: DashboardViewModel,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsState()
    val selectedRange by viewModel.selectedRange.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val actionError by viewModel.actionError.collectAsState()

    var isSearchActive by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showActivityDetail by remember { mutableStateOf(false) }
    var selectedAppForDetail by remember { mutableStateOf<AppUsageInfo?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    // Held here rather than inside DashboardContent so it survives the screen swap: the
    // slot is disposed while the reader is in the timeline or an app's record, and a
    // state recreated there would drop them back at the top on the way back.
    val dashboardListState = rememberLazyListState()

    LaunchedEffect(actionError) {
        actionError?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearActionError()
        }
    }

    // The stack is the navigation: one entry per screen, top last. Back — gesture or
    // button — is handled once by PredictiveBackStack, which is also what makes the
    // gesture track the finger. Screens register no handlers of their own.
    val successData = uiState as? UiState.Success
    val entries = buildList {
        add(
            BackEntry("dashboard") {
                DashboardDestination(
                    uiState = uiState,
                    selectedRange = selectedRange,
                    searchQuery = searchQuery,
                    isSearchActive = isSearchActive,
                    onSearchActiveChange = {
                        isSearchActive = it
                        if (!it) viewModel.onSearchQueryChanged("")
                    },
                    onSearchQueryChanged = viewModel::onSearchQueryChanged,
                    showDatePicker = showDatePicker,
                    onOpenDatePicker = { showDatePicker = true },
                    onDismissDatePicker = { showDatePicker = false },
                    onSelectCustomDate = { viewModel.selectCustomDateFromUtcMillis(it) },
                    onRefresh = { viewModel.loadDataForSelectedRange(showLoadingIndicator = true) },
                    onSelectToday = viewModel::selectToday,
                    onSelectYesterday = viewModel::selectYesterday,
                    onSelectThisWeek = viewModel::selectThisWeek,
                    onSelectThisMonth = viewModel::selectThisMonth,
                    currentMonthName = viewModel.currentMonthName,
                    onOpenTimeline = { showActivityDetail = true },
                    onSelectApp = { selectedAppForDetail = it },
                    onLaunchApp = viewModel::launchApp,
                    onToggleFreeze = viewModel::toggleAppFreeze,
                    onRequestUsageAccess = viewModel::requestUsageAccess,
                    onRetry = { viewModel.loadDataForSelectedRange(showLoadingIndicator = true) },
                    snackbarHostState = snackbarHostState,
                    listState = dashboardListState,
                    modifier = modifier,
                )
            }
        )
        if (showActivityDetail && successData != null) {
            add(
                BackEntry("timeline") {
                    ActivityTimelineScreen(
                        rangeLabel = selectedRange.label,
                        hourlyBuckets = successData.data.hourlyBuckets,
                        isRootActive = successData.data.isRootActive,
                        onBack = { showActivityDetail = false },
                        onSelectApp = { selectedAppForDetail = it },
                        onLaunchApp = viewModel::launchApp,
                        onToggleFreeze = viewModel::toggleAppFreeze,
                    )
                }
            )
        }
        val app = selectedAppForDetail
        if (app != null && successData != null) {
            add(
                BackEntry("app:${app.packageName}") {
                    AppDetailScreen(
                        appInfo = app,
                        rangeLabel = selectedRange.label,
                        hourlyBuckets = successData.data.hourlyBuckets,
                        onBack = { selectedAppForDetail = null },
                        onLaunchApp = viewModel::launchApp,
                        onToggleFreeze = { pkg, freeze ->
                            viewModel.toggleAppFreeze(pkg, freeze)
                            selectedAppForDetail = selectedAppForDetail?.copy(isSuspended = freeze)
                        },
                        isRootActive = successData.data.isRootActive,
                    )
                }
            )
        }
    }

    PredictiveBackStack(
        entries = entries,
        onPop = {
            // Pop one level: an app record returns to whatever opened it.
            when {
                selectedAppForDetail != null -> selectedAppForDetail = null
                showActivityDetail -> showActivityDetail = false
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DashboardDestination(
    uiState: UiState,
    selectedRange: DashboardRange,
    searchQuery: String,
    isSearchActive: Boolean,
    onSearchActiveChange: (Boolean) -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    showDatePicker: Boolean,
    onOpenDatePicker: () -> Unit,
    onDismissDatePicker: () -> Unit,
    onSelectCustomDate: (Long) -> Unit,
    onRefresh: () -> Unit,
    onSelectToday: () -> Unit,
    onSelectYesterday: () -> Unit,
    onSelectThisWeek: () -> Unit,
    onSelectThisMonth: () -> Unit,
    currentMonthName: String,
    onOpenTimeline: () -> Unit,
    onSelectApp: (AppUsageInfo) -> Unit,
    onLaunchApp: (String) -> Unit,
    onToggleFreeze: (String, Boolean) -> Unit,
    onRequestUsageAccess: () -> Unit,
    onRetry: () -> Unit,
    snackbarHostState: SnackbarHostState,
    listState: LazyListState,
    modifier: Modifier = Modifier,
) {
    if (showDatePicker) {
        val initialUtcMillis = remember(selectedRange.startTime) {
            localDateToUtcMidnight(selectedRange.startTime)
        }
        val maxUtcMillis = remember { utcEndOfToday() }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialUtcMillis,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= maxUtcMillis
            },
        )
        DatePickerDialog(
            onDismissRequest = onDismissDatePicker,
            colors = DatePickerDefaults.colors(
                containerColor = Console.Paper2,
                titleContentColor = Console.Ink,
                headlineContentColor = Console.Ink,
                weekdayContentColor = Console.Muted,
                subheadContentColor = Console.Muted,
                yearContentColor = Console.Muted,
                currentYearContentColor = Console.Cool,
                selectedYearContentColor = Console.AccentInk,
                selectedYearContainerColor = Console.Accent,
                dayContentColor = Console.Ink2,
                selectedDayContentColor = Console.AccentInk,
                selectedDayContainerColor = Console.Accent,
                todayContentColor = Console.Cool,
                todayDateBorderColor = Console.Cool,
                dividerColor = Console.Rule,
            ),
            confirmButton = {
                TextButton(onClick = {
                    onDismissDatePicker()
                    datePickerState.selectedDateMillis?.let(onSelectCustomDate)
                }) {
                    Text("Select", color = Console.Accent, fontWeight = FontWeight.Medium)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissDatePicker) {
                    Text("Cancel", color = Console.Muted)
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }

    DashboardScaffold(
        uiState = uiState,
        selectedRange = selectedRange,
        searchQuery = searchQuery,
        isSearchActive = isSearchActive,
        onSearchActiveChange = onSearchActiveChange,
        onSearchQueryChanged = onSearchQueryChanged,
        onOpenDatePicker = onOpenDatePicker,
        onRefresh = onRefresh,
        onSelectToday = onSelectToday,
        onSelectYesterday = onSelectYesterday,
        onSelectThisWeek = onSelectThisWeek,
        onSelectThisMonth = onSelectThisMonth,
        currentMonthName = currentMonthName,
        onOpenTimeline = onOpenTimeline,
        onSelectApp = onSelectApp,
        onLaunchApp = onLaunchApp,
        onToggleFreeze = onToggleFreeze,
        onRequestUsageAccess = onRequestUsageAccess,
        onRetry = onRetry,
        snackbarHostState = snackbarHostState,
        listState = listState,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DashboardScaffold(
    uiState: UiState,
    selectedRange: DashboardRange,
    searchQuery: String,
    isSearchActive: Boolean,
    onSearchActiveChange: (Boolean) -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onOpenDatePicker: () -> Unit,
    onRefresh: () -> Unit,
    onSelectToday: () -> Unit,
    onSelectYesterday: () -> Unit,
    onSelectThisWeek: () -> Unit,
    onSelectThisMonth: () -> Unit,
    currentMonthName: String,
    onOpenTimeline: () -> Unit,
    onSelectApp: (AppUsageInfo) -> Unit,
    onLaunchApp: (String) -> Unit,
    onToggleFreeze: (String, Boolean) -> Unit,
    onRequestUsageAccess: () -> Unit,
    onRetry: () -> Unit,
    snackbarHostState: SnackbarHostState,
    listState: LazyListState,
    modifier: Modifier = Modifier,
) {
    FrostField(modifier) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        // Transparent so the drifting frost field behind the stack shows through every
        // screen; the scaffold is layout, not a painted surface.
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column(
                Modifier
                    .fillMaxWidth()
                    // A frost pane over the field: the drifting light shows through the
                    // bar rather than being cut off by an opaque strip.
                    .background(Console.Paper.copy(alpha = 0.72f))
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                AnimatedContent(
                    targetState = isSearchActive,
                    transitionSpec = {
                        fadeIn(tween(ConsoleMotion.VALUE_MS)) togetherWith fadeOut(tween(ConsoleMotion.VALUE_MS))
                    },
                    label = "searchSwap",
                ) { searching ->
                    if (searching) {
                        // Focusing on entry: the reader tapped the magnifier to type, so
                        // making them tap the field again is a wasted step. The keyboard
                        // request must wait one frame for the field to exist.
                        val focusRequester = remember { FocusRequester() }
                        LaunchedEffect(Unit) {
                            focusRequester.requestFocus()
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextField(
                                value = searchQuery,
                                onValueChange = onSearchQueryChanged,
                                placeholder = { Text("Filter apps", color = Console.Muted) },
                                singleLine = true,
                                colors = consoleFieldColors(),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                modifier = Modifier
                                    .weight(1f)
                                    .focusRequester(focusRequester),
                            )
                            IconButton(onClick = { onSearchActiveChange(false) }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Close search", tint = Console.Muted)
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = "FrostTime",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = Console.Ink,
                                )
                                Text(
                                    text = selectedRange.label,
                                    style = MeasuredStyle.copy(fontSize = 12.sp),
                                    color = Console.Muted,
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = onOpenDatePicker) {
                                    Icon(
                                        Icons.Rounded.CalendarMonth,
                                        contentDescription = "Pick a date",
                                        tint = if (selectedRange.type == RangeType.CUSTOM) Console.Accent else Console.Muted,
                                    )
                                }
                                IconButton(onClick = { onSearchActiveChange(true) }) {
                                    Icon(Icons.Rounded.Search, contentDescription = "Search apps", tint = Console.Muted)
                                }
                                IconButton(onClick = onRefresh) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = Console.Muted)
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                RangeFilterRow(
                    selectedRange = selectedRange,
                    currentMonthName = currentMonthName,
                    onSelectToday = onSelectToday,
                    onSelectYesterday = onSelectYesterday,
                    onSelectThisWeek = onSelectThisWeek,
                    onSelectThisMonth = onSelectThisMonth,
                    onOpenCalendar = onOpenDatePicker,
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (val state = uiState) {
                is UiState.Loading -> LoadingSkeleton()

                is UiState.NeedsUsageAccess -> UsageAccessScreen(
                    onOpenSettings = onRequestUsageAccess,
                    onGrantRoot = onRetry,
                )

                is UiState.Error -> ErrorState(state.message, onRetry)

                is UiState.Success -> {
                    val data = state.data
                    DashboardContent(
                        data = data,
                        searchQuery = searchQuery,
                        selectedRange = selectedRange,
                        onOpenTimeline = onOpenTimeline,
                        onSelectApp = onSelectApp,
                        onLaunchApp = onLaunchApp,
                        onToggleFreeze = onToggleFreeze,
                        listState = listState,
                    )
                }
            }
        }
    }
    }
}

@Composable
private fun DashboardContent(
    data: com.frost.time.data.UsageDashboardData,
    searchQuery: String,
    selectedRange: DashboardRange,
    onOpenTimeline: () -> Unit,
    onSelectApp: (AppUsageInfo) -> Unit,
    onLaunchApp: (String) -> Unit,
    onToggleFreeze: (String, Boolean) -> Unit,
    listState: LazyListState,
) {
    val filteredApps = remember(data.appList, searchQuery) {
        if (searchQuery.isBlank()) data.appList
        else data.appList.filter {
            it.appName.contains(searchQuery, ignoreCase = true) ||
                it.packageName.contains(searchQuery, ignoreCase = true)
        }
    }
    // While filtering, the record sections are noise between the field and the answers:
    // the reader typed to find an app, so the apps come first.
    val isFiltering = searchQuery.isNotBlank()

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        if (!isFiltering) {
            item {
                HeroReading(
                    totalScreenTimeMs = data.totalScreenTimeMs,
                    hourlyBuckets = data.hourlyBuckets,
                    rangeTitle = selectedRange.label,
                    rangeKey = selectedRange.startTime,
                )
            }

            // The day's shape: the wellbeing reading, above the raw counts.
            data.insights?.let { insights ->
                item {
                    Column(Modifier.padding(top = 18.dp)) {
                        Hairline()
                        Spacer(Modifier.height(16.dp))
                        DayShapeSection(insights = insights)
                        Spacer(Modifier.height(6.dp))
                    }
                }
            }

            // Verification strip: what the device counted, and how the app got it.
            item {
                Column(Modifier.padding(top = 18.dp)) {
                    Hairline()
                    Spacer(Modifier.height(14.dp))
                    EngineStrip(
                        unlockCount = data.unlockCount,
                        // The merged count, so this matches the wellbeing section above; the raw
                        // resume count would include every hop through the launcher.
                        sessionCount = data.insights?.sessionCount ?: data.sessionCount,
                        isRootActive = data.isRootActive,
                    )
                    Spacer(Modifier.height(14.dp))
                    Hairline()
                }
            }

            // The record above already carries the day's shape and its peak, so this
            // is one row of navigation rather than a second copy of the same chart.
            if (data.hourlyBuckets.isNotEmpty()) {
                item {
                    NavRow(
                        title = "Hour by hour",
                        subtitle = "Every app, every hour",
                        onClick = onOpenTimeline,
                    )
                }
            }
        }

        item {
            Column(Modifier.padding(top = if (isFiltering) 6.dp else 26.dp)) {
                if (!isFiltering) Hairline()
                if (!isFiltering) Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Text(
                        text = if (isFiltering) "Matching apps" else "Apps by time",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        color = Console.Ink,
                    )
                    Text(
                        text = if (filteredApps.size == 1) "1 app" else "${filteredApps.size} apps",
                        style = MeasuredStyle.copy(fontSize = 12.sp),
                        color = Console.Muted,
                    )
                }
                Spacer(Modifier.height(6.dp))
            }
        }

        if (filteredApps.isEmpty()) {
            item {
                EmptyApps(query = searchQuery, isLiveRange = selectedRange.isLive)
            }
        } else {
            // One panel, seams between rows: a table, not a stack of cards.
            itemsIndexed(filteredApps, key = { _, it -> it.packageName }) { index, appItem ->
                Column(Modifier.fillMaxWidth()) {
                    AppUsageRow(
                        item = appItem,
                        index = index,
                        isRootActive = data.isRootActive,
                        onAppClick = onSelectApp,
                        onLaunchApp = onLaunchApp,
                        onToggleFreeze = onToggleFreeze,
                    )
                    if (index != filteredApps.lastIndex) Hairline()
                }
            }
        }

        item { Spacer(Modifier.height(32.dp)) }
    }
}

/**
 * The page's one loud thing: the total, then the band that shows how it was spent.
 * The reading sits on the app's one glass pane — frosted, with a cold sheen and a single
 * glint as it appears — so the number reads as engraved under ice rather than printed on
 * a card.
 */
@Composable
private fun HeroReading(
    totalScreenTimeMs: Long,
    hourlyBuckets: List<com.frost.time.data.HourlyUsage>,
    rangeTitle: String,
    rangeKey: Long,
) {
    val peakBucket = remember(hourlyBuckets) { hourlyBuckets.maxByOrNull { it.durationMs } }
    // An empty day still has 24 buckets, all zero, so maxByOrNull hands back hour 0. It is
    // not a peak: highlighting it would draw an amber column and print "12 am" on a day
    // where nothing was measured.
    val peakHour = if ((peakBucket?.durationMs ?: 0L) > 0) peakBucket!!.hour else -1

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
    ) {
        PanelLabel("screen time, ${rangeTitle.lowercase()}")

        Spacer(Modifier.height(6.dp))

        Box(
            Modifier
                .fillMaxWidth()
                .clip(ConsoleShape.hero)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Console.Accent.copy(alpha = 0.14f),
                            Console.Glaze.copy(alpha = 0.10f),
                            Console.Paper2.copy(alpha = 0.42f),
                        ),
                    ),
                )
                .border(1.dp, Console.Glaze.copy(alpha = 0.20f), ConsoleShape.hero),
        ) {
            // The sheen and the one-time glint: what makes the pane read as glass.
            GlassSurface(
                modifier = Modifier.matchParentSize().clip(ConsoleShape.hero),
                fill = androidx.compose.ui.graphics.Color.Transparent,
            )
            Box(
                Modifier
                    .matchParentSize()
                    .clip(ConsoleShape.hero),
            ) {
                GlassGlint()
            }
            HourRecordBody(
                totalScreenTimeMs = totalScreenTimeMs,
                hourlyBuckets = hourlyBuckets,
                rangeTitle = rangeTitle,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            )
        }

        Spacer(Modifier.height(16.dp))

        HourBand(
            hourDurations = hourlyBuckets.toHourDurations(),
            highlightHour = peakHour,
            animateKey = rangeKey,
        )

        Spacer(Modifier.height(8.dp))
        HourAxis()

        Spacer(Modifier.height(16.dp))
        Hairline()
        Spacer(Modifier.height(14.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            RecordFact(
                label = "Busiest hour",
                value = if (peakHour >= 0) formatHour(peakHour) else "none",
                // Amber marks a reading. On an empty day there is no reading, so the
                // fallback stays muted instead of looking like a value.
                accent = peakHour >= 0,
                modifier = Modifier.weight(1f),
            )
            RecordFact(
                label = "Peak",
                value = if ((peakBucket?.durationMs ?: 0L) > 0) formatMinutes(peakBucket!!.durationMs) else "none",
                modifier = Modifier.weight(1f),
            )
            RecordFact(
                label = "Hours in use",
                value = hourlyBuckets.count { it.durationMs > 0 }.let { "$it/24" },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun HourRecordBody(
    totalScreenTimeMs: Long,
    hourlyBuckets: List<com.frost.time.data.HourlyUsage>,
    rangeTitle: String,
    modifier: Modifier = Modifier,
) {
    val hours = java.util.concurrent.TimeUnit.MILLISECONDS.toHours(totalScreenTimeMs)
    val minutes = java.util.concurrent.TimeUnit.MILLISECONDS.toMinutes(totalScreenTimeMs) % 60
    val activeHours = hourlyBuckets.count { it.durationMs > 0 }
    val display by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(ConsoleMotion.CHART_MS),
        label = "heroFade",
    )

    Column(modifier) {
        MeasuredText(
            value = formatHoursMinutes(hours, minutes),
            size = 76,
            lineHeight = 76,
            letterSpacing = -0.03f,
            modifier = Modifier.alpha(display),
        )
        // One sentence, and only when it adds something the facts row cannot: an empty
        // range says so here, because "none" in a facts row is easy to miss.
        if (totalScreenTimeMs == 0L) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Nothing measured for ${rangeTitle.lowercase()}.",
                style = MaterialTheme.typography.bodySmall,
                color = Console.Muted,
                modifier = Modifier.alpha(display),
            )
        }
    }
}

@Composable
private fun RecordFact(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
) {
    Column(modifier = modifier) {
        PanelLabel(label)
        Spacer(Modifier.height(3.dp))
        MeasuredText(
            value = value,
            size = 13,
            color = if (accent) Console.Accent else Console.Ink2,
        )
    }
}

@Composable
private fun EngineStrip(
    unlockCount: Int,
    sessionCount: Int,
    isRootActive: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EngineStat("$unlockCount", "Unlocks", Modifier.weight(1f))
        Box(
            Modifier
                .width(1.dp)
                .height(34.dp)
                .background(Console.Rule),
        )
        EngineStat("$sessionCount", "Sittings", Modifier.weight(1f).padding(start = 16.dp))
        Spacer(Modifier.width(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(6.dp)
                    .background(if (isRootActive) Console.Ok else Console.Muted, RoundedCornerShape(3.dp)),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (isRootActive) "root" else "no root",
                style = MaterialTheme.typography.labelSmall,
                color = Console.Muted,
            )
        }
    }
}

@Composable
private fun EngineStat(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = value,
            style = MeasuredStyle.copy(fontSize = 26.sp, lineHeight = 28.sp),
            color = Console.Ink,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Console.Muted,
        )
    }
}

/** A row that opens another screen: pressed feedback, a chevron, no card. */
@Composable
private fun NavRow(title: String, subtitle: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val alpha by animateFloatAsState(
        targetValue = if (pressed) 0.62f else 1f,
        animationSpec = tween(ConsoleMotion.PRESS_MS),
        label = "navPress",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(alpha)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                color = Console.Ink,
            )
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = Console.Muted,
                modifier = Modifier
                    .padding(start = 2.dp)
                    .size(16.dp),
            )
        }
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = Console.Muted,
        )
    }
}

@Composable
private fun EmptyApps(query: String, isLiveRange: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = when {
                query.isNotBlank() -> "No app matches “$query”"
                // A past day cannot fill in later, so "yet" would be a promise the record
                // will not keep; only the live range can still gain time.
                isLiveRange -> "Nothing measured yet"
                else -> "Nothing measured"
            },
            style = MaterialTheme.typography.titleSmall,
            color = Console.Ink2,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (query.isNotBlank()) {
                "Try a shorter search, or clear the filter to see every app."
            } else if (isLiveRange) {
                "Use your phone for a little while, then refresh. FrostTime reads the record; it does not watch."
            } else {
                "No screen time was recorded for this range. FrostTime reads the record; it does not watch."
            },
            style = MaterialTheme.typography.bodySmall,
            color = Console.Muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
    }
}

@Composable
private fun ErrorState(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "Could not read the record",
            style = MaterialTheme.typography.titleMedium,
            color = Console.Ink,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = Console.Muted,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(18.dp))
        AccentButton("Try again", onClick = onRetry)
    }
}

/**
 * One primary control: amber fill, dark ink, 6px corner. Pressing dips the control slightly
 * and dims it, so a tap is acknowledged at the point of contact rather than on the next
 * screen.
 */
@Composable
fun AccentButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = tween(ConsoleMotion.PRESS_MS),
        label = "accentPress",
    )
    Text(
        text = text,
        modifier = modifier
            .heightIn(min = 44.dp)
            .scale(scale)
            .background(Console.Accent, ConsoleShape.control)
            .clip(ConsoleShape.control)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        style = MaterialTheme.typography.labelLarge,
        color = Console.AccentInk,
        fontWeight = FontWeight.Medium,
        textAlign = TextAlign.Center,
    )
}

@Composable
fun GhostButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = tween(ConsoleMotion.PRESS_MS),
        label = "ghostPress",
    )
    Text(
        text = text,
        modifier = modifier
            .heightIn(min = 44.dp)
            .scale(scale)
            .background(Console.Paper2, ConsoleShape.control)
            .border(1.dp, Console.Rule2, ConsoleShape.control)
            .clip(ConsoleShape.control)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        style = MaterialTheme.typography.labelLarge,
        color = Console.Ink,
        textAlign = TextAlign.Center,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun consoleFieldColors() = TextFieldDefaults.colors(
    focusedContainerColor = Console.Paper3,
    unfocusedContainerColor = Console.Paper3,
    focusedIndicatorColor = Console.Cool,
    unfocusedIndicatorColor = Console.Rule,
    focusedTextColor = Console.Ink,
    unfocusedTextColor = Console.Ink,
    cursorColor = Console.Accent,
)

/** Loading in the shape of what is coming: a reading, a band, a couple of lines. */
@Composable
private fun LoadingSkeleton() {
    val pulse by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(700),
        label = "skeletonPulse",
    )
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SkeletonBar(14.dp, 0.30f)
        SkeletonBar(58.dp, 0.52f)
        SkeletonBar(96.dp, 1f)
        Spacer(Modifier.height(4.dp))
        SkeletonBar(12.dp, 0.7f)
        Spacer(Modifier.height(8.dp))
        repeat(3) { i ->
            SkeletonBar(14.dp, 0.9f - i * 0.12f)
        }
    }
}

@Composable
private fun SkeletonBar(height: androidx.compose.ui.unit.Dp, widthFraction: Float) {
    Box(
        Modifier
            .fillMaxWidth(widthFraction)
            .height(height)
            .background(Console.Paper2, ConsoleShape.chip),
    ) {}
}

@Composable
private fun RangeFilterRow(
    selectedRange: DashboardRange,
    currentMonthName: String,
    onSelectToday: () -> Unit,
    onSelectYesterday: () -> Unit,
    onSelectThisWeek: () -> Unit,
    onSelectThisMonth: () -> Unit,
    onOpenCalendar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SelectableChip("Today", selectedRange.type == RangeType.TODAY, onSelectToday)
        SelectableChip("Yesterday", selectedRange.type == RangeType.YESTERDAY, onSelectYesterday)
        SelectableChip("This week", selectedRange.type == RangeType.THIS_WEEK, onSelectThisWeek)
        SelectableChip(currentMonthName, selectedRange.type == RangeType.THIS_MONTH, onSelectThisMonth)

        if (selectedRange.type == RangeType.CUSTOM) {
            SelectableChip(selectedRange.label, true, onOpenCalendar)
        }
    }
}

@Composable
private fun UsageAccessScreen(
    onOpenSettings: () -> Unit,
    onGrantRoot: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        PanelLabel("Setup")
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Usage access",
            style = MaterialTheme.typography.headlineSmall,
            color = Console.Ink,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Android keeps this record. FrostTime reads it when you open the app and " +
                "runs nothing in the background. Grant usage access to start; root is optional " +
                "and only adds silent granting and app freezing.",
            style = MaterialTheme.typography.bodyMedium,
            color = Console.Muted,
            lineHeight = 21.sp,
        )
        Spacer(Modifier.height(22.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AccentButton("Open settings", onClick = onOpenSettings)
            GhostButton("Grant with root", onClick = onGrantRoot)
        }
    }
}

private fun localDateToUtcMidnight(localMillis: Long): Long {
    val localCal = Calendar.getInstance().apply { timeInMillis = localMillis }
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(
            localCal.get(Calendar.YEAR),
            localCal.get(Calendar.MONTH),
            localCal.get(Calendar.DAY_OF_MONTH),
            0, 0, 0,
        )
    }.timeInMillis
}

private fun utcEndOfToday(): Long {
    val today = Calendar.getInstance()
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(
            today.get(Calendar.YEAR),
            today.get(Calendar.MONTH),
            today.get(Calendar.DAY_OF_MONTH),
            23, 59, 59,
        )
    }.timeInMillis
}
