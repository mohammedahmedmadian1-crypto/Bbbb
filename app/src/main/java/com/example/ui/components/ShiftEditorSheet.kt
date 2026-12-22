package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.NightlightRound
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ScheduleSnapshot
import com.example.domain.ScheduleIntelligence
import com.example.ui.ShiftEditorTarget
import com.example.ui.theme.ScheduleTheme

private val QuickStartHours = listOf(8, 9, 10, 11, 12, 13, 14, 16, 17, 18, 20)
private val QuickEndHours = listOf(16, 18, 20, 22, 23, 0, 1, 2, 3, 4)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShiftEditorSheet(
    target: ShiftEditorTarget,
    snapshot: ScheduleSnapshot,
    onDismiss: () -> Unit,
    onSave: (
        shiftId: Long?,
        dayId: Long,
        columnId: Long,
        employeeName: String,
        startMinutes: Int,
        endMinutes: Int,
        note: String,
        supervisorName: String,
        rowIndex: Int?
    ) -> Unit,
    onDelete: (Long) -> Unit,
    onDuplicateToDay: (Long) -> Unit
) {
    val existing = target.existingShift
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = ScheduleTheme.colors

    var selectedDayId by remember(target) { mutableLongStateOf(target.dayId) }
    var selectedColumnId by remember(target) { mutableLongStateOf(target.columnId) }
    var employeeName by remember(target) { mutableStateOf(existing?.employeeName ?: "") }
    var startMinutes by remember(target) { mutableIntStateOf(existing?.startMinutes ?: 12 * 60) }
    var endMinutes by remember(target) { mutableIntStateOf(existing?.endMinutes ?: 2 * 60) }
    var note by remember(target) { mutableStateOf(existing?.note ?: "") }
    var supervisorName by remember(target) { mutableStateOf(existing?.supervisorName ?: "") }
    var showDuplicateRow by remember { mutableStateOf(false) }

    val durationMinutes by remember {
        derivedStateOf { ScheduleIntelligence.calculateDurationMinutes(startMinutes, endMinutes) }
    }
    val isOvernight by remember {
        derivedStateOf { ScheduleIntelligence.isOvernightShift(startMinutes, endMinutes) }
    }
    val isInvalidSameTime by remember {
        derivedStateOf {
            ScheduleIntelligence.normalizeMinutes(startMinutes) == ScheduleIntelligence.normalizeMinutes(endMinutes)
        }
    }

    // Live pre-save smart conflict check against existing shifts on the selected day
    val liveConflictWarning by remember(selectedDayId, employeeName, startMinutes, endMinutes, snapshot) {
        derivedStateOf {
            val clean = employeeName.trim()
            if (clean.isEmpty() || isInvalidSameTime) return@derivedStateOf null
            val candidateRange = ScheduleIntelligence.toExpandedRange(startMinutes, endMinutes)
            val overlap = snapshot.shifts.firstOrNull { other ->
                other.dayId == selectedDayId &&
                    other.id != existing?.id &&
                    other.employeeName.equals(clean, ignoreCase = true) &&
                    ScheduleIntelligence.rangesOverlap(
                        candidateRange,
                        ScheduleIntelligence.toExpandedRange(other.startMinutes, other.endMinutes)
                    )
            }
            overlap?.let {
                "تنبيه تعارض: $clean مجدول بالفعل في ${it.columnName} (${ScheduleIntelligence.formatRangeCompact(it.startMinutes, it.endMinutes)})"
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (existing == null) "إضافة وردية جديدة" else "تعديل الوردية",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "إغلاق")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Day selection
            Text("اليوم", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                snapshot.days.forEach { day ->
                    FilterChip(
                        selected = selectedDayId == day.id,
                        onClick = { selectedDayId = day.id },
                        label = { Text(day.name) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colors.shiftFill,
                            selectedLabelColor = colors.shiftText
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Column selection
            Text("القسم / المجموعة", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                snapshot.columns.forEach { col ->
                    FilterChip(
                        selected = selectedColumnId == col.id,
                        onClick = { selectedColumnId = col.id },
                        label = { Text(col.name) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colors.headerBar,
                            selectedLabelColor = colors.headerBarText
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Employee name input + real roster quick pick
            OutlinedTextField(
                value = employeeName,
                onValueChange = { employeeName = it },
                label = { Text("اسم الموظف") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("shift_employee_input")
            )

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                snapshot.employees.forEach { emp ->
                    val selected = employeeName.trim().equals(emp.name, ignoreCase = true)
                    FilterChip(
                        selected = selected,
                        onClick = {
                            employeeName = emp.name
                            if (note.isBlank() && emp.defaultNote.isNotBlank()) note = emp.defaultNote
                            if (supervisorName.isBlank() && emp.supervisorName.isNotBlank()) supervisorName = emp.supervisorName
                        },
                        label = { Text(emp.name, style = MaterialTheme.typography.bodySmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(14.dp))

            // Start Time stepper + quick presets
            TimeStepperSection(
                label = "وقت البداية",
                minutes = startMinutes,
                quickHours = QuickStartHours,
                onMinutesChange = { startMinutes = it }
            )

            Spacer(modifier = Modifier.height(12.dp))

            // End Time stepper + quick presets
            TimeStepperSection(
                label = "وقت النهاية",
                minutes = endMinutes,
                quickHours = QuickEndHours,
                onMinutesChange = { endMinutes = it }
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Live Smart Duration & Status Banner
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = when {
                    isInvalidSameTime || liveConflictWarning != null -> colors.conflictFill
                    durationMinutes > ScheduleIntelligence.LONG_SHIFT_THRESHOLD_MINUTES -> colors.overtimeFill
                    else -> colors.shiftFill.copy(alpha = 0.45f)
                },
                border = BorderStroke(
                    1.dp,
                    when {
                        isInvalidSameTime || liveConflictWarning != null -> colors.conflictBorder
                        durationMinutes > ScheduleIntelligence.LONG_SHIFT_THRESHOLD_MINUTES -> colors.overtimeBorder
                        else -> colors.gridBorderSubtle
                    }
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (isOvernight) Icons.Outlined.NightlightRound else Icons.Outlined.AccessTime,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (isInvalidSameTime) {
                                    "اختر وقت بداية ونهاية مختلفين"
                                } else {
                                    "المدة: ${ScheduleIntelligence.formatHoursArabic(durationMinutes)}" +
                                        if (isOvernight) " • بعد منتصف الليل" else ""
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        LtrTimeText(
                            text = ScheduleIntelligence.formatRangeCompact(startMinutes, endMinutes),
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (liveConflictWarning != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = colors.conflictText,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = liveConflictWarning!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.conflictText,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    } else if (!isInvalidSameTime && durationMinutes > ScheduleIntelligence.LONG_SHIFT_THRESHOLD_MINUTES) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "تنبيه: هذه الوردية تتجاوز 12 ساعة عمل.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.overtimeText
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Note & Supervisor linking
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("ملاحظة (مثال: تبع طارق)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("shift_note_input")
            )

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "مرتبط بمشرف (للتحقق الذكي من التغطية):",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                FilterChip(
                    selected = supervisorName.isBlank(),
                    onClick = { supervisorName = "" },
                    label = { Text("بدون") }
                )
                snapshot.employees
                    .filter { !it.name.equals(employeeName.trim(), ignoreCase = true) }
                    .forEach { emp ->
                        FilterChip(
                            selected = supervisorName.equals(emp.name, ignoreCase = true),
                            onClick = {
                                supervisorName = emp.name
                                if (note.isBlank()) note = "تبع ${emp.name}"
                            },
                            label = { Text(emp.name) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colors.dependencyFill,
                                selectedLabelColor = colors.dependencyText
                            )
                        )
                    }
            }

            // Duplicate to another day (when editing)
            if (existing != null && snapshot.days.size > 1) {
                Spacer(modifier = Modifier.height(10.dp))
                TextButton(onClick = { showDuplicateRow = !showDuplicateRow }) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("نسخ هذه الوردية إلى يوم آخر")
                }
                if (showDuplicateRow) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        snapshot.days.filter { it.id != existing.dayId }.forEach { otherDay ->
                            OutlinedButton(onClick = { onDuplicateToDay(otherDay.id) }) {
                                Text(otherDay.name)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Primary actions
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = {
                        onSave(
                            existing?.id,
                            selectedDayId,
                            selectedColumnId,
                            employeeName,
                            startMinutes,
                            endMinutes,
                            note,
                            supervisorName,
                            if (existing != null && existing.dayId == selectedDayId && existing.columnId == selectedColumnId) {
                                existing.rowIndex
                            } else {
                                target.rowIndex
                            }
                        )
                    },
                    enabled = employeeName.trim().isNotEmpty() && !isInvalidSameTime,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("save_shift_button")
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("حفظ الوردية")
                }

                if (existing != null) {
                    OutlinedButton(
                        onClick = { onDelete(existing.id) },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.conflictText),
                        border = BorderStroke(1.dp, colors.conflictBorder),
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("delete_shift_button")
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "حذف", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("حذف")
                    }
                }
            }
        }
    }
}

@Composable
private fun TimeStepperSection(
    label: String,
    minutes: Int,
    quickHours: List<Int>,
    onMinutesChange: (Int) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
                    .padding(horizontal = 4.dp)
            ) {
                IconButton(
                    onClick = { onMinutesChange(ScheduleIntelligence.normalizeMinutes(minutes - 30)) }
                ) {
                    Icon(Icons.Default.Remove, contentDescription = "تقليل نصف ساعة")
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 6.dp)) {
                    LtrTimeText(
                        text = ScheduleIntelligence.formatCompactTime(minutes),
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = ScheduleIntelligence.formatArabicTime(minutes),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { onMinutesChange(ScheduleIntelligence.normalizeMinutes(minutes + 30)) }
                ) {
                    Icon(Icons.Default.Add, contentDescription = "زيادة نصف ساعة")
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            quickHours.forEach { hour ->
                val targetMin = hour * 60
                val selected = ScheduleIntelligence.normalizeMinutes(minutes) == targetMin
                FilterChip(
                    selected = selected,
                    onClick = { onMinutesChange(targetMin) },
                    label = {
                        LtrTimeText(
                            text = ScheduleIntelligence.formatCompactTime(targetMin),
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
            }
        }
    }
}
