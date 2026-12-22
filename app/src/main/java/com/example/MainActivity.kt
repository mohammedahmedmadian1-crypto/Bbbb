package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ViewTimeline
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.ViewTimeline
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.ScheduleTab
import com.example.ui.ScheduleUiState
import com.example.ui.ScheduleViewModel
import com.example.ui.components.ColumnOptionsSheet
import com.example.ui.components.DayOptionsSheet
import com.example.ui.components.EmptyScheduleState
import com.example.ui.components.ShiftEditorSheet
import com.example.ui.screens.InsightsScreen
import com.example.ui.screens.ManageScreen
import com.example.ui.screens.ScheduleGridScreen
import com.example.ui.screens.TimelineScreen
import com.example.ui.theme.SmartScheduleTheme
import com.example.util.ScheduleExportUtil

class MainActivity : ComponentActivity() {
    private val viewModel: ScheduleViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            var isDarkMode by remember { mutableStateOf(false) }
            SmartScheduleTheme(darkTheme = isDarkMode) {
                SmartScheduleApp(
                    viewModel = viewModel,
                    isDarkMode = isDarkMode,
                    onToggleDarkMode = { isDarkMode = !isDarkMode }
                )
            }
        }
    }
}

private data class NavDestination(
    val tab: ScheduleTab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val NavDestinations = listOf(
    NavDestination(ScheduleTab.TABLE, "الجدول", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth),
    NavDestination(ScheduleTab.TIMELINE, "الخط الزمني", Icons.Filled.ViewTimeline, Icons.Outlined.ViewTimeline),
    NavDestination(ScheduleTab.INSIGHTS, "التحليلات", Icons.Filled.Analytics, Icons.Outlined.Analytics),
    NavDestination(ScheduleTab.MANAGE, "الإدارة", Icons.Filled.Settings, Icons.Outlined.Settings)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SmartScheduleApp(
    viewModel: ScheduleViewModel,
    isDarkMode: Boolean,
    onToggleDarkMode: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val editorTarget by viewModel.editorTarget.collectAsStateWithLifecycle()
    val dayActionTarget by viewModel.dayActionTarget.collectAsStateWithLifecycle()
    val columnActionTarget by viewModel.columnActionTarget.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    var showShareMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val readyState = uiState as? ScheduleUiState.Ready
    val activeTab = readyState?.activeTab ?: ScheduleTab.TABLE
    val alertCount = readyState?.snapshot?.let {
        it.conflictCount + it.supervisorWarningCount
    } ?: 0

    // Handle system Back button inside secondary tabs or search mode
    BackHandler(enabled = readyState != null && (readyState.isSearchVisible || readyState.activeTab != ScheduleTab.TABLE)) {
        if (readyState != null) {
            if (readyState.isSearchVisible && readyState.activeTab == ScheduleTab.TABLE) {
                viewModel.toggleSearch()
            } else {
                viewModel.selectTab(ScheduleTab.TABLE)
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        titleContentColor = MaterialTheme.colorScheme.onPrimary,
                        actionIconContentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    title = {
                        Column {
                            Text(
                                text = "جدول المواعيد",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = when (activeTab) {
                                    ScheduleTab.TABLE -> "الجدول الذكي للورديات"
                                    ScheduleTab.TIMELINE -> "التغطية والخط الزمني"
                                    ScheduleTab.INSIGHTS -> "التحليلات والتنبيهات"
                                    ScheduleTab.MANAGE -> "إدارة الموظفين والأقسام"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                            )
                        }
                    },
                    actions = {
                        if (activeTab == ScheduleTab.TABLE && readyState != null) {
                            IconButton(
                                onClick = viewModel::toggleSearch,
                                modifier = Modifier.testTag("topbar_search_button")
                            ) {
                                Icon(Icons.Default.Search, contentDescription = "بحث")
                            }
                        }
                        if (readyState != null) {
                            Box {
                                IconButton(
                                    onClick = { showShareMenu = true },
                                    modifier = Modifier.testTag("topbar_share_button")
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = "مشاركة الجدول")
                                }
                                DropdownMenu(
                                    expanded = showShareMenu,
                                    onDismissRequest = { showShareMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("تصدير كصورة (واتساب)") },
                                        leadingIcon = { Icon(Icons.Outlined.Image, contentDescription = null) },
                                        onClick = {
                                            showShareMenu = false
                                            val ok = ScheduleExportUtil.shareScheduleImage(context, readyState.snapshot)
                                            if (!ok) viewModel.notifyMessage("تعذّر تصدير صورة الجدول")
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("مشاركة كنص منسّق") },
                                        leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                                        onClick = {
                                            showShareMenu = false
                                            ScheduleExportUtil.sharePlainText(
                                                context,
                                                ScheduleExportUtil.buildFormattedText(readyState.snapshot)
                                            )
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("تصدير ملف CSV (Excel)") },
                                        leadingIcon = { Icon(Icons.Outlined.TableChart, contentDescription = null) },
                                        onClick = {
                                            showShareMenu = false
                                            val ok = ScheduleExportUtil.shareCsv(context, readyState.snapshot)
                                            if (!ok) viewModel.notifyMessage("تعذّر تصدير ملف CSV")
                                        }
                                    )
                                }
                            }
                        }
                        Box {
                            IconButton(
                                onClick = { showMoreMenu = true },
                                modifier = Modifier.testTag("topbar_more_button")
                            ) {
                                Icon(Icons.Default.MoreVert, contentDescription = "خيارات إضافية")
                            }
                            DropdownMenu(
                                expanded = showMoreMenu,
                                onDismissRequest = { showMoreMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("ترتيب زمني ذكي للورديات") },
                                    leadingIcon = { Icon(Icons.Outlined.Sort, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        viewModel.smartSortAllByTime()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (isDarkMode) "الوضع النهاري" else "الوضع الليلي") },
                                    leadingIcon = {
                                        Icon(
                                            if (isDarkMode) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        onToggleDarkMode()
                                    }
                                )
                            }
                        }
                    }
                )
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp
                    ) {
                        NavDestinations.forEach { dest ->
                            val selected = activeTab == dest.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    if (dest.tab == ScheduleTab.INSIGHTS && alertCount > 0) {
                                        BadgedBox(
                                            badge = { Badge { Text("$alertCount") } }
                                        ) {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.label
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    }
                                },
                                label = { Text(dest.label, style = MaterialTheme.typography.labelMedium) },
                                colors = NavigationBarItemDefaults.colors(
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.testTag("nav_tab_${dest.tab.name.lowercase()}")
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (readyState != null &&
                    (activeTab == ScheduleTab.TABLE || activeTab == ScheduleTab.TIMELINE) &&
                    readyState.snapshot.days.isNotEmpty() &&
                    readyState.snapshot.columns.isNotEmpty()
                ) {
                    FloatingActionButton(
                        onClick = {
                            val defaultDay = readyState.selectedTimelineDayId ?: readyState.snapshot.days.first().id
                            val defaultCol = readyState.snapshot.columns.first().id
                            viewModel.openNewShift(dayId = defaultDay, columnId = defaultCol)
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("fab_add_shift")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "إضافة وردية جديدة")
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.navigationBarsPadding()
                    ) {
                        Spacer(modifier = Modifier.size(12.dp))
                        NavDestinations.forEach { dest ->
                            val selected = activeTab == dest.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    if (dest.tab == ScheduleTab.INSIGHTS && alertCount > 0) {
                                        BadgedBox(badge = { Badge { Text("$alertCount") } }) {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.label
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    }
                                },
                                label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    when (val state = uiState) {
                        is ScheduleUiState.Loading -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.size(12.dp))
                                Text("جاري تحميل الجدول…", style = MaterialTheme.typography.bodyMedium)
                            }
                        }

                        is ScheduleUiState.Error -> {
                            EmptyScheduleState(
                                title = "تعذّر تحميل البيانات",
                                subtitle = state.message
                            )
                        }

                        is ScheduleUiState.Ready -> {
                            when (state.activeTab) {
                                ScheduleTab.TABLE -> ScheduleGridScreen(
                                    state = state,
                                    onCellClick = viewModel::openEditShift,
                                    onEmptySlotClick = { dayId, colId, rowIdx ->
                                        viewModel.openNewShift(dayId, colId, rowIdx)
                                    },
                                    onDayHeaderClick = viewModel::openDayOptions,
                                    onColumnHeaderClick = viewModel::openColumnOptions,
                                    onFocusEmployee = viewModel::focusEmployee,
                                    onSearchChange = viewModel::updateSearchQuery,
                                    onToggleSmartBadges = viewModel::toggleSmartBadges,
                                    onToggleCompactGrid = viewModel::toggleCompactGrid,
                                    onJumpToInsights = { viewModel.selectTab(ScheduleTab.INSIGHTS) },
                                    onAddDayClick = { viewModel.selectTab(ScheduleTab.MANAGE) }
                                )

                                ScheduleTab.TIMELINE -> TimelineScreen(
                                    state = state,
                                    onSelectDay = viewModel::selectTimelineDay,
                                    onShiftClick = viewModel::openEditShift
                                )

                                ScheduleTab.INSIGHTS -> InsightsScreen(
                                    state = state,
                                    onEditShift = viewModel::openEditShift,
                                    onHighlightEmployeeOnTable = viewModel::jumpToEmployeeOnTable
                                )

                                ScheduleTab.MANAGE -> ManageScreen(
                                    state = state,
                                    onAddDay = viewModel::addDay,
                                    onDayOptions = viewModel::openDayOptions,
                                    onAddColumn = viewModel::addColumn,
                                    onColumnOptions = viewModel::openColumnOptions,
                                    onSaveEmployee = viewModel::saveEmployee,
                                    onDeleteEmployee = viewModel::deleteEmployee,
                                    onSmartSort = viewModel::smartSortAllByTime,
                                    onRestoreDefault = viewModel::restoreDefaultSchedule,
                                    onShareImage = {
                                        val ok = ScheduleExportUtil.shareScheduleImage(context, state.snapshot)
                                        if (!ok) viewModel.notifyMessage("تعذّر تصدير صورة الجدول")
                                    },
                                    onShareText = {
                                        ScheduleExportUtil.sharePlainText(
                                            context,
                                            ScheduleExportUtil.buildFormattedText(state.snapshot)
                                        )
                                    },
                                    onShareCsv = {
                                        val ok = ScheduleExportUtil.shareCsv(context, state.snapshot)
                                        if (!ok) viewModel.notifyMessage("تعذّر تصدير ملف CSV")
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Shift Editor Bottom Sheet
    val target = editorTarget
    if (target != null && readyState != null) {
        ShiftEditorSheet(
            target = target,
            snapshot = readyState.snapshot,
            onDismiss = viewModel::closeShiftEditor,
            onSave = viewModel::saveShift,
            onDelete = viewModel::deleteShift,
            onDuplicateToDay = { destDayId ->
                target.existingShift?.let { viewModel.duplicateShiftToDay(it, destDayId) }
            }
        )
    }

    // Day Options Sheet
    val dayTarget = dayActionTarget
    if (dayTarget != null && readyState != null) {
        DayOptionsSheet(
            day = dayTarget,
            allDays = readyState.snapshot.days,
            onDismiss = viewModel::closeDayOptions,
            onRename = { newName -> viewModel.renameDay(dayTarget, newName) },
            onCopyToDay = { targetId, replace -> viewModel.copyDayShifts(dayTarget.id, targetId, replace) },
            onAddShift = {
                viewModel.closeDayOptions()
                val colId = readyState.snapshot.columns.firstOrNull()?.id ?: return@DayOptionsSheet
                viewModel.openNewShift(dayTarget.id, colId)
            },
            onDelete = { viewModel.deleteDay(dayTarget.id) }
        )
    }

    // Column Options Sheet
    val colTarget = columnActionTarget
    if (colTarget != null && readyState != null) {
        ColumnOptionsSheet(
            column = colTarget,
            canDelete = readyState.snapshot.columns.size > 1,
            onDismiss = viewModel::closeColumnOptions,
            onRename = { newName -> viewModel.renameColumn(colTarget, newName) },
            onDelete = { viewModel.deleteColumn(colTarget.id) }
        )
    }
}
