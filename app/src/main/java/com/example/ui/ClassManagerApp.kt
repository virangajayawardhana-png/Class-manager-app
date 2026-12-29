package com.example.ui

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.ScienceAtomBadge
import com.example.ui.dialogs.BulkWhatsAppDialog
import com.example.ui.dialogs.ConfirmActionDialog
import com.example.ui.dialogs.EnterMarksDialog
import com.example.ui.dialogs.ExamFormDialog
import com.example.ui.dialogs.ManageClassesDialog
import com.example.ui.dialogs.OutboxDialog
import com.example.ui.dialogs.ReceiptDetailDialog
import com.example.ui.dialogs.SettingsDialog
import com.example.ui.dialogs.StudentFormDialog
import com.example.ui.dialogs.StudentHistoryDialog
import com.example.ui.screens.AttendanceScreen
import com.example.ui.screens.BackupScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExamsScreen
import com.example.ui.screens.FeesScreen
import com.example.ui.screens.ReceiptsScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.StudentsScreen
import com.example.ui.state.AppDestination
import com.example.ui.state.ClassManagerUiState
import com.example.ui.state.ClassManagerViewModel
import com.example.ui.state.SyncStatus
import com.example.ui.state.UiEvent
import com.example.ui.theme.ClassManagerTheme
import com.example.util.PdfReportGenerator
import com.example.util.WhatsAppHelper

private data class NavMeta(
    val dest: AppDestination,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val allNavMeta = listOf(
    NavMeta(AppDestination.DASHBOARD, Icons.Filled.Home, Icons.Outlined.Home),
    NavMeta(AppDestination.FEES, Icons.Filled.Payments, Icons.Outlined.Payments),
    NavMeta(AppDestination.ATTENDANCE, Icons.Filled.FactCheck, Icons.Outlined.FactCheck),
    NavMeta(AppDestination.EXAMS, Icons.Filled.Quiz, Icons.Outlined.Quiz),
    NavMeta(AppDestination.STUDENTS, Icons.Filled.Groups, Icons.Outlined.Groups),
    NavMeta(AppDestination.RECEIPTS, Icons.Filled.ReceiptLong, Icons.Outlined.ReceiptLong),
    NavMeta(AppDestination.REPORTS, Icons.Filled.BarChart, Icons.Outlined.BarChart),
    NavMeta(AppDestination.BACKUP, Icons.Filled.CloudUpload, Icons.Outlined.CloudUpload)
)

@Composable
fun ClassManagerApp(
    viewModel: ClassManagerViewModel,
    onSignOut: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var pendingJsonContent by remember { mutableStateOf<String?>(null) }
    var pendingCsvContent by remember { mutableStateOf<String?>(null) }
    var pendingPdfBytes by remember { mutableStateOf<ByteArray?>(null) }

    val saveJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        val content = pendingJsonContent
        pendingJsonContent = null
        if (uri != null && content != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                }
                viewModel.notifyFileSaved("Backup file saved!")
            } catch (_: Exception) {
                viewModel.notifyFileError("Could not write backup file.")
            }
        }
    }

    val saveCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        val content = pendingCsvContent
        pendingCsvContent = null
        if (uri != null && content != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                }
                viewModel.notifyFileSaved("Payment history CSV exported!")
            } catch (_: Exception) {
                viewModel.notifyFileError("Could not export CSV file.")
            }
        }
    }

    val savePdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        val bytes = pendingPdfBytes
        pendingPdfBytes = null
        if (uri != null && bytes != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(bytes)
                }
                viewModel.notifyFileSaved("PDF report saved!")
            } catch (_: Exception) {
                viewModel.notifyFileError("Could not write PDF file.")
            }
        }
    }

    val openJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                var displayName = "backup.json"
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) displayName = cursor.getString(idx) ?: displayName
                    }
                }
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (text != null) {
                    viewModel.onBackupFileRead(displayName, text)
                }
            } catch (_: Exception) {
                viewModel.notifyFileError("Could not read selected file.")
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.Toast -> snackbarHostState.showSnackbar(event.message)
                is UiEvent.OpenWhatsApp -> {
                    val launched = WhatsAppHelper.openWhatsApp(context, event.phone, event.message, event.countryCode)
                    if (!launched) {
                        WhatsAppHelper.copyToClipboard(context, event.message)
                        snackbarHostState.showSnackbar("WhatsApp not found — message copied to clipboard.")
                    }
                }
                is UiEvent.CopyText -> {
                    WhatsAppHelper.copyToClipboard(context, event.text)
                    snackbarHostState.showSnackbar(event.toastMessage)
                }
                is UiEvent.ShareTextViaWa -> {
                    val shared = WhatsAppHelper.shareBroadcastText(context, event.message, event.title)
                    if (!shared) {
                        WhatsAppHelper.copyToClipboard(context, event.message)
                        snackbarHostState.showSnackbar("WhatsApp not found — broadcast summary copied to clipboard.")
                    }
                }
                is UiEvent.SaveJsonFile -> {
                    pendingJsonContent = event.content
                    saveJsonLauncher.launch(event.fileName)
                }
                is UiEvent.SaveCsvFile -> {
                    pendingCsvContent = event.content
                    saveCsvLauncher.launch(event.fileName)
                }
                is UiEvent.SavePdfFile -> {
                    pendingPdfBytes = event.bytes
                    savePdfLauncher.launch(event.fileName)
                }
                is UiEvent.SharePdfFile -> {
                    try {
                        val uri = PdfReportGenerator.writePdfToCacheAndGetUri(context, event.fileName, event.bytes)
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/pdf"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            putExtra(Intent.EXTRA_SUBJECT, event.fileName)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Share PDF Report"))
                    } catch (_: Exception) {
                        snackbarHostState.showSnackbar("Could not open share sheet for PDF.")
                    }
                }
            }
        }
    }

    BackHandler(enabled = state.currentDestination != AppDestination.DASHBOARD) {
        viewModel.navigateTo(AppDestination.DASHBOARD)
    }

    val isMoreGroup = state.currentDestination == AppDestination.STUDENTS ||
        state.currentDestination == AppDestination.RECEIPTS ||
        state.currentDestination == AppDestination.REPORTS ||
        state.currentDestination == AppDestination.BACKUP

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                AppHeader(
                    state = state,
                    onSwitchClass = viewModel::switchClass,
                    onOpenClasses = viewModel::openClassesDialog,
                    onOpenSettings = { viewModel.openSettingsDialog(0) },
                    onOpenOutbox = viewModel::openOutboxDialog,
                    onOpenSync = { viewModel.navigateTo(AppDestination.BACKUP) }
                )
            },
            bottomBar = {
                if (!isExpanded) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        listOf(
                            allNavMeta[0], // Home
                            allNavMeta[1], // Fees
                            allNavMeta[2], // Attend.
                            allNavMeta[3]  // Exams
                        ).forEach { item ->
                            val selected = state.currentDestination == item.dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.navigateTo(item.dest) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.dest.label
                                    )
                                },
                                label = { Text(item.dest.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${item.dest.name.lowercase()}")
                            )
                        }
                        NavigationBarItem(
                            selected = isMoreGroup,
                            onClick = {
                                if (!isMoreGroup) viewModel.navigateTo(AppDestination.STUDENTS)
                            },
                            icon = {
                                Icon(
                                    imageVector = if (isMoreGroup) Icons.Filled.MoreHoriz else Icons.Outlined.MoreHoriz,
                                    contentDescription = "More"
                                )
                            },
                            label = { Text("More", maxLines = 1) },
                            modifier = Modifier.testTag("nav_more")
                        )
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isExpanded) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                    ) {
                        allNavMeta.forEach { item ->
                            val selected = state.currentDestination == item.dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.navigateTo(item.dest) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.dest.label
                                    )
                                },
                                label = { Text(item.dest.label, maxLines = 1) }
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (!isExpanded && isMoreGroup) {
                        SingleChoiceSegmentedButtonRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 640.dp)
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            val subTabs = listOf(
                                AppDestination.STUDENTS,
                                AppDestination.RECEIPTS,
                                AppDestination.REPORTS,
                                AppDestination.BACKUP
                            )
                            subTabs.forEachIndexed { idx, dest ->
                                SegmentedButton(
                                    selected = state.currentDestination == dest,
                                    onClick = { viewModel.navigateTo(dest) },
                                    shape = SegmentedButtonDefaults.itemShape(idx, subTabs.size),
                                    modifier = Modifier.testTag("subtab_${dest.name.lowercase()}")
                                ) {
                                    Text(dest.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .widthIn(max = 960.dp)
                            .fillMaxWidth()
                    ) {
                        if (state.isLoading) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    CircularProgressIndicator()
                                    Text(
                                        "Syncing your classes from cloud…",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            when (state.currentDestination) {
                                AppDestination.DASHBOARD -> DashboardScreen(
                                    state = state,
                                    onNavigate = viewModel::navigateTo,
                                    onAddStudent = viewModel::openAddStudentDialog,
                                    onOneTapPay = viewModel::oneTapMarkPaid,
                                    onSendReminder = viewModel::sendSingleFeeReminder,
                                    onOpenReceipt = viewModel::openReceiptDialog
                                )
                                AppDestination.FEES -> FeesScreen(
                                    state = state,
                                    onMonthChange = viewModel::setFeeMonth,
                                    onFilterChange = viewModel::setFeeFilter,
                                    onSearchChange = viewModel::setFeeSearchQuery,
                                    onToggleAutoWa = viewModel::toggleAutoWa,
                                    onOneTapPay = viewModel::oneTapMarkPaid,
                                    onHalfPay = viewModel::recordHalfPayment,
                                    onCustomPay = viewModel::recordCustomPayment,
                                    onSendReminder = viewModel::sendSingleFeeReminder,
                                    onOpenBulkReminder = viewModel::openBulkFeeReminder,
                                    onOpenHistory = viewModel::openStudentHistoryDialog,
                                    onOpenReceipt = viewModel::openReceiptDialog
                                )
                                AppDestination.ATTENDANCE -> AttendanceScreen(
                                    state = state,
                                    onViewModeChange = viewModel::setAttendanceViewMode,
                                    onDateChange = viewModel::setAttendanceDate,
                                    onMonthChange = viewModel::setAttendanceMonth,
                                    onSearchChange = viewModel::setAttendanceSearchQuery,
                                    onToggleStudent = viewModel::toggleAttendance,
                                    onTickAll = viewModel::tickAllAttendance,
                                    onSendSingleWa = viewModel::sendSingleAttendanceWa,
                                    onOpenBulkWa = viewModel::openBulkAttendanceWa,
                                    onSendMonthlySummaryWa = viewModel::sendMonthlyAttendanceWa
                                )
                                AppDestination.EXAMS -> ExamsScreen(
                                    state = state,
                                    onSubTabChange = viewModel::setExamSubTab,
                                    onAddExam = viewModel::openAddExamDialog,
                                    onEditExam = viewModel::openEditExamDialog,
                                    onDeleteExam = viewModel::requestDeleteExam,
                                    onEnterMarks = viewModel::openEnterMarksDialog,
                                    onSelectGraphStudent = viewModel::setSelectedGraphStudent,
                                    onSelectGraphExam = viewModel::setSelectedGraphExam,
                                    onSelectReportScope = viewModel::setReportScope,
                                    onSelectReportExam = viewModel::setSelectedReportExam,
                                    onSavePdf = viewModel::triggerSaveExamPdf,
                                    onSharePdf = viewModel::triggerShareExamPdf,
                                    onOpenBulkExamResultsWa = viewModel::openBulkExamResultsWa
                                )
                                AppDestination.STUDENTS -> StudentsScreen(
                                    state = state,
                                    onSearchChange = viewModel::setStudentSearchQuery,
                                    onAddStudent = viewModel::openAddStudentDialog,
                                    onEditStudent = viewModel::openEditStudentDialog,
                                    onDeleteStudent = viewModel::requestDeleteStudent,
                                    onOpenHistory = viewModel::openStudentHistoryDialog
                                )
                                AppDestination.RECEIPTS -> ReceiptsScreen(
                                    state = state,
                                    onToggleCurrentClassOnly = viewModel::setReceiptsCurrentClassOnly,
                                    onExportCsv = viewModel::triggerExportPaymentsCsv,
                                    onOpenReceipt = viewModel::openReceiptDialog,
                                    onDeletePayment = viewModel::requestDeletePayment
                                )
                                AppDestination.REPORTS -> ReportsScreen(
                                    state = state,
                                    onMonthChange = viewModel::setReportMonth,
                                    onAddExpense = viewModel::addExpense,
                                    onDeleteExpense = viewModel::requestDeleteExpense
                                )
                                AppDestination.BACKUP -> BackupScreen(
                                    state = state,
                                    onExportJson = viewModel::triggerExportBackupJson,
                                    onImportJson = {
                                        openJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                    },
                                    onResetDemo = viewModel::requestResetToDemo,
                                    onSignOut = onSignOut
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // ---- Modal Dialogs ----
    if (state.showStudentDialog) {
        StudentFormDialog(
            state = state,
            editingStudent = state.editingStudent,
            onDismiss = viewModel::closeStudentDialog,
            onSave = viewModel::saveStudent
        )
    }

    if (state.showExamDialog) {
        ExamFormDialog(
            editingExam = state.editingExam,
            className = state.activeClass?.name ?: "Class",
            onDismiss = viewModel::closeExamDialog,
            onSave = viewModel::saveExam
        )
    }

    state.enteringMarksExamId?.let { exId ->
        val exam = state.examById(exId)
        if (exam != null) {
            EnterMarksDialog(
                state = state,
                exam = exam,
                onDismiss = viewModel::closeEnterMarksDialog,
                onSaveAll = { list -> viewModel.saveExamMarks(exam, list) },
                onShareWa = { stu, mk -> viewModel.shareExamResultWa(exam, stu, mk) }
            )
        }
    }

    if (state.showClassesDialog) {
        ManageClassesDialog(
            state = state,
            onDismiss = viewModel::closeClassesDialog,
            onAddClass = viewModel::addClass,
            onOpenClass = viewModel::switchClass,
            onDeleteClass = viewModel::requestDeleteClass
        )
    }

    state.receiptDialogPaymentId?.let { payId ->
        val payment = state.payments.firstOrNull { it.id == payId }
        if (payment != null) {
            ReceiptDetailDialog(
                state = state,
                payment = payment,
                onDismiss = viewModel::closeReceiptDialog,
                onShareWa = { viewModel.sharePaymentReceiptWa(payment) },
                onCopy = { viewModel.copyPaymentReceipt(payment) }
            )
        }
    }

    state.historyDialogStudentId?.let { stuId ->
        val student = state.studentById(stuId)
        if (student != null) {
            StudentHistoryDialog(
                state = state,
                student = student,
                onDismiss = viewModel::closeStudentHistoryDialog,
                onOpenReceipt = viewModel::openReceiptDialog
            )
        }
    }

    if (state.showBulkWaDialog) {
        BulkWhatsAppDialog(
            state = state,
            onDismiss = viewModel::closeBulkWaDialog,
            onTemplateChange = viewModel::updateBulkTemplate,
            onEditTemplates = {
                viewModel.closeBulkWaDialog()
                viewModel.openSettingsDialog(1)
            },
            onSendItem = viewModel::sendBulkItem,
            onCopyItem = viewModel::copyBulkItem,
            onSendNext = viewModel::sendNextBulkWa,
            onQueueAll = viewModel::queueAllBulkToOutbox,
            onCopyBroadcast = viewModel::copyBulkBroadcast,
            onShareBroadcast = viewModel::shareBulkBroadcastWa
        )
    }

    if (state.showSettingsDialog) {
        SettingsDialog(
            state = state,
            initialTab = state.settingsInitialTab,
            onDismiss = viewModel::closeSettingsDialog,
            onSave = viewModel::saveSettings,
            onResetTemplates = viewModel::requestResetTemplates,
            onTestWhatsApp = viewModel::testWhatsApp
        )
    }

    if (state.showOutboxDialog) {
        OutboxDialog(
            state = state,
            onDismiss = viewModel::closeOutboxDialog,
            onSendNext = viewModel::sendNextOutbox,
            onClearSent = viewModel::requestClearSentOutbox,
            onSendItem = viewModel::sendOutboxItem,
            onCopyItem = viewModel::copyOutboxItem
        )
    }

    state.confirmDialog?.let { confirm ->
        ConfirmActionDialog(
            confirm = confirm,
            onDismiss = viewModel::dismissConfirmDialog
        )
    }
}

@Composable
private fun AppHeader(
    state: ClassManagerUiState,
    onSwitchClass: (String) -> Unit,
    onOpenClasses: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenOutbox: () -> Unit,
    onOpenSync: () -> Unit
) {
    val sem = ClassManagerTheme.semantic
    var classMenuExpanded by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ScienceAtomBadge(size = 40.dp)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onOpenSettings() }
                        .testTag("header_academy_title")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = state.settings.instituteName.ifBlank { "Class Manager" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit academy name",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = "Class Manager",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Live cloud sync indicator icon
                val (syncIcon, syncTint, syncDesc) = when (state.syncStatus) {
                    SyncStatus.SYNCED -> Triple(Icons.Rounded.CloudDone, sem.success, "Cloud synced")
                    SyncStatus.SYNCING -> Triple(Icons.Rounded.CloudSync, sem.info, "Syncing with cloud")
                    SyncStatus.ERROR -> Triple(Icons.Rounded.CloudOff, sem.danger, "Cloud sync error")
                }
                IconButton(
                    onClick = onOpenSync,
                    modifier = Modifier.testTag("header_sync_btn")
                ) {
                    Icon(
                        imageVector = syncIcon,
                        contentDescription = syncDesc,
                        tint = syncTint
                    )
                }

                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("header_settings_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "App Settings & WhatsApp Templates",
                        tint = sem.success
                    )
                }
                IconButton(
                    onClick = onOpenOutbox,
                    modifier = Modifier.testTag("header_outbox_btn")
                ) {
                    BadgedBox(
                        badge = {
                            if (state.pendingOutboxCount > 0) {
                                Badge(containerColor = sem.danger) {
                                    Text(state.pendingOutboxCount.toString())
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MailOutline,
                            contentDescription = "WhatsApp Outbox"
                        )
                    }
                }
            }

            // Class Switcher Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    Surface(
                        onClick = { classMenuExpanded = true },
                        shape = RoundedCornerShape(12.dp),
                        color = sem.subtleSurface,
                        border = BorderStroke(1.dp, sem.cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("header_class_switcher")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = state.activeClass?.name ?: "Select Class",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Switch class",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = classMenuExpanded,
                        onDismissRequest = { classMenuExpanded = false }
                    ) {
                        state.classes.forEach { cls ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = cls.name,
                                        fontWeight = if (cls.id == state.activeClassId) FontWeight.ExtraBold else FontWeight.Medium
                                    )
                                },
                                onClick = {
                                    classMenuExpanded = false
                                    onSwitchClass(cls.id)
                                }
                            )
                        }
                    }
                }

                Button(
                    onClick = onOpenClasses,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    modifier = Modifier.testTag("header_add_class_btn")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Class", fontWeight = FontWeight.ExtraBold)
                }
            }
        }
        HorizontalDivider(color = sem.cardBorder)
    }
}
