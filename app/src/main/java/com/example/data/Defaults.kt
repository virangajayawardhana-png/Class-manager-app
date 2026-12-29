package com.example.data

import com.example.data.local.AttendanceEntity
import com.example.data.local.ClassEntity
import com.example.data.local.ExamEntity
import com.example.data.local.ExamMarkEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.OutboxEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.SettingsEntity
import com.example.data.local.StudentEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

data class AppSnapshot(
    val settings: SettingsEntity,
    val classes: List<ClassEntity>,
    val students: List<StudentEntity>,
    val payments: List<PaymentEntity>,
    val attendance: List<AttendanceEntity>,
    val expenses: List<ExpenseEntity>,
    val outbox: List<OutboxEntity>,
    val exams: List<ExamEntity> = emptyList(),
    val examMarks: List<ExamMarkEntity> = emptyList()
)

object DefaultTemplates {
    const val PAYMENT = "{greeting} {parent},\n\nPayment Received!\nStudent: {student}\nClass: {class}\nMonth: {month}\nPayment Date: {date}\nType: {type}\nAmount Paid: {amount}\n{statusLine}\nReceipt #: {receiptNo}\n\nThank you!\n— {institute}"
    const val LEGACY_PAYMENT = "{greeting} {parent},\n\nPayment Received!\nStudent: {student}\nClass: {class}\nMonth: {month}\nType: {type}\nAmount Paid: {amount}\n{statusLine}\nReceipt #: {receiptNo}\n\nThank you!\n— {institute}"
    const val REMINDER = "{greeting} {parent},\n\nFriendly reminder regarding tuition fee for {student} ({class}).\nMonth: {month}\nOutstanding Balance: {balance}\n\nThank you!\n— {institute}"
    const val ATTENDANCE = "{greeting} {parent},\n\n{student} attended {class} today ({date}).\nStatus: {status}\n\n— {institute}"
    const val ATTENDANCE_ABSENT = "{greeting} {parent},\n\nPlease note that {student} was ABSENT for {class} today ({date}).\nStatus: {status}\n\n— {institute}"
    const val MONTHLY_ATTENDANCE = "{greeting} {parent},\n\nMonthly Attendance Summary ({month})\nStudent: {student}\nClass: {class}\nAttended: {presentDays} / {totalDays} days ({rate}%)\n\n— {institute}"
    const val EXAM_RESULT = "{greeting} {parent},\n\nExam Result Update\nStudent: {student}{admissionLine}\nClass: {class}\nExam: {exam}\nSubject: {subject}\nDate: {date}\n{scoreLine}{rankLine}{noteLine}\n— {institute}"

    fun upgradePaymentTemplate(tpl: String): String =
        if (tpl == LEGACY_PAYMENT) PAYMENT else tpl
}

object ExamGrading {
    fun gradeFor(percentage: Double, absent: Boolean): String {
        if (absent) return "AB"
        return when {
            percentage >= 75.0 -> "A"
            percentage >= 65.0 -> "B"
            percentage >= 50.0 -> "C"
            percentage >= 35.0 -> "S"
            else -> "W"
        }
    }

    fun percent(marks: Double, maxMarks: Double): Double {
        if (maxMarks <= 0.0) return 0.0
        return ((marks / maxMarks) * 100.0).coerceIn(0.0, 100.0)
    }

    fun formatScore(marks: Double): String {
        return if (marks % 1.0 == 0.0) {
            marks.toInt().toString()
        } else {
            String.format(Locale.US, "%.1f", marks)
        }
    }

    fun sanitizeIdPart(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")

    fun attendanceDocId(classId: String, date: String, studentId: String): String =
        "${sanitizeIdPart(classId)}__${sanitizeIdPart(date)}__${sanitizeIdPart(studentId)}"

    fun examMarkDocId(examId: String, studentId: String): String =
        "${sanitizeIdPart(examId)}__${sanitizeIdPart(studentId)}"
}

object DateUtils {
    private fun isoDateFormat() = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private fun isoMonthFormat() = SimpleDateFormat("yyyy-MM", Locale.US)
    private fun monthLabelFormat() = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
    private fun timeFormat() = SimpleDateFormat("hh:mm a", Locale.getDefault())

    fun todayIso(): String = isoDateFormat().format(Date())

    fun currentMonthIso(): String = isoMonthFormat().format(Date())

    fun nowTimeLabel(): String = timeFormat().format(Date())

    fun formatMonthLabel(ym: String): String {
        return try {
            val date = isoMonthFormat().parse(ym) ?: return ym
            monthLabelFormat().format(date)
        } catch (_: Exception) {
            ym
        }
    }

    fun shiftMonth(ym: String, delta: Int): String {
        return try {
            val date = isoMonthFormat().parse(ym) ?: Date()
            val cal = Calendar.getInstance()
            cal.time = date
            cal.add(Calendar.MONTH, delta)
            isoMonthFormat().format(cal.time)
        } catch (_: Exception) {
            currentMonthIso()
        }
    }

    fun shiftDate(ymd: String, deltaDays: Int): String {
        return try {
            val date = isoDateFormat().parse(ymd) ?: Date()
            val cal = Calendar.getInstance()
            cal.time = date
            cal.add(Calendar.DAY_OF_MONTH, deltaDays)
            isoDateFormat().format(cal.time)
        } catch (_: Exception) {
            todayIso()
        }
    }

    fun toIsoDate(millis: Long): String = isoDateFormat().format(Date(millis))

    fun parseIsoDateMillis(ymd: String): Long? {
        return try {
            isoDateFormat().parse(ymd)?.time
        } catch (_: Exception) {
            null
        }
    }

    fun uid(prefix: String = "id"): String {
        val short = UUID.randomUUID().toString().replace("-", "").take(8)
        return "${prefix}_${java.lang.Long.toString(System.currentTimeMillis(), 36)}_$short"
    }

    fun formatCurrency(amount: Double, currencyPrefix: String = "Rs."): String {
        val prefix = currencyPrefix.ifBlank { "Rs." }
        val formatted = if (amount % 1.0 == 0.0) {
            String.format(Locale.US, "%,.0f", amount)
        } else {
            String.format(Locale.US, "%,.2f", amount)
        }
        return "$prefix $formatted"
    }
}

object DemoDataFactory {
    fun create(): AppSnapshot {
        val m = DateUtils.currentMonthIso()
        val t = DateUtils.todayIso()
        val d1 = DateUtils.shiftDate(t, -28)
        val d2 = DateUtils.shiftDate(t, -14)
        val now = System.currentTimeMillis()
        val c1 = "cls_g8_sci"
        val c2 = "cls_g9_sci"
        val s1 = "stu_1"
        val s2 = "stu_2"
        val s3 = "stu_3"
        val s4 = "stu_4"
        val s5 = "stu_5"
        val ex1 = "exam_g8_u1"
        val ex2 = "exam_g8_u2"
        val ex3 = "exam_g8_mid"

        val settings = SettingsEntity(
            id = 1,
            activeClassId = c1,
            instituteName = "Science Tuition Academy",
            countryCode = "94",
            currency = "Rs.",
            autoOpenWa = true,
            nextReceiptSeq = 1004,
            tplPayment = DefaultTemplates.PAYMENT,
            tplReminder = DefaultTemplates.REMINDER,
            tplAttendance = DefaultTemplates.ATTENDANCE,
            tplAttendanceAbsent = DefaultTemplates.ATTENDANCE_ABSENT,
            tplMonthlyAttendance = DefaultTemplates.MONTHLY_ATTENDANCE,
            tplExamResult = DefaultTemplates.EXAM_RESULT,
            themeMode = "system"
        )

        val classes = listOf(
            ClassEntity(id = c1, name = "G8 Science", defaultFee = 2500.0),
            ClassEntity(id = c2, name = "G9 Science", defaultFee = 3000.0)
        )

        val students = listOf(
            StudentEntity(s1, c1, "Kasun Perera", "Mr. Perera", "0771234567", 2500.0, "ADM-001"),
            StudentEntity(s2, c1, "Nethmi Silva", "Mrs. Silva", "0772345678", 2500.0, "ADM-002"),
            StudentEntity(s3, c1, "Kavindu Bandara", "Mr. Bandara", "0713456789", 2500.0, "ADM-003"),
            StudentEntity(s4, c2, "Tharushi Fernando", "Mrs. Fernando", "0764567890", 3000.0, "ADM-004"),
            StudentEntity(s5, c2, "Dineth Jayawardena", "Mr. Jayawardena", "0755678901", 3000.0, "ADM-005")
        )

        val payments = listOf(
            PaymentEntity("pay_demo_1", "CM-1001", s1, c1, m, 2500.0, "Full Monthly", t, now - 3000L),
            PaymentEntity("pay_demo_2", "CM-1002", s2, c1, m, 1250.0, "Half (50%)", t, now - 2000L),
            PaymentEntity("pay_demo_3", "CM-1003", s4, c2, m, 3000.0, "Full Monthly", t, now - 1000L)
        )

        val attendance = listOf(
            AttendanceEntity(c1, t, s1, "present"),
            AttendanceEntity(c1, t, s2, "present"),
            AttendanceEntity(c1, t, s3, "absent"),
            AttendanceEntity(c2, t, s4, "present"),
            AttendanceEntity(c2, t, s5, "present")
        )

        val expenses = listOf(
            ExpenseEntity("exp_demo_1", "Lab Chemicals & Slides", 1800.0, m, c1, t, now - 2000L),
            ExpenseEntity("exp_demo_2", "Printed Tute Sheets", 1200.0, m, "general", t, now - 1000L)
        )

        val exams = listOf(
            ExamEntity(ex1, c1, "Unit Test 1 — Light", "Science", d1, 100.0, 35.0),
            ExamEntity(ex2, c1, "Unit Test 2 — Cells", "Science", d2, 100.0, 35.0),
            ExamEntity(ex3, c1, "Mid-Term Paper", "Science", t, 100.0, 35.0)
        )

        val examMarks = listOf(
            ExamMarkEntity(ExamGrading.examMarkDocId(ex1, s1), ex1, c1, s1, 72.0, false, "Good grasp"),
            ExamMarkEntity(ExamGrading.examMarkDocId(ex1, s2), ex1, c1, s2, 64.0, false, ""),
            ExamMarkEntity(ExamGrading.examMarkDocId(ex1, s3), ex1, c1, s3, 41.0, false, "Revise diagrams"),
            ExamMarkEntity(ExamGrading.examMarkDocId(ex2, s1), ex2, c1, s1, 80.0, false, "Strong improvement"),
            ExamMarkEntity(ExamGrading.examMarkDocId(ex2, s2), ex2, c1, s2, 71.0, false, ""),
            ExamMarkEntity(ExamGrading.examMarkDocId(ex2, s3), ex2, c1, s3, 49.0, false, "Steady progress"),
            ExamMarkEntity(ExamGrading.examMarkDocId(ex3, s1), ex3, c1, s1, 86.0, false, "Top scorer"),
            ExamMarkEntity(ExamGrading.examMarkDocId(ex3, s2), ex3, c1, s2, 78.0, false, "Well done"),
            ExamMarkEntity(ExamGrading.examMarkDocId(ex3, s3), ex3, c1, s3, 55.0, false, "Keep practicing")
        )

        return AppSnapshot(
            settings = settings,
            classes = classes,
            students = students,
            payments = payments,
            attendance = attendance,
            expenses = expenses,
            outbox = emptyList(),
            exams = exams,
            examMarks = examMarks
        )
    }
}
