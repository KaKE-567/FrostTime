package com.frost.time.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.frost.time.data.AppUsageInfo
import com.frost.time.data.DashboardRange
import com.frost.time.data.RangeType
import com.frost.time.data.UiState
import com.frost.time.ui.components.*
import com.frost.time.ui.theme.Console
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

    LaunchedEffect(actionError) {
        actionError?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearActionError()
        }
    }

    if (selectedAppForDetail != null && uiState is UiState.Success) {
        val successData = (uiState as UiState.Success).data
        AppDetailScreen(
            appInfo = selectedAppForDetail!!,
            rangeLabel = selectedRange.label,
            hourlyBuckets = successData.hourlyBuckets,
            onBack = { selectedAppForDetail = null },
            onLaunchApp = { viewModel.launchApp(it) },
            onToggleFreeze = { pkg, freeze ->
                viewModel.toggleAppFreeze(pkg, freeze)
                selectedAppForDetail = selectedAppForDetail?.copy(isSuspended = freeze)
            },
        )
        return
    }

    if (showActivityDetail && uiState is UiState.Success) {
        val successData = (uiState as UiState.Success).data
        ActivityTimelineScreen(
            rangeLabel = selectedRange.label,
            hourlyBuckets = successData.hourlyBuckets,
            isRootActive = successData.isRootActive,
            onBack = { showActivityDetail = false },
            onLaunchApp = { viewModel.launchApp(it) },
            onToggleFreeze = { pkg, freeze -> viewModel.toggleAppFreeze(pkg, freeze) },
        )
        return
    }

    if (showDatePicker) {
        val initialUtcMillis = remember(selectedRange.startTime) {
            val localCal = Calendar.getInstance().apply { timeInMillis = selectedRange.startTime }
            Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(
                    localCal.get(Calendar.YEAR),
                    localCal.get(Calendar.MONTH),
                    localCal.get(Calendar.DAY_OF_MONTH),
                    0, 0, 0,
                )
            }.timeInMillis
        }
        val maxUtcMillis = remember {
            val today = Calendar.getInstance()
            Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(
                    today.get(Calendar.YEAR),
                    today.get(Calendar.MONTH),
                    today.get(Calendar.DAY_OF_MONTH),
                    23, 59, 59,
                )
            }.timeInMillis
        }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialUtcMillis,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= maxUtcMillis
            },
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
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
                    showDatePicker = false
                    datePickerState.selectedDateMillis?.let { viewModel.selectCustomDateFromUtcMillis(it) }
                }) {
                    Text("Select", color = Console.Accent, fontWeight = FontWeight.Medium)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel", color = Console.Muted)
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Console.Paper,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Console.Paper)
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
            ) {
                if (isSearchActive) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextField(
                            value = searchQuery,
                            onValueChange = viewModel::onSearchQueryChanged,
                            placeholder = { Text("Filter apps", color = Console.Muted) },
                            singleLine = true,
                            colors = consoleFieldColors(),
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = {
                            isSearchActive = false
                            viewModel.onSearchQueryChanged("")
                        }) {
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
                            IconButton(onClick = { showDatePicker = true }) {
                                Icon(
                                    Icons.Rounded.CalendarMonth,
                                    contentDescription = "Pick a date",
                                    tint = if (selectedRange.type == RangeType.CUSTOM) Console.Accent else Console.Muted,
                                )
                            }
                            IconButton(onClick = { isSearchActive = true }) {
                                Icon(Icons.Rounded.Search, contentDescription = "Search apps", tint = Console.Muted)
                            }
                            IconButton(onClick = { viewModel.loadDataForSelectedRange(showLoadingIndicator = true) }) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = Console.Muted)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                RangeFilterRow(
                    selectedRange = selectedRange,
                    currentMonthName = viewModel.currentMonthName,
                    onSelectToday = viewModel::selectToday,
                    onSelectYesterday = viewModel::selectYesterday,
                    onSelectThisWeek = viewModel::selectThisWeek,
                    onSelectThisMonth = viewModel::selectThisMonth,
                    onOpenCalendar = { showDatePicker = true },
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
                is UiState.Loading -> {
                    // Skeleton in the shape of the record, not a spinner in the middle.
                    LoadingSkeleton()
                }

                is UiState.NeedsUsageAccess -> {
                    UsageAccessScreen(
                        onOpenSettings = { viewModel.requestUsageAccess() },
                        onGrantRoot = { viewModel.loadDataForSelectedRange(showLoadingIndicator = true) },
                    )
                }

                is UiState.Error -> {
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
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Console.Muted,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(18.dp))
                        AccentButton("Try again") {
                            viewModel.loadDataForSelectedRange(showLoadingIndicator = true)
                        }
                    }
                }

                is UiState.Success -> {
                    val data = state.data
                    val filteredApps = remember(data.appList, searchQuery) {
                        if (searchQuery.isBlank()) data.appList
                        else data.appList.filter {
                            it.appName.contains(searchQuery, ignoreCase = true) ||
                                it.packageName.contains(searchQuery, ignoreCase = true)
                        }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(1.dp),
                    ) {
                        item {
                            Column(Modifier.padding(top = 6.dp, bottom = 4.dp)) {
                                HourRecord(
                                    totalScreenTimeMs = data.totalScreenTimeMs,
                                    hourlyBuckets = data.hourlyBuckets,
                                    rangeTitle = selectedRange.label,
                                )
                            }
                        }

                        item { PanelGap() }

                        item {
                            ConsolePanel {
                                BentoStatsRow(
                                    unlockCount = data.unlockCount,
                                    sessionCount = data.sessionCount,
                                    isRootActive = data.isRootActive,
                                )
                            }
                        }

                        // The record above already carries the day's shape and its peak, so this
                        // is one row of navigation rather than a second copy of the same chart.
                        if (data.hourlyBuckets.isNotEmpty()) {
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { showActivityDetail = true }
                                        .padding(vertical = 14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "Hour by hour",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Medium,
                                            color = Console.Ink,
                                        )
                                        Icon(
                                            Icons.Rounded.ChevronRight,
                                            contentDescription = "Open timeline",
                                            tint = Console.Muted,
                                            modifier = Modifier
                                                .padding(start = 2.dp)
                                                .size(16.dp),
                                        )
                                    }
                                    Text(
                                        text = "Every app, every hour",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Console.Muted,
                                    )
                                }
                            }
                        }

                        item {
                            Column(Modifier.padding(top = 26.dp)) {
                                Hairline()
                                Spacer(Modifier.height(16.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Bottom,
                                ) {
                                    Text(
                                        text = "Apps by time",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = Console.Ink,
                                    )
                                    Text(
                                        text = "${filteredApps.size} apps",
                                        style = MeasuredStyle.copy(fontSize = 12.sp),
                                        color = Console.Muted,
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                            }
                        }

                        // One panel, seams between rows: a table, not a stack of cards.
                        itemsIndexed(filteredApps, key = { _, it -> it.packageName }) { index, appItem ->
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .then(if (index == filteredApps.lastIndex) Modifier else Modifier),
                            ) {
                                AppUsageRow(
                                    item = appItem,
                                    index = index,
                                    isRootActive = data.isRootActive,
                                    onAppClick = { selectedAppForDetail = it },
                                    onLaunchApp = viewModel::launchApp,
                                    onToggleFreeze = viewModel::toggleAppFreeze,
                                )
                                if (index != filteredApps.lastIndex) Hairline()
                            }
                        }

                        item {
                            Spacer(Modifier.height(32.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PanelGap() = Spacer(Modifier.height(14.dp))

/** One primary control: amber fill, dark ink, 6px corner. */
@Composable
fun AccentButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Text(
        text = text,
        modifier = modifier
            .background(Console.Accent, ConsoleShape.control)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        style = MaterialTheme.typography.labelLarge,
        color = Console.AccentInk,
        fontWeight = FontWeight.Medium,
        textAlign = TextAlign.Center,
    )
}

@Composable
fun GhostButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Text(
        text = text,
        modifier = modifier
            .background(Console.Paper2, ConsoleShape.control)
            .border(1.dp, Console.Rule2, ConsoleShape.control)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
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

/**
 * Loading state in the shape of what is coming: a reading, a tick row, a couple of lines.
 */
@Composable
private fun LoadingSkeleton() {
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SkeletonBar(96.dp, 0.42f)
        SkeletonBar(56.dp, 1f)
        SkeletonBar(14.dp, 0.8f)
        Spacer(Modifier.height(4.dp))
        ConsolePanel {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(4) { SkeletonBar(14.dp, 0.9f - it * 0.12f) }
            }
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
        RangeChip("Today", selectedRange.type == RangeType.TODAY, onSelectToday)
        RangeChip("Yesterday", selectedRange.type == RangeType.YESTERDAY, onSelectYesterday)
        RangeChip("This week", selectedRange.type == RangeType.THIS_WEEK, onSelectThisWeek)
        RangeChip(currentMonthName, selectedRange.type == RangeType.THIS_MONTH, onSelectThisMonth)

        if (selectedRange.type == RangeType.CUSTOM) {
            RangeChip(selectedRange.label, true, onOpenCalendar)
        }
    }
}

/** A chip carries state only: selected is amber, the rest are a hairline on the panel step. */
@Composable
private fun RangeChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = text,
        modifier = Modifier
            .background(
                if (selected) Console.Accent else Console.Paper2,
                ConsoleShape.chip,
            )
            .border(
                1.dp,
                if (selected) Console.Accent else Console.Rule,
                ConsoleShape.chip,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        style = MaterialTheme.typography.labelMedium,
        color = if (selected) Console.AccentInk else Console.Ink2,
        fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
        maxLines = 1,
    )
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
            AccentButton("Open settings") { onOpenSettings() }
            GhostButton("Grant with root") { onGrantRoot() }
        }
    }
}
