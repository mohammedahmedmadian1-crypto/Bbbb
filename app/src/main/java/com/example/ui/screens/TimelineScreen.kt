package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.EnrichedShift
import com.example.domain.ScheduleIntelligence
import com.example.ui.ScheduleUiState
import com.example.ui.components.EmptyScheduleState
import com.example.ui.components.LtrTimeText
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.SmartBadgeChip
import com.example.ui.theme.ScheduleTheme

// Timeline spans 8:00 AM (8*60=480) to 4:00 AM next day (28*60=1680) => 20 hours
private const val TIMELINE_START_HOUR = 8
private const val TIMELINE_END_HOUR = 28
private const val TIMELINE_TOTAL_MINUTES = (TIMELINE_END_HOUR - TIMELINE_START_HOUR) * 60

@Composable
fun TimelineScreen(
    state: ScheduleUiState.Ready,
    onSelectDay: (Long) -> Unit,
    onShiftClick: (EnrichedShift) -> Unit,
    modifier: Modifier = Modifier
) {
    val snapshot = state.snapshot
    val colors = ScheduleTheme.colors
    val selectedDay = snapshot.days.find { it.id == state.selectedTimelineDayId } ?: snapshot.days.firstOrNull()

    if (selectedDay == null) {
        EmptyScheduleState(
            title = "لا توجد أيام لعرضها",
            subtitle = "أضف أياماً في الجدول لعرض الخط الزمني للتغطية."
        )
        return
    }

    val dayShifts = snapshot.shifts
        .filter { it.dayId == selectedDay.id }
        .sortedWith(compareBy({ it.columnId }, { it.startMinutes }))

    val hourCounts = (TIMELINE_START_HOUR until TIMELINE_END_HOUR).map { h ->
        h to ScheduleIntelligence.countActiveAtHour(dayShifts, h)
    }
    val maxActive = (hourCounts.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Day Switcher Chips
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            snapshot.days.forEach { day ->
                val selected = day.id == selectedDay.id
                val count = snapshot.shifts.count { it.dayId == day.id }
                FilterChip(
                    selected = selected,
                    onClick = { onSelectDay(day.id) },
                    label = { Text("${day.name} ($count)") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Hourly Staff Coverage Bar Chart
            item {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, colors.gridBorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        SectionHeaderRow(
                            title = "التغطية بالساعة — يوم ${selectedDay.name}",
                            subtitle = "ذروة التواجد: $maxActive موظفين في نفس الساعة"
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.Bottom,
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .height(104.dp)
                        ) {
                            hourCounts.forEach { (hourOffset, count) ->
                                val fraction = if (maxActive == 0) 0f else count.toFloat() / maxActive
                                val hourLabel = ScheduleIntelligence.formatCompactTime((hourOffset % 24) * 60)
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Bottom,
                                    modifier = Modifier
                                        .width(34.dp)
                                        .fillMaxHeight()
                                ) {
                                    Text(
                                        text = if (count > 0) "$count" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Box(
                                        modifier = Modifier
                                            .width(22.dp)
                                            .height((fraction * 62).dp.coerceAtLeast(if (count > 0) 6.dp else 2.dp))
                                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                            .background(
                                                when {
                                                    count == 0 -> colors.gridBorderSubtle.copy(alpha = 0.4f)
                                                    count == maxActive -> MaterialTheme.colorScheme.primary
                                                    else -> colors.shiftFill
                                                }
                                            )
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    LtrTimeText(
                                        text = hourLabel.replace("m", ""),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 9.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Gantt Timeline Bars grouped by column
            snapshot.columns.forEach { col ->
                val colShifts = dayShifts.filter { it.columnId == col.id }
                if (colShifts.isNotEmpty()) {
                    item(key = "col_header_${col.id}") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colors.headerBar, RoundedCornerShape(6.dp))
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "${col.name} (${colShifts.size} ورديات)",
                                color = colors.headerBarText,
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                    }

                    items(colShifts, key = { "tl_${it.id}" }) { shift ->
                        TimelineShiftBarCard(
                            shift = shift,
                            onClick = { onShiftClick(shift) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TimelineShiftBarCard(
    shift: EnrichedShift,
    onClick: () -> Unit
) {
    val colors = ScheduleTheme.colors
    val range = ScheduleIntelligence.toExpandedRange(shift.startMinutes, shift.endMinutes)
    val startClamped = (range.first - TIMELINE_START_HOUR * 60).coerceIn(0, TIMELINE_TOTAL_MINUTES)
    val endClamped = (range.second - TIMELINE_START_HOUR * 60).coerceIn(startClamped, TIMELINE_TOTAL_MINUTES)
    val startRatio = startClamped.toFloat() / TIMELINE_TOTAL_MINUTES
    val widthRatio = ((endClamped - startClamped).toFloat() / TIMELINE_TOTAL_MINUTES).coerceAtLeast(0.05f)

    val barColor = when {
        shift.hasConflict -> colors.conflictFill
        shift.hasMissingSupervisor -> colors.missingSupFill
        shift.isLongShift -> colors.overtimeFill
        else -> colors.shiftFill
    }
    val barBorder = when {
        shift.hasConflict -> colors.conflictBorder
        shift.isLongShift -> colors.overtimeBorder
        else -> colors.gridBorder
    }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, colors.gridBorderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = shift.displayTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (shift.supervisorName.isNotBlank()) {
                        Icon(
                            imageVector = Icons.Default.Link,
                            contentDescription = "تابع لمشرف",
                            tint = colors.dependencyText,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    if (shift.hasConflict) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "تعارض",
                            tint = colors.conflictBorder,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LtrTimeText(
                        text = ScheduleIntelligence.formatRangeCompact(shift.startMinutes, shift.endMinutes),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp
                    )
                    SmartBadgeChip(
                        text = ScheduleIntelligence.formatHoursArabic(shift.durationMinutes),
                        backgroundColor = barColor,
                        contentColor = colors.shiftText,
                        borderColor = barBorder
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Horizontal Gantt Track (8am -> 4am next day)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp))
                    .border(0.5.dp, colors.gridBorderSubtle, RoundedCornerShape(4.dp))
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (startRatio > 0f) {
                        Spacer(modifier = Modifier.weight(startRatio))
                    }
                    Box(
                        modifier = Modifier
                            .weight(widthRatio)
                            .fillMaxHeight()
                            .background(barColor, RoundedCornerShape(4.dp))
                            .border(1.dp, barBorder, RoundedCornerShape(4.dp))
                    )
                    val endGap = (1f - startRatio - widthRatio).coerceAtLeast(0f)
                    if (endGap > 0f) {
                        Spacer(modifier = Modifier.weight(endGap))
                    }
                }
            }

            Spacer(modifier = Modifier.height(3.dp))
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                LtrTimeText("8am", MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 9.sp)
                LtrTimeText("2pm", MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 9.sp)
                LtrTimeText("8pm", MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 9.sp)
                LtrTimeText("2am", MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 9.sp)
            }
        }
    }
}
