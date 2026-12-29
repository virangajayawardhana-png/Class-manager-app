package com.example.data

import com.example.data.local.AttendanceEntity
import com.example.data.local.ClassEntity
import com.example.data.local.ClassManagerDao
import com.example.data.local.ExpenseEntity
import com.example.data.local.OutboxEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.SettingsEntity
import com.example.data.local.StudentEntity
import kotlinx.coroutines.flow.Flow

class ClassManagerRepository(private val dao: ClassManagerDao) {

    val classesFlow: Flow<List<ClassEntity>> = dao.observeClasses()
    val studentsFlow: Flow<List<StudentEntity>> = dao.observeStudents()
    val paymentsFlow: Flow<List<PaymentEntity>> = dao.observePayments()
    val attendanceFlow: Flow<List<AttendanceEntity>> = dao.observeAttendance()
    val expensesFlow: Flow<List<ExpenseEntity>> = dao.observeExpenses()
    val outboxFlow: Flow<List<OutboxEntity>> = dao.observeOutbox()
    val settingsFlow: Flow<SettingsEntity?> = dao.observeSettings()

    suspend fun ensureSeeded() {
        if (dao.countClasses() == 0 || dao.getSettings() == null) {
            val demo = DemoDataFactory.create()
            dao.replaceAll(
                settings = demo.settings,
                classes = demo.classes,
                students = demo.students,
                payments = demo.payments,
                attendance = demo.attendance,
                expenses = demo.expenses,
                outbox = demo.outbox
            )
        }
    }

    suspend fun exportSnapshot(): AppSnapshot {
        val settings = dao.getSettings() ?: DemoDataFactory.create().settings
        return AppSnapshot(
            settings = settings,
            classes = dao.getAllClasses(),
            students = dao.getAllStudents(),
            payments = dao.getAllPayments(),
            attendance = dao.getAllAttendance(),
            expenses = dao.getAllExpenses(),
            outbox = dao.getAllOutbox()
        )
    }

    suspend fun replaceAll(snapshot: AppSnapshot) {
        dao.replaceAll(
            settings = snapshot.settings,
            classes = snapshot.classes,
            students = snapshot.students,
            payments = snapshot.payments,
            attendance = snapshot.attendance,
            expenses = snapshot.expenses,
            outbox = snapshot.outbox
        )
    }

    suspend fun resetToDemo() {
        replaceAll(DemoDataFactory.create())
    }

    suspend fun upsertSettings(settings: SettingsEntity) = dao.upsertSettings(settings)

    suspend fun addClass(classEntity: ClassEntity) = dao.insertClass(classEntity)

    suspend fun deleteClassCascade(classId: String, nextActiveClassId: String) =
        dao.deleteClassCascade(classId, nextActiveClassId)

    suspend fun upsertStudent(student: StudentEntity) = dao.insertStudent(student)

    suspend fun deleteStudentCascade(studentId: String) = dao.deleteStudentCascade(studentId)

    suspend fun insertPayment(payment: PaymentEntity) = dao.insertPayment(payment)

    suspend fun deletePaymentById(paymentId: String) = dao.deletePaymentById(paymentId)

    suspend fun upsertAttendance(entity: AttendanceEntity) = dao.upsertAttendance(entity)

    suspend fun upsertAttendanceList(entities: List<AttendanceEntity>) = dao.upsertAttendanceList(entities)

    suspend fun insertExpense(entity: ExpenseEntity) = dao.insertExpense(entity)

    suspend fun deleteExpenseById(expenseId: String) = dao.deleteExpenseById(expenseId)

    suspend fun insertOutboxItem(entity: OutboxEntity) {
        dao.insertOutboxItem(entity)
        dao.trimOutbox()
    }

    suspend fun updateOutboxStatus(id: String, status: String) = dao.updateOutboxStatus(id, status)

    suspend fun clearSentOutbox() = dao.clearSentOutbox()
}
