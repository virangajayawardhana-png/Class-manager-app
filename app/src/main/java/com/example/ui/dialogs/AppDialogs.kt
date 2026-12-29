package com.example.ui.dialogs

import android.app.Activity
import android.content.Intent
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.DateUtils
import com.example.data.ExamGrading
import com.example.data.local.ClassEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.StudentEntity
import com.example.ui.components.StatusPill
import com.example.ui.state.BulkWaMode
import com.example.ui.state.ClassManagerUiState
import com.example.ui.theme.ClassManagerTheme
import com.example.ui.theme.JetBrainsMonoFamily
import java.util.Locale

@Composable
fun ModalContainer(
    title: String,
    subtitle: String? = null,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .widthIn(max = 520.dp)
                .heightIn(max = 680.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close dialog")
                    }
                }
                Spacer(Modifier.height(12.dp))
                content()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentFormDialog(
    state: ClassManagerUiState,
    editingStudent: StudentEntity?,
    onDismiss: () -> Unit,
    onSave: (
        id: String?,
        name: String,
        admissionNo: String,
        classId: String,
        parentName: String,
        phone: String,
        fee: Double
    ) -> Unit
) {
    val sem = ClassManagerTheme.semantic
    val context = LocalContext.current
    val activeCls = state.activeClass
    var name by remember(editingStudent) { mutableStateOf(editingStudent?.name.orEmpty()) }
    var admissionNo by remember(editingStudent) { mutableStateOf(editingStudent?.admissionNo.orEmpty()) }
    var classId by remember(editingStudent, activeCls?.id) {
        mutableStateOf(editingStudent?.classId ?: activeCls?.id.orEmpty())
    }
    var parentName by remember(editingStudent) { mutableStateOf(editingStudent?.parentName.orEmpty()) }
    var phone by remember(editingStudent) { mutableStateOf(editingStudent?.phone.orEmpty()) }
    var feeText by remember(editingStudent, activeCls?.defaultFee) {
        mutableStateOf(
            (editingStudent?.monthlyFee ?: activeCls?.defaultFee ?: 2500.0)
                .let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() }
        )
    }
    var contactHint by remember { mutableStateOf<String?>(null) }
    var expanded by remember { mutableStateOf(false) }

    // Zero-permission system contact picker: returns temporary read grant for selected phone entry
    val contactPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val uri = result.data?.data ?: return@rememberLauncherForActivityResult
        try {
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                    val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                    val pickedName = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty().trim() else ""
                    val pickedNumber = if (numIdx >= 0) {
                        cursor.getString(numIdx).orEmpty().replace(Regex("[^0-9+]"), "")
                    } else ""
                    if (pickedName.isNotBlank()) name = pickedName
                    if (pickedNumber.isNotBlank()) phone = pickedNumber
                    contactHint = "Imported from Contacts — review or edit below before saving."
                }
            }
        } catch (_: Exception) {
            contactHint = "Could not read selected contact. Please enter details manually."
        }
    }

    ModalContainer(
        title = if (editingStudent == null) "Add Student" else "Edit Student",
        subtitle = if (editingStudent == null) "Import from phone contacts or enter manually" else null,
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (editingStudent == null) {
                OutlinedButton(
                    onClick = {
                        val pickIntent = Intent(
                            Intent.ACTION_PICK,
                            ContactsContract.CommonDataKinds.Phone.CONTENT_URI
                        )
                        try {
                            contactPickerLauncher.launch(pickIntent)
                        } catch (_: Exception) {
                            contactHint = "No contacts app available. Enter details manually below."
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_pick_contact_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Contacts,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Pick from Phone Contacts", fontWeight = FontWeight.ExtraBold)
                }

                if (contactHint != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = sem.infoContainer,
                        border = BorderStroke(1.dp, sem.info.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = contactHint.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = sem.onInfoContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f), color = sem.cardBorder)
                    Text(
                        text = "OR ENTER MANUALLY",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider(modifier = Modifier.weight(1f), color = sem.cardBorder)
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Student Full Name") },
                placeholder = { Text("e.g. Kasun Perera") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("student_name_input")
            )

            OutlinedTextField(
                value = admissionNo,
                onValueChange = { admissionNo = it.take(40) },
                label = { Text("Admission Number (optional)") },
                placeholder = { Text("e.g. ADM-006") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("student_admission_input")
            )

            ExposedDropdownMenuBox(
                expanded = expanded,
                onExpandedChange = { expanded = it }
            ) {
                OutlinedTextField(
                    value = state.className(classId),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Class") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                )
                ExposedDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    state.classes.forEach { c ->
                        DropdownMenuItem(
                            text = { Text(c.name) },
                            onClick = {
                                classId = c.id
                                expanded = false
                            }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = parentName,
                onValueChange = { parentName = it },
                label = { Text("Parent Name") },
                placeholder = { Text("e.g. Mr. Perera") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("Parent WhatsApp") },
                placeholder = { Text("0771234567") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("student_phone_input")
            )
            OutlinedTextField(
                value = feeText,
                onValueChange = { feeText = it },
                label = { Text("Monthly Fee (${state.settings.currency})") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        onSave(
                            editingStudent?.id,
                            name,
                            admissionNo,
                            classId,
                            parentName,
                            phone,
                            feeText.toDoubleOrNull() ?: 0.0
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("student_save_btn")
                ) {
                    Text("Save Student", fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

@Composable
fun ManageClassesDialog(
    state: ClassManagerUiState,
    onDismiss: () -> Unit,
    onAddClass: (name: String, defaultFee: Double) -> Unit,
    onOpenClass: (String) -> Unit,
    onDeleteClass: (ClassEntity) -> Unit
) {
    val sem = ClassManagerTheme.semantic
    var newName by remember { mutableStateOf("") }
    var newFee by remember { mutableStateOf("") }

    ModalContainer(
        title = "Manage Classes",
        subtitle = "Create, switch, or remove tuition classes",
        onDismiss = onDismiss
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    placeholder = { Text("e.g. G10 Science") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1.7f)
                        .testTag("new_class_name_input")
                )
                OutlinedTextField(
                    value = newFee,
                    onValueChange = { newFee = it },
                    placeholder = { Text("Fee") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
            }
            Button(
                onClick = {
                    if (newName.isNotBlank()) {
                        onAddClass(newName, newFee.toDoubleOrNull() ?: 2500.0)
                        newName = ""
                        newFee = ""
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_class_btn")
            ) {
                Text("+ Create Class", fontWeight = FontWeight.ExtraBold)
            }

            HorizontalDivider(color = sem.cardBorder)

            LazyColumn(
                modifier = Modifier.heightIn(max = 260.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(state.classes, key = { _, c -> c.id }) { _, cls ->
                    val count = state.studentsInClass(cls.id).size
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (cls.id == state.activeClassId) MaterialTheme.colorScheme.primaryContainer else sem.subtleSurface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(cls.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "$count student(s) • Fee: ${state.formatMoney(cls.defaultFee)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = {
                                onOpenClass(cls.id)
                                onDismiss()
                            }) {
                                Text("Open", fontWeight = FontWeight.Bold)
                            }
                            TextButton(
                                onClick = { onDeleteClass(cls) },
                                colors = ButtonDefaults.textButtonColors(contentColor = sem.danger)
                            ) {
                                Text("Delete", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ReceiptDetailDialog(
    state: ClassManagerUiState,
    payment: PaymentEntity,
    onDismiss: () -> Unit,
    onShareWa: () -> Unit,
    onCopy: () -> Unit
) {
    val sem = ClassManagerTheme.semantic
    val stuName = state.studentById(payment.studentId)?.name ?: "Removed Student"

    ModalContainer(title = "Payment Receipt", onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = sem.subtleSurface,
                border = BorderStroke(1.dp, sem.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            state.settings.instituteName,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            payment.receiptNo,
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily)
                        )
                    }
                    HorizontalDivider(color = sem.cardBorder)
                    ReceiptFieldRow("Student", stuName)
                    ReceiptFieldRow("Class", state.className(payment.classId))
                    ReceiptFieldRow("Fee Month", DateUtils.formatMonthLabel(payment.month))
                    ReceiptFieldRow("Payment Date", payment.date)
                    ReceiptFieldRow("Type", payment.type)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Amount Paid", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            state.formatMoney(payment.amount),
                            style = MaterialTheme.typography.titleMedium,
                            color = sem.success,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onShareWa,
                    colors = ButtonDefaults.buttonColors(containerColor = sem.success),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Share on WhatsApp", fontWeight = FontWeight.ExtraBold)
                }
                OutlinedButton(
                    onClick = onCopy,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Copy Text", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ReceiptFieldRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun StudentHistoryDialog(
    state: ClassManagerUiState,
    student: StudentEntity,
    onDismiss: () -> Unit,
    onOpenReceipt: (String) -> Unit
) {
    val sem = ClassManagerTheme.semantic
    val pays = state.payments.filter { it.studentId == student.id }.sortedByDescending { it.date }
    val total = pays.sumOf { it.amount }

    ModalContainer(
        title = "${student.name} — History",
        subtitle = "${state.className(student.classId)} • ${pays.size} payment(s) • Total: ${state.formatMoney(total)}",
        onDismiss = onDismiss
    ) {
        if (pays.isEmpty()) {
            Text(
                "No payments recorded for this student yet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 20.dp)
            )
        } else {
            LazyColumn(
                modifier = Modifier.heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(pays, key = { _, p -> p.id }) { _, p ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = sem.subtleSurface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${DateUtils.formatMonthLabel(p.month)} (${p.type})",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    "${p.receiptNo} • Paid on ${p.date}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                state.formatMoney(p.amount),
                                style = MaterialTheme.typography.labelLarge,
                                color = sem.success,
                                fontWeight = FontWeight.ExtraBold
                            )
                            TextButton(onClick = { onOpenReceipt(p.id) }) {
                                Text("Receipt", fontWeight = FontWeight.Bold)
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
fun BulkWhatsAppDialog(
    state: ClassManagerUiState,
    onDismiss: () -> Unit,
    onTemplateChange: (String) -> Unit,
    onEditTemplates: () -> Unit,
    onSendItem: (Int) -> Unit,
    onCopyItem: (Int) -> Unit,
    onSendNext: () -> Unit,
    onQueueAll: () -> Unit,
    onCopyBroadcast: () -> Unit,
    onShareBroadcast: () -> Unit
) {
    val sem = ClassManagerTheme.semantic
    val mode = state.bulkWaMode
    val queue = state.bulkWaQueue
    val sentCount = queue.count { it.sent }
    val missingPhoneCount = queue.count { it.student.phone.isBlank() }
    val exam = if (mode == BulkWaMode.EXAM_RESULT) {
        state.examById(queue.firstOrNull()?.examId)
    } else null

    val title = when (mode) {
        BulkWaMode.ALL_TICKED -> "Bulk WhatsApp — Present & Absent"
        BulkWaMode.PRESENT -> "Bulk WhatsApp — Present"
        BulkWaMode.ABSENT -> "Bulk WhatsApp — Absent"
        BulkWaMode.FEE_REMINDER -> "Bulk Payment Reminders"
        BulkWaMode.EXAM_RESULT -> "Bulk WhatsApp — Exam Results"
    }
    val subtitle = when (mode) {
        BulkWaMode.ALL_TICKED -> {
            val pCnt = queue.count { it.status == "present" }
            "${state.activeClass?.name.orEmpty()} • ${queue.firstOrNull()?.date.orEmpty()} • $pCnt Present, ${queue.size - pCnt} Absent"
        }
        BulkWaMode.FEE_REMINDER -> {
            val m = queue.firstOrNull()?.month ?: state.feeMonth
            "${state.activeClass?.name.orEmpty()} • ${DateUtils.formatMonthLabel(m)} • ${queue.size} pending"
        }
        BulkWaMode.EXAM_RESULT -> {
            "${exam?.title ?: "Exam"} • ${queue.size} student result(s)"
        }
        else -> "${state.activeClass?.name.orEmpty()} • ${queue.firstOrNull()?.date.orEmpty()} • ${queue.size} student(s)"
    }

    ModalContainer(title = title, subtitle = subtitle, onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Live send progress bar
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Progress: $sentCount / ${queue.size} opened",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (sentCount == queue.size && queue.isNotEmpty()) sem.success else MaterialTheme.colorScheme.onSurface
                    )
                    if (missingPhoneCount > 0) {
                        StatusPill(
                            text = "$missingPhoneCount missing phone",
                            backgroundColor = sem.warningContainer,
                            contentColor = sem.onWarningContainer
                        )
                    }
                }
                LinearProgressIndicator(
                    progress = { if (queue.isNotEmpty()) sentCount.toFloat() / queue.size.toFloat() else 0f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = sem.success,
                    trackColor = sem.cardBorder
                )
            }

            if (mode == BulkWaMode.ALL_TICKED) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Ticked students receive your Present template; unticked receive your Absent template.",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(onClick = onEditTemplates, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                            Text("Edit", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            } else {
                OutlinedTextField(
                    value = state.bulkWaTemplate,
                    onValueChange = onTemplateChange,
                    label = {
                        Text(
                            if (mode == BulkWaMode.EXAM_RESULT) "Exam Result Template" else "Message Template"
                        )
                    },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onSendNext,
                    colors = ButtonDefaults.buttonColors(containerColor = sem.success),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("bulk_wa_send_next_btn")
                ) {
                    Text("Send Next (1-Tap)", fontWeight = FontWeight.ExtraBold)
                }
                Button(
                    onClick = onShareBroadcast,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("bulk_wa_broadcast_group_btn")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Broadcast Group (WA)", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onQueueAll,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("bulk_wa_queue_all_btn")
                ) {
                    Text("Queue All")
                }
                OutlinedButton(
                    onClick = onCopyBroadcast,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Copy Summary")
                }
            }

            HorizontalDivider(color = sem.cardBorder)

            LazyColumn(
                modifier = Modifier.heightIn(max = 260.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(queue) { idx, item ->
                    val missingPhone = item.student.phone.isBlank()
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (item.sent) sem.subtleSurface else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (missingPhone && !item.sent) sem.warning.copy(alpha = 0.55f) else sem.cardBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        item.student.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    when (mode) {
                                        BulkWaMode.FEE_REMINDER -> {
                                            StatusPill("Due ${state.formatMoney(item.balance)}", sem.warningContainer, sem.onWarningContainer)
                                        }
                                        BulkWaMode.EXAM_RESULT -> {
                                            val mk = item.mark
                                            val maxM = exam?.maxMarks ?: 100.0
                                            if (mk == null || mk.absent) {
                                                StatusPill("AB", sem.dangerContainer, sem.onDangerContainer)
                                            } else {
                                                val pct = ExamGrading.percent(mk.marks, maxM)
                                                val grade = ExamGrading.gradeFor(pct, absent = false)
                                                StatusPill(
                                                    "${ExamGrading.formatScore(mk.marks)} ($grade)",
                                                    if (mk.marks >= (exam?.passMarks ?: 35.0)) sem.successContainer else sem.warningContainer,
                                                    if (mk.marks >= (exam?.passMarks ?: 35.0)) sem.onSuccessContainer else sem.onWarningContainer
                                                )
                                            }
                                        }
                                        else -> {
                                            StatusPill(
                                                item.status.uppercase(),
                                                if (item.status == "present") sem.successContainer else sem.dangerContainer,
                                                if (item.status == "present") sem.onSuccessContainer else sem.onDangerContainer
                                            )
                                        }
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (missingPhone) {
                                        Icon(
                                            Icons.Rounded.WarningAmber,
                                            contentDescription = "No phone number",
                                            tint = sem.warning,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                    val meta = buildString {
                                        if (item.student.admissionNo.isNotBlank()) append("#${item.student.admissionNo} • ")
                                        append(item.student.parentName)
                                        append(" • ")
                                        append(if (missingPhone) "No phone" else item.student.phone)
                                        if (item.sent) append(" • ✓ Opened")
                                    }
                                    Text(
                                        text = meta,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = when {
                                            item.sent -> sem.success
                                            missingPhone -> sem.warning
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onCopyItem(idx) },
                                modifier = Modifier.testTag("bulk_wa_copy_$idx")
                            ) {
                                Icon(
                                    Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy message",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Button(
                                onClick = { onSendItem(idx) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (item.sent) sem.subtleSurface else sem.success,
                                    contentColor = if (item.sent) MaterialTheme.colorScheme.onSurface else Color.White
                                ),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    when {
                                        missingPhone -> "Copy"
                                        item.sent -> "Resend"
                                        else -> "Send WA"
                                    },
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
