package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.EmployeeEntity
import com.example.data.model.ScheduleColumnEntity
import com.example.data.model.ScheduleDayEntity
import com.example.ui.ScheduleUiState
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.SmartBadgeChip
import com.example.ui.theme.ScheduleTheme

private val StandardWeekDays = listOf("الإثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت", "الأحد")

@Composable
fun ManageScreen(
    state: ScheduleUiState.Ready,
    onAddDay: (String) -> Unit,
    onDayOptions: (ScheduleDayEntity) -> Unit,
    onAddColumn: (String) -> Unit,
    onColumnOptions: (ScheduleColumnEntity) -> Unit,
    onSaveEmployee: (EmployeeEntity?, String, String, String) -> Unit,
    onDeleteEmployee: (Long) -> Unit,
    onSmartSort: () -> Unit,
    onRestoreDefault: () -> Unit,
    onShareImage: () -> Unit,
    onShareText: () -> Unit,
    onShareCsv: () -> Unit,
    modifier: Modifier = Modifier
) {
    val snapshot = state.snapshot
    val colors = ScheduleTheme.colors

    var newDayName by remember { mutableStateOf("") }
    var newColumnName by remember { mutableStateOf("") }
    var editingEmployee by remember { mutableStateOf<EmployeeEntity?>(null) }
    var showEmployeeDialog by remember { mutableStateOf(false) }
    var showRestoreConfirm by remember { mutableStateOf(false) }

    val existingDayNames = remember(snapshot.days) { snapshot.days.map { it.name }.toSet() }
    val missingWeekDays = remember(existingDayNames) {
        StandardWeekDays.filter { it !in existingDayNames }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Quick Export & Smart Tools
        item {
            SectionHeaderRow(title = "أدوات الجدول والتصدير")
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, colors.gridBorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = onShareImage,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_image_button")
                        ) {
                            Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("تصدير كصورة")
                        }
                        OutlinedButton(
                            onClick = onShareText,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("مشاركة كنص")
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = onShareCsv,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ملف CSV")
                        }
                        OutlinedButton(
                            onClick = onSmartSort,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Sort, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ترتيب زمني")
                        }
                    }
                    TextButton(
                        onClick = { showRestoreConfirm = true },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("استعادة الجدول الأصلي من الصورة")
                    }
                }
            }
        }

        // Manage Days
        item {
            Spacer(modifier = Modifier.height(4.dp))
            SectionHeaderRow(title = "أيام الجدول (${snapshot.days.size})")
            Spacer(modifier = Modifier.height(6.dp))
            if (missingWeekDays.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    missingWeekDays.forEach { dayName ->
                        OutlinedButton(onClick = { onAddDay(dayName) }) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(dayName)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = newDayName,
                    onValueChange = { newDayName = it },
                    label = { Text("يوم مخصص أو تاريخ") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        if (newDayName.isNotBlank()) {
                            onAddDay(newDayName.trim())
                            newDayName = ""
                        }
                    },
                    enabled = newDayName.isNotBlank()
                ) {
                    Icon(Icons.Default.Add, contentDescription = "إضافة يوم")
                }
            }
        }

        items(snapshot.days, key = { "m_day_${it.id}" }) { day ->
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, colors.gridBorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmartBadgeChip(
                            text = day.name,
                            backgroundColor = colors.dayPanel,
                            contentColor = colors.dayPanelText
                        )
                        Text(
                            text = "${snapshot.shifts.count { it.dayId == day.id }} ورديات",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onDayOptions(day) }) {
                        Icon(Icons.Default.Edit, contentDescription = "إدارة اليوم")
                    }
                }
            }
        }

        // Manage Columns / Sections
        item {
            Spacer(modifier = Modifier.height(6.dp))
            SectionHeaderRow(title = "الأقسام / الأعمدة (${snapshot.columns.size})")
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = newColumnName,
                    onValueChange = { newColumnName = it },
                    label = { Text("اسم القسم الجديد") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        if (newColumnName.isNotBlank()) {
                            onAddColumn(newColumnName.trim())
                            newColumnName = ""
                        }
                    },
                    enabled = newColumnName.isNotBlank()
                ) {
                    Icon(Icons.Default.Add, contentDescription = "إضافة قسم")
                }
            }
        }

        items(snapshot.columns, key = { "m_col_${it.id}" }) { col ->
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, colors.gridBorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmartBadgeChip(
                            text = col.name,
                            backgroundColor = colors.headerBar,
                            contentColor = colors.headerBarText
                        )
                        Text(
                            text = "${snapshot.shifts.count { it.columnId == col.id }} ورديات",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onColumnOptions(col) }) {
                        Icon(Icons.Default.Edit, contentDescription = "إدارة القسم")
                    }
                }
            }
        }

        // Manage Employees (synced across all screens!)
        item {
            Spacer(modifier = Modifier.height(6.dp))
            SectionHeaderRow(
                title = "الموظفون (${snapshot.employees.size})",
                subtitle = "أي تعديل ينعكس تلقائياً في جميع الورديات والشاشات",
                trailing = {
                    Button(
                        onClick = {
                            editingEmployee = null
                            showEmployeeDialog = true
                        },
                        modifier = Modifier.testTag("add_employee_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("إضافة")
                    }
                }
            )
        }

        items(snapshot.employees, key = { "m_emp_${it.id}" }) { emp ->
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, colors.gridBorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = emp.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (emp.defaultNote.isNotBlank() || emp.supervisorName.isNotBlank()) {
                            Text(
                                text = listOfNotNull(
                                    emp.defaultNote.takeIf { it.isNotBlank() },
                                    emp.supervisorName.takeIf { it.isNotBlank() }?.let { "مشرف: $it" }
                                ).joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.dependencyText
                            )
                        }
                    }
                    Row {
                        IconButton(
                            onClick = {
                                editingEmployee = emp
                                showEmployeeDialog = true
                            }
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "تعديل الموظف")
                        }
                        IconButton(onClick = { onDeleteEmployee(emp.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "حذف الموظف", tint = colors.conflictText)
                        }
                    }
                }
            }
        }
    }

    if (showEmployeeDialog) {
        EmployeeEditorDialog(
            existing = editingEmployee,
            allEmployees = snapshot.employees,
            onDismiss = { showEmployeeDialog = false },
            onSave = { name, note, sup ->
                onSaveEmployee(editingEmployee, name, note, sup)
                showEmployeeDialog = false
            }
        )
    }

    if (showRestoreConfirm) {
        AlertDialog(
            onDismissRequest = { showRestoreConfirm = false },
            title = { Text("استعادة الجدول الأصلي") },
            text = { Text("سيتم استبدال التعديلات الحالية بالجدول الأصلي المرفق في الصورة (الجمعة، السبت، الأحد). هل تريد المتابعة؟") },
            confirmButton = {
                Button(
                    onClick = {
                        showRestoreConfirm = false
                        onRestoreDefault()
                    }
                ) { Text("استعادة") }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreConfirm = false }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun EmployeeEditorDialog(
    existing: EmployeeEntity?,
    allEmployees: List<EmployeeEntity>,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
    var note by remember(existing) { mutableStateOf(existing?.defaultNote ?: "") }
    var supervisor by remember(existing) { mutableStateOf(existing?.supervisorName ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "إضافة موظف" else "تعديل بيانات الموظف") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسم الموظف") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("ملاحظة افتراضية (مثال: تبع طارق)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "المشرف المباشر (اختياري):",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    OutlinedButton(onClick = { supervisor = "" }) {
                        Text(if (supervisor.isBlank()) "✓ بدون" else "بدون")
                    }
                    allEmployees
                        .filter { it.id != existing?.id }
                        .forEach { emp ->
                            val selected = supervisor == emp.name
                            OutlinedButton(onClick = { supervisor = emp.name }) {
                                Text(if (selected) "✓ ${emp.name}" else emp.name)
                            }
                        }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name.trim(), note.trim(), supervisor.trim()) },
                enabled = name.isNotBlank()
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
