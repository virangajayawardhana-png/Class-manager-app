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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DateUtils
import com.example.data.local.ExpenseEntity
import com.example.ui.components.KpiCard
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.state.ClassManagerUiState
import com.example.ui.theme.ClassManagerTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    state: ClassManagerUiState,
    onMonthChange: (String) -> Unit,
    onAddExpense: (title: String, amount: String, scopeClassId: String) -> Unit,
    onDeleteExpense: (ExpenseEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = ClassManagerTheme.semantic
    val month = state.reportMonth
    val monthPayments = state.payments.filter { it.month == month }
    val totalIncome = monthPayments.sumOf { it.amount }
    val monthExpenses = state.expenses.filter { it.month == month }
    val totalExpenses = monthExpenses.sumOf { it.amount }
    val netProfit = totalIncome - totalExpenses

    data class ClassRow(val name: String, val count: Int, val expected: Double, val collected: Double, val outstanding: Double)
    var totalOutstanding = 0.0
    val classRows = state.classes.map { c ->
        val stus = state.studentsInClass(c.id)
        var exp = 0.0
        var col = 0.0
        var out = 0.0
        stus.forEach { s ->
            val paid = state.studentMonthPaid(s.id, month)
            exp += s.monthlyFee
            col += paid
            out += (s.monthlyFee - paid).coerceAtLeast(0.0)
        }
        totalOutstanding += out
        ClassRow(c.name, stus.size, exp, col, out)
    }

    val activeCls = state.activeClass
    val attStats = state.monthlyAttendanceStats(state.activeClassId, month)

    var expTitle by remember { mutableStateOf("") }
    var expAmount by remember { mutableStateOf("") }
    var expScope by remember(state.activeClassId) { mutableStateOf(state.activeClassId) }
    var scopeExpanded by remember { mutableStateOf(false) }

    val scopeOptions = buildList {
        activeCls?.let { add(it.id to "Active: ${it.name}") }
        add("general" to "General / Shared")
        state.classes.filter { it.id != state.activeClassId }.forEach { add(it.id to it.name) }
    }
    val scopeLabel = scopeOptions.firstOrNull { it.first == expScope }?.second ?: "General / Shared"

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Monthly Reports & Expenses", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Income, expenses, net profit, outstanding fees, and combined monthly monitor",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    MonthSelectorBar(
                        monthIso = month,
                        onMonthChange = onMonthChange,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Financial KPIs
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiCard("Total Income", state.formatMoney(totalIncome), DateUtils.formatMonthLabel(month), sem.success, Modifier.weight(1f))
                    KpiCard("Total Expenses", state.formatMoney(totalExpenses), "${monthExpenses.size} record(s)", sem.warning, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiCard("Net Profit", state.formatMoney(netProfit), "Income - Expenses", MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                    KpiCard("Outstanding Fees", state.formatMoney(totalOutstanding), "All classes", sem.danger, Modifier.weight(1f))
                }
            }
        }

        // All Classes Summary Table
        item {
            SectionCard {
                Text("All Classes Summary", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    Row(
                        modifier = Modifier
                            .background(sem.subtleSurface)
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text("CLASS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(120.dp))
                        Text("STU", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(46.dp))
                        Text("EXPECTED", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(92.dp))
                        Text("COLLECTED", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(92.dp))
                        Text("OUTST.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(92.dp))
                    }
                    HorizontalDivider(color = sem.cardBorder)
                    classRows.forEach { r ->
                        Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
                            Text(r.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(120.dp))
                            Text(r.count.toString(), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.End, modifier = Modifier.width(46.dp))
                            Text(state.formatMoney(r.expected), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.End, modifier = Modifier.width(92.dp))
                            Text(state.formatMoney(r.collected), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = sem.success, textAlign = TextAlign.End, modifier = Modifier.width(92.dp))
                            Text(
                                state.formatMoney(r.outstanding),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = if (r.outstanding > 0.0) sem.danger else MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(92.dp)
                            )
                        }
                        HorizontalDivider(color = sem.cardBorder.copy(alpha = 0.6f))
                    }
                }
            }
        }

        // Unified Monthly Monitor
        item {
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Payments & Attendance",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    StatusPill(
                        text = activeCls?.name ?: "Class",
                        backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Spacer(Modifier.height(10.dp))
                if (attStats.rows.isEmpty()) {
                    Text(
                        "No students in ${activeCls?.name ?: "this class"}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        Row(
                            modifier = Modifier
                                .background(sem.subtleSurface)
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Text("STUDENT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(130.dp))
                            Text("FEE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(80.dp))
                            Text("PAID", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(80.dp))
                            Text("BALANCE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(80.dp))
                            Text("ATTENDANCE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.width(100.dp))
                        }
                        HorizontalDivider(color = sem.cardBorder)
                        attStats.rows.forEach { r ->
                            val paid = state.studentMonthPaid(r.student.id, month)
                            val bal = (r.student.monthlyFee - paid).coerceAtLeast(0.0)
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(r.student.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(130.dp))
                                Text(state.formatMoney(r.student.monthlyFee), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.End, modifier = Modifier.width(80.dp))
                                Text(state.formatMoney(paid), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = sem.success, textAlign = TextAlign.End, modifier = Modifier.width(80.dp))
                                Text(
                                    state.formatMoney(bal),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (bal > 0.0) sem.danger else MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.width(80.dp)
                                )
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(100.dp)) {
                                    StatusPill(
                                        text = "${r.presentDays}/${r.totalRecorded} (${r.rate}%)",
                                        backgroundColor = sem.infoContainer,
                                        contentColor = sem.onInfoContainer
                                    )
                                }
                            }
                            HorizontalDivider(color = sem.cardBorder.copy(alpha = 0.6f))
                        }
                    }
                }
            }
        }

        // Expenses Manager
        item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Record Monthly Expense", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = expTitle,
                        onValueChange = { expTitle = it },
                        label = { Text("Expense description") },
                        placeholder = { Text("e.g. Lab chemicals, Hall rent") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = expAmount,
                        onValueChange = { expAmount = it },
                        label = { Text("Amount (${state.settings.currency})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    ExposedDropdownMenuBox(
                        expanded = scopeExpanded,
                        onExpandedChange = { scopeExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = scopeLabel,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Class / Scope") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = scopeExpanded) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                        )
                        ExposedDropdownMenu(
                            expanded = scopeExpanded,
                            onDismissRequest = { scopeExpanded = false }
                        ) {
                            scopeOptions.forEach { (id, label) ->
                                DropdownMenuItem(
                                    text = { Text(label) },
                                    onClick = {
                                        expScope = id
                                        scopeExpanded = false
                                    }
                                )
                            }
                        }
                    }
                    Button(
                        onClick = {
                            onAddExpense(expTitle, expAmount, expScope)
                            if (expTitle.isNotBlank() && (expAmount.toDoubleOrNull() ?: 0.0) > 0.0) {
                                expTitle = ""
                                expAmount = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = sem.warning),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reports_add_expense_btn")
                    ) {
                        Text("+ Add Expense", fontWeight = FontWeight.ExtraBold)
                    }

                    Spacer(Modifier.height(4.dp))
                    HorizontalDivider(color = sem.cardBorder)

                    if (monthExpenses.isEmpty()) {
                        Text(
                            "No expenses recorded for ${DateUtils.formatMonthLabel(month)}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        monthExpenses.forEach { e ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(e.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${state.className(e.classId)} • ${e.date}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    state.formatMoney(e.amount),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = sem.onWarningContainer,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                OutlinedButton(
                                    onClick = { onDeleteExpense(e) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = sem.dangerContainer,
                                        contentColor = sem.onDangerContainer
                                    ),
                                    border = BorderStroke(1.dp, sem.danger.copy(alpha = 0.3f)),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Remove", style = MaterialTheme.typography.labelSmall)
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
