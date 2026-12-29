package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "classes")
data class ClassEntity(
    @PrimaryKey val id: String,
    val name: String,
    val defaultFee: Double
)

@Entity(tableName = "students")
data class StudentEntity(
    @PrimaryKey val id: String,
    val classId: String,
    val name: String,
    val parentName: String,
    val phone: String,
    val monthlyFee: Double,
    val admissionNo: String = ""
)

@Entity(tableName = "payments")
data class PaymentEntity(
    @PrimaryKey val id: String,
    val receiptNo: String,
    val studentId: String,
    val classId: String,
    val month: String,
    val amount: Double,
    val type: String,
    val date: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "attendance",
    primaryKeys = ["classId", "date", "studentId"]
)
data class AttendanceEntity(
    val classId: String,
    val date: String,
    val studentId: String,
    val status: String // "present" | "absent"
)

@Entity(tableName = "expenses")
data class ExpenseEntity(
    @PrimaryKey val id: String,
    val title: String,
    val amount: Double,
    val month: String,
    val classId: String, // classId or "general"
    val date: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "outbox")
data class OutboxEntity(
    @PrimaryKey val id: String,
    val studentName: String,
    val parentName: String,
    val phone: String,
    val category: String,
    val message: String,
    val status: String, // "pending" | "sent"
    val createdAt: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "settings")
data class SettingsEntity(
    @PrimaryKey val id: Int = 1,
    val activeClassId: String,
    val instituteName: String,
    val countryCode: String,
    val currency: String,
    val autoOpenWa: Boolean,
    val nextReceiptSeq: Int,
    val tplPayment: String,
    val tplReminder: String,
    val tplAttendance: String,
    val tplAttendanceAbsent: String,
    val tplMonthlyAttendance: String,
    val tplExamResult: String = "",
    val themeMode: String = "system" // "system" | "light" | "dark"
)

data class ExamEntity(
    val id: String,
    val classId: String,
    val title: String,
    val subject: String = "Science",
    val date: String,
    val maxMarks: Double = 100.0,
    val passMarks: Double = 35.0
)

data class ExamMarkEntity(
    val id: String, // deterministic: "${examId}__${studentId}"
    val examId: String,
    val classId: String,
    val studentId: String,
    val marks: Double,
    val absent: Boolean = false,
    val note: String = ""
)
