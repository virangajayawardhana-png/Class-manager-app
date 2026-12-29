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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DateUtils
import com.example.data.local.StudentEntity
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.components.matchesSearchQuery
import com.example.ui.state.ClassManagerUiState
import com.example.ui.state.FeeFilterStatus
import com.example.ui.theme.ClassManagerTheme
import kotlin.math.roundToInt

private data class EnrichedFeeItem(
    val student: StudentEntity,
    val paid: Double,
    val balance: Double,
    val status: FeeFilterStatus,
    val latestPayDate: String?,
    val latestPayId: String?
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FeesScreen(
    state: ClassManagerUiState,
    onMonthChange: (String) -> Unit,
    onFilterChange: (FeeFilterStatus) -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleAutoWa: (Boolean) -> Unit,
    onOneTapPay: (StudentEntity, String) -> Unit,
    onHalfPay: (StudentEntity, String) -> Unit,
    onCustomPay: (StudentEntity, String, String) -> Unit,
    onSendReminder: (StudentEntity, String) -> Unit,
    onOpenBulkReminder: () -> Unit,
    onOpenHistory: (String) -> Unit,
    onOpenReceipt: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val month = state.feeMonth
    val students = state.studentsInClass(state.activeClassId)
    val sem = ClassManagerTheme.semantic

    var expectedTotal = 0.0
    var collectedTotal = 0.0
    var paidCount = 0
    var partialCount = 0
    var unpaidCount = 0

    val enriched = students.map { s ->
        val paid = state.studentMonthPaid(s.id, month)
        val bal = (s.monthlyFee - paid).coerceAtLeast(0.0)
        val status = when {
            bal <= 0.0 -> FeeFilterStatus.PAID
            paid > 0.0 -> FeeFilterStatus.PARTIAL
            else -> FeeFilterStatus.UNPAID
        }
        expectedTotal += s.monthlyFee
        collectedTotal += paid.coerceAtMost(s.monthlyFee)
        when (status) {
            FeeFilterStatus.PAID -> paidCount++
            FeeFilterStatus.PARTIAL -> partialCount++
            FeeFilterStatus.UNPAID -> unpaidCount++
            else -> Unit
        }
        val latest = state.latestPaymentForMonth(s.id, month)
        EnrichedFeeItem(s, paid, bal, status, latest?.date, latest?.id)
    }

    val pct = if (expectedTotal > 0.0) ((collectedTotal / expectedTotal) * 100.0).roundToInt() else 0
    val filtered = enriched.filter { item ->
        (state.feeFilter == FeeFilterStatus.ALL || item.status == state.feeFilter) &&
            item.student.matchesSearchQuery(state.feeSearchQuery)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionCard(verticalSpacing = 12.dp) {
                Text(
                    text = "Monthly Fees & 1-Tap Payment",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "One tap marks full balance received, generates receipt & sends WhatsApp confirmation",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                MonthSelectorBar(
                    monthIso = month,
                    onMonthChange = onMonthChange,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = state.feeSearchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Search name or admission number...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (state.feeSearchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fees_search_input")
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FeeFilterStatus.entries.forEach { filter ->
                        FilterChip(
                            selected = state.feeFilter == filter,
                            onClick = { onFilterChange(filter) },
                            label = { Text(filter.label) },
                            modifier = Modifier.testTag("fee_filter_${filter.name.lowercase()}")
                        )
                    }
                }

                // Auto-WhatsApp Strip
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = sem.successContainer,
                    border = BorderStroke(1.dp, sem.successBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(sem.success),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Auto-Open WhatsApp on 1-Tap Pay",
                                style = MaterialTheme.typography.labelLarge,
                                color = sem.onSuccessContainer
                            )
                            Text(
                                text = "Launches parent's WhatsApp with pre-filled receipt",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = sem.onSuccessContainer.copy(alpha = 0.85f)
                            )
                        }
                        Switch(
                            checked = state.settings.autoOpenWa,
                            onCheckedChange = onToggleAutoWa,
                            colors = SwitchDefaults.colors(checkedTrackColor = sem.success),
                            modifier = Modifier.testTag("fees_auto_wa_switch")
                        )
                    }
                }

                // Collection Progress Monitor
                Surface(
                    shape = RoundedCornerShape(14.dp),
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
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Progress (${DateUtils.formatMonthLabel(month)})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "$pct%",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (pct / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = sem.success,
                            trackColor = sem.cardBorder
                        )
                        Text(
                            text = "Collected: ${state.formatMoney(collectedTotal)} / ${state.formatMoney(expectedTotal)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            itemVerticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill("Paid: $paidCount", sem.successContainer, sem.onSuccessContainer)
                            StatusPill("Partial: $partialCount", sem.warningContainer, sem.onWarningContainer)
                            StatusPill("Unpaid: $unpaidCount", sem.dangerContainer, sem.onDangerContainer)
                        }
                        Button(
                            onClick = onOpenBulkReminder,
                            colors = ButtonDefaults.buttonColors(containerColor = sem.warning),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("fees_bulk_remind_btn")
                        ) {
                            Text(
                                text = "WA Remind Pending (${unpaidCount + partialCount})",
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.Payments,
                    title = "No matching students",
                    subtitle = "No students match the selected fee filter for ${DateUtils.formatMonthLabel(month)}."
                )
            }
        } else {
            items(filtered, key = { it.student.id }) { item ->
                FeeStudentCard(
                    state = state,
                    item = item,
                    month = month,
                    onOneTapPay = { onOneTapPay(item.student, month) },
                    onHalfPay = { onHalfPay(item.student, month) },
                    onCustomPay = { amount -> onCustomPay(item.student, month, amount) },
                    onSendReminder = { onSendReminder(item.student, month) },
                    onOpenHistory = { onOpenHistory(item.student.id) },
                    onOpenReceipt = { item.latestPayId?.let(onOpenReceipt) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FeeStudentCard(
    state: ClassManagerUiState,
    item: EnrichedFeeItem,
    month: String,
    onOneTapPay: () -> Unit,
    onHalfPay: () -> Unit,
    onCustomPay: (String) -> Unit,
    onSendReminder: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenReceipt: () -> Unit
) {
    val sem = ClassManagerTheme.semantic
    val s = item.student
    var customAmount by remember(s.id, month) { mutableStateOf("") }
    val halfAmt = ((s.monthlyFee / 2.0) * 100.0).roundToInt() / 100.0
    val effectiveHalf = halfAmt.coerceAtMost(item.balance)

    val (badgeBg, badgeFg, badgeText) = when (item.status) {
        FeeFilterStatus.PAID -> Triple(sem.successContainer, sem.onSuccessContainer, "PAID")
        FeeFilterStatus.PARTIAL -> Triple(sem.warningContainer, sem.onWarningContainer, "PARTIAL")
        else -> Triple(sem.dangerContainer, sem.onDangerContainer, "UNPAID")
    }

    SectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = s.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    StatusPill(badgeText, badgeBg, badgeFg)
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = buildString {
                        if (s.admissionNo.isNotBlank()) append("#${s.admissionNo} • ")
                        append("${s.parentName} • ${s.phone}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            OutlinedButton(
                onClick = onOpenHistory,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("History", style = MaterialTheme.typography.labelMedium)
            }
        }

        Spacer(Modifier.height(12.dp))

        // 3-column Fee / Paid / Balance strip
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = sem.subtleSurface,
            border = BorderStroke(1.dp, sem.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Text("Monthly Fee", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(state.formatMoney(s.monthlyFee), style = MaterialTheme.typography.labelLarge)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Text("Paid", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(state.formatMoney(item.paid), style = MaterialTheme.typography.labelLarge, color = sem.success)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Text("Balance", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        state.formatMoney(item.balance),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (item.balance > 0.0) sem.danger else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        if (item.balance > 0.0) {
            Button(
                onClick = onOneTapPay,
                colors = ButtonDefaults.buttonColors(containerColor = sem.success),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("fee_mark_paid_${s.id}")
            ) {
                Text(
                    text = "✓ Mark Payment Received (${state.formatMoney(item.balance)})",
                    fontWeight = FontWeight.ExtraBold
                )
            }
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onHalfPay,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Half (${state.formatMoney(effectiveHalf)})", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onSendReminder,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = sem.warningContainer,
                        contentColor = sem.onWarningContainer
                    ),
                    border = BorderStroke(1.dp, sem.warningBorder),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("WA Remind", style = MaterialTheme.typography.labelMedium)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = customAmount,
                    onValueChange = { customAmount = it },
                    placeholder = { Text("Custom amount (${state.settings.currency})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        onCustomPay(customAmount)
                        customAmount = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.onSurface),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Pay", fontWeight = FontWeight.Bold)
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "✓ Paid on ${item.latestPayDate.orEmpty()}",
                    style = MaterialTheme.typography.labelLarge,
                    color = sem.success
                )
                if (item.latestPayId != null) {
                    OutlinedButton(
                        onClick = onOpenReceipt,
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = sem.successContainer,
                            contentColor = sem.onSuccessContainer
                        ),
                        border = BorderStroke(1.dp, sem.successBorder),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("View / WA Receipt", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionCard(
    verticalSpacing: androidx.compose.ui.unit.Dp,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    SectionCard {
        Column(verticalArrangement = Arrangement.spacedBy(verticalSpacing), content = content)
    }
}
