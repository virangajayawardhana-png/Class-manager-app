package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DateUtils
import com.example.data.local.StudentEntity
import com.example.ui.components.KpiCard
import com.example.ui.components.SectionCard
import com.example.ui.state.AppDestination
import com.example.ui.state.ClassManagerUiState
import com.example.ui.theme.ClassManagerTheme
import com.example.ui.theme.Cyan800
import com.example.ui.theme.Emerald700
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.Teal700
import com.example.ui.theme.Teal800

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    state: ClassManagerUiState,
    onNavigate: (AppDestination) -> Unit,
    onAddStudent: () -> Unit,
    onOneTapPay: (StudentEntity, String) -> Unit,
    onSendReminder: (StudentEntity, String) -> Unit,
    onOpenReceipt: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeCls = state.activeClass
    val month = DateUtils.currentMonthIso()
    val today = DateUtils.todayIso()
    val students = activeCls?.let { state.studentsInClass(it.id) }.orEmpty()

    var collected = 0.0
    var outstanding = 0.0
    var paidCount = 0
    val pendingList = mutableListOf<Pair<StudentEntity, Double>>()

    students.forEach { s ->
        val paid = state.studentMonthPaid(s.id, month)
        val bal = (s.monthlyFee - paid).coerceAtLeast(0.0)
        collected += paid
        outstanding += bal
        if (bal <= 0.0) paidCount++ else pendingList.add(s to bal)
    }

    val presentIds = activeCls?.let { state.presentStudentIds(it.id, today) }.orEmpty()
    val presentToday = students.count { it.id in presentIds }
    val recentReceipts = state.payments.filter { it.classId == state.activeClassId }.take(5)
    val sem = ClassManagerTheme.semantic

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Active Class Hero Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Teal700, Emerald700, Cyan800)
                        )
                    )
                    .padding(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.White.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "ACTIVE CLASS",
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Text(
                            text = activeCls?.name ?: "No Class Selected",
                            style = MaterialTheme.typography.displaySmall,
                            color = Color.White
                        )
                        Text(
                            text = "${DateUtils.formatMonthLabel(month)} • Default Fee: ${state.formatMoney(activeCls?.defaultFee ?: 0.0)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onNavigate(AppDestination.FEES) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = Teal800
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("dash_collect_fees_btn")
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("1-Tap Collect Fees", fontWeight = FontWeight.ExtraBold)
                        }

                        OutlinedButton(
                            onClick = { onNavigate(AppDestination.ATTENDANCE) },
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Color.Black.copy(alpha = 0.22f),
                                contentColor = Color.White
                            ),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("dash_mark_attendance_btn")
                        ) {
                            Icon(Icons.Rounded.FactCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Attendance")
                        }

                        OutlinedButton(
                            onClick = onAddStudent,
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Color.Black.copy(alpha = 0.22f),
                                contentColor = Color.White
                            ),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("dash_add_student_btn")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Student")
                        }
                    }
                }
            }
        }

        // 2x2 KPI Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiCard(
                        label = "Students in Class",
                        value = students.size.toString(),
                        subtitle = "${state.students.size} total across ${state.classes.size} class(es)",
                        valueColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        label = "Collected (Month)",
                        value = state.formatMoney(collected),
                        subtitle = "$paidCount of ${students.size} fully paid",
                        valueColor = sem.success,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiCard(
                        label = "Outstanding",
                        value = state.formatMoney(outstanding),
                        subtitle = "${pendingList.size} pending student(s)",
                        valueColor = sem.danger,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        label = "Today's Attendance",
                        value = "$presentToday / ${students.size}",
                        subtitle = today,
                        valueColor = sem.info,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Quick 1-Tap Payment Received
        item {
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Quick 1-Tap Payment Received",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Mark monthly fee paid & notify parent on WhatsApp",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = { onNavigate(AppDestination.FEES) }) {
                        Text("View All", fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (pendingList.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = sem.successContainer,
                        border = BorderStroke(1.dp, sem.successBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "All students in ${activeCls?.name ?: "this class"} are paid for ${DateUtils.formatMonthLabel(month)}!",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = sem.onSuccessContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        pendingList.take(6).forEach { (student, balance) ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = sem.subtleSurface,
                                border = BorderStroke(1.dp, sem.cardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = student.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Due: ${state.formatMoney(balance)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = sem.danger,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { onSendReminder(student, month) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = sem.warningContainer,
                                            contentColor = sem.onWarningContainer
                                        ),
                                        border = BorderStroke(1.dp, sem.warningBorder),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text("Remind", style = MaterialTheme.typography.labelMedium)
                                    }
                                    Button(
                                        onClick = { onOneTapPay(student, month) },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = sem.success),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.testTag("dash_pay_${student.id}")
                                    ) {
                                        Text("✓ Paid", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Recent Receipts
        item {
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Recent Receipts",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Latest payments recorded in this class",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = { onNavigate(AppDestination.RECEIPTS) }) {
                        Text("History", fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (recentReceipts.isEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.ReceiptLong,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "No payments recorded yet for ${activeCls?.name ?: "this class"}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        recentReceipts.forEach { pay ->
                            val stuName = state.studentById(pay.studentId)?.name ?: "Student"
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = sem.subtleSurface,
                                border = BorderStroke(1.dp, sem.cardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stuName,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${pay.receiptNo} • ${pay.date} • ${pay.type}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = state.formatMoney(pay.amount),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = sem.success,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    OutlinedButton(
                                        onClick = { onOpenReceipt(pay.id) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text("WA", style = MaterialTheme.typography.labelMedium)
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
