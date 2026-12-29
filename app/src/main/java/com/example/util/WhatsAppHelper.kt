package com.example.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.DateUtils
import com.example.data.DefaultTemplates
import com.example.data.ExamGrading
import com.example.data.local.ExamEntity
import com.example.data.local.ExamMarkEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.SettingsEntity
import com.example.data.local.StudentEntity
import java.net.URLEncoder
import java.util.Calendar
import java.util.Locale

object WhatsAppHelper {

    fun getTimeGreeting(): String {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when {
            hour < 12 -> "Good morning"
            hour < 17 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    fun fillTemplate(
        template: String,
        instituteName: String,
        vars: Map<String, String>
    ): String {
        var result = template
        val merged = buildMap {
            put("greeting", getTimeGreeting())
            put("institute", instituteName.ifBlank { "Class Manager" })
            putAll(vars)
        }
        merged.forEach { (key, value) ->
            result = result.replace("{$key}", value)
        }
        return result
    }

    fun buildPaymentMessage(
        settings: SettingsEntity,
        payment: PaymentEntity,
        student: StudentEntity,
        className: String,
        totalPaidForMonth: Double
    ): String {
        val fee = student.monthlyFee
        val remaining = (fee - totalPaidForMonth).coerceAtLeast(0.0)
        val statusLine = if (remaining <= 0.0) {
            "Balance: Settled (Paid in Full)"
        } else {
            "Remaining Balance: ${DateUtils.formatCurrency(remaining, settings.currency)}"
        }
        val rawTpl = settings.tplPayment.ifBlank { DefaultTemplates.PAYMENT }
        val monthLabel = DateUtils.formatMonthLabel(payment.month)
        val paymentDate = payment.date.ifBlank { DateUtils.todayIso() }
        var msg = fillTemplate(
            template = rawTpl,
            instituteName = settings.instituteName,
            vars = mapOf(
                "parent" to student.parentName.ifBlank { "Parent" },
                "student" to student.name,
                "class" to className,
                "month" to monthLabel,
                "date" to paymentDate,
                "type" to payment.type.ifBlank { "Payment" },
                "amount" to DateUtils.formatCurrency(payment.amount, settings.currency),
                "statusLine" to statusLine,
                "receiptNo" to payment.receiptNo.ifBlank { "-" }
            )
        )
        if (!rawTpl.contains("{date}") && payment.date.isNotBlank()) {
            val dateLine = "Payment Date: ${payment.date}"
            msg = if (msg.contains("Month: $monthLabel")) {
                msg.replace("Month: $monthLabel", "Month: $monthLabel\n$dateLine")
            } else {
                "$msg\n$dateLine"
            }
        }
        return msg
    }

    fun buildReminderMessage(
        settings: SettingsEntity,
        student: StudentEntity,
        className: String,
        month: String,
        balance: Double
    ): String {
        val rawTpl = settings.tplReminder.ifBlank { DefaultTemplates.REMINDER }
        return fillTemplate(
            template = rawTpl,
            instituteName = settings.instituteName,
            vars = mapOf(
                "parent" to student.parentName.ifBlank { "Parent" },
                "student" to student.name,
                "class" to className,
                "month" to DateUtils.formatMonthLabel(month),
                "balance" to DateUtils.formatCurrency(balance, settings.currency)
            )
        )
    }

    fun buildAttendanceMessage(
        settings: SettingsEntity,
        student: StudentEntity,
        className: String,
        date: String,
        isAbsent: Boolean,
        customTemplate: String? = null
    ): String {
        val defaultTpl = if (isAbsent) {
            settings.tplAttendanceAbsent.ifBlank { DefaultTemplates.ATTENDANCE_ABSENT }
        } else {
            settings.tplAttendance.ifBlank { DefaultTemplates.ATTENDANCE }
        }
        val tpl = customTemplate ?: defaultTpl
        return fillTemplate(
            template = tpl,
            instituteName = settings.instituteName,
            vars = mapOf(
                "parent" to student.parentName.ifBlank { "Parent" },
                "student" to student.name,
                "class" to className,
                "date" to date,
                "status" to if (isAbsent) "ABSENT" else "PRESENT"
            )
        )
    }

    fun buildMonthlyAttendanceMessage(
        settings: SettingsEntity,
        student: StudentEntity,
        className: String,
        month: String,
        presentDays: Int,
        totalDays: Int,
        rate: Int
    ): String {
        val rawTpl = settings.tplMonthlyAttendance.ifBlank { DefaultTemplates.MONTHLY_ATTENDANCE }
        return fillTemplate(
            template = rawTpl,
            instituteName = settings.instituteName,
            vars = mapOf(
                "parent" to student.parentName.ifBlank { "Parent" },
                "student" to student.name,
                "class" to className,
                "month" to DateUtils.formatMonthLabel(month),
                "presentDays" to presentDays.toString(),
                "totalDays" to totalDays.toString(),
                "rate" to rate.toString()
            )
        )
    }

    fun buildExamResultMessage(
        settings: SettingsEntity,
        student: StudentEntity,
        className: String,
        exam: ExamEntity,
        mark: ExamMarkEntity,
        rank: Int?,
        totalStudents: Int,
        customTemplate: String? = null
    ): String {
        val rawTpl = customTemplate?.takeIf { it.isNotBlank() }
            ?: settings.tplExamResult.ifBlank { DefaultTemplates.EXAM_RESULT }
        val admissionNo = student.admissionNo.trim()
        val admissionLine = if (admissionNo.isNotBlank()) " ($admissionNo)" else ""
        val noteLine = if (mark.note.isNotBlank()) "Teacher Note: ${mark.note}\n" else ""

        if (mark.absent) {
            return fillTemplate(
                template = rawTpl,
                instituteName = settings.instituteName,
                vars = mapOf(
                    "parent" to student.parentName.ifBlank { "Parent" },
                    "student" to student.name,
                    "admissionNo" to admissionNo,
                    "admissionLine" to admissionLine,
                    "class" to className,
                    "exam" to exam.title,
                    "subject" to exam.subject.ifBlank { "Science" },
                    "date" to exam.date,
                    "marks" to "AB",
                    "maxMarks" to ExamGrading.formatScore(exam.maxMarks),
                    "percent" to "0",
                    "grade" to "AB",
                    "status" to "ABSENT",
                    "scoreLine" to "Status: ABSENT (AB)\n",
                    "rank" to "-",
                    "rankLine" to "",
                    "note" to mark.note,
                    "noteLine" to noteLine
                )
            ).trim()
        }

        val pct = ExamGrading.percent(mark.marks, exam.maxMarks)
        val grade = ExamGrading.gradeFor(pct, absent = false)
        val pctLabel = String.format(Locale.US, "%.1f", pct)
        val passLabel = if (mark.marks >= exam.passMarks) "PASS" else "NEEDS IMPROVEMENT"
        val marksStr = ExamGrading.formatScore(mark.marks)
        val maxStr = ExamGrading.formatScore(exam.maxMarks)
        val rankLine = if (rank != null && rank > 0) "Rank: #$rank / $totalStudents\n" else ""
        val scoreLine = "Marks: $marksStr / $maxStr ($pctLabel%)\nGrade: $grade ($passLabel)\n"

        return fillTemplate(
            template = rawTpl,
            instituteName = settings.instituteName,
            vars = mapOf(
                "parent" to student.parentName.ifBlank { "Parent" },
                "student" to student.name,
                "admissionNo" to admissionNo,
                "admissionLine" to admissionLine,
                "class" to className,
                "exam" to exam.title,
                "subject" to exam.subject.ifBlank { "Science" },
                "date" to exam.date,
                "marks" to marksStr,
                "maxMarks" to maxStr,
                "percent" to pctLabel,
                "grade" to grade,
                "status" to passLabel,
                "scoreLine" to scoreLine,
                "rank" to (rank?.let { "#$it" } ?: "-"),
                "rankLine" to rankLine,
                "note" to mark.note,
                "noteLine" to noteLine
            )
        ).trim()
    }

    fun formatPhoneForWa(rawPhone: String, countryCode: String): String {
        var digits = rawPhone.filter { it.isDigit() }
        val cc = countryCode.filter { it.isDigit() }.ifBlank { "94" }
        if (digits.isEmpty()) return ""
        digits = when {
            digits.startsWith("00") -> digits.drop(2)
            digits.startsWith("0") -> cc + digits.drop(1)
            digits.length <= 9 -> cc + digits
            else -> digits
        }
        return digits
    }

    fun buildWaUrl(phone: String, message: String, countryCode: String): String {
        val formatted = formatPhoneForWa(phone, countryCode)
        // URLEncoder uses '+' for spaces; WhatsApp deep links require '%20'.
        val encoded = URLEncoder.encode(message, "UTF-8").replace("+", "%20")
        return if (formatted.isNotEmpty()) {
            "https://wa.me/$formatted?text=$encoded"
        } else {
            "https://wa.me/?text=$encoded"
        }
    }

    fun openWhatsApp(context: Context, phone: String, message: String, countryCode: String): Boolean {
        val url = buildWaUrl(phone, message, countryCode)
        val uri = Uri.parse(url)
        // Try installed WhatsApp / WhatsApp Business packages directly first for reliable hand-off.
        val packages = listOf("com.whatsapp", "com.whatsapp.w4b")
        for (pkg in packages) {
            try {
                val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                    setPackage(pkg)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (intent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(intent)
                    return true
                }
            } catch (_: Exception) {
                // Fall through to next option
            }
        }
        return try {
            val fallback = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(fallback)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun shareBroadcastText(context: Context, message: String, title: String = "Broadcast via WhatsApp"): Boolean {
        // Prefer direct share into WhatsApp so teacher can select a class group/broadcast list in 1 tap.
        for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
            try {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, message)
                    setPackage(pkg)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (intent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(intent)
                    return true
                }
            } catch (_: Exception) {
                // Try next
            }
        }
        return try {
            val chooser = Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, message)
                },
                title
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun copyToClipboard(context: Context, text: String, label: String = "Class Manager") {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
    }
}
