package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DateUtils
import com.example.data.local.PaymentEntity
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.state.ClassManagerUiState
import com.example.ui.theme.ClassManagerTheme
import com.example.ui.theme.JetBrainsMonoFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReceiptsScreen(
    state: ClassManagerUiState,
    onToggleCurrentClassOnly: (Boolean) -> Unit,
    onExportCsv: () -> Unit,
    onOpenReceipt: (String) -> Unit,
    onDeletePayment: (PaymentEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = ClassManagerTheme.semantic
    val list = if (state.receiptsCurrentClassOnly) {
        state.payments.filter { it.classId == state.activeClassId }
    } else {
        state.payments
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Receipts & Payment History", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Review every payment receipt, filter by class, share on WhatsApp, or export CSV",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        itemVerticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = state.receiptsCurrentClassOnly,
                                onCheckedChange = onToggleCurrentClassOnly
                            )
                            Text(
                                text = "Current Class Only",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        Button(
                            onClick = onExportCsv,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.onSurface),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("receipts_export_csv_btn")
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export CSV", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        if (list.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.ReceiptLong,
                    title = "No payment receipts yet",
                    subtitle = "Recorded payments will appear here with shareable WhatsApp receipts."
                )
            }
        } else {
            items(list, key = { it.id }) { pay ->
                val stuName = state.studentById(pay.studentId)?.name ?: "Removed Student"
                val className = state.className(pay.classId)
                SectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StatusPill(
                                    text = pay.receiptNo,
                                    backgroundColor = sem.subtleSurface,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = pay.date,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = stuName,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$className • ${DateUtils.formatMonthLabel(pay.month)} • ${pay.type}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = state.formatMoney(pay.amount),
                            style = MaterialTheme.typography.titleMedium,
                            color = sem.success,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = sem.cardBorder)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onOpenReceipt(pay.id) },
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = sem.successContainer,
                                contentColor = sem.onSuccessContainer
                            ),
                            border = BorderStroke(1.dp, sem.successBorder),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("View / WA", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = { onDeletePayment(pay) },
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = sem.dangerContainer,
                                contentColor = sem.onDangerContainer
                            ),
                            border = BorderStroke(1.dp, sem.danger.copy(alpha = 0.3f)),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Delete", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}
