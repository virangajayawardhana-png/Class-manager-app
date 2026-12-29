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
import org.json.JSONArray
import org.json.JSONObject

object BackupCodec {

    private val isoDateRegex = Regex("^\\d{4}-\\d{2}-\\d{2}$")

    fun encodeToJson(snapshot: AppSnapshot): String {
        val root = JSONObject()
        root.put("version", 4)
        root.put("activeClassId", snapshot.settings.activeClassId)

        val settingsObj = JSONObject().apply {
            put("instituteName", snapshot.settings.instituteName)
            put("countryCode", snapshot.settings.countryCode)
            put("currency", snapshot.settings.currency)
            put("autoOpenWa", snapshot.settings.autoOpenWa)
            put("themeMode", snapshot.settings.themeMode)
            put("templates", JSONObject().apply {
                put("payment", snapshot.settings.tplPayment)
                put("reminder", snapshot.settings.tplReminder)
                put("attendance", snapshot.settings.tplAttendance)
                put("attendanceAbsent", snapshot.settings.tplAttendanceAbsent)
                put("monthlyAttendance", snapshot.settings.tplMonthlyAttendance)
                put("examResult", snapshot.settings.tplExamResult)
            })
        }
        root.put("settings", settingsObj)

        val classesArr = JSONArray()
        snapshot.classes.forEach { c ->
            classesArr.put(JSONObject().apply {
                put("id", c.id)
                put("name", c.name)
                put("defaultFee", c.defaultFee)
            })
        }
        root.put("classes", classesArr)

        val studentsArr = JSONArray()
        snapshot.students.forEach { s ->
            studentsArr.put(JSONObject().apply {
                put("id", s.id)
                put("classId", s.classId)
                put("name", s.name)
                put("admissionNo", s.admissionNo)
                put("parentName", s.parentName)
                put("phone", s.phone)
                put("monthlyFee", s.monthlyFee)
            })
        }
        root.put("students", studentsArr)

        val paymentsArr = JSONArray()
        snapshot.payments.forEach { p ->
            paymentsArr.put(JSONObject().apply {
                put("id", p.id)
                put("receiptNo", p.receiptNo)
                put("studentId", p.studentId)
                put("classId", p.classId)
                put("month", p.month)
                put("amount", p.amount)
                put("type", p.type)
                put("date", p.date)
            })
        }
        root.put("payments", paymentsArr)

        val attObj = JSONObject()
        snapshot.attendance.groupBy { it.classId }.forEach { (classId, byClass) ->
            val datesObj = JSONObject()
            byClass.groupBy { it.date }.forEach { (date, byDate) ->
                val studentMap = JSONObject()
                byDate.forEach { rec ->
                    studentMap.put(rec.studentId, if (rec.status == "absent") "absent" else "present")
                }
                datesObj.put(date, studentMap)
            }
            attObj.put(classId, datesObj)
        }
        root.put("attendance", attObj)

        val expensesArr = JSONArray()
        snapshot.expenses.forEach { e ->
            expensesArr.put(JSONObject().apply {
                put("id", e.id)
                put("title", e.title)
                put("amount", e.amount)
                put("month", e.month)
                put("classId", e.classId)
                put("date", e.date)
            })
        }
        root.put("expenses", expensesArr)

        val outboxArr = JSONArray()
        snapshot.outbox.forEach { o ->
            outboxArr.put(JSONObject().apply {
                put("id", o.id)
                put("studentName", o.studentName)
                put("parentName", o.parentName)
                put("phone", o.phone)
                put("category", o.category)
                put("message", o.message)
                put("status", o.status)
                put("createdAt", o.createdAt)
            })
        }
        root.put("outbox", outboxArr)

        val examsArr = JSONArray()
        snapshot.exams.forEach { ex ->
            examsArr.put(JSONObject().apply {
                put("id", ex.id)
                put("classId", ex.classId)
                put("title", ex.title)
                put("subject", ex.subject)
                put("date", ex.date)
                put("maxMarks", ex.maxMarks)
                put("passMarks", ex.passMarks)
            })
        }
        root.put("exams", examsArr)

        val marksArr = JSONArray()
        snapshot.examMarks.forEach { mk ->
            marksArr.put(JSONObject().apply {
                put("id", mk.id)
                put("examId", mk.examId)
                put("classId", mk.classId)
                put("studentId", mk.studentId)
                put("marks", mk.marks)
                put("absent", mk.absent)
                put("note", mk.note)
            })
        }
        root.put("examMarks", marksArr)

        root.put("nextReceiptSeq", snapshot.settings.nextReceiptSeq)
        return root.toString(2)
    }

    fun decodeFromJson(rawJson: String): AppSnapshot {
        val raw = JSONObject(rawJson)
        val rawSettings = raw.optJSONObject("settings")
        val rawTpls = rawSettings?.optJSONObject("templates")

        val classesArr = raw.optJSONArray("classes")
        val classes = mutableListOf<ClassEntity>()
        if (classesArr != null) {
            for (i in 0 until classesArr.length()) {
                val c = classesArr.optJSONObject(i) ?: continue
                val id = ExamGrading.sanitizeIdPart(c.optString("id").ifBlank { DateUtils.uid("cls") })
                val name = c.optString("name").ifBlank { "Unnamed Class" }
                val fee = c.optDouble("defaultFee", 2500.0).let { if (it.isNaN() || it < 0) 2500.0 else it }
                classes.add(ClassEntity(id, name, fee))
            }
        }
        if (classes.isEmpty()) {
            classes.add(ClassEntity("cls_default", "G8 Science", 2500.0))
        }
        val classIds = classes.map { it.id }.toSet()
        val fallbackClassId = classes.first().id

        val requestedActive = ExamGrading.sanitizeIdPart(raw.optString("activeClassId"))
        val activeClassId = if (requestedActive in classIds) requestedActive else fallbackClassId

        val studentsArr = raw.optJSONArray("students")
        val students = mutableListOf<StudentEntity>()
        if (studentsArr != null) {
            for (i in 0 until studentsArr.length()) {
                val s = studentsArr.optJSONObject(i) ?: continue
                val rawClassId = ExamGrading.sanitizeIdPart(s.optString("classId"))
                students.add(
                    StudentEntity(
                        id = ExamGrading.sanitizeIdPart(s.optString("id").ifBlank { DateUtils.uid("stu") }),
                        classId = if (rawClassId in classIds) rawClassId else fallbackClassId,
                        name = s.optString("name").ifBlank { "Unnamed Student" },
                        parentName = s.optString("parentName").ifBlank { "Parent" },
                        phone = s.optString("phone", ""),
                        monthlyFee = s.optDouble("monthlyFee", 0.0).let { if (it.isNaN() || it < 0) 0.0 else it },
                        admissionNo = s.optString("admissionNo", "")
                    )
                )
            }
        }
        val studentById = students.associateBy { it.id }

        val paymentsArr = raw.optJSONArray("payments")
        val payments = mutableListOf<PaymentEntity>()
        val baseTime = System.currentTimeMillis()
        if (paymentsArr != null) {
            for (i in 0 until paymentsArr.length()) {
                val p = paymentsArr.optJSONObject(i) ?: continue
                val stuId = ExamGrading.sanitizeIdPart(p.optString("studentId"))
                val cid = ExamGrading.sanitizeIdPart(p.optString("classId").ifBlank { studentById[stuId]?.classId ?: fallbackClassId })
                val amt = p.optDouble("amount", 0.0).let { if (it.isNaN() || it <= 0) 0.01 else it }
                payments.add(
                    PaymentEntity(
                        id = ExamGrading.sanitizeIdPart(p.optString("id").ifBlank { DateUtils.uid("pay") }),
                        receiptNo = p.optString("receiptNo").ifBlank { "CM-${1001 + i}" },
                        studentId = stuId.ifBlank { "unknown" },
                        classId = cid.ifBlank { fallbackClassId },
                        month = p.optString("month").ifBlank { DateUtils.currentMonthIso() },
                        amount = amt,
                        type = p.optString("type").ifBlank { "Payment" },
                        date = p.optString("date").ifBlank { DateUtils.todayIso() },
                        createdAtMillis = baseTime - i
                    )
                )
            }
        }

        val attendance = mutableListOf<AttendanceEntity>()
        val rawAtt = raw.optJSONObject("attendance")
        if (rawAtt != null) {
            val keys = rawAtt.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val child = rawAtt.optJSONObject(k) ?: continue
                if (isoDateRegex.matches(k)) {
                    val stuKeys = child.keys()
                    while (stuKeys.hasNext()) {
                        val stuId = ExamGrading.sanitizeIdPart(stuKeys.next())
                        val stVal = if (child.optString(stuId) == "absent") "absent" else "present"
                        val cid = studentById[stuId]?.classId ?: fallbackClassId
                        attendance.add(AttendanceEntity(cid, k, stuId, stVal))
                    }
                } else {
                    val dateKeys = child.keys()
                    while (dateKeys.hasNext()) {
                        val dt = dateKeys.next()
                        val dayMap = child.optJSONObject(dt) ?: continue
                        val stuKeys = dayMap.keys()
                        while (stuKeys.hasNext()) {
                            val stuId = stuKeys.next()
                            val stVal = if (dayMap.optString(stuId) == "absent") "absent" else "present"
                            attendance.add(AttendanceEntity(ExamGrading.sanitizeIdPart(k), dt, ExamGrading.sanitizeIdPart(stuId), stVal))
                        }
                    }
                }
            }
        }

        val expensesArr = raw.optJSONArray("expenses")
        val expenses = mutableListOf<ExpenseEntity>()
        if (expensesArr != null) {
            for (i in 0 until expensesArr.length()) {
                val e = expensesArr.optJSONObject(i) ?: continue
                val amt = e.optDouble("amount", 0.0).let { if (it.isNaN() || it <= 0) 0.01 else it }
                expenses.add(
                    ExpenseEntity(
                        id = ExamGrading.sanitizeIdPart(e.optString("id").ifBlank { DateUtils.uid("exp") }),
                        title = e.optString("title").ifBlank { "Expense" },
                        amount = amt,
                        month = e.optString("month").ifBlank { DateUtils.currentMonthIso() },
                        classId = ExamGrading.sanitizeIdPart(e.optString("classId").ifBlank { "general" }),
                        date = e.optString("date").ifBlank { DateUtils.todayIso() },
                        createdAtMillis = baseTime - i
                    )
                )
            }
        }

        val outboxArr = raw.optJSONArray("outbox")
        val outbox = mutableListOf<OutboxEntity>()
        if (outboxArr != null) {
            for (i in 0 until outboxArr.length()) {
                val o = outboxArr.optJSONObject(i) ?: continue
                outbox.add(
                    OutboxEntity(
                        id = ExamGrading.sanitizeIdPart(o.optString("id").ifBlank { DateUtils.uid("wa") }),
                        studentName = o.optString("studentName", ""),
                        parentName = o.optString("parentName").ifBlank { "Parent" },
                        phone = o.optString("phone", ""),
                        category = o.optString("category").ifBlank { "Message" },
                        message = o.optString("message", ""),
                        status = if (o.optString("status") == "sent") "sent" else "pending",
                        createdAt = o.optString("createdAt").ifBlank { DateUtils.nowTimeLabel() },
                        createdAtMillis = baseTime - i
                    )
                )
            }
        }

        val examsArr = raw.optJSONArray("exams")
        val exams = mutableListOf<ExamEntity>()
        if (examsArr != null) {
            for (i in 0 until examsArr.length()) {
                val ex = examsArr.optJSONObject(i) ?: continue
                val maxM = ex.optDouble("maxMarks", 100.0).let { if (it.isNaN() || it <= 0) 100.0 else it.coerceAtMost(10000.0) }
                val passM = ex.optDouble("passMarks", 35.0).let { if (it.isNaN() || it < 0) 0.0 else it.coerceAtMost(maxM) }
                exams.add(
                    ExamEntity(
                        id = ExamGrading.sanitizeIdPart(ex.optString("id").ifBlank { DateUtils.uid("exam") }),
                        classId = ExamGrading.sanitizeIdPart(ex.optString("classId").ifBlank { fallbackClassId }),
                        title = ex.optString("title").ifBlank { "Exam" },
                        subject = ex.optString("subject").ifBlank { "Science" },
                        date = ex.optString("date").ifBlank { DateUtils.todayIso() },
                        maxMarks = maxM,
                        passMarks = passM
                    )
                )
            }
        }

        val marksArr = raw.optJSONArray("examMarks")
        val examMarks = mutableListOf<ExamMarkEntity>()
        if (marksArr != null) {
            for (i in 0 until marksArr.length()) {
                val mk = marksArr.optJSONObject(i) ?: continue
                val exId = ExamGrading.sanitizeIdPart(mk.optString("examId"))
                val stuId = ExamGrading.sanitizeIdPart(mk.optString("studentId"))
                if (exId.isBlank() || stuId.isBlank()) continue
                val score = mk.optDouble("marks", 0.0).let { if (it.isNaN() || it < 0) 0.0 else it.coerceAtMost(10000.0) }
                examMarks.add(
                    ExamMarkEntity(
                        id = ExamGrading.examMarkDocId(exId, stuId),
                        examId = exId,
                        classId = ExamGrading.sanitizeIdPart(mk.optString("classId").ifBlank { studentById[stuId]?.classId ?: fallbackClassId }),
                        studentId = stuId,
                        marks = score,
                        absent = mk.optBoolean("absent", false),
                        note = mk.optString("note", "").take(240)
                    )
                )
            }
        }

        val nextSeq = raw.optInt("nextReceiptSeq", 0).let {
            if (it > 0) it else 1001 + payments.size
        }

        val paymentTpl = DefaultTemplates.upgradePaymentTemplate(
            rawTpls?.optString("payment").orEmpty().ifBlank { DefaultTemplates.PAYMENT }
        )

        val settings = SettingsEntity(
            id = 1,
            activeClassId = activeClassId,
            instituteName = rawSettings?.optString("instituteName").orEmpty().ifBlank { "Science Tuition Academy" },
            countryCode = rawSettings?.optString("countryCode").orEmpty().filter { it.isDigit() }.ifBlank { "94" },
            currency = rawSettings?.optString("currency").orEmpty().ifBlank { "Rs." },
            autoOpenWa = rawSettings?.optBoolean("autoOpenWa", true) ?: true,
            nextReceiptSeq = nextSeq,
            tplPayment = paymentTpl,
            tplReminder = rawTpls?.optString("reminder").orEmpty().ifBlank { DefaultTemplates.REMINDER },
            tplAttendance = rawTpls?.optString("attendance").orEmpty().ifBlank { DefaultTemplates.ATTENDANCE },
            tplAttendanceAbsent = rawTpls?.optString("attendanceAbsent").orEmpty().ifBlank { DefaultTemplates.ATTENDANCE_ABSENT },
            tplMonthlyAttendance = rawTpls?.optString("monthlyAttendance").orEmpty().ifBlank { DefaultTemplates.MONTHLY_ATTENDANCE },
            tplExamResult = rawTpls?.optString("examResult").orEmpty().ifBlank { DefaultTemplates.EXAM_RESULT },
            themeMode = rawSettings?.optString("themeMode").orEmpty().let { if (it in listOf("light", "dark", "system")) it else "system" }
        )

        return AppSnapshot(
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

    fun encodePaymentsCsv(
        payments: List<PaymentEntity>,
        studentsById: Map<String, StudentEntity>,
        classNameLookup: (String) -> String
    ): String {
        val header = listOf("ReceiptNo", "Date", "Student", "Class", "Month", "Type", "Amount")
        val lines = mutableListOf(header.joinToString(","))
        payments.forEach { p ->
            val stuName = studentsById[p.studentId]?.name ?: "Removed Student"
            val row = listOf(
                p.receiptNo,
                p.date,
                stuName,
                classNameLookup(p.classId),
                p.month,
                p.type,
                p.amount.toString()
            ).joinToString(",") { value ->
                "\"${value.replace("\"", "\"\"")}\""
            }
            lines.add(row)
        }
        return lines.joinToString("\n")
    }
}
