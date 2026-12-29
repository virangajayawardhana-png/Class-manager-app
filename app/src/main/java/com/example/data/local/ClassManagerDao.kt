package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ClassManagerDao {

    // ---- Flows ----
    @Query("SELECT * FROM classes ORDER BY rowid ASC")
    fun observeClasses(): Flow<List<ClassEntity>>

    @Query("SELECT * FROM students ORDER BY name COLLATE NOCASE ASC")
    fun observeStudents(): Flow<List<StudentEntity>>

    @Query("SELECT * FROM payments ORDER BY createdAtMillis DESC, receiptNo DESC")
    fun observePayments(): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM attendance")
    fun observeAttendance(): Flow<List<AttendanceEntity>>

    @Query("SELECT * FROM expenses ORDER BY createdAtMillis DESC, date DESC")
    fun observeExpenses(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM outbox ORDER BY createdAtMillis DESC")
    fun observeOutbox(): Flow<List<OutboxEntity>>

    @Query("SELECT * FROM settings WHERE id = 1 LIMIT 1")
    fun observeSettings(): Flow<SettingsEntity?>

    // ---- One-shot reads ----
    @Query("SELECT COUNT(*) FROM classes")
    suspend fun countClasses(): Int

    @Query("SELECT * FROM classes ORDER BY rowid ASC")
    suspend fun getAllClasses(): List<ClassEntity>

    @Query("SELECT * FROM students ORDER BY name COLLATE NOCASE ASC")
    suspend fun getAllStudents(): List<StudentEntity>

    @Query("SELECT * FROM payments ORDER BY createdAtMillis DESC")
    suspend fun getAllPayments(): List<PaymentEntity>

    @Query("SELECT * FROM attendance")
    suspend fun getAllAttendance(): List<AttendanceEntity>

    @Query("SELECT * FROM expenses ORDER BY createdAtMillis DESC")
    suspend fun getAllExpenses(): List<ExpenseEntity>

    @Query("SELECT * FROM outbox ORDER BY createdAtMillis DESC")
    suspend fun getAllOutbox(): List<OutboxEntity>

    @Query("SELECT * FROM settings WHERE id = 1 LIMIT 1")
    suspend fun getSettings(): SettingsEntity?

    // ---- Writes: Classes ----
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClass(entity: ClassEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClasses(entities: List<ClassEntity>)

    @Query("DELETE FROM classes WHERE id = :classId")
    suspend fun deleteClassById(classId: String)

    // ---- Writes: Students ----
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudent(entity: StudentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudents(entities: List<StudentEntity>)

    @Update
    suspend fun updateStudent(entity: StudentEntity)

    @Query("DELETE FROM students WHERE id = :studentId")
    suspend fun deleteStudentById(studentId: String)

    @Query("DELETE FROM students WHERE classId = :classId")
    suspend fun deleteStudentsByClassId(classId: String)

    // ---- Writes: Payments ----
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayment(entity: PaymentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayments(entities: List<PaymentEntity>)

    @Query("DELETE FROM payments WHERE id = :paymentId")
    suspend fun deletePaymentById(paymentId: String)

    @Query("DELETE FROM payments WHERE studentId = :studentId")
    suspend fun deletePaymentsByStudentId(studentId: String)

    @Query("DELETE FROM payments WHERE classId = :classId")
    suspend fun deletePaymentsByClassId(classId: String)

    // ---- Writes: Attendance ----
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttendance(entity: AttendanceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttendanceList(entities: List<AttendanceEntity>)

    @Query("DELETE FROM attendance WHERE studentId = :studentId")
    suspend fun deleteAttendanceByStudentId(studentId: String)

    @Query("DELETE FROM attendance WHERE classId = :classId")
    suspend fun deleteAttendanceByClassId(classId: String)

    // ---- Writes: Expenses ----
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(entity: ExpenseEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpenses(entities: List<ExpenseEntity>)

    @Query("DELETE FROM expenses WHERE id = :expenseId")
    suspend fun deleteExpenseById(expenseId: String)

    // ---- Writes: Outbox ----
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOutboxItem(entity: OutboxEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOutboxItems(entities: List<OutboxEntity>)

    @Query("UPDATE outbox SET status = :status WHERE id = :id")
    suspend fun updateOutboxStatus(id: String, status: String)

    @Query("DELETE FROM outbox WHERE status = 'sent'")
    suspend fun clearSentOutbox()

    @Query("DELETE FROM outbox WHERE id NOT IN (SELECT id FROM outbox ORDER BY createdAtMillis DESC LIMIT 100)")
    suspend fun trimOutbox()

    // ---- Writes: Settings ----
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(entity: SettingsEntity)

    // ---- Clear all for restore / reset ----
    @Query("DELETE FROM classes")
    suspend fun clearClasses()

    @Query("DELETE FROM students")
    suspend fun clearStudents()

    @Query("DELETE FROM payments")
    suspend fun clearPayments()

    @Query("DELETE FROM attendance")
    suspend fun clearAttendance()

    @Query("DELETE FROM expenses")
    suspend fun clearExpenses()

    @Query("DELETE FROM outbox")
    suspend fun clearOutbox()

    @Transaction
    suspend fun replaceAll(
        settings: SettingsEntity,
        classes: List<ClassEntity>,
        students: List<StudentEntity>,
        payments: List<PaymentEntity>,
        attendance: List<AttendanceEntity>,
        expenses: List<ExpenseEntity>,
        outbox: List<OutboxEntity>
    ) {
        clearClasses()
        clearStudents()
        clearPayments()
        clearAttendance()
        clearExpenses()
        clearOutbox()
        insertClasses(classes)
        insertStudents(students)
        insertPayments(payments)
        upsertAttendanceList(attendance)
        insertExpenses(expenses)
        insertOutboxItems(outbox)
        upsertSettings(settings)
    }

    @Transaction
    suspend fun deleteClassCascade(classId: String, nextActiveClassId: String) {
        deleteClassById(classId)
        deleteStudentsByClassId(classId)
        deletePaymentsByClassId(classId)
        deleteAttendanceByClassId(classId)
        val current = getSettings()
        if (current != null && current.activeClassId == classId) {
            upsertSettings(current.copy(activeClassId = nextActiveClassId))
        }
    }

    @Transaction
    suspend fun deleteStudentCascade(studentId: String) {
        deleteStudentById(studentId)
        deletePaymentsByStudentId(studentId)
        deleteAttendanceByStudentId(studentId)
    }
}
