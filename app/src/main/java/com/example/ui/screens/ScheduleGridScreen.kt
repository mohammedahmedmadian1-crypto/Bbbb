package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.EnrichedShift
import com.example.data.model.ScheduleColumnEntity
import com.example.data.model.ScheduleDayEntity
import com.example.domain.ScheduleIntelligence
import com.example.ui.ScheduleUiState
import com.example.ui.components.EmptyScheduleState
import com.example.ui.components.KpiTile
import com.example.ui.components.LtrTimeText
import com.example.ui.components.SmartBadgeChip
import com.example.ui.theme.ScheduleTheme

@Composable
fun ScheduleGridScreen(
    state: ScheduleUiState.Ready,
    onCellClick: (EnrichedShift) -> Unit,
    onEmptySlotClick: (dayId: Long, columnId: Long, rowIndex: Int) -> Unit,
    onDayHeaderClick: (ScheduleDayEntity) -> Unit,
    onColumnHeaderClick: (ScheduleColumnEntity) -> Unit,
    onFocusEmployee: (Long?) -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleSmartBadges: () -> Unit,
    onToggleCompactGrid: () -> Unit,
    onJumpToInsights: () -> Unit,
    onAddDayClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val snapshot = state.snapshot
    val colors = ScheduleTheme.colors
    val query = state.searchQuery.trim()
    val focusedId = state.focusedEmployeeId

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Collapsible Search Bar
        AnimatedVisibility(visible = state.isSearchVisible) {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("ابحث باسم الموظف أو الملاحظة…") },
                singleLine = true,
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = "مسح البحث")
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag("schedule_search_input")
            )
        }

        // Slim Smart KPI Summary Bar
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            KpiTile(
                value = "${snapshot.totalShiftCount}",
                label = "وردية",
                containerColor = colors.shiftFill.copy(alpha = 0.55f),
                contentColor = colors.shiftText,
                modifier = Modifier.weight(1f)
            )
            KpiTile(
                value = ScheduleIntelligence.formatHoursArabic(snapshot.totalMinutes),
                label = "إجمالي الساعات",
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                borderColor = colors.gridBorderSubtle,
                modifier = Modifier.weight(1.25f)
            )
            KpiTile(
                value = "${snapshot.conflictCount}",
                label = "تعارضات",
                containerColor = if (snapshot.conflictCount > 0) colors.conflictFill else colors.successFill,
                contentColor = if (snapshot.conflictCount > 0) colors.conflictText else colors.successText,
                borderColor = if (snapshot.conflictCount > 0) colors.conflictBorder else colors.gridBorderSubtle,
                onClick = onJumpToInsights,
                modifier = Modifier
                    .weight(1f)
                    .testTag("kpi_conflicts_tile")
            )
            KpiTile(
                value = "${snapshot.longShiftCount + snapshot.supervisorWarningCount}",
                label = "تنبيهات",
                containerColor = if ((snapshot.longShiftCount + snapshot.supervisorWarningCount) > 0) {
                    colors.overtimeFill
                } else {
                    MaterialTheme.colorScheme.surface
                },
                contentColor = if ((snapshot.longShiftCount + snapshot.supervisorWarningCount) > 0) {
                    colors.overtimeText
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                borderColor = if ((snapshot.longShiftCount + snapshot.supervisorWarningCount) > 0) {
                    colors.overtimeBorder
                } else {
                    colors.gridBorderSubtle
                },
                onClick = onJumpToInsights,
                modifier = Modifier
                    .weight(1f)
                    .testTag("kpi_warnings_tile")
            )
        }

        // Quick View Controls + Employee Highlight Strip
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 2.dp)
        ) {
            FilterChip(
                selected = state.showSmartBadges,
                onClick = onToggleSmartBadges,
                leadingIcon = {
                    Icon(
                        imageVector = if (state.showSmartBadges) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = {
                    Text(
                        if (state.showSmartBadges) "مؤشرات ذكية" else "نمط كلاسيكي",
                        style = MaterialTheme.typography.labelMedium
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                modifier = Modifier.testTag("toggle_smart_badges_chip")
            )

            FilterChip(
                selected = !state.compactGrid,
                onClick = onToggleCompactGrid,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.ViewColumn,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = {
                    Text(
                        if (state.compactGrid) "عرض مضغوط" else "عرض واسع",
                        style = MaterialTheme.typography.labelMedium
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                ),
                modifier = Modifier.testTag("toggle_density_chip")
            )

            if (focusedId != null) {
                FilterChip(
                    selected = true,
                    onClick = { onFocusEmployee(null) },
                    leadingIcon = { Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    label = { Text("عرض الكل", style = MaterialTheme.typography.labelMedium) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
            }

            snapshot.employees.forEach { emp ->
                val isSelected = focusedId == emp.id
                FilterChip(
                    selected = isSelected,
                    onClick = { onFocusEmployee(emp.id) },
                    label = {
                        Text(
                            emp.name,
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = colors.shiftFillHighlight,
                        selectedLabelColor = colors.shiftText
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (snapshot.days.isEmpty()) {
            EmptyScheduleState(
                title = "لا توجد أيام في الجدول",
                subtitle = "أضف يوماً جديداً لبدء تنظيم الورديات.",
                action = {
                    Button(onClick = onAddDayClick) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("إضافة يوم")
                    }
                }
            )
            return@Column
        }

        // Main Classic Spreadsheet Grid (with optional horizontal scroll for wide mode / extra columns)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp)
        ) {
            val colCount = snapshot.columns.size.coerceAtLeast(1)
            val dayColWidth = if (state.compactGrid && maxWidth < 500.dp) 62.dp else 84.dp
            val useHorizontalScroll = !state.compactGrid || colCount > 3 || maxWidth < 340.dp
            val dataColWidth: Dp = if (useHorizontalScroll) {
                if (state.compactGrid) 142.dp else 210.dp
            } else {
                ((maxWidth - dayColWidth) / colCount).coerceAtLeast(96.dp)
            }
            val totalGridWidth = dayColWidth + (dataColWidth * colCount)

            val hScroll = rememberScrollState()

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (useHorizontalScroll) Modifier.horizontalScroll(hScroll) else Modifier)
            ) {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 96.dp),
                    modifier = Modifier
                        .width(totalGridWidth)
                        .fillMaxHeight()
                ) {
                    items(snapshot.days, key = { it.id }) { day ->
                        DaySpreadsheetBlock(
                            day = day,
                            columns = snapshot.columns,
                            shifts = snapshot.shifts.filter { it.dayId == day.id },
                            dayColWidth = dayColWidth,
                            dataColWidth = dataColWidth,
                            compact = state.compactGrid,
                            showSmartBadges = state.showSmartBadges,
                            focusedEmployeeId = focusedId,
                            searchQuery = query,
                            onDayHeaderClick = { onDayHeaderClick(day) },
                            onColumnHeaderClick = onColumnHeaderClick,
                            onCellClick = onCellClick,
                            onEmptySlotClick = onEmptySlotClick
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun DaySpreadsheetBlock(
    day: ScheduleDayEntity,
    columns: List<ScheduleColumnEntity>,
    shifts: List<EnrichedShift>,
    dayColWidth: Dp,
    dataColWidth: Dp,
    compact: Boolean,
    showSmartBadges: Boolean,
    focusedEmployeeId: Long?,
    searchQuery: String,
    onDayHeaderClick: () -> Unit,
    onColumnHeaderClick: (ScheduleColumnEntity) -> Unit,
    onCellClick: (EnrichedShift) -> Unit,
    onEmptySlotClick: (dayId: Long, columnId: Long, rowIndex: Int) -> Unit
) {
    val colors = ScheduleTheme.colors
    val maxRowUsed = shifts.maxOfOrNull { it.rowIndex + 1 } ?: 0
    // Keep at least 1 empty row below the fullest column so new shifts are always one tap away
    val totalRows = maxOf(day.minRows, maxRowUsed + 1).coerceAtLeast(4)
    val rowHeight = when {
        compact && showSmartBadges -> 62.dp
        compact -> 50.dp
        else -> 50.dp
    }
    val headerBarHeight = 32.dp
    val totalBlockHeight = headerBarHeight + (rowHeight * totalRows)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, colors.gridBorder)
    ) {
        // Rightmost pinned Day panel (cool gray #C6C9CB matching attached image!)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .width(dayColWidth)
                .height(totalBlockHeight)
                .background(colors.dayPanel)
                .border(0.5.dp, colors.gridBorder)
                .clickable(onClick = onDayHeaderClick)
                .padding(horizontal = 4.dp)
                .testTag("day_panel_${day.id}")
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = day.name,
                    color = colors.dayPanelText,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                    maxLines = 2
                )
                if (showSmartBadges && shifts.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = colors.headerBar.copy(alpha = 0.2f)
                    ) {
                        Text(
                            text = "${shifts.size}",
                            color = colors.dayPanelText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                }
            }
        }

        // Columns container
        Row(modifier = Modifier.weight(1f)) {
            columns.forEach { col ->
                val shiftsByRow = shifts
                    .filter { it.columnId == col.id }
                    .associateBy { it.rowIndex }

                Column(modifier = Modifier.width(dataColWidth)) {
                    // Dark slate gray header bar matching the attached image dividers
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(headerBarHeight)
                            .background(colors.headerBar)
                            .border(0.5.dp, colors.gridBorder)
                            .clickable { onColumnHeaderClick(col) }
                            .padding(horizontal = 4.dp)
                            .testTag("column_header_${day.id}_${col.id}")
                    ) {
                        Text(
                            text = col.name,
                            color = colors.headerBarText,
                            style = MaterialTheme.typography.labelLarge,
                            fontSize = if (compact) 11.sp else 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Shift Rows (filled sage green cells + empty crisp white tappable slots)
                    for (rowIdx in 0 until totalRows) {
                        val shift = shiftsByRow[rowIdx]
                        if (shift != null) {
                            val matchesFocus = (focusedEmployeeId == null || shift.employeeId == focusedEmployeeId) &&
                                (searchQuery.isEmpty() ||
                                    shift.employeeName.contains(searchQuery, ignoreCase = true) ||
                                    shift.note.contains(searchQuery, ignoreCase = true))

                            FilledShiftCell(
                                shift = shift,
                                rowHeight = rowHeight,
                                compact = compact,
                                showSmartBadges = showSmartBadges,
                                highlighted = (focusedEmployeeId == shift.employeeId) ||
                                    (searchQuery.isNotEmpty() && matchesFocus),
                                dimmed = !matchesFocus,
                                onClick = { onCellClick(shift) }
                            )
                        } else {
                            EmptyShiftCell(
                                rowHeight = rowHeight,
                                isFirstEmpty = rowIdx == (shiftsByRow.keys.maxOrNull()?.plus(1) ?: 0),
                                onClick = { onEmptySlotClick(day.id, col.id, rowIdx) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilledShiftCell(
    shift: EnrichedShift,
    rowHeight: Dp,
    compact: Boolean,
    showSmartBadges: Boolean,
    highlighted: Boolean,
    dimmed: Boolean,
    onClick: () -> Unit
) {
    val colors = ScheduleTheme.colors
    val bgColor = when {
        showSmartBadges && shift.hasConflict -> colors.conflictFill
        showSmartBadges && shift.hasMissingSupervisor -> colors.missingSupFill
        highlighted -> colors.shiftFillHighlight
        else -> colors.shiftFill
    }
    val borderColor = when {
        showSmartBadges && shift.hasConflict -> colors.conflictBorder
        else -> colors.gridBorder
    }
    val textColor = when {
        showSmartBadges && shift.hasConflict -> colors.conflictText
        showSmartBadges && shift.hasMissingSupervisor -> colors.missingSupText
        else -> colors.shiftText
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .height(rowHeight)
            .heightIn(min = 48.dp)
            .alpha(if (dimmed) 0.30f else 1f)
            .background(bgColor)
            .border(if (shift.hasConflict && showSmartBadges) 1.2.dp else 0.5.dp, borderColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 2.dp)
            .testTag("shift_cell_${shift.id}")
    ) {
        if (!compact) {
            // Wide Classic Excel style: single horizontal line just like the user's screenshot!
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = shift.displayTitle,
                    color = textColor,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(5.dp))
                LtrTimeText(
                    text = "(${ScheduleIntelligence.formatRangeCompact(shift.startMinutes, shift.endMinutes)})",
                    color = textColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (showSmartBadges && shift.hasConflict) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = "تعارض زمني",
                        tint = colors.conflictBorder,
                        modifier = Modifier.size(14.dp)
                    )
                } else if (showSmartBadges && shift.isLongShift) {
                    Spacer(modifier = Modifier.width(4.dp))
                    SmartBadgeChip(
                        text = ScheduleIntelligence.formatHoursArabic(shift.durationMinutes),
                        backgroundColor = colors.overtimeFill,
                        contentColor = colors.overtimeText,
                        borderColor = colors.overtimeBorder
                    )
                }
            }
        } else {
            // Compact fit-on-phone style: 2 ultra-clean lines + crisp optional badges
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = shift.displayTitle,
                    color = textColor,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                LtrTimeText(
                    text = ScheduleIntelligence.formatRangeCompact(shift.startMinutes, shift.endMinutes),
                    color = textColor.copy(alpha = 0.92f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (showSmartBadges) {
                    Spacer(modifier = Modifier.height(1.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (shift.hasConflict) {
                            SmartBadgeChip(
                                text = "تعارض",
                                backgroundColor = colors.conflictBorder,
                                contentColor = androidx.compose.ui.graphics.Color.White
                            )
                        } else if (shift.hasMissingSupervisor) {
                            SmartBadgeChip(
                                text = "مشرف",
                                backgroundColor = colors.missingSupText,
                                contentColor = androidx.compose.ui.graphics.Color.White
                            )
                        } else {
                            SmartBadgeChip(
                                text = ScheduleIntelligence.formatHoursArabic(shift.durationMinutes),
                                backgroundColor = if (shift.isLongShift) colors.overtimeFill else colors.shiftFillAlt,
                                contentColor = if (shift.isLongShift) colors.overtimeText else colors.shiftText,
                                borderColor = if (shift.isLongShift) colors.overtimeBorder else null,
                                icon = if (shift.isLongShift) Icons.Outlined.AccessTime else null
                            )
                        }
                        if (shift.supervisorName.isNotBlank() && !shift.hasMissingSupervisor) {
                            Icon(
                                imageVector = Icons.Default.Link,
                                contentDescription = "موظف تابع لمشرف",
                                tint = colors.dependencyText,
                                modifier = Modifier.size(11.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyShiftCell(
    rowHeight: Dp,
    isFirstEmpty: Boolean,
    onClick: () -> Unit
) {
    val colors = ScheduleTheme.colors
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .height(rowHeight)
            .heightIn(min = 48.dp)
            .background(colors.emptyCell)
            .border(0.5.dp, colors.gridBorder)
            .clickable(onClick = onClick)
    ) {
        if (isFirstEmpty) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "إضافة وردية في هذه الخانة",
                tint = colors.gridBorderSubtle,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
