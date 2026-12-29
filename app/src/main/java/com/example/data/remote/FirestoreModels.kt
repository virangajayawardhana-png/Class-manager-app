package com.example.data.remote

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class FsSettings(
    @DocumentId val id: String = "",
    val activeClassId: String = "",
    val instituteName: String = "Science Tuition Academy",
    val countryCode: String = "94",
    val currency: String = "Rs.",
    val autoOpenWa: Boolean = true,
    val nextReceiptSeq: Long = 1004L,
    val themeMode: String = "system",
    val tplPayment: String = "",
    val tplReminder: String = "",
    val tplAttendance: String = "",
    val tplAttendanceAbsent: String = "",
    val tplMonthlyAttendance: String = "",
    val tplExamResult: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsClass(
    @DocumentId val id: String = "",
    val name: String = "",
    val defaultFee: Double = 2500.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsStudent(
    @DocumentId val id: String = "",
    val classId: String = "",
    val name: String = "",
    val admissionNo: String = "",
    val parentName: String = "Parent",
    val phone: String = "",
    val monthlyFee: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsPayment(
    @DocumentId val id: String = "",
    val receiptNo: String = "",
    val studentId: String = "",
    val classId: String = "",
    val month: String = "",
    val amount: Double = 0.0,
    val type: String = "Payment",
    val date: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsAttendance(
    @DocumentId val id: String = "",
    val classId: String = "",
    val date: String = "",
    val studentId: String = "",
    val status: String = "present",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsExpense(
    @DocumentId val id: String = "",
    val title: String = "",
    val amount: Double = 0.0,
    val month: String = "",
    val classId: String = "general",
    val date: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsOutbox(
    @DocumentId val id: String = "",
    val studentName: String = "",
    val parentName: String = "Parent",
    val phone: String = "",
    val category: String = "Message",
    val message: String = "",
    val status: String = "pending",
    val createdAtLabel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsExam(
    @DocumentId val id: String = "",
    val classId: String = "",
    val title: String = "",
    val subject: String = "Science",
    val date: String = "",
    val maxMarks: Double = 100.0,
    val passMarks: Double = 35.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsExamMark(
    @DocumentId val id: String = "",
    val examId: String = "",
    val classId: String = "",
    val studentId: String = "",
    val marks: Double = 0.0,
    val absent: Boolean = false,
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
