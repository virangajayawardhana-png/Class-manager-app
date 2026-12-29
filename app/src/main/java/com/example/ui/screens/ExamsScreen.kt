package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ExamGrading
import com.example.data.local.ExamEntity
import com.example.ui.components.ClassTrendLineChart
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ExamScoreBarChart
import com.example.ui.components.KpiCard
import com.example.ui.components.SearchableStudentPicker
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.components.StudentVsClassChart
import com.example.ui.components.gradeColors
import com.example.ui.state.ClassManagerUiState
import com.example.ui.state.ExamSubTab
import com.example.ui.state.ReportScope
import com.example.ui.theme.ClassManagerTheme
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExamsScreen(
    state: ClassManagerUiState,
    onSubTabChange: (ExamSubTab) -> Unit,
    onAddExam: () -> Unit,
    onEditExam: (ExamEntity) -> Unit,
    onDeleteExam: (ExamEntity) -> Unit,
    onEnterMarks: (String) -> Unit,
    onSelectGraphStudent: (String) -> Unit,
    onSelectGraphExam: (String) -> Unit,
    onSelectReportScope: (ReportScope) -> Unit,
    onSelectReportExam: (String) -> Unit,
    onSavePdf: (ReportScope, String?) -> Unit,
    onSharePdf: (ReportScope, String?) -> Unit,
    onOpenBulkExamResultsWa: (ExamEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val exams = remember(state.exams, state.activeClassId) { state.examsInClass(state.activeClassId) }
    val students = remember(state.students, state.activeClassId) { state.studentsInClass(state.activeClassId) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header + Sub-tabs
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Exams & Marks", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "${state.activeClass?.name ?: "Class"} • ${exams.size} exam(s) • ${students.size} student(s)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = onAddExam,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("exams_add_btn")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Exam", fontWeight = FontWeight.ExtraBold)
                    }
                }

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    ExamSubTab.entries.forEachIndexed { idx, tab ->
                        SegmentedButton(
                            selected = state.examSubTab == tab,
                            onClick = { onSubTabChange(tab) },
                            shape = SegmentedButtonDefaults.itemShape(idx, ExamSubTab.entries.size),
                            modifier = Modifier.testTag("exams_subtab_${tab.name.lowercase()}")
                        ) {
                            Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        when (state.examSubTab) {
            ExamSubTab.EXAMS -> {
                val statsList = exams.map { state.examStats(it) }
                val graded = statsList.filter { it.presentCount > 0 }
                val overallAvg = if (graded.isNotEmpty()) graded.map { it.averagePercent }.average() else 0.0
                val latestAvg = graded.lastOrNull()?.averagePercent ?: 0.0
                val avgPassRate = if (graded.isNotEmpty()) graded.map { it.passRate }.average() else 0.0

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        KpiCard(
                            label = "Class Average",
                            value = String.format(Locale.US, "%.1f%%", overallAvg),
                            subtitle = "${graded.size} graded exam(s)",
                            valueColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        KpiCard(
                            label = "Pass Rate",
                            value = String.format(Locale.US, "%.0f%%", avgPassRate),
                            subtitle = "Latest avg: ${String.format(Locale.US, "%.0f%%", latestAvg)}",
                            valueColor = ClassManagerTheme.semantic.success,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (exams.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Quiz,
                            title = "No exams added yet",
                            subtitle = "Create a unit test or term paper to start recording marks and tracking progress.",
                            actionLabel = "Create First Exam",
                            onAction = onAddExam
                        )
                    }
                } else {
                    items(exams.reversed(), key = { it.id }) { exam ->
                        ExamSummaryCard(
                            state = state,
                            exam = exam,
                            onEnterMarks = { onEnterMarks(exam.id) },
                            onEdit = { onEditExam(exam) },
                            onDelete = { onDeleteExam(exam) },
                            onSavePdf = { onSavePdf(ReportScope.SINGLE_EXAM, exam.id) },
                            onSharePdf = { onSharePdf(ReportScope.SINGLE_EXAM, exam.id) },
                            onBulkWaResults = { onOpenBulkExamResultsWa(exam) }
                        )
                    }
                }
            }

            ExamSubTab.GRAPHS -> {
                if (exams.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.ShowChart,
                            title = "No progress data yet",
                            subtitle = "Add exams and enter student marks to view trend graphs and rankings.",
                            actionLabel = "Add Exam",
                            onAction = onAddExam
                        )
                    }
                } else {
                    val statsList = exams.map { state.examStats(it) }
                    val defaultPassPct = exams.lastOrNull()?.let { ExamGrading.percent(it.passMarks, it.maxMarks) } ?: 35.0

                    // 1. Class Average Trend
                    item {
                        SectionCard {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Column {
                                    Text("Class Average Trend", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Performance trajectory across ${exams.size} exam(s)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                ClassTrendLineChart(
                                    statsList = statsList,
                                    passPercent = defaultPassPct
                                )
                            }
                        }
                    }

                    // 2. Student vs Class Average Overlay
                    item {
                        val selectedStudent = students.firstOrNull { it.id == state.selectedGraphStudentId }
                            ?: students.firstOrNull()
                        val points = selectedStudent?.let { state.studentProgressPoints(state.activeClassId, it.id) }.orEmpty()
                        val scored = points.mapNotNull { it.studentPercent }
                        val stuAvg = if (scored.isNotEmpty()) scored.average() else null
                        val stuBest = scored.maxOrNull()
                        val stuDelta = if (scored.size >= 2) scored.last() - scored.first() else null
                        val sem = ClassManagerTheme.semantic

                        SectionCard {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Student Progress", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "Student vs. class average",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (students.isNotEmpty()) {
                                        SearchableStudentPicker(
                                            students = students,
                                            selectedStudent = selectedStudent,
                                            onSelect = { stu -> onSelectGraphStudent(stu.id) },
                                            label = "Select Student",
                                            testTag = "graph_student_picker"
                                        )
                                    }
                                }

                                if (selectedStudent != null) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        StatusPill(
                                            text = "Avg: ${stuAvg?.let { String.format(Locale.US, "%.1f%%", it) } ?: "—"}",
                                            backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        StatusPill(
                                            text = "Best: ${stuBest?.let { String.format(Locale.US, "%.0f%%", it) } ?: "—"}",
                                            backgroundColor = sem.successContainer,
                                            contentColor = sem.onSuccessContainer
                                        )
                                        val deltaText = stuDelta?.let {
                                            val sign = if (it >= 0) "+" else ""
                                            "Trend: $sign${String.format(Locale.US, "%.0f%%", it)}"
                                        } ?: "Trend: —"
                                        StatusPill(
                                            text = deltaText,
                                            backgroundColor = if ((stuDelta ?: 0.0) >= 0.0) sem.successContainer else sem.dangerContainer,
                                            contentColor = if ((stuDelta ?: 0.0) >= 0.0) sem.onSuccessContainer else sem.onDangerContainer
                                        )
                                    }
                                }

                                StudentVsClassChart(points = points)
                            }
                        }
                    }

                    // 3. Exam Ranking & Score Distribution Bar Chart
                    item {
                        val selectedExam = state.examById(state.selectedGraphExamId)
                            ?: exams.lastOrNull()
                        SectionCard {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Score Ranking", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "Color-coded by grade band (A–W)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (selectedExam != null) {
                                        DropdownSelector(
                                            label = selectedExam.title,
                                            items = exams.map { it.id to it.title },
                                            onSelect = onSelectGraphExam,
                                            testTag = "graph_exam_picker"
                                        )
                                    }
                                }
                                if (selectedExam != null) {
                                    ExamScoreBarChart(
                                        rows = state.rankedRowsForExam(selectedExam),
                                        maxMarks = selectedExam.maxMarks
                                    )
                                }
                            }
                        }
                    }
                }
            }

            ExamSubTab.REPORT -> {
                item {
                    val sem = ClassManagerTheme.semantic
                    val selectedExam = state.examById(state.selectedReportExamId) ?: exams.lastOrNull()

                    SectionCard {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Column {
                                Text("Generate Class PDF Report", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Create a clean A4 PDF report with KPIs, embedded chart, and ranked student marks.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                ReportScope.entries.forEachIndexed { idx, scope ->
                                    SegmentedButton(
                                        selected = state.reportScope == scope,
                                        onClick = { onSelectReportScope(scope) },
                                        shape = SegmentedButtonDefaults.itemShape(idx, ReportScope.entries.size),
                                        modifier = Modifier.testTag("report_scope_${scope.name.lowercase()}")
                                    ) {
                                        Text(scope.label, maxLines = 1)
                                    }
                                }
                            }

                            if (state.reportScope == ReportScope.SINGLE_EXAM && exams.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        "Select Exam",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    DropdownSelector(
                                        label = selectedExam?.title ?: "Select Exam",
                                        items = exams.map { it.id to it.title },
                                        onSelect = onSelectReportExam,
                                        testTag = "report_exam_picker"
                                    )
                                }
                            }

                            HorizontalDivider(color = sem.cardBorder)

                            if (exams.isEmpty()) {
                                Text(
                                    "Add at least one exam before exporting a PDF report.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else if (state.reportScope == ReportScope.SINGLE_EXAM && selectedExam != null) {
                                val st = state.examStats(selectedExam)
                                val top3 = state.rankedRowsForExam(selectedExam).filter { it.rank != null }.take(3)
                                Text("Preview Summary", style = MaterialTheme.typography.titleSmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    PreviewMiniStat("Graded", "${st.presentCount}/${st.totalStudents}", Modifier.weight(1f))
                                    PreviewMiniStat("Avg", String.format(Locale.US, "%.1f%%", st.averagePercent), Modifier.weight(1f))
                                    PreviewMiniStat("Pass", "${st.passRate}%", Modifier.weight(1f))
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf("A", "B", "C", "S", "W", "AB").forEach { g ->
                                        val (_, bg, fg) = gradeColors(g)
                                        StatusPill(text = "$g: ${st.gradeCounts[g] ?: 0}", backgroundColor = bg, contentColor = fg)
                                    }
                                }
                                if (top3.isNotEmpty()) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            "Top Performers",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        top3.forEach { row ->
                                            Text(
                                                "#${row.rank} ${row.student.name} — ${String.format(Locale.US, "%.1f%%", row.percent)} (${row.grade})",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            } else {
                                val allStats = exams.map { state.examStats(it) }
                                val overallAvg = allStats.filter { it.presentCount > 0 }
                                    .map { it.averagePercent }.let { if (it.isNotEmpty()) it.average() else 0.0 }
                                Text("Preview Summary", style = MaterialTheme.typography.titleSmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    PreviewMiniStat("Exams", exams.size.toString(), Modifier.weight(1f))
                                    PreviewMiniStat("Students", students.size.toString(), Modifier.weight(1f))
                                    PreviewMiniStat("Overall", String.format(Locale.US, "%.1f%%", overallAvg), Modifier.weight(1f))
                                }
                                Text(
                                    "Includes a class average trend line chart and multi-exam student progress matrix (up to 6 latest exams per sheet).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    enabled = exams.isNotEmpty(),
                                    onClick = { onSavePdf(state.reportScope, selectedExam?.id) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("report_save_pdf_btn")
                                ) {
                                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Save PDF", fontWeight = FontWeight.ExtraBold)
                                }
                                Button(
                                    enabled = exams.isNotEmpty(),
                                    onClick = { onSharePdf(state.reportScope, selectedExam?.id) },
                                    colors = ButtonDefaults.buttonColors(containerColor = sem.success),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("report_share_pdf_btn")
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Share PDF", fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExamSummaryCard(
    state: ClassManagerUiState,
    exam: ExamEntity,
    onEnterMarks: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onSavePdf: () -> Unit,
    onSharePdf: () -> Unit,
    onBulkWaResults: () -> Unit
) {
    val sem = ClassManagerTheme.semantic
    val stats = remember(exam, state.examMarks, state.students) { state.examStats(exam) }

    SectionCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = exam.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "${exam.subject.ifBlank { "Science" }} • ${exam.date} • Max ${ExamGrading.formatScore(exam.maxMarks)} (Pass ${ExamGrading.formatScore(exam.passMarks)})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.testTag("exam_edit_${exam.id}")) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit exam", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.testTag("exam_delete_${exam.id}")) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete exam", tint = sem.danger, modifier = Modifier.size(18.dp))
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatusPill(
                    text = "Entered: ${stats.enteredCount}/${stats.totalStudents}",
                    backgroundColor = sem.subtleSurface,
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
                StatusPill(
                    text = "Avg: ${String.format(Locale.US, "%.1f%%", stats.averagePercent)}",
                    backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
                StatusPill(
                    text = "Pass: ${stats.passRate}%",
                    backgroundColor = sem.successContainer,
                    contentColor = sem.onSuccessContainer
                )
                if (stats.presentCount > 0) {
                    StatusPill(
                        text = "Top: ${String.format(Locale.US, "%.0f%%", stats.highestPercent)}",
                        backgroundColor = sem.infoContainer,
                        contentColor = sem.onInfoContainer
                    )
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onEnterMarks,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("exam_enter_marks_${exam.id}")
                ) {
                    Text("Enter Marks", fontWeight = FontWeight.ExtraBold, maxLines = 1)
                }
                Button(
                    onClick = onBulkWaResults,
                    colors = ButtonDefaults.buttonColors(containerColor = sem.success),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("exam_wa_results_${exam.id}")
                ) {
                    Icon(Icons.Rounded.Send, contentDescription = "Send marks via WhatsApp", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("WA Results", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onSavePdf,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("exam_pdf_${exam.id}")
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = "Save PDF", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("PDF", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onSharePdf,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("exam_share_${exam.id}")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = "Share PDF", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Share", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun PreviewMiniStat(label: String, value: String, modifier: Modifier = Modifier) {
    val sem = ClassManagerTheme.semantic
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = sem.subtleSurface,
        border = BorderStroke(1.dp, sem.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DropdownSelector(
    label: String,
    items: List<Pair<String, String>>,
    onSelect: (String) -> Unit,
    testTag: String
) {
    val sem = ClassManagerTheme.semantic
    var expanded by remember { mutableStateOf(false) }

    Box {
        Surface(
            onClick = { expanded = true },
            shape = RoundedCornerShape(10.dp),
            color = sem.subtleSurface,
            border = BorderStroke(1.dp, sem.cardBorder),
            modifier = Modifier.testTag(testTag)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Select", modifier = Modifier.size(16.dp))
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            items.forEach { (id, text) ->
                DropdownMenuItem(
                    text = { Text(text) },
                    onClick = {
                        expanded = false
                        onSelect(id)
                    }
                )
            }
        }
    }
}
