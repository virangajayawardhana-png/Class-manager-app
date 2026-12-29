package com.example.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AppSnapshot
import com.example.data.BackupCodec
import com.example.data.DateUtils
import com.example.data.DefaultTemplates
import com.example.data.DemoDataFactory
import com.example.data.ExamGrading
import com.example.data.local.AttendanceEntity
import com.example.data.local.ClassEntity
import com.example.data.local.ExamEntity
import com.example.data.local.ExamMarkEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.OutboxEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.SettingsEntity
import com.example.data.local.StudentEntity
import com.example.data.remote.FirestoreRepository
import com.example.util.PdfReportGenerator
import com.example.util.WhatsAppHelper
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

enum class AppDestination(val label: String) {
    DASHBOARD("Home"),
    FEES("Fees"),
    ATTENDANCE("Attend."),
    EXAMS("Exams"),
    STUDENTS("Students"),
    RECEIPTS("Receipts"),
    REPORTS("Reports"),
    BACKUP("Backup")
}

enum class SyncStatus { SYNCING, SYNCED, ERROR }

enum class ExamSubTab(val label: String) {
    EXAMS("Exams & Marks"),
    GRAPHS("Progress"),
    REPORT("PDF Report")
}

enum class ReportScope(val label: String) {
    SINGLE_EXAM("Single Exam"),
    ALL_EXAMS("Full Class")
}

enum class AttendanceViewMode { DAILY, MONTHLY }
enum class FeeFilterStatus(val label: String) {
    ALL("All"),
    UNPAID("Unpaid"),
    PARTIAL("Partial"),
    PAID("Paid")
}

enum class BulkWaMode { ALL_TICKED, PRESENT, ABSENT, FEE_REMINDER, EXAM_RESULT }

data class BulkWaItem(
    val student: StudentEntity,
    val status: String, // "present" | "absent" | "due" | "result"
    val date: String = "",
    val month: String = "",
    val balance: Double = 0.0,
    val examId: String = "",
    val mark: ExamMarkEntity? = null,
    val rank: Int? = null,
    val totalGraded: Int = 0,
    val sent: Boolean = false
)

data class ConfirmDialogState(
    val title: String,
    val message: String,
    val confirmLabel: String = "Confirm",
    val onConfirm: () -> Unit
)

data class StudentAttendanceRow(
    val student: StudentEntity,
    val presentDays: Int,
    val absentDays: Int,
    val totalRecorded: Int,
    val rate: Int,
    val presentDates: List<String>
)

data class MonthlyAttendanceStats(
    val datesInMonth: List<String>,
    val rows: List<StudentAttendanceRow>
)

data class ExamStats(
    val exam: ExamEntity,
    val enteredCount: Int,
    val presentCount: Int,
    val absentCount: Int,
    val totalStudents: Int,
    val averagePercent: Double,
    val passCount: Int,
    val passRate: Int,
    val highestPercent: Double,
    val lowestPercent: Double,
    val topStudentName: String,
    val gradeCounts: Map<String, Int>
)

data class RankedExamRow(
    val rank: Int?, // null for absent or unentered
    val student: StudentEntity,
    val mark: ExamMarkEntity?,
    val percent: Double,
    val grade: String,
    val passed: Boolean
)

data class StudentProgressPoint(
    val exam: ExamEntity,
    val studentPercent: Double?,
    val classAveragePercent: Double,
    val absent: Boolean
)

private val DefaultFallbackSettings: SettingsEntity by lazy {
    SettingsEntity(
        id = 1,
        activeClassId = "cls_g8_sci",
        instituteName = "Science Tuition Academy",
        countryCode = "94",
        currency = "Rs.",
        autoOpenWa = true,
        nextReceiptSeq = 1001,
        tplPayment = DefaultTemplates.PAYMENT,
        tplReminder = DefaultTemplates.REMINDER,
        tplAttendance = DefaultTemplates.ATTENDANCE,
        tplAttendanceAbsent = DefaultTemplates.ATTENDANCE_ABSENT,
        tplMonthlyAttendance = DefaultTemplates.MONTHLY_ATTENDANCE,
        tplExamResult = DefaultTemplates.EXAM_RESULT,
        themeMode = "system"
    )
}

data class ClassManagerUiState(
    val isLoading: Boolean = true,
    val syncStatus: SyncStatus = SyncStatus.SYNCING,
    val syncErrorMessage: String? = null,
    val currentUserEmail: String = "",
    val settings: SettingsEntity = DefaultFallbackSettings,
    val classes: List<ClassEntity> = emptyList(),
    val students: List<StudentEntity> = emptyList(),
    val payments: List<PaymentEntity> = emptyList(),
    val attendance: List<AttendanceEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList(),
    val outbox: List<OutboxEntity> = emptyList(),
    val exams: List<ExamEntity> = emptyList(),
    val examMarks: List<ExamMarkEntity> = emptyList(),

    // Navigation & filters
    val currentDestination: AppDestination = AppDestination.DASHBOARD,
    val feeMonth: String = DateUtils.currentMonthIso(),
    val feeFilter: FeeFilterStatus = FeeFilterStatus.ALL,
    val feeSearchQuery: String = "",
    val attendanceViewMode: AttendanceViewMode = AttendanceViewMode.DAILY,
    val attendanceDate: String = DateUtils.todayIso(),
    val attendanceMonth: String = DateUtils.currentMonthIso(),
    val attendanceSearchQuery: String = "",
    val studentSearchQuery: String = "",
    val receiptsCurrentClassOnly: Boolean = true,
    val reportMonth: String = DateUtils.currentMonthIso(),

    // Exams state
    val examSubTab: ExamSubTab = ExamSubTab.EXAMS,
    val selectedGraphStudentId: String? = null,
    val selectedGraphExamId: String? = null,
    val reportScope: ReportScope = ReportScope.SINGLE_EXAM,
    val selectedReportExamId: String? = null,

    // Modals
    val showClassesDialog: Boolean = false,
    val showStudentDialog: Boolean = false,
    val editingStudent: StudentEntity? = null,
    val showExamDialog: Boolean = false,
    val editingExam: ExamEntity? = null,
    val enteringMarksExamId: String? = null,
    val receiptDialogPaymentId: String? = null,
    val historyDialogStudentId: String? = null,
    val showSettingsDialog: Boolean = false,
    val settingsInitialTab: Int = 0,
    val showOutboxDialog: Boolean = false,
    val showBulkWaDialog: Boolean = false,
    val bulkWaMode: BulkWaMode = BulkWaMode.ALL_TICKED,
    val bulkWaTemplate: String = DefaultTemplates.ATTENDANCE,
    val bulkWaQueue: List<BulkWaItem> = emptyList(),
    val confirmDialog: ConfirmDialogState? = null
) {
    val activeClass: ClassEntity?
        get() = classes.firstOrNull { it.id == settings.activeClassId } ?: classes.firstOrNull()

    val activeClassId: String
        get() = activeClass?.id ?: settings.activeClassId

    val pendingOutboxCount: Int
        get() = outbox.count { it.status == "pending" }

    fun className(classId: String): String {
        if (classId == "general") return "General / Shared"
        return classes.firstOrNull { it.id == classId }?.name ?: "Unknown Class"
    }

    fun studentsInClass(classId: String): List<StudentEntity> =
        students.filter { it.classId == classId }.sortedBy { it.name.lowercase() }

    fun studentById(studentId: String): StudentEntity? =
        students.firstOrNull { it.id == studentId }

    fun studentMonthPaid(studentId: String, month: String): Double =
        payments.filter { it.studentId == studentId && it.month == month }.sumOf { it.amount }

    fun studentTotalPaidAllTime(studentId: String): Double =
        payments.filter { it.studentId == studentId }.sumOf { it.amount }

    fun latestPaymentForMonth(studentId: String, month: String): PaymentEntity? =
        payments.firstOrNull { it.studentId == studentId && it.month == month }

    fun attendanceStatus(classId: String, date: String, studentId: String): String? =
        attendance.firstOrNull { it.classId == classId && it.date == date && it.studentId == studentId }?.status

    fun presentStudentIds(classId: String, date: String): Set<String> =
        attendance
            .filter { it.classId == classId && it.date == date && it.status == "present" }
            .map { it.studentId }
            .toSet()

    fun examsInClass(classId: String): List<ExamEntity> =
        exams.filter { it.classId == classId }.sortedBy { it.date }

    fun examById(examId: String?): ExamEntity? =
        examId?.let { id -> exams.firstOrNull { it.id == id } }

    fun marksForExam(examId: String): List<ExamMarkEntity> =
        examMarks.filter { it.examId == examId }

    fun markFor(examId: String, studentId: String): ExamMarkEntity? =
        examMarks.firstOrNull { it.examId == examId && it.studentId == studentId }

    fun examStats(exam: ExamEntity): ExamStats {
        val classStudents = studentsInClass(exam.classId)
        val marksMap = marksForExam(exam.id).associateBy { it.studentId }
        val presentMarks = mutableListOf<Pair<StudentEntity, Double>>()
        var absentCount = 0
        var passCount = 0
        val gradeCounts = linkedMapOf("A" to 0, "B" to 0, "C" to 0, "S" to 0, "W" to 0, "AB" to 0)

        marksMap.values.forEach { mk ->
            if (mk.absent) {
                absentCount++
                gradeCounts["AB"] = (gradeCounts["AB"] ?: 0) + 1
            } else {
                val pct = ExamGrading.percent(mk.marks, exam.maxMarks)
                val student = classStudents.firstOrNull { it.id == mk.studentId }
                if (student != null) {
                    presentMarks.add(student to pct)
                } else {
                    presentMarks.add(
                        StudentEntity(mk.studentId, exam.classId, "Removed Student", "", "", 0.0) to pct
                    )
                }
                if (mk.marks >= exam.passMarks) passCount++
                val g = ExamGrading.gradeFor(pct, absent = false)
                gradeCounts[g] = (gradeCounts[g] ?: 0) + 1
            }
        }

        val avg = if (presentMarks.isNotEmpty()) presentMarks.map { it.second }.average() else 0.0
        val passRate = if (presentMarks.isNotEmpty()) {
            ((passCount.toDouble() / presentMarks.size) * 100.0).roundToInt()
        } else 0
        val best = presentMarks.maxByOrNull { it.second }
        val lowest = presentMarks.minOfOrNull { it.second } ?: 0.0

        return ExamStats(
            exam = exam,
            enteredCount = marksMap.size,
            presentCount = presentMarks.size,
            absentCount = absentCount,
            totalStudents = classStudents.size,
            averagePercent = avg,
            passCount = passCount,
            passRate = passRate,
            highestPercent = best?.second ?: 0.0,
            lowestPercent = lowest,
            topStudentName = best?.first?.name ?: "—",
            gradeCounts = gradeCounts
        )
    }

    fun rankedRowsForExam(exam: ExamEntity): List<RankedExamRow> {
        val classStudents = studentsInClass(exam.classId)
        val marksMap = marksForExam(exam.id).associateBy { it.studentId }

        val presentRows = mutableListOf<RankedExamRow>()
        val absentRows = mutableListOf<RankedExamRow>()
        val unenteredRows = mutableListOf<RankedExamRow>()

        classStudents.forEach { student ->
            val mk = marksMap[student.id]
            when {
                mk == null -> unenteredRows.add(
                    RankedExamRow(null, student, null, 0.0, "—", false)
                )
                mk.absent -> absentRows.add(
                    RankedExamRow(null, student, mk, 0.0, "AB", false)
                )
                else -> {
                    val pct = ExamGrading.percent(mk.marks, exam.maxMarks)
                    val grade = ExamGrading.gradeFor(pct, absent = false)
                    presentRows.add(
                        RankedExamRow(null, student, mk, pct, grade, mk.marks >= exam.passMarks)
                    )
                }
            }
        }

        val sortedPresent = presentRows.sortedWith(
            compareByDescending<RankedExamRow> { it.mark?.marks ?: 0.0 }
                .thenBy { it.student.name.lowercase() }
        )

        var currentRank = 0
        var lastScore = Double.NaN
        val rankedPresent = sortedPresent.mapIndexed { idx, row ->
            val score = row.mark?.marks ?: 0.0
            if (idx == 0 || score != lastScore) {
                currentRank = idx + 1
                lastScore = score
            }
            row.copy(rank = currentRank)
        }

        return rankedPresent + absentRows.sortedBy { it.student.name.lowercase() } +
            unenteredRows.sortedBy { it.student.name.lowercase() }
    }

    fun studentProgressPoints(classId: String, studentId: String): List<StudentProgressPoint> {
        val classExams = examsInClass(classId)
        return classExams.map { ex ->
            val stats = examStats(ex)
            val mk = markFor(ex.id, studentId)
            val stuPct = if (mk != null && !mk.absent) ExamGrading.percent(mk.marks, ex.maxMarks) else null
            StudentProgressPoint(
                exam = ex,
                studentPercent = stuPct,
                classAveragePercent = stats.averagePercent,
                absent = mk?.absent == true
            )
        }
    }

    fun monthlyAttendanceStats(classId: String, month: String): MonthlyAttendanceStats {
        val classAtt = attendance.filter { it.classId == classId && it.date.startsWith(month) }
        val datesInMonth = classAtt.map { it.date }.distinct().sorted()
        val classStudents = studentsInClass(classId)
        val lookup = classAtt.associateBy { it.date to it.studentId }

        val rows = classStudents.map { student ->
            val presentDates = mutableListOf<String>()
            var absentDays = 0
            datesInMonth.forEach { d ->
                when (lookup[d to student.id]?.status) {
                    "present" -> presentDates.add(d.takeLast(2))
                    "absent" -> absentDays++
                }
            }
            val total = datesInMonth.size
            val rate = if (total > 0) ((presentDates.size.toDouble() / total) * 100.0).roundToInt() else 0
            StudentAttendanceRow(
                student = student,
                presentDays = presentDates.size,
                absentDays = absentDays,
                totalRecorded = total,
                rate = rate,
                presentDates = presentDates
            )
        }
        return MonthlyAttendanceStats(datesInMonth, rows)
    }

    fun formatMoney(amount: Double): String = DateUtils.formatCurrency(amount, settings.currency)

    fun buildSnapshot(): AppSnapshot = AppSnapshot(
        settings = settings,
        classes = classes,
        students = students,
        payments = payments,
        attendance = attendance,
        expenses = expenses,
        outbox = outbox,
        exams = exams,
        examMarks = examMarks
    )
}

sealed interface UiEvent {
    data class Toast(val message: String, val isError: Boolean = false) : UiEvent
    data class OpenWhatsApp(val phone: String, val message: String, val countryCode: String) : UiEvent
    data class ShareTextViaWa(val message: String, val title: String = "Broadcast via WhatsApp") : UiEvent
    data class CopyText(val text: String, val toastMessage: String = "Copied to clipboard!") : UiEvent
    data class SaveJsonFile(val fileName: String, val content: String) : UiEvent
    data class SaveCsvFile(val fileName: String, val content: String) : UiEvent
    data class SavePdfFile(val fileName: String, val bytes: ByteArray) : UiEvent
    data class SharePdfFile(val fileName: String, val bytes: ByteArray) : UiEvent
}

private data class LocalNavState(
    val currentDestination: AppDestination = AppDestination.DASHBOARD,
    val feeMonth: String = DateUtils.currentMonthIso(),
    val feeFilter: FeeFilterStatus = FeeFilterStatus.ALL,
    val feeSearchQuery: String = "",
    val attendanceViewMode: AttendanceViewMode = AttendanceViewMode.DAILY,
    val attendanceDate: String = DateUtils.todayIso(),
    val attendanceMonth: String = DateUtils.currentMonthIso(),
    val attendanceSearchQuery: String = "",
    val studentSearchQuery: String = "",
    val receiptsCurrentClassOnly: Boolean = true,
    val reportMonth: String = DateUtils.currentMonthIso(),
    val examSubTab: ExamSubTab = ExamSubTab.EXAMS,
    val selectedGraphStudentId: String? = null,
    val selectedGraphExamId: String? = null,
    val reportScope: ReportScope = ReportScope.SINGLE_EXAM,
    val selectedReportExamId: String? = null,
    val showClassesDialog: Boolean = false,
    val showStudentDialog: Boolean = false,
    val editingStudent: StudentEntity? = null,
    val showExamDialog: Boolean = false,
    val editingExam: ExamEntity? = null,
    val enteringMarksExamId: String? = null,
    val receiptDialogPaymentId: String? = null,
    val historyDialogStudentId: String? = null,
    val showSettingsDialog: Boolean = false,
    val settingsInitialTab: Int = 0,
    val showOutboxDialog: Boolean = false,
    val showBulkWaDialog: Boolean = false,
    val bulkWaMode: BulkWaMode = BulkWaMode.ALL_TICKED,
    val bulkWaTemplate: String = DefaultTemplates.ATTENDANCE,
    val bulkWaQueue: List<BulkWaItem> = emptyList(),
    val confirmDialog: ConfirmDialogState? = null,
    val syncErrorMessage: String? = null
)

class ClassManagerViewModel(
    private val repository: FirestoreRepository,
    @Suppress("unused") private val currentUserId: String,
    private val currentUserEmail: String
) : ViewModel() {

    private val localState = MutableStateFlow(LocalNavState())
    private val inFlightWrites = MutableStateFlow(0)
    private val _uiState = MutableStateFlow(
        ClassManagerUiState(currentUserEmail = currentUserEmail)
    )
    val uiState: StateFlow<ClassManagerUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            repository.ensureSeeded().onFailure { err ->
                reportSyncError(err, "Cloud sync setup failed.")
            }
        }

        val dbPart1 = combine(
            repository.observeSettings(),
            repository.observeClasses(),
            repository.observeStudents(),
            repository.observePayments(),
            repository.observeAttendance()
        ) { settings, classes, students, payments, attendance ->
            DbPart1(settings, classes, students, payments, attendance)
        }

        val dbPart2 = combine(
            repository.observeExpenses(),
            repository.observeOutbox(),
            repository.observeExams(),
            repository.observeExamMarks()
        ) { expenses, outbox, exams, examMarks ->
            DbPart2(expenses, outbox, exams, examMarks)
        }

        viewModelScope.launch {
            combine(dbPart1, dbPart2, localState, inFlightWrites) { p1, p2, nav, activeWrites ->
                val resolvedSettings = p1.settings ?: DefaultFallbackSettings
                val validActiveClassId = if (p1.classes.isNotEmpty() && p1.classes.none { it.id == resolvedSettings.activeClassId }) {
                    p1.classes.first().id
                } else {
                    resolvedSettings.activeClassId
                }
                val validSettings = resolvedSettings.copy(activeClassId = validActiveClassId)

                val classStudents = p1.students.filter { it.classId == validActiveClassId }.sortedBy { it.name.lowercase() }
                val classExams = p2.exams.filter { it.classId == validActiveClassId }.sortedBy { it.date }

                val effectiveGraphStudent = nav.selectedGraphStudentId
                    ?.takeIf { id -> classStudents.any { it.id == id } }
                    ?: classStudents.firstOrNull()?.id

                val effectiveGraphExam = nav.selectedGraphExamId
                    ?.takeIf { id -> classExams.any { it.id == id } }
                    ?: classExams.lastOrNull()?.id

                val effectiveReportExam = nav.selectedReportExamId
                    ?.takeIf { id -> classExams.any { it.id == id } }
                    ?: classExams.lastOrNull()?.id

                val computedSync = when {
                    nav.syncErrorMessage != null -> SyncStatus.ERROR
                    activeWrites > 0 -> SyncStatus.SYNCING
                    else -> SyncStatus.SYNCED
                }

                ClassManagerUiState(
                    isLoading = false,
                    syncStatus = computedSync,
                    syncErrorMessage = nav.syncErrorMessage,
                    currentUserEmail = currentUserEmail,
                    settings = validSettings,
                    classes = p1.classes,
                    students = p1.students,
                    payments = p1.payments,
                    attendance = p1.attendance,
                    expenses = p2.expenses,
                    outbox = p2.outbox,
                    exams = p2.exams,
                    examMarks = p2.examMarks,
                    currentDestination = nav.currentDestination,
                    feeMonth = nav.feeMonth,
                    feeFilter = nav.feeFilter,
                    feeSearchQuery = nav.feeSearchQuery,
                    attendanceViewMode = nav.attendanceViewMode,
                    attendanceDate = nav.attendanceDate,
                    attendanceMonth = nav.attendanceMonth,
                    attendanceSearchQuery = nav.attendanceSearchQuery,
                    studentSearchQuery = nav.studentSearchQuery,
                    receiptsCurrentClassOnly = nav.receiptsCurrentClassOnly,
                    reportMonth = nav.reportMonth,
                    examSubTab = nav.examSubTab,
                    selectedGraphStudentId = effectiveGraphStudent,
                    selectedGraphExamId = effectiveGraphExam,
                    reportScope = nav.reportScope,
                    selectedReportExamId = effectiveReportExam,
                    showClassesDialog = nav.showClassesDialog,
                    showStudentDialog = nav.showStudentDialog,
                    editingStudent = nav.editingStudent,
                    showExamDialog = nav.showExamDialog,
                    editingExam = nav.editingExam,
                    enteringMarksExamId = nav.enteringMarksExamId,
                    receiptDialogPaymentId = nav.receiptDialogPaymentId,
                    historyDialogStudentId = nav.historyDialogStudentId,
                    showSettingsDialog = nav.showSettingsDialog,
                    settingsInitialTab = nav.settingsInitialTab,
                    showOutboxDialog = nav.showOutboxDialog,
                    showBulkWaDialog = nav.showBulkWaDialog,
                    bulkWaMode = nav.bulkWaMode,
                    bulkWaTemplate = nav.bulkWaTemplate,
                    bulkWaQueue = nav.bulkWaQueue,
                    confirmDialog = nav.confirmDialog
                )
            }
                .flowOn(Dispatchers.Default)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    reportSyncError(firestoreError ?: error, "Live sync interrupted. Check connection or permissions.")
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            syncStatus = SyncStatus.ERROR,
                            syncErrorMessage = firestoreError?.message ?: error.message ?: "Sync error"
                        )
                    }
                }
                .collect { combined ->
                    _uiState.value = combined
                }
        }
    }

    private data class DbPart1(
        val settings: SettingsEntity?,
        val classes: List<ClassEntity>,
        val students: List<StudentEntity>,
        val payments: List<PaymentEntity>,
        val attendance: List<AttendanceEntity>
    )

    private data class DbPart2(
        val expenses: List<ExpenseEntity>,
        val outbox: List<OutboxEntity>,
        val exams: List<ExamEntity>,
        val examMarks: List<ExamMarkEntity>
    )

    private fun reportSyncError(err: Throwable, fallback: String) {
        val msg = err.localizedMessage?.takeIf { it.isNotBlank() } ?: fallback
        localState.update { it.copy(syncErrorMessage = msg) }
        emitToast(msg, isError = true)
    }

    private fun clearSyncError() {
        if (localState.value.syncErrorMessage != null) {
            localState.update { it.copy(syncErrorMessage = null) }
        }
    }

    private fun runRepoAction(
        successToast: String? = null,
        onSuccess: (() -> Unit)? = null,
        action: suspend () -> Result<Unit>
    ) {
        viewModelScope.launch {
            inFlightWrites.update { it + 1 }
            try {
                val result = withContext(Dispatchers.IO) { action() }
                result.onSuccess {
                    clearSyncError()
                    onSuccess?.invoke()
                    if (successToast != null) emitToast(successToast)
                }.onFailure { err ->
                    reportSyncError(err, "Could not sync change to cloud.")
                }
            } finally {
                inFlightWrites.update { (it - 1).coerceAtLeast(0) }
            }
        }
    }

    // ---- Navigation & Filters ----
    fun navigateTo(dest: AppDestination) {
        localState.update { it.copy(currentDestination = dest) }
    }

    fun switchClass(classId: String) {
        val state = _uiState.value
        val target = state.classes.firstOrNull { it.id == classId } ?: return
        runRepoAction(successToast = "Switched to ${target.name}") {
            repository.upsertSettings(state.settings.copy(activeClassId = target.id))
        }
    }

    fun setFeeMonth(month: String) = localState.update { it.copy(feeMonth = month) }
    fun setFeeFilter(filter: FeeFilterStatus) = localState.update { it.copy(feeFilter = filter) }
    fun setFeeSearchQuery(query: String) = localState.update { it.copy(feeSearchQuery = query) }
    fun setAttendanceViewMode(mode: AttendanceViewMode) = localState.update { it.copy(attendanceViewMode = mode) }
    fun setAttendanceDate(date: String) = localState.update { it.copy(attendanceDate = date) }
    fun setAttendanceMonth(month: String) = localState.update { it.copy(attendanceMonth = month) }
    fun setAttendanceSearchQuery(query: String) = localState.update { it.copy(attendanceSearchQuery = query) }
    fun setStudentSearchQuery(query: String) = localState.update { it.copy(studentSearchQuery = query) }
    fun setReceiptsCurrentClassOnly(only: Boolean) = localState.update { it.copy(receiptsCurrentClassOnly = only) }
    fun setReportMonth(month: String) = localState.update { it.copy(reportMonth = month) }

    // Exams filters
    fun setExamSubTab(tab: ExamSubTab) = localState.update { it.copy(examSubTab = tab) }
    fun setSelectedGraphStudent(studentId: String) = localState.update { it.copy(selectedGraphStudentId = studentId) }
    fun setSelectedGraphExam(examId: String) = localState.update { it.copy(selectedGraphExamId = examId) }
    fun setReportScope(scope: ReportScope) = localState.update { it.copy(reportScope = scope) }
    fun setSelectedReportExam(examId: String) = localState.update { it.copy(selectedReportExamId = examId) }

    // ---- Dialogs ----
    fun openClassesDialog() = localState.update { it.copy(showClassesDialog = true) }
    fun closeClassesDialog() = localState.update { it.copy(showClassesDialog = false) }

    fun openAddStudentDialog() = localState.update { it.copy(showStudentDialog = true, editingStudent = null) }
    fun openEditStudentDialog(student: StudentEntity) = localState.update { it.copy(showStudentDialog = true, editingStudent = student) }
    fun closeStudentDialog() = localState.update { it.copy(showStudentDialog = false, editingStudent = null) }

    fun openAddExamDialog() = localState.update { it.copy(showExamDialog = true, editingExam = null) }
    fun openEditExamDialog(exam: ExamEntity) = localState.update { it.copy(showExamDialog = true, editingExam = exam) }
    fun closeExamDialog() = localState.update { it.copy(showExamDialog = false, editingExam = null) }

    fun openEnterMarksDialog(examId: String) = localState.update { it.copy(enteringMarksExamId = examId) }
    fun closeEnterMarksDialog() = localState.update { it.copy(enteringMarksExamId = null) }

    fun openReceiptDialog(paymentId: String) = localState.update { it.copy(receiptDialogPaymentId = paymentId) }
    fun closeReceiptDialog() = localState.update { it.copy(receiptDialogPaymentId = null) }

    fun openStudentHistoryDialog(studentId: String) = localState.update { it.copy(historyDialogStudentId = studentId) }
    fun closeStudentHistoryDialog() = localState.update { it.copy(historyDialogStudentId = null) }

    fun openSettingsDialog(initialTab: Int = 0) = localState.update { it.copy(showSettingsDialog = true, settingsInitialTab = initialTab) }
    fun closeSettingsDialog() = localState.update { it.copy(showSettingsDialog = false) }

    fun openOutboxDialog() = localState.update { it.copy(showOutboxDialog = true) }
    fun closeOutboxDialog() = localState.update { it.copy(showOutboxDialog = false) }

    fun closeBulkWaDialog() = localState.update { it.copy(showBulkWaDialog = false) }
    fun dismissConfirmDialog() = localState.update { it.copy(confirmDialog = null) }

    fun askConfirm(title: String, message: String, confirmLabel: String = "Confirm", onConfirm: () -> Unit) {
        localState.update {
            it.copy(confirmDialog = ConfirmDialogState(title, message, confirmLabel, onConfirm))
        }
    }

    // ---- Classes CRUD ----
    fun addClass(name: String, defaultFee: Double) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            emitToast("Enter a class name.", isError = true)
            return
        }
        val fee = if (defaultFee >= 0.0) defaultFee else 2500.0
        val newCls = ClassEntity(id = DateUtils.uid("cls"), name = cleanName, defaultFee = fee)
        val settings = _uiState.value.settings
        runRepoAction(successToast = "Created class \"$cleanName\".") {
            val res = repository.addClass(newCls)
            if (res.isFailure) res
            else repository.upsertSettings(settings.copy(activeClassId = newCls.id))
        }
    }

    fun requestDeleteClass(cls: ClassEntity) {
        val state = _uiState.value
        if (state.classes.size <= 1) {
            emitToast("You must keep at least one class.", isError = true)
            return
        }
        val count = state.studentsInClass(cls.id).size
        askConfirm(
            title = "Delete Class",
            message = "Are you sure you want to delete \"${cls.name}\" along with its $count student(s), payments, attendance, and exam records?",
            confirmLabel = "Delete"
        ) {
            val nextId = state.classes.firstOrNull { it.id != cls.id }?.id ?: cls.id
            runRepoAction(successToast = "Deleted \"${cls.name}\".") {
                repository.deleteClassCascade(cls.id, nextId)
            }
        }
    }

    // ---- Students CRUD ----
    fun saveStudent(
        id: String?,
        name: String,
        admissionNo: String,
        classId: String,
        parentName: String,
        phone: String,
        monthlyFee: Double
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            emitToast("Student name is required.", isError = true)
            return
        }
        val entity = StudentEntity(
            id = id ?: DateUtils.uid("stu"),
            classId = classId,
            name = cleanName,
            parentName = parentName.trim().ifBlank { "Parent" },
            phone = phone.trim(),
            monthlyFee = monthlyFee.coerceAtLeast(0.0),
            admissionNo = admissionNo.trim().take(40)
        )
        runRepoAction(
            successToast = if (id == null) "Added $cleanName." else "Updated $cleanName.",
            onSuccess = { closeStudentDialog() }
        ) {
            repository.upsertStudent(entity)
        }
    }

    fun requestDeleteStudent(student: StudentEntity) {
        askConfirm(
            title = "Remove Student",
            message = "Are you sure you want to remove \"${student.name}\" and their payment, attendance, and exam mark history?",
            confirmLabel = "Remove"
        ) {
            runRepoAction(successToast = "Removed ${student.name}.") {
                repository.deleteStudentCascade(student.id)
            }
        }
    }

    // ---- Exams & Marks CRUD ----
    fun saveExam(
        id: String?,
        title: String,
        subject: String,
        date: String,
        maxMarks: Double,
        passMarks: Double
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) {
            emitToast("Exam title is required.", isError = true)
            return
        }
        if (maxMarks <= 0.0 || maxMarks > 10000.0) {
            emitToast("Max marks must be between 1 and 10,000.", isError = true)
            return
        }
        if (passMarks < 0.0 || passMarks > maxMarks) {
            emitToast("Pass marks cannot exceed max marks.", isError = true)
            return
        }
        val state = _uiState.value
        val examId = id ?: DateUtils.uid("exam")
        val exam = ExamEntity(
            id = examId,
            classId = state.activeClassId,
            title = cleanTitle,
            subject = subject.trim().ifBlank { "Science" },
            date = date.ifBlank { DateUtils.todayIso() },
            maxMarks = maxMarks,
            passMarks = passMarks
        )
        runRepoAction(
            successToast = if (id == null) "Added exam \"$cleanTitle\"." else "Updated \"$cleanTitle\".",
            onSuccess = {
                closeExamDialog()
                localState.update {
                    it.copy(
                        selectedGraphExamId = examId,
                        selectedReportExamId = examId
                    )
                }
            }
        ) {
            repository.upsertExam(exam)
        }
    }

    fun requestDeleteExam(exam: ExamEntity) {
        val markCount = _uiState.value.marksForExam(exam.id).size
        askConfirm(
            title = "Delete Exam",
            message = "Delete \"${exam.title}\" and its $markCount saved student mark(s)?",
            confirmLabel = "Delete"
        ) {
            runRepoAction(successToast = "Deleted exam \"${exam.title}\".") {
                repository.deleteExamCascade(exam.id)
            }
        }
    }

    fun saveExamMarks(exam: ExamEntity, marks: List<ExamMarkEntity>) {
        if (marks.isEmpty()) {
            closeEnterMarksDialog()
            emitToast("No marks to save.")
            return
        }
        val sanitized = marks.map { mk ->
            val clamped = mk.marks.coerceIn(0.0, exam.maxMarks)
            mk.copy(
                id = ExamGrading.examMarkDocId(exam.id, mk.studentId),
                examId = exam.id,
                classId = exam.classId,
                marks = if (mk.absent) 0.0 else clamped,
                note = mk.note.trim().take(240)
            )
        }
        runRepoAction(
            successToast = "Saved marks for ${sanitized.size} student(s)!",
            onSuccess = { closeEnterMarksDialog() }
        ) {
            repository.saveExamMarksBatch(exam.id, sanitized)
        }
    }

    fun shareExamResultWa(exam: ExamEntity, student: StudentEntity, mark: ExamMarkEntity) {
        val state = _uiState.value
        val ranked = state.rankedRowsForExam(exam)
        val presentTotal = ranked.count { it.rank != null }
        val rank = ranked.firstOrNull { it.student.id == student.id }?.rank
        val msg = WhatsAppHelper.buildExamResultMessage(
            settings = state.settings,
            student = student,
            className = state.className(exam.classId),
            exam = exam,
            mark = mark,
            rank = rank,
            totalStudents = presentTotal
        )
        queueAndOpenWhatsApp(student, "Exam Result", msg)
    }

    fun openBulkExamResultsWa(exam: ExamEntity) {
        val state = _uiState.value
        val ranked = state.rankedRowsForExam(exam)
        val presentTotal = ranked.count { it.rank != null }
        val queue = ranked.mapNotNull { row ->
            val mk = row.mark ?: return@mapNotNull null
            BulkWaItem(
                student = row.student,
                status = "result",
                date = exam.date,
                examId = exam.id,
                mark = mk,
                rank = row.rank,
                totalGraded = presentTotal
            )
        }
        if (queue.isEmpty()) {
            emitToast("Enter marks for at least one student first.", isError = true)
            return
        }
        localState.update {
            it.copy(
                showBulkWaDialog = true,
                bulkWaMode = BulkWaMode.EXAM_RESULT,
                bulkWaTemplate = state.settings.tplExamResult.ifBlank { DefaultTemplates.EXAM_RESULT },
                bulkWaQueue = queue
            )
        }
    }

    fun triggerSaveExamPdf(scope: ReportScope, examId: String?) {
        val state = _uiState.value
        viewModelScope.launch {
            try {
                val (fileName, bytes) = buildPdfPayload(state, scope, examId) ?: return@launch
                _events.tryEmit(UiEvent.SavePdfFile(fileName, bytes))
            } catch (e: Exception) {
                emitToast(e.message ?: "Failed to generate PDF report.", isError = true)
            }
        }
    }

    fun triggerShareExamPdf(scope: ReportScope, examId: String?) {
        val state = _uiState.value
        viewModelScope.launch {
            try {
                val (fileName, bytes) = buildPdfPayload(state, scope, examId) ?: return@launch
                _events.tryEmit(UiEvent.SharePdfFile(fileName, bytes))
            } catch (e: Exception) {
                emitToast(e.message ?: "Failed to share PDF report.", isError = true)
            }
        }
    }

    private suspend fun buildPdfPayload(
        state: ClassManagerUiState,
        scope: ReportScope,
        examId: String?
    ): Pair<String, ByteArray>? {
        val classSlug = ExamGrading.sanitizeIdPart(state.activeClass?.name ?: "class").lowercase(Locale.US)
        return when (scope) {
            ReportScope.SINGLE_EXAM -> {
                val exam = state.examById(examId) ?: state.examsInClass(state.activeClassId).lastOrNull()
                if (exam == null) {
                    emitToast("Create an exam first to generate a report.", isError = true)
                    return null
                }
                val bytes = withContext(Dispatchers.Default) {
                    PdfReportGenerator.generateSingleExamPdf(state, exam)
                }
                val exSlug = ExamGrading.sanitizeIdPart(exam.title).lowercase(Locale.US).take(24)
                "${classSlug}_${exSlug}_${exam.date}.pdf" to bytes
            }
            ReportScope.ALL_EXAMS -> {
                if (state.examsInClass(state.activeClassId).isEmpty()) {
                    emitToast("Add at least one exam before generating a class report.", isError = true)
                    return null
                }
                val bytes = withContext(Dispatchers.Default) {
                    PdfReportGenerator.generateClassProgressPdf(state)
                }
                "${classSlug}_progress_report_${DateUtils.todayIso()}.pdf" to bytes
            }
        }
    }

    // ---- Payments ----
    fun oneTapMarkPaid(student: StudentEntity, month: String) {
        val state = _uiState.value
        val paid = state.studentMonthPaid(student.id, month)
        val remaining = (student.monthlyFee - paid).coerceAtLeast(0.0)
        if (remaining <= 0.0) {
            emitToast("${student.name} is already paid in full for ${DateUtils.formatMonthLabel(month)}.")
            return
        }
        val label = if (paid > 0.0) "Balance Settled" else "Full Monthly"
        recordPayment(student, month, remaining, label)
    }

    fun recordHalfPayment(student: StudentEntity, month: String) {
        val state = _uiState.value
        val paid = state.studentMonthPaid(student.id, month)
        val remaining = (student.monthlyFee - paid).coerceAtLeast(0.0)
        if (remaining <= 0.0) {
            emitToast("${student.name} is already paid in full.")
            return
        }
        val half = ((student.monthlyFee / 2.0) * 100.0).roundToInt() / 100.0
        val amount = half.coerceAtMost(remaining)
        recordPayment(student, month, amount, "Half (50%)")
    }

    fun recordCustomPayment(student: StudentEntity, month: String, rawAmount: String) {
        val amt = rawAmount.toDoubleOrNull()
        if (amt == null || amt <= 0.0) {
            emitToast("Enter a valid payment amount.", isError = true)
            return
        }
        recordPayment(student, month, amt, "Partial")
    }

    private fun recordPayment(student: StudentEntity, month: String, amount: Double, typeLabel: String) {
        val state = _uiState.value
        val settings = state.settings
        val seq = settings.nextReceiptSeq
        val receiptNo = "CM-$seq"
        val payment = PaymentEntity(
            id = DateUtils.uid("pay"),
            receiptNo = receiptNo,
            studentId = student.id,
            classId = student.classId,
            month = month,
            amount = amount,
            type = typeLabel,
            date = DateUtils.todayIso(),
            createdAtMillis = System.currentTimeMillis()
        )
        val newTotalPaid = state.studentMonthPaid(student.id, month) + amount
        val waMsg = WhatsAppHelper.buildPaymentMessage(
            settings = settings,
            payment = payment,
            student = student,
            className = state.className(payment.classId),
            totalPaidForMonth = newTotalPaid
        )

        runRepoAction(
            successToast = "Marked ${state.formatMoney(amount)} received for ${student.name} ($receiptNo)!"
        ) {
            val res = repository.addPaymentAndAdvanceSeq(payment, seq + 1)
            if (res.isFailure) return@runRepoAction res
            val outboxItem = OutboxEntity(
                id = DateUtils.uid("wa"),
                studentName = student.name,
                parentName = student.parentName.ifBlank { "Parent" },
                phone = student.phone,
                category = "Payment Receipt",
                message = waMsg,
                status = if (settings.autoOpenWa) "sent" else "pending",
                createdAt = DateUtils.nowTimeLabel(),
                createdAtMillis = System.currentTimeMillis()
            )
            val outRes = repository.addOutboxItem(outboxItem)
            if (settings.autoOpenWa) {
                _events.tryEmit(UiEvent.OpenWhatsApp(student.phone, waMsg, settings.countryCode))
            }
            outRes
        }
    }

    fun requestDeletePayment(payment: PaymentEntity) {
        val money = _uiState.value.formatMoney(payment.amount)
        askConfirm(
            title = "Delete Receipt",
            message = "Delete payment receipt ${payment.receiptNo} ($money)? This will restore the student's unpaid balance.",
            confirmLabel = "Delete"
        ) {
            runRepoAction(successToast = "Deleted receipt ${payment.receiptNo}.") {
                repository.deletePayment(payment.id)
            }
        }
    }

    fun sendSingleFeeReminder(student: StudentEntity, month: String) {
        val state = _uiState.value
        val paid = state.studentMonthPaid(student.id, month)
        val bal = (student.monthlyFee - paid).coerceAtLeast(0.0)
        if (bal <= 0.0) {
            emitToast("${student.name} has no outstanding balance.")
            return
        }
        val msg = WhatsAppHelper.buildReminderMessage(
            settings = state.settings,
            student = student,
            className = state.className(student.classId),
            month = month,
            balance = bal
        )
        queueAndOpenWhatsApp(student, "Fee Reminder", msg)
    }

    fun toggleAutoWa(enabled: Boolean) {
        val settings = _uiState.value.settings
        runRepoAction(successToast = "Auto-Open WhatsApp turned ${if (enabled) "ON" else "OFF"}.") {
            repository.upsertSettings(settings.copy(autoOpenWa = enabled))
        }
    }

    // ---- Attendance ----
    fun toggleAttendance(student: StudentEntity, isPresent: Boolean) {
        val state = _uiState.value
        val entity = AttendanceEntity(
            classId = state.activeClassId,
            date = state.attendanceDate,
            studentId = student.id,
            status = if (isPresent) "present" else "absent"
        )
        runRepoAction {
            repository.upsertAttendance(entity)
        }
    }

    fun tickAllAttendance(isPresent: Boolean) {
        val state = _uiState.value
        val status = if (isPresent) "present" else "absent"
        val records = state.studentsInClass(state.activeClassId).map { s ->
            AttendanceEntity(state.activeClassId, state.attendanceDate, s.id, status)
        }
        runRepoAction(successToast = if (isPresent) "Ticked all students as Present." else "Unticked all students (Absent).") {
            repository.upsertAttendanceList(records)
        }
    }

    fun sendSingleAttendanceWa(student: StudentEntity) {
        val state = _uiState.value
        val isPresent = state.attendanceStatus(state.activeClassId, state.attendanceDate, student.id) == "present"
        val status = if (isPresent) "present" else "absent"
        val msg = WhatsAppHelper.buildAttendanceMessage(
            settings = state.settings,
            student = student,
            className = state.className(student.classId),
            date = state.attendanceDate,
            isAbsent = !isPresent
        )
        runRepoAction(successToast = "Opened ${status.uppercase()} WhatsApp for ${student.name}.") {
            val res = repository.upsertAttendance(AttendanceEntity(state.activeClassId, state.attendanceDate, student.id, status))
            if (res.isFailure) return@runRepoAction res
            val outboxItem = OutboxEntity(
                id = DateUtils.uid("wa"),
                studentName = student.name,
                parentName = student.parentName.ifBlank { "Parent" },
                phone = student.phone,
                category = if (isPresent) "Attendance (Present)" else "Attendance (Absent)",
                message = msg,
                status = "sent",
                createdAt = DateUtils.nowTimeLabel(),
                createdAtMillis = System.currentTimeMillis()
            )
            val outRes = repository.addOutboxItem(outboxItem)
            _events.tryEmit(UiEvent.OpenWhatsApp(student.phone, msg, state.settings.countryCode))
            outRes
        }
    }

    fun sendMonthlyAttendanceWa(row: StudentAttendanceRow, month: String) {
        val state = _uiState.value
        val msg = WhatsAppHelper.buildMonthlyAttendanceMessage(
            settings = state.settings,
            student = row.student,
            className = state.className(row.student.classId),
            month = month,
            presentDays = row.presentDays,
            totalDays = row.totalRecorded,
            rate = row.rate
        )
        queueAndOpenWhatsApp(row.student, "Monthly Attendance", msg)
    }

    // ---- Bulk WhatsApp ----
    fun openBulkAttendanceWa(mode: BulkWaMode) {
        val state = _uiState.value
        val classStudents = state.studentsInClass(state.activeClassId)
        val date = state.attendanceDate
        val presentSet = state.presentStudentIds(state.activeClassId, date)

        val persisted = classStudents.map { s ->
            AttendanceEntity(
                classId = state.activeClassId,
                date = date,
                studentId = s.id,
                status = if (s.id in presentSet) "present" else "absent"
            )
        }
        runRepoAction { repository.upsertAttendanceList(persisted) }

        val queue = when (mode) {
            BulkWaMode.ALL_TICKED -> classStudents.map { s ->
                BulkWaItem(s, status = if (s.id in presentSet) "present" else "absent", date = date)
            }
            BulkWaMode.PRESENT -> classStudents.filter { it.id in presentSet }.map { s ->
                BulkWaItem(s, status = "present", date = date)
            }
            BulkWaMode.ABSENT -> classStudents.filter { it.id !in presentSet }.map { s ->
                BulkWaItem(s, status = "absent", date = date)
            }
            BulkWaMode.FEE_REMINDER, BulkWaMode.EXAM_RESULT -> emptyList()
        }

        if (queue.isEmpty()) {
            emitToast("No students match this WhatsApp selection.", isError = true)
            return
        }

        val tpl = when (mode) {
            BulkWaMode.ABSENT -> state.settings.tplAttendanceAbsent.ifBlank { DefaultTemplates.ATTENDANCE_ABSENT }
            else -> state.settings.tplAttendance.ifBlank { DefaultTemplates.ATTENDANCE }
        }
        localState.update {
            it.copy(
                showBulkWaDialog = true,
                bulkWaMode = mode,
                bulkWaTemplate = tpl,
                bulkWaQueue = queue
            )
        }
    }

    fun openBulkFeeReminder() {
        val state = _uiState.value
        val month = state.feeMonth
        val queue = state.studentsInClass(state.activeClassId).mapNotNull { s ->
            val paid = state.studentMonthPaid(s.id, month)
            val bal = (s.monthlyFee - paid).coerceAtLeast(0.0)
            if (bal > 0.0) BulkWaItem(s, status = "due", month = month, balance = bal) else null
        }
        if (queue.isEmpty()) {
            emitToast("All students are paid in full for this month!")
            return
        }
        localState.update {
            it.copy(
                showBulkWaDialog = true,
                bulkWaMode = BulkWaMode.FEE_REMINDER,
                bulkWaTemplate = state.settings.tplReminder.ifBlank { DefaultTemplates.REMINDER },
                bulkWaQueue = queue
            )
        }
    }

    fun updateBulkTemplate(tpl: String) {
        localState.update { it.copy(bulkWaTemplate = tpl) }
    }

    private fun buildBulkItemMessage(item: BulkWaItem): String {
        val state = _uiState.value
        val className = state.className(item.student.classId)
        return when (state.bulkWaMode) {
            BulkWaMode.FEE_REMINDER -> WhatsAppHelper.fillTemplate(
                template = state.bulkWaTemplate.ifBlank { state.settings.tplReminder },
                instituteName = state.settings.instituteName,
                vars = mapOf(
                    "parent" to item.student.parentName.ifBlank { "Parent" },
                    "student" to item.student.name,
                    "class" to className,
                    "month" to DateUtils.formatMonthLabel(item.month),
                    "balance" to state.formatMoney(item.balance)
                )
            )
            BulkWaMode.EXAM_RESULT -> {
                val exam = state.examById(item.examId)
                val mk = item.mark
                if (exam != null && mk != null) {
                    WhatsAppHelper.buildExamResultMessage(
                        settings = state.settings,
                        student = item.student,
                        className = className,
                        exam = exam,
                        mark = mk,
                        rank = item.rank,
                        totalStudents = item.totalGraded,
                        customTemplate = state.bulkWaTemplate
                    )
                } else ""
            }
            BulkWaMode.ALL_TICKED -> WhatsAppHelper.buildAttendanceMessage(
                settings = state.settings,
                student = item.student,
                className = className,
                date = item.date,
                isAbsent = item.status == "absent",
                customTemplate = null
            )
            BulkWaMode.PRESENT, BulkWaMode.ABSENT -> WhatsAppHelper.buildAttendanceMessage(
                settings = state.settings,
                student = item.student,
                className = className,
                date = item.date,
                isAbsent = item.status == "absent",
                customTemplate = state.bulkWaTemplate
            )
        }
    }

    private fun bulkCategoryLabel(item: BulkWaItem): String {
        return when (_uiState.value.bulkWaMode) {
            BulkWaMode.FEE_REMINDER -> "Fee Reminder"
            BulkWaMode.EXAM_RESULT -> "Exam Result"
            else -> "Attendance (${item.status})"
        }
    }

    fun copyBulkItem(index: Int) {
        val item = _uiState.value.bulkWaQueue.getOrNull(index) ?: return
        val msg = buildBulkItemMessage(item)
        if (msg.isNotBlank()) {
            _events.tryEmit(UiEvent.CopyText(msg, "Message for ${item.student.name} copied!"))
        }
    }

    fun sendBulkItem(index: Int) {
        val state = _uiState.value
        val item = state.bulkWaQueue.getOrNull(index) ?: return
        val msg = buildBulkItemMessage(item)
        if (msg.isBlank()) {
            emitToast("Message could not be prepared for ${item.student.name}.", isError = true)
            return
        }
        val category = bulkCategoryLabel(item)
        if (item.student.phone.isBlank()) {
            _events.tryEmit(UiEvent.CopyText(msg, "No phone for ${item.student.name} — message copied."))
        } else {
            queueAndOpenWhatsApp(item.student, category, msg)
        }
        localState.update { nav ->
            nav.copy(
                bulkWaQueue = nav.bulkWaQueue.mapIndexed { idx, old ->
                    if (idx == index) old.copy(sent = true) else old
                }
            )
        }
    }

    fun sendNextBulkWa() {
        val queue = _uiState.value.bulkWaQueue
        val nextValidIdx = queue.indexOfFirst { !it.sent && it.student.phone.isNotBlank() }
        if (nextValidIdx != -1) {
            sendBulkItem(nextValidIdx)
            return
        }
        val missingPhoneCount = queue.count { !it.sent && it.student.phone.isBlank() }
        if (missingPhoneCount > 0) {
            emitToast("$missingPhoneCount remaining student(s) have no WhatsApp number. Use Copy or Broadcast Group.")
        } else {
            emitToast("All students in this list have been messaged!")
        }
    }

    fun queueAllBulkToOutbox() {
        val state = _uiState.value
        val pending = state.bulkWaQueue.mapIndexedNotNull { i, item -> if (!item.sent) i to item else null }
        if (pending.isEmpty()) {
            emitToast("All messages already queued/opened.")
            return
        }
        val firstValid = pending.firstOrNull { it.second.student.phone.isNotBlank() }
        val baseTime = System.currentTimeMillis()
        val timeLabel = DateUtils.nowTimeLabel()

        // Launch WhatsApp immediately for the first valid student (never blocked on Firestore round-trip)
        val firstMsg = firstValid?.let { buildBulkItemMessage(it.second) }.orEmpty()
        if (firstValid != null && firstMsg.isNotBlank()) {
            _events.tryEmit(UiEvent.OpenWhatsApp(firstValid.second.student.phone, firstMsg, state.settings.countryCode))
            localState.update { nav ->
                nav.copy(
                    bulkWaQueue = nav.bulkWaQueue.mapIndexed { idx, old ->
                        if (idx == firstValid.first) old.copy(sent = true) else old
                    }
                )
            }
        }

        val outboxItems = pending.mapIndexed { order, (idx, item) ->
            val msg = buildBulkItemMessage(item)
            OutboxEntity(
                id = DateUtils.uid("wa"),
                studentName = item.student.name,
                parentName = item.student.parentName.ifBlank { "Parent" },
                phone = item.student.phone,
                category = bulkCategoryLabel(item),
                message = msg,
                status = if (firstValid != null && idx == firstValid.first) "sent" else "pending",
                createdAt = timeLabel,
                createdAtMillis = baseTime + order
            )
        }

        val skippedCount = pending.count { it.second.student.phone.isBlank() }
        val toastText = buildString {
            append("Queued ${outboxItems.size} message(s) in Outbox")
            if (firstValid != null) append(" & opened WhatsApp for ${firstValid.second.student.name}.")
            else append(".")
            if (skippedCount > 0) append(" ($skippedCount missing phone)")
        }
        runRepoAction(successToast = toastText) {
            repository.addOutboxBatch(outboxItems)
        }
    }

    private fun buildBroadcastSummaryText(): String {
        val state = _uiState.value
        val clsName = state.activeClass?.name ?: "Class"
        val sb = StringBuilder()
        sb.append("${WhatsAppHelper.getTimeGreeting()}! $clsName — ${state.settings.instituteName}\n")
        when (state.bulkWaMode) {
            BulkWaMode.FEE_REMINDER -> {
                val month = state.bulkWaQueue.firstOrNull()?.month ?: state.feeMonth
                sb.append("Fee Reminder List (${DateUtils.formatMonthLabel(month)}):\n")
                state.bulkWaQueue.forEach { item ->
                    val adm = if (item.student.admissionNo.isNotBlank()) " [${item.student.admissionNo}]" else ""
                    sb.append("• ${item.student.name}$adm: Due ${state.formatMoney(item.balance)}\n")
                }
            }
            BulkWaMode.EXAM_RESULT -> {
                val exam = state.examById(state.bulkWaQueue.firstOrNull()?.examId)
                if (exam != null) {
                    sb.append("Exam Results — ${exam.title} (${exam.subject}, ${exam.date}):\n")
                    state.bulkWaQueue.forEach { item ->
                        val mk = item.mark
                        val adm = if (item.student.admissionNo.isNotBlank()) " [${item.student.admissionNo}]" else ""
                        if (mk == null || mk.absent) {
                            sb.append("• ${item.student.name}$adm: ABSENT\n")
                        } else {
                            val pct = ExamGrading.percent(mk.marks, exam.maxMarks)
                            val grade = ExamGrading.gradeFor(pct, absent = false)
                            val rankTxt = item.rank?.let { " (#$it)" } ?: ""
                            sb.append("• ${item.student.name}$adm: ${ExamGrading.formatScore(mk.marks)}/${ExamGrading.formatScore(exam.maxMarks)} (${String.format(Locale.US, "%.1f", pct)}% • $grade)$rankTxt\n")
                        }
                    }
                }
            }
            else -> {
                val date = state.bulkWaQueue.firstOrNull()?.date ?: state.attendanceDate
                val present = state.bulkWaQueue.filter { it.status == "present" }.map { it.student.name }
                val absent = state.bulkWaQueue.filter { it.status == "absent" }.map { it.student.name }
                sb.append("Attendance Summary ($date):\n")
                if (present.isNotEmpty()) sb.append("Present (${present.size}): ${present.joinToString(", ")}\n")
                if (absent.isNotEmpty()) sb.append("Absent (${absent.size}): ${absent.joinToString(", ")}\n")
            }
        }
        return sb.toString().trim()
    }

    fun copyBulkBroadcast() {
        _events.tryEmit(UiEvent.CopyText(buildBroadcastSummaryText(), "Broadcast summary copied!"))
    }

    fun shareBulkBroadcastWa() {
        val text = buildBroadcastSummaryText()
        if (text.isBlank()) {
            emitToast("Nothing to broadcast yet.", isError = true)
            return
        }
        _events.tryEmit(UiEvent.ShareTextViaWa(text, "Broadcast via WhatsApp"))
    }

    // ---- Expenses ----
    fun addExpense(title: String, rawAmount: String, classId: String) {
        val cleanTitle = title.trim()
        val amount = rawAmount.toDoubleOrNull() ?: 0.0
        if (cleanTitle.isEmpty() || amount <= 0.0) {
            emitToast("Enter a valid expense title and amount.", isError = true)
            return
        }
        val state = _uiState.value
        val entity = ExpenseEntity(
            id = DateUtils.uid("exp"),
            title = cleanTitle,
            amount = amount,
            month = state.reportMonth,
            classId = classId.ifBlank { "general" },
            date = DateUtils.todayIso(),
            createdAtMillis = System.currentTimeMillis()
        )
        runRepoAction(successToast = "Recorded expense: $cleanTitle") {
            repository.addExpense(entity)
        }
    }

    fun requestDeleteExpense(expense: ExpenseEntity) {
        val money = _uiState.value.formatMoney(expense.amount)
        askConfirm(
            title = "Delete Expense",
            message = "Are you sure you want to delete expense \"${expense.title}\" ($money)?",
            confirmLabel = "Delete"
        ) {
            runRepoAction(successToast = "Expense deleted.") {
                repository.deleteExpense(expense.id)
            }
        }
    }

    // ---- Settings & Templates ----
    fun saveSettings(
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
    ) {
        val current = _uiState.value.settings
        val normalizedTheme = when (themeMode) {
            "light", "dark", "system" -> themeMode
            else -> "system"
        }
        val updated = current.copy(
            instituteName = instituteName.trim().ifBlank { "Science Tuition Academy" },
            countryCode = countryCode.filter { it.isDigit() }.ifBlank { "94" },
            currency = currency.trim().ifBlank { "Rs." },
            autoOpenWa = autoOpenWa,
            themeMode = normalizedTheme,
            tplPayment = tplPayment.trim().ifBlank { DefaultTemplates.PAYMENT },
            tplReminder = tplReminder.trim().ifBlank { DefaultTemplates.REMINDER },
            tplAttendance = tplAttendance.trim().ifBlank { DefaultTemplates.ATTENDANCE },
            tplAttendanceAbsent = tplAttendanceAbsent.trim().ifBlank { DefaultTemplates.ATTENDANCE_ABSENT },
            tplMonthlyAttendance = tplMonthlyAttendance.trim().ifBlank { DefaultTemplates.MONTHLY_ATTENDANCE },
            tplExamResult = tplExamResult.trim().ifBlank { DefaultTemplates.EXAM_RESULT }
        )
        runRepoAction(
            successToast = "App settings & WhatsApp templates saved.",
            onSuccess = { closeSettingsDialog() }
        ) {
            repository.upsertSettings(updated)
        }
    }

    fun requestResetTemplates(onApplied: () -> Unit) {
        askConfirm(
            title = "Reset Message Templates",
            message = "Reset all 6 WhatsApp message templates back to their default text?",
            confirmLabel = "Reset"
        ) {
            val current = _uiState.value.settings
            runRepoAction(
                successToast = "Templates reset to defaults.",
                onSuccess = onApplied
            ) {
                repository.upsertSettings(
                    current.copy(
                        tplPayment = DefaultTemplates.PAYMENT,
                        tplReminder = DefaultTemplates.REMINDER,
                        tplAttendance = DefaultTemplates.ATTENDANCE,
                        tplAttendanceAbsent = DefaultTemplates.ATTENDANCE_ABSENT,
                        tplMonthlyAttendance = DefaultTemplates.MONTHLY_ATTENDANCE,
                        tplExamResult = DefaultTemplates.EXAM_RESULT
                    )
                )
            }
        }
    }

    fun testWhatsApp() {
        val s = _uiState.value.settings
        val msg = "${WhatsAppHelper.getTimeGreeting()}! This is a test message from ${s.instituteName} (Class Manager)."
        _events.tryEmit(UiEvent.OpenWhatsApp("", msg, s.countryCode))
    }

    // ---- Outbox ----
    fun sendOutboxItem(item: OutboxEntity) {
        val cc = _uiState.value.settings.countryCode
        runRepoAction {
            val res = repository.updateOutboxStatus(item.id, "sent")
            if (res.isSuccess) _events.tryEmit(UiEvent.OpenWhatsApp(item.phone, item.message, cc))
            res
        }
    }

    fun copyOutboxItem(item: OutboxEntity) {
        _events.tryEmit(UiEvent.CopyText(item.message))
    }

    fun sendNextOutbox() {
        val next = _uiState.value.outbox.firstOrNull { it.status == "pending" }
        if (next == null) {
            emitToast("No pending messages in outbox.")
            return
        }
        sendOutboxItem(next)
    }

    fun requestClearSentOutbox() {
        val count = _uiState.value.outbox.count { it.status == "sent" }
        if (count == 0) {
            emitToast("No sent messages to clear.")
            return
        }
        askConfirm(
            title = "Clear Sent Messages",
            message = "Remove $count sent message(s) from the WhatsApp outbox?",
            confirmLabel = "Clear"
        ) {
            runRepoAction(successToast = "Cleared sent outbox messages.") {
                repository.clearSentOutbox()
            }
        }
    }

    // ---- Receipt / Clipboard helpers ----
    fun sharePaymentReceiptWa(payment: PaymentEntity) {
        val state = _uiState.value
        val stu = state.studentById(payment.studentId) ?: StudentEntity(
            id = payment.studentId,
            classId = payment.classId,
            name = "Removed Student",
            parentName = "Parent",
            phone = "",
            monthlyFee = payment.amount
        )
        val msg = WhatsAppHelper.buildPaymentMessage(
            settings = state.settings,
            payment = payment,
            student = stu,
            className = state.className(payment.classId),
            totalPaidForMonth = state.studentMonthPaid(stu.id, payment.month)
        )
        _events.tryEmit(UiEvent.OpenWhatsApp(stu.phone, msg, state.settings.countryCode))
    }

    fun copyPaymentReceipt(payment: PaymentEntity) {
        val state = _uiState.value
        val stu = state.studentById(payment.studentId) ?: StudentEntity(
            id = payment.studentId,
            classId = payment.classId,
            name = "Removed Student",
            parentName = "Parent",
            phone = "",
            monthlyFee = payment.amount
        )
        val msg = WhatsAppHelper.buildPaymentMessage(
            settings = state.settings,
            payment = payment,
            student = stu,
            className = state.className(payment.classId),
            totalPaidForMonth = state.studentMonthPaid(stu.id, payment.month)
        )
        _events.tryEmit(UiEvent.CopyText(msg, "Receipt text copied!"))
    }

    // ---- Backup, Restore, CSV Export ----
    fun triggerExportBackupJson() {
        try {
            val snapshot = _uiState.value.buildSnapshot()
            val json = BackupCodec.encodeToJson(snapshot)
            val fileName = "class-manager-backup-${DateUtils.todayIso()}.json"
            _events.tryEmit(UiEvent.SaveJsonFile(fileName, json))
        } catch (_: Exception) {
            emitToast("Failed to prepare backup JSON.", isError = true)
        }
    }

    fun onBackupFileRead(fileName: String, content: String) {
        try {
            val snapshot = BackupCodec.decodeFromJson(content)
            askConfirm(
                title = "Restore From Backup",
                message = "Restoring \"$fileName\" will replace your cloud records: ${snapshot.classes.size} classes, ${snapshot.students.size} students, ${snapshot.payments.size} payments, ${snapshot.exams.size} exams, and ${snapshot.examMarks.size} marks. Continue?",
                confirmLabel = "Restore"
            ) {
                runRepoAction(successToast = "Backup restored & synced to cloud!") {
                    repository.replaceAll(snapshot)
                }
            }
        } catch (_: Exception) {
            emitToast("Invalid JSON backup file.", isError = true)
        }
    }

    fun triggerExportPaymentsCsv() {
        val state = _uiState.value
        val list = if (state.receiptsCurrentClassOnly) {
            state.payments.filter { it.classId == state.activeClassId }
        } else {
            state.payments
        }
        val csv = BackupCodec.encodePaymentsCsv(
            payments = list,
            studentsById = state.students.associateBy { it.id },
            classNameLookup = { state.className(it) }
        )
        val fileName = "class-manager-payments-${DateUtils.todayIso()}.csv"
        _events.tryEmit(UiEvent.SaveCsvFile(fileName, csv))
    }

    fun requestResetToDemo() {
        askConfirm(
            title = "Reset to Demo Data",
            message = "This will replace your cloud records with the sample G8 Science & G9 Science demo data (including sample exams and marks). Are you sure?",
            confirmLabel = "Reset"
        ) {
            runRepoAction(successToast = "Reset to demo data complete.") {
                repository.resetToDemo()
            }
        }
    }

    fun notifyFileSaved(label: String) = emitToast(label)
    fun notifyFileError(message: String) = emitToast(message, isError = true)

    private fun queueAndOpenWhatsApp(student: StudentEntity, category: String, message: String) {
        val cc = _uiState.value.settings.countryCode
        // Launch WhatsApp immediately so Android never blocks/drops the user-gesture intent
        _events.tryEmit(UiEvent.OpenWhatsApp(student.phone, message, cc))
        runRepoAction {
            repository.addOutboxItem(
                OutboxEntity(
                    id = DateUtils.uid("wa"),
                    studentName = student.name,
                    parentName = student.parentName.ifBlank { "Parent" },
                    phone = student.phone,
                    category = category,
                    message = message,
                    status = "sent",
                    createdAt = DateUtils.nowTimeLabel(),
                    createdAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    private fun emitToast(message: String, isError: Boolean = false) {
        _events.tryEmit(UiEvent.Toast(message, isError))
    }
}

class ClassManagerViewModelFactory(
    private val repository: FirestoreRepository,
    private val currentUserId: String,
    private val currentUserEmail: String
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ClassManagerViewModel::class.java)) {
            return ClassManagerViewModel(repository, currentUserId, currentUserEmail) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
