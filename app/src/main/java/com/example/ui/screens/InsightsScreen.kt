package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import com.example.data.model.EmployeeStat
import com.example.data.model.EnrichedShift
import com.example.data.model.ShiftAlert
import com.example.data.model.ShiftAlertType
import com.example.domain.ScheduleIntelligence
import com.example.ui.ScheduleUiState
import com.example.ui.components.KpiTile
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.SmartBadgeChip
import com.example.ui.theme.ScheduleTheme

@Composable
fun InsightsScreen(
    state: ScheduleUiState.Ready,
    onEditShift: (EnrichedShift) -> Unit,
    onHighlightEmployeeOnTable: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val snapshot = state.snapshot
    val colors = ScheduleTheme.colors
    val maxEmpMinutes = (snapshot.employeeStats.maxOfOrNull { it.totalMinutes } ?: 1).coerceAtLeast(1)

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Overview KPIs
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                KpiTile(
                    value = ScheduleIntelligence.formatHoursArabic(snapshot.totalMinutes),
                    label = "إجمالي الساعات",
                    containerColor = colors.shiftFill.copy(alpha = 0.6f),
                    contentColor = colors.shiftText,
                    modifier = Modifier.weight(1f)
                )
                KpiTile(
                    value = "${snapshot.employees.size}",
                    label = "موظف فعلي",
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    borderColor = colors.gridBorderSubtle,
                    modifier = Modifier.weight(1f)
                )
                KpiTile(
                    value = "${snapshot.conflictCount}",
                    label = "تعارض",
                    containerColor = if (snapshot.conflictCount > 0) colors.conflictFill else colors.successFill,
                    contentColor = if (snapshot.conflictCount > 0) colors.conflictText else colors.successText,
                    borderColor = if (snapshot.conflictCount > 0) colors.conflictBorder else colors.gridBorderSubtle,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Smart Alerts Section
        item {
            Spacer(modifier = Modifier.height(4.dp))
            SectionHeaderRow(
                title = "مركز التنبيهات الذكية",
                subtitle = "رصد التعارضات، تبعية المشرفين، والورديات الطويلة (+12 ساعة)"
            )
        }

        if (snapshot.alerts.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.successFill,
                    border = BorderStroke(1.dp, colors.gridBorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = colors.successText
                        )
                        Text(
                            text = "ممتاز! لا توجد أي تعارضات أو ملاحظات حالياً.",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.successText
                        )
                    }
                }
            }
        } else {
            items(snapshot.alerts, key = { "${it.type}_${it.shiftId}_${it.message}" }) { alert ->
                AlertItemCard(
                    alert = alert,
                    onClick = {
                        snapshot.shifts.find { it.id == alert.shiftId }?.let(onEditShift)
                    }
                )
            }
        }

        // Employee Hours Breakdown
        item {
            Spacer(modifier = Modifier.height(6.dp))
            SectionHeaderRow(
                title = "توزيع ساعات الموظفين",
                subtitle = "اضغط على أي موظف لتمييز وردياته داخل الجدول"
            )
        }

        items(snapshot.employeeStats, key = { "stat_${it.employee.id}" }) { stat ->
            EmployeeStatCard(
                stat = stat,
                maxMinutes = maxEmpMinutes,
                onClick = { onHighlightEmployeeOnTable(stat.employee.id) }
            )
        }

        // Day Coverage Summary
        item {
            Spacer(modifier = Modifier.height(6.dp))
            SectionHeaderRow(
                title = "ملخص التغطية اليومية"
            )
        }

        items(snapshot.dayCoverage, key = { "day_cov_${it.day.id}" }) { cov ->
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, colors.gridBorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .width(72.dp)
                                .background(colors.dayPanel, RoundedCornerShape(6.dp))
                                .padding(vertical = 8.dp)
                        ) {
                            Text(
                                text = cov.day.name,
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.dayPanelText
                            )
                        }
                        Column {
                            Text(
                                text = "${cov.shiftCount} وردية • ${cov.uniqueEmployees} موظف",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = if (cov.peakHour != null) {
                                    "الذروة: ${cov.peakCount} موظفين عند ${ScheduleIntelligence.formatArabicTime(cov.peakHour * 60)}"
                                } else {
                                    "لا توجد ورديات"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    SmartBadgeChip(
                        text = ScheduleIntelligence.formatHoursArabic(cov.totalMinutes),
                        backgroundColor = colors.shiftFill.copy(alpha = 0.6f),
                        contentColor = colors.shiftText
                    )
                }
            }
        }
    }
}

@Composable
private fun AlertItemCard(
    alert: ShiftAlert,
    onClick: () -> Unit
) {
    val colors = ScheduleTheme.colors
    val (bg, border, text, icon) = when (alert.type) {
        ShiftAlertType.TIME_CONFLICT -> Quad(colors.conflictFill, colors.conflictBorder, colors.conflictText, Icons.Default.Warning)
        ShiftAlertType.SUPERVISOR_MISSING -> Quad(colors.missingSupFill, colors.missingSupText, colors.missingSupText, Icons.Default.LinkOff)
        ShiftAlertType.LONG_SHIFT -> Quad(colors.overtimeFill, colors.overtimeBorder, colors.overtimeText, Icons.Outlined.AccessTime)
    }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = text,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = alert.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = text,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "اضغط لتعديل الوردية مباشرة",
                    style = MaterialTheme.typography.labelSmall,
                    color = text.copy(alpha = 0.8f)
                )
            }
        }
    }
}

@Composable
private fun EmployeeStatCard(
    stat: EmployeeStat,
    maxMinutes: Int,
    onClick: () -> Unit
) {
    val colors = ScheduleTheme.colors
    val progress = (stat.totalMinutes.toFloat() / maxMinutes.toFloat()).coerceIn(0f, 1f)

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
                        text = stat.employee.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (stat.employee.supervisorName.isNotBlank()) {
                        SmartBadgeChip(
                            text = "تبع ${stat.employee.supervisorName}",
                            backgroundColor = colors.dependencyFill,
                            contentColor = colors.dependencyText
                        )
                    }
                    if (stat.conflictCount > 0) {
                        SmartBadgeChip(
                            text = "${stat.conflictCount} تعارض",
                            backgroundColor = colors.conflictFill,
                            contentColor = colors.conflictText,
                            borderColor = colors.conflictBorder
                        )
                    }
                }
                Text(
                    text = ScheduleIntelligence.formatHoursArabic(stat.totalMinutes),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { progress },
                color = if (stat.conflictCount > 0) colors.conflictBorder else colors.shiftFillHighlight,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "${stat.shiftCount} ورديات" + if (stat.overnightCount > 0) " • ${stat.overnightCount} ليلية" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (stat.daysWorked.isEmpty()) "غير مجدول" else stat.daysWorked.joinToString("، "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
