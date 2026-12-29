package com.example.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.DateUtils
import com.example.data.ExamGrading
import com.example.data.local.ExamEntity
import com.example.data.local.ExamMarkEntity
import com.example.data.local.StudentEntity
import com.example.ui.components.DateSelectorBar
import com.example.ui.components.StatusPill
import com.example.ui.components.gradeColors
import com.example.ui.components.matchesSearchQuery
import com.example.ui.state.ClassManagerUiState
import com.example.ui.theme.ClassManagerTheme
import java.util.Locale

@Composable
fun ExamFormDialog(
    editingExam: ExamEntity?,
    className: String,
    onDismiss: () -> Unit,
    onSave: (id: String?, title: String, subject: String, date: String, maxMarks: Double, passMarks: Double) -> Unit
) {
    var title by remember(editingExam) { mutableStateOf(editingExam?.title ?: "") }
    var subject by remember(editingExam) { mutableStateOf(editingExam?.subject ?: "Science") }
    var date by remember(editingExam) { mutableStateOf(editingExam?.date ?: DateUtils.todayIso()) }
    var maxMarksText by remember(editingExam) {
        mutableStateOf(editingExam?.let { ExamGrading.formatScore(it.maxMarks) } ?: "100")
    }
    var passMarksText by remember(editingExam) {
        mutableStateOf(editingExam?.let { ExamGrading.formatScore(it.passMarks) } ?: "35")
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (editingExam == null) "New Exam" else "Edit Exam",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = className,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; errorMsg = null },
                    label = { Text("Exam Title") },
                    placeholder = { Text("e.g., Unit Test 3 — Electricity") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("exam_title_input")
                )

                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Subject") },
                    placeholder = { Text("Science") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("exam_subject_input")
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "Exam Date",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    DateSelectorBar(
                        dateIso = date,
                        onDateChange = { date = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = maxMarksText,
                        onValueChange = { maxMarksText = it; errorMsg = null },
                        label = { Text("Max Marks") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("exam_max_input")
                    )
                    OutlinedTextField(
                        value = passMarksText,
                        onValueChange = { passMarksText = it; errorMsg = null },
                        label = { Text("Pass Marks") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("exam_pass_input")
                    )
                }

                if (errorMsg != null) {
                    Text(
                        text = errorMsg ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            val cleanTitle = title.trim()
                            val maxM = maxMarksText.toDoubleOrNull()
                            val passM = passMarksText.toDoubleOrNull()
                            when {
                                cleanTitle.isEmpty() -> errorMsg = "Enter an exam title."
                                maxM == null || maxM <= 0.0 || maxM > 10000.0 -> errorMsg = "Enter valid max marks (1–10,000)."
                                passM == null || passM < 0.0 || passM > maxM -> errorMsg = "Pass marks must be between 0 and max marks."
                                else -> onSave(editingExam?.id, cleanTitle, subject.trim().ifBlank { "Science" }, date, maxM, passM)
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("exam_save_btn")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save Exam", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}

private data class MarkDraft(
    val scoreText: String = "",
    val absent: Boolean = false,
    val note: String = ""
)

@Composable
fun EnterMarksDialog(
    state: ClassManagerUiState,
    exam: ExamEntity,
    onDismiss: () -> Unit,
    onSaveAll: (List<ExamMarkEntity>) -> Unit,
    onShareWa: (StudentEntity, ExamMarkEntity) -> Unit
) {
    val sem = ClassManagerTheme.semantic
    val students = remember(state.students, exam.classId) { state.studentsInClass(exam.classId) }
    var searchQuery by remember { mutableStateOf("") }
    val filteredStudents = remember(students, searchQuery) {
        students.filter { it.matchesSearchQuery(searchQuery) }
    }

    val drafts = remember(exam.id, state.examMarks, students) {
        mutableStateMapOf<String, MarkDraft>().apply {
            students.forEach { stu ->
                val existing = state.markFor(exam.id, stu.id)
                put(
                    stu.id,
                    if (existing != null) {
                        MarkDraft(
                            scoreText = if (existing.absent) "" else ExamGrading.formatScore(existing.marks),
                            absent = existing.absent,
                            note = existing.note
                        )
                    } else {
                        MarkDraft()
                    }
                )
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 720.dp)
                .padding(horizontal = 12.dp, vertical = 16.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Enter Marks — ${exam.title}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${exam.date} • Max: ${ExamGrading.formatScore(exam.maxMarks)} • Pass: ${ExamGrading.formatScore(exam.passMarks)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }
                HorizontalDivider(color = sem.cardBorder)

                if (students.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "Add students to this class before entering marks.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search name or admission number...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .testTag("marks_search_input")
                    )

                    LazyColumn(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredStudents, key = { it.id }) { stu ->
                            val draft = drafts[stu.id] ?: MarkDraft()
                            val numeric = draft.scoreText.toDoubleOrNull()?.coerceIn(0.0, exam.maxMarks)
                            val pct = if (!draft.absent && numeric != null) ExamGrading.percent(numeric, exam.maxMarks) else null
                            val grade = when {
                                draft.absent -> "AB"
                                pct != null -> ExamGrading.gradeFor(pct, absent = false)
                                else -> "—"
                            }
                            val (_, pillBg, pillFg) = gradeColors(grade)
                            val canShare = draft.absent || numeric != null

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = sem.subtleSurface,
                                border = BorderStroke(1.dp, sem.cardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = stu.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (stu.admissionNo.isNotBlank()) {
                                                    StatusPill(
                                                        text = "#${stu.admissionNo}",
                                                        backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                                    )
                                                }
                                            }
                                            Text(
                                                text = when {
                                                    draft.absent -> "Marked Absent"
                                                    pct != null -> "${String.format(Locale.US, "%.1f%%", pct)} • ${if ((numeric ?: 0.0) >= exam.passMarks) "Pass" else "Below pass"}"
                                                    else -> "Not entered yet"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (draft.absent) sem.danger else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        StatusPill(text = grade, backgroundColor = pillBg, contentColor = pillFg)
                                        IconButton(
                                            enabled = canShare,
                                            onClick = {
                                                val mk = ExamMarkEntity(
                                                    id = ExamGrading.examMarkDocId(exam.id, stu.id),
                                                    examId = exam.id,
                                                    classId = exam.classId,
                                                    studentId = stu.id,
                                                    marks = if (draft.absent) 0.0 else (numeric ?: 0.0),
                                                    absent = draft.absent,
                                                    note = draft.note.trim()
                                                )
                                                onShareWa(stu, mk)
                                            },
                                            modifier = Modifier.testTag("marks_wa_${stu.id}")
                                        ) {
                                            Icon(
                                                Icons.Rounded.Send,
                                                contentDescription = "Share result on WhatsApp",
                                                tint = if (canShare) sem.success else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = if (draft.absent) "" else draft.scoreText,
                                            onValueChange = { raw ->
                                                val filtered = raw.filter { it.isDigit() || it == '.' }
                                                val parsed = filtered.toDoubleOrNull()
                                                val clampedStr = if (parsed != null && parsed > exam.maxMarks) {
                                                    ExamGrading.formatScore(exam.maxMarks)
                                                } else filtered
                                                drafts[stu.id] = draft.copy(scoreText = clampedStr, absent = false)
                                            },
                                            enabled = !draft.absent,
                                            label = { Text("Marks / ${ExamGrading.formatScore(exam.maxMarks)}") },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("marks_input_${stu.id}")
                                        )
                                        Surface(
                                            onClick = {
                                                drafts[stu.id] = draft.copy(
                                                    absent = !draft.absent,
                                                    scoreText = if (!draft.absent) "" else draft.scoreText
                                                )
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (draft.absent) sem.dangerContainer else MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(
                                                1.dp,
                                                if (draft.absent) sem.danger.copy(alpha = 0.5f) else sem.cardBorder
                                            ),
                                            modifier = Modifier.testTag("marks_absent_${stu.id}")
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(end = 10.dp)
                                            ) {
                                                Checkbox(
                                                    checked = draft.absent,
                                                    onCheckedChange = { checked ->
                                                        drafts[stu.id] = draft.copy(
                                                            absent = checked,
                                                            scoreText = if (checked) "" else draft.scoreText
                                                        )
                                                    }
                                                )
                                                Text(
                                                    "AB",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = if (draft.absent) sem.onDangerContainer else MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }

                                    OutlinedTextField(
                                        value = draft.note,
                                        onValueChange = { drafts[stu.id] = draft.copy(note = it.take(240)) },
                                        label = { Text("Teacher Note (optional)") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = sem.cardBorder)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Close")
                    }
                    Button(
                        enabled = students.isNotEmpty(),
                        onClick = {
                            val toSave = students.mapNotNull { stu ->
                                val d = drafts[stu.id] ?: return@mapNotNull null
                                when {
                                    d.absent -> ExamMarkEntity(
                                        id = ExamGrading.examMarkDocId(exam.id, stu.id),
                                        examId = exam.id,
                                        classId = exam.classId,
                                        studentId = stu.id,
                                        marks = 0.0,
                                        absent = true,
                                        note = d.note.trim()
                                    )
                                    d.scoreText.isNotBlank() -> {
                                        val valNum = d.scoreText.toDoubleOrNull()?.coerceIn(0.0, exam.maxMarks) ?: return@mapNotNull null
                                        ExamMarkEntity(
                                            id = ExamGrading.examMarkDocId(exam.id, stu.id),
                                            examId = exam.id,
                                            classId = exam.classId,
                                            studentId = stu.id,
                                            marks = valNum,
                                            absent = false,
                                            note = d.note.trim()
                                        )
                                    }
                                    else -> null
                                }
                            }
                            onSaveAll(toSave)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = sem.success),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1.3f)
                            .testTag("marks_save_all_btn")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save All Marks", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}
