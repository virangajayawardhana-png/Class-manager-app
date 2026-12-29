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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DateUtils
import com.example.data.local.StudentEntity
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.components.matchesSearchQuery
import com.example.ui.state.ClassManagerUiState
import com.example.ui.theme.ClassManagerTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudentsScreen(
    state: ClassManagerUiState,
    onSearchChange: (String) -> Unit,
    onAddStudent: () -> Unit,
    onEditStudent: (StudentEntity) -> Unit,
    onDeleteStudent: (StudentEntity) -> Unit,
    onOpenHistory: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = ClassManagerTheme.semantic
    val q = state.studentSearchQuery.trim()
    val filtered = state.studentsInClass(state.activeClassId).filter { s ->
        s.matchesSearchQuery(q)
    }
    val currentMonth = DateUtils.currentMonthIso()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Students", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "Add, edit, remove students & inspect payment history",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = onAddStudent,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("students_add_btn")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add", fontWeight = FontWeight.ExtraBold)
                        }
                    }

                    OutlinedTextField(
                        value = state.studentSearchQuery,
                        onValueChange = onSearchChange,
                        placeholder = { Text("Search name, admission no., parent or phone...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (state.studentSearchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("students_search_input")
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.PersonSearch,
                    title = "No students found in ${state.activeClass?.name ?: "this class"}",
                    subtitle = if (q.isNotEmpty()) "Try clearing your search filter." else "Add your first student to get started.",
                    actionLabel = "+ Add First Student",
                    onAction = onAddStudent
                )
            }
        } else {
            items(filtered, key = { it.id }) { s ->
                val paid = state.studentMonthPaid(s.id, currentMonth)
                val bal = (s.monthlyFee - paid).coerceAtLeast(0.0)
                val totalAllTime = state.studentTotalPaidAllTime(s.id)

                SectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = s.name,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${s.parentName} • ${s.phone}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Total: ${state.formatMoney(totalAllTime)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (s.admissionNo.isNotBlank()) {
                            StatusPill(
                                text = "#${s.admissionNo}",
                                backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        StatusPill(
                            text = "Fee: ${state.formatMoney(s.monthlyFee)}/mo",
                            backgroundColor = sem.subtleSurface,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                        StatusPill(
                            text = if (bal <= 0.0) "This Month Paid" else "Due: ${state.formatMoney(bal)}",
                            backgroundColor = if (bal <= 0.0) sem.successContainer else sem.dangerContainer,
                            contentColor = if (bal <= 0.0) sem.onSuccessContainer else sem.onDangerContainer
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = sem.cardBorder)
                    Spacer(Modifier.height(8.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onOpenHistory(s.id) },
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Payment History", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = { onEditStudent(s) },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Edit", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = { onDeleteStudent(s) },
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = sem.dangerContainer,
                                contentColor = sem.onDangerContainer
                            ),
                            border = BorderStroke(1.dp, sem.danger.copy(alpha = 0.3f)),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Remove", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}
