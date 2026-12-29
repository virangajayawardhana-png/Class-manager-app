package com.example.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DefaultTemplates
import com.example.data.local.OutboxEntity
import com.example.ui.components.StatusPill
import com.example.ui.state.ClassManagerUiState
import com.example.ui.state.ConfirmDialogState
import com.example.ui.theme.ClassManagerTheme
import com.example.util.WhatsAppHelper

@Composable
fun SettingsDialog(
    state: ClassManagerUiState,
    initialTab: Int,
    onDismiss: () -> Unit,
    onSave: (
        instituteName: String,
        countryCode: String,
        currency: String,
        autoOpenWa: Boolean,
        themeMode: String,
        tplPayment: String,
        tplReminder: String,
        tplAttendance: String,
        tplAttendanceAbsent: String,
        tplMonthlyAttendance: String,
        tplExamResult: String
    ) -> Unit,
    onResetTemplates: (onApplied: () -> Unit) -> Unit,
    onTestWhatsApp: () -> Unit
) {
    val sem = ClassManagerTheme.semantic
    val s = state.settings
    var activeTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }

    var instituteName by remember(s) { mutableStateOf(s.instituteName) }
    var countryCode by remember(s) { mutableStateOf(s.countryCode) }
    var currency by remember(s) { mutableStateOf(s.currency) }
    var autoOpenWa by remember(s) { mutableStateOf(s.autoOpenWa) }
    var themeMode by remember(s) { mutableStateOf(s.themeMode.ifBlank { "system" }) }
    var tplPayment by remember(s) { mutableStateOf(s.tplPayment) }
    var tplReminder by remember(s) { mutableStateOf(s.tplReminder) }
    var tplAttendance by remember(s) { mutableStateOf(s.tplAttendance) }
    var tplAttendanceAbsent by remember(s) { mutableStateOf(s.tplAttendanceAbsent) }
    var tplMonthlyAttendance by remember(s) { mutableStateOf(s.tplMonthlyAttendance) }
    var tplExamResult by remember(s) {
        mutableStateOf(s.tplExamResult.ifBlank { DefaultTemplates.EXAM_RESULT })
    }

    ModalContainer(
        title = "App Settings",
        subtitle = "Academy header, theme mode & WhatsApp templates",
        onDismiss = onDismiss
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(
                    text = "Now: ${WhatsAppHelper.getTimeGreeting()}",
                    backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    modifier = Modifier.testTag("settings_tab_general")
                ) { Text("General & Theme") }
                SegmentedButton(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    modifier = Modifier.testTag("settings_tab_templates")
                ) { Text("WA Templates") }
            }

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (activeTab == 0) {
                    OutlinedTextField(
                        value = instituteName,
                        onValueChange = { instituteName = it },
                        label = { Text("Academy / Header Name") },
                        supportingText = { Text("Shown in the app header and all receipts/reports") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_institute_name_input")
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "App Theme",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val options = listOf(
                            Triple("system", "System", Icons.Rounded.BrightnessAuto),
                            Triple("light", "Light", Icons.Rounded.LightMode),
                            Triple("dark", "Dark", Icons.Rounded.DarkMode)
                        )
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            options.forEachIndexed { idx, (key, label, icon) ->
                                SegmentedButton(
                                    selected = themeMode == key,
                                    onClick = { themeMode = key },
                                    shape = SegmentedButtonDefaults.itemShape(idx, options.size),
                                    icon = {
                                        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    modifier = Modifier.testTag("settings_theme_$key")
                                ) {
                                    Text(label, maxLines = 1)
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = countryCode,
                            onValueChange = { countryCode = it },
                            label = { Text("Country Code") },
                            placeholder = { Text("94") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = currency,
                            onValueChange = { currency = it },
                            label = { Text("Currency") },
                            placeholder = { Text("Rs.") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = sem.subtleSurface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Checkbox(checked = autoOpenWa, onCheckedChange = { autoOpenWa = it })
                            Text(
                                "Auto-open WhatsApp on 1-tap Payment & Attendance",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = sem.successContainer,
                        border = BorderStroke(1.dp, sem.successBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Use {greeting} to auto-insert Good morning, Good afternoon, or Good evening based on the time of day.",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = sem.onSuccessContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    TemplateField(
                        label = "1. Payment Received",
                        vars = "{greeting} {parent} {student} {class} {month} {date} {amount} {type} {statusLine} {receiptNo}",
                        value = tplPayment,
                        onValueChange = { tplPayment = it }
                    )
                    TemplateField(
                        label = "2. Fee Reminder",
                        vars = "{greeting} {parent} {student} {class} {month} {balance} {institute}",
                        value = tplReminder,
                        onValueChange = { tplReminder = it }
                    )
                    TemplateField(
                        label = "3. Attendance (Present)",
                        vars = "{greeting} {parent} {student} {class} {date} {status} {institute}",
                        value = tplAttendance,
                        onValueChange = { tplAttendance = it }
                    )
                    TemplateField(
                        label = "4. Attendance (Absent)",
                        vars = "{greeting} {parent} {student} {class} {date} {status} {institute}",
                        value = tplAttendanceAbsent,
                        onValueChange = { tplAttendanceAbsent = it }
                    )
                    TemplateField(
                        label = "5. Monthly Attendance Summary",
                        vars = "{greeting} {parent} {student} {class} {month} {presentDays} {totalDays} {rate} {institute}",
                        value = tplMonthlyAttendance,
                        onValueChange = { tplMonthlyAttendance = it }
                    )
                    TemplateField(
                        label = "6. Exam Result (Individual Marks)",
                        vars = "{greeting} {parent} {student} {admissionNo} {admissionLine} {class} {exam} {subject} {date} {marks} {maxMarks} {percent} {grade} {status} {scoreLine} {rank} {rankLine} {note} {noteLine} {institute}",
                        value = tplExamResult,
                        onValueChange = { tplExamResult = it }
                    )

                    OutlinedButton(
                        onClick = {
                            onResetTemplates {
                                tplPayment = DefaultTemplates.PAYMENT
                                tplReminder = DefaultTemplates.REMINDER
                                tplAttendance = DefaultTemplates.ATTENDANCE
                                tplAttendanceAbsent = DefaultTemplates.ATTENDANCE_ABSENT
                                tplMonthlyAttendance = DefaultTemplates.MONTHLY_ATTENDANCE
                                tplExamResult = DefaultTemplates.EXAM_RESULT
                            }
                        },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Reset Default Templates", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            HorizontalDivider(color = sem.cardBorder)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onTestWhatsApp,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = sem.successContainer,
                        contentColor = sem.onSuccessContainer
                    ),
                    border = BorderStroke(1.dp, sem.successBorder),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Test WA", style = MaterialTheme.typography.labelMedium)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Button(
                        onClick = {
                            onSave(
                                instituteName,
                                countryCode,
                                currency,
                                autoOpenWa,
                                themeMode,
                                tplPayment,
                                tplReminder,
                                tplAttendance,
                                tplAttendanceAbsent,
                                tplMonthlyAttendance,
                                tplExamResult
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("settings_save_btn")
                    ) {
                        Text("Save", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun TemplateField(
    label: String,
    vars: String,
    value: String,
    onValueChange: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Text(vars, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            minLines = 3,
            maxLines = 6,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun OutboxDialog(
    state: ClassManagerUiState,
    onDismiss: () -> Unit,
    onSendNext: () -> Unit,
    onClearSent: () -> Unit,
    onSendItem: (OutboxEntity) -> Unit,
    onCopyItem: (OutboxEntity) -> Unit
) {
    val sem = ClassManagerTheme.semantic
    ModalContainer(
        title = "WhatsApp Message Outbox",
        subtitle = "Queued payment receipts & attendance alerts",
        onDismiss = onDismiss
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onSendNext,
                    colors = ButtonDefaults.buttonColors(containerColor = sem.success),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Send Next Pending", fontWeight = FontWeight.ExtraBold)
                }
                OutlinedButton(onClick = onClearSent, shape = RoundedCornerShape(10.dp)) {
                    Text("Clear Sent")
                }
            }

            if (state.outbox.isEmpty()) {
                Text(
                    "No messages in outbox yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.outbox, key = { it.id }) { item ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = sem.subtleSurface,
                            border = BorderStroke(1.dp, sem.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(item.studentName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                        StatusPill(
                                            text = if (item.status == "sent") "Sent" else "Pending",
                                            backgroundColor = if (item.status == "sent") sem.successContainer else sem.warningContainer,
                                            contentColor = if (item.status == "sent") sem.onSuccessContainer else sem.onWarningContainer
                                        )
                                    }
                                    Text(
                                        "${item.category} • ${item.createdAt}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        item.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Button(
                                        onClick = { onSendItem(item) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = sem.success),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text("Send WA", style = MaterialTheme.typography.labelSmall)
                                    }
                                    OutlinedButton(
                                        onClick = { onCopyItem(item) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text("Copy", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ConfirmActionDialog(
    confirm: ConfirmDialogState,
    onDismiss: () -> Unit
) {
    val sem = ClassManagerTheme.semantic
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(confirm.title, fontWeight = FontWeight.ExtraBold) },
        text = { Text(confirm.message) },
        confirmButton = {
            Button(
                onClick = {
                    val action = confirm.onConfirm
                    onDismiss()
                    action()
                },
                colors = ButtonDefaults.buttonColors(containerColor = sem.danger),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(confirm.confirmLabel, fontWeight = FontWeight.ExtraBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
