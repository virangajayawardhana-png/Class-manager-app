package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.StudentEntity
import com.example.ui.components.DateSelectorBar
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.components.matchesSearchQuery
import com.example.ui.state.AttendanceViewMode
import com.example.ui.state.BulkWaMode
import com.example.ui.state.ClassManagerUiState
import com.example.ui.state.StudentAttendanceRow
import com.example.ui.theme.ClassManagerTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AttendanceScreen(
    state: ClassManagerUiState,
    onViewModeChange: (AttendanceViewMode) -> Unit,
    onDateChange: (String) -> Unit,
    onMonthChange: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleStudent: (StudentEntity, Boolean) -> Unit,
    onTickAll: (Boolean) -> Unit,
    onSendSingleWa: (StudentEntity) -> Unit,
    onOpenBulkWa: (BulkWaMode) -> Unit,
    onSendMonthlySummaryWa: (StudentAttendanceRow, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = ClassManagerTheme.semantic
    val classStudents = state.studentsInClass(state.activeClassId)
    val filteredStudents = classStudents.filter { it.matchesSearchQuery(state.attendanceSearchQuery) }
    val presentSet = state.presentStudentIds(state.activeClassId, state.attendanceDate)
    val presentCount = classStudents.count { it.id in presentSet }
    val absentCount = classStudents.size - presentCount

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column {
                        Text(
                            text = "Attendance & Bulk WhatsApp",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "Tick students who attended & send Present/Absent alerts in one go",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = state.attendanceViewMode == AttendanceViewMode.DAILY,
                            onClick = { onViewModeChange(AttendanceViewMode.DAILY) },
                            shape = SegmentedButtonDefaults.itemShape(0, 2),
                            modifier = Modifier.testTag("att_mode_daily")
                        ) {
                            Text("Daily Marking")
                        }
                        SegmentedButton(
                            selected = state.attendanceViewMode == AttendanceViewMode.MONTHLY,
                            onClick = { onViewModeChange(AttendanceViewMode.MONTHLY) },
                            shape = SegmentedButtonDefaults.itemShape(1, 2),
                            modifier = Modifier.testTag("att_mode_monthly")
                        ) {
                            Text("Monthly Monitor")
                        }
                    }

                    if (state.attendanceViewMode == AttendanceViewMode.DAILY) {
                        DateSelectorBar(
                            dateIso = state.attendanceDate,
                            onDateChange = onDateChange,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = state.attendanceSearchQuery,
                            onValueChange = onSearchChange,
                            placeholder = { Text("Search name or admission number...") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            trailingIcon = {
                                if (state.attendanceSearchQuery.isNotEmpty()) {
                                    IconButton(onClick = { onSearchChange("") }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("att_search_input")
                        )

                        StatusPill(
                            text = "Present: $presentCount  •  Absent: $absentCount / ${classStudents.size}",
                            backgroundColor = sem.infoContainer,
                            contentColor = sem.onInfoContainer
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { onTickAll(true) },
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = sem.successContainer,
                                    contentColor = sem.onSuccessContainer
                                ),
                                border = BorderStroke(1.dp, sem.successBorder),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Tick All (Present)", style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = { onTickAll(false) },
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = sem.dangerContainer,
                                    contentColor = sem.onDangerContainer
                                ),
                                border = BorderStroke(1.dp, sem.danger.copy(alpha = 0.35f)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Untick All (Absent)", style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        // Bulk WhatsApp Bar
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = sem.successContainer,
                            border = BorderStroke(1.dp, sem.successBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Tick = Present  |  Unticked = Absent",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = sem.onSuccessContainer
                                )
                                Text(
                                    text = "Tick students who attended, then send Present & Absent WhatsApp alerts.",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = sem.onSuccessContainer.copy(alpha = 0.85f)
                                )
                                Button(
                                    onClick = { onOpenBulkWa(BulkWaMode.ALL_TICKED) },
                                    colors = ButtonDefaults.buttonColors(containerColor = sem.success),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("att_bulk_wa_all_btn")
                                ) {
                                    Text(
                                        "WhatsApp All ($presentCount Present, $absentCount Absent)",
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { onOpenBulkWa(BulkWaMode.PRESENT) },
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text("Present Only ($presentCount)", style = MaterialTheme.typography.labelMedium)
                                    }
                                    Button(
                                        onClick = { onOpenBulkWa(BulkWaMode.ABSENT) },
                                        colors = ButtonDefaults.buttonColors(containerColor = sem.danger),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text("Absent Only ($absentCount)", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    } else {
                        MonthSelectorBar(
                            monthIso = state.attendanceMonth,
                            onMonthChange = onMonthChange,
                            modifier = Modifier.fillMaxWidth()
                        )
                        val stats = state.monthlyAttendanceStats(state.activeClassId, state.attendanceMonth)
                        StatusPill(
                            text = "Class Days Recorded: ${stats.datesInMonth.size}",
                            backgroundColor = sem.subtleSurface,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        if (state.attendanceViewMode == AttendanceViewMode.DAILY) {
            if (filteredStudents.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Rounded.Groups,
                        title = if (classStudents.isEmpty()) "No students in this class yet" else "No matching student",
                        subtitle = if (classStudents.isEmpty()) "Add students first to start marking attendance." else "Try clearing your search filter."
                    )
                }
            } else {
                items(filteredStudents, key = { it.id }) { student ->
                    val isPresent = student.id in presentSet
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isPresent) sem.successContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (isPresent) sem.successBorder else sem.cardBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleStudent(student, !isPresent) }
                            .testTag("att_row_${student.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Checkbox(
                                checked = isPresent,
                                onCheckedChange = { onToggleStudent(student, it) },
                                colors = CheckboxDefaults.colors(checkedColor = sem.success)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = student.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        if (student.admissionNo.isNotBlank()) append("#${student.admissionNo} • ")
                                        append("${student.parentName} • ${student.phone}")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            StatusPill(
                                text = if (isPresent) "PRESENT" else "ABSENT",
                                backgroundColor = if (isPresent) sem.successContainer else sem.dangerContainer,
                                contentColor = if (isPresent) sem.onSuccessContainer else sem.onDangerContainer
                            )
                            Button(
                                onClick = { onSendSingleWa(student) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isPresent) sem.success else sem.danger
                                ),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("WA", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }
            }
        } else {
            item {
                val stats = state.monthlyAttendanceStats(state.activeClassId, state.attendanceMonth)
                if (stats.rows.isEmpty()) {
                    EmptyStatePanel(
                        icon = Icons.Rounded.Groups,
                        title = "No students in this class",
                        subtitle = "Add students to view monthly attendance statistics."
                    )
                } else {
                    SectionCard(contentPadding = PaddingValues(0.dp)) {
                        Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            // Header row
                            Row(
                                modifier = Modifier
                                    .background(sem.subtleSurface)
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("STUDENT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(150.dp))
                                Text("PRESENT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.width(66.dp))
                                Text("ABSENT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.width(60.dp))
                                Text("RATE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.width(64.dp))
                                Text("DAYS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(110.dp))
                                Text("WHATSAPP", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(110.dp))
                            }
                            HorizontalDivider(color = sem.cardBorder)
                            stats.rows.forEach { row ->
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        row.student.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.width(150.dp)
                                    )
                                    Text(
                                        row.presentDays.toString(),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = sem.success,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.width(66.dp)
                                    )
                                    Text(
                                        row.absentDays.toString(),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = sem.danger,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.width(60.dp)
                                    )
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.width(64.dp)
                                    ) {
                                        StatusPill(
                                            text = "${row.rate}%",
                                            backgroundColor = if (row.rate >= 75) sem.successContainer else sem.warningContainer,
                                            contentColor = if (row.rate >= 75) sem.onSuccessContainer else sem.onWarningContainer
                                        )
                                    }
                                    Text(
                                        if (row.presentDates.isNotEmpty()) row.presentDates.joinToString(", ") else "—",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.width(110.dp)
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.End,
                                        modifier = Modifier.width(110.dp)
                                    ) {
                                        Button(
                                            onClick = { onSendMonthlySummaryWa(row, state.attendanceMonth) },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = sem.success),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Text("WA Summary", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                                HorizontalDivider(color = sem.cardBorder.copy(alpha = 0.6f))
                            }
                        }
                    }
                }
            }
        }
    }
}
