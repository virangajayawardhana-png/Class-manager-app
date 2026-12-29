package com.example.data.remote

import com.example.data.AppSnapshot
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
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreRepository(
    private val db: FirebaseFirestore,
    private val userId: String,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val userRoot: DocumentReference
        get() = db.collection("users").document(userId)

    private fun requireActiveUid(): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        check(uid == userId) { "Signed-in account changed; refusing cross-user write." }
        return uid
    }

    private fun <T> Flow<T>.handleListenerErrors(path: String): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val ex = firestoreError ?: (error as? Exception)
        if (ex != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(ex, OperationType.LIST, path)
        }
        throw error
    }

    private val estimate = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE

    // ---- Real-time Flows ----
    fun observeSettings(): Flow<SettingsEntity?> =
        userRoot.collection("settings").document("app")
            .snapshots()
            .map { snap ->
                if (!snap.exists()) null
                else snap.toObject(FsSettings::class.java, estimate)?.toEntity()
            }
            .handleListenerErrors("users/$userId/settings/app")

    fun observeClasses(): Flow<List<ClassEntity>> =
        userRoot.collection("classes")
            .snapshots()
            .map { snap ->
                snap.toObjects(FsClass::class.java, estimate)
                    .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                    .map { ClassEntity(it.id, it.name, it.defaultFee) }
            }
            .handleListenerErrors("users/$userId/classes")

    fun observeStudents(): Flow<List<StudentEntity>> =
        userRoot.collection("students")
            .snapshots()
            .map { snap ->
                snap.toObjects(FsStudent::class.java, estimate)
                    .sortedBy { it.name.lowercase() }
                    .map { StudentEntity(it.id, it.classId, it.name, it.parentName, it.phone, it.monthlyFee, it.admissionNo) }
            }
            .handleListenerErrors("users/$userId/students")

    fun observePayments(): Flow<List<PaymentEntity>> =
        userRoot.collection("payments")
            .snapshots()
            .map { snap ->
                snap.toObjects(FsPayment::class.java, estimate)
                    .sortedWith(
                        compareByDescending<FsPayment> { it.createdAt?.seconds ?: 0L }
                            .thenByDescending { it.receiptNo }
                    )
                    .map { p ->
                        PaymentEntity(
                            id = p.id,
                            receiptNo = p.receiptNo,
                            studentId = p.studentId,
                            classId = p.classId,
                            month = p.month,
                            amount = p.amount,
                            type = p.type,
                            date = p.date,
                            createdAtMillis = p.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                        )
                    }
            }
            .handleListenerErrors("users/$userId/payments")

    fun observeAttendance(): Flow<List<AttendanceEntity>> =
        userRoot.collection("attendance")
            .snapshots()
            .map { snap ->
                snap.toObjects(FsAttendance::class.java, estimate)
                    .map { AttendanceEntity(it.classId, it.date, it.studentId, it.status) }
            }
            .handleListenerErrors("users/$userId/attendance")

    fun observeExpenses(): Flow<List<ExpenseEntity>> =
        userRoot.collection("expenses")
            .snapshots()
            .map { snap ->
                snap.toObjects(FsExpense::class.java, estimate)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
                    .map { e ->
                        ExpenseEntity(
                            id = e.id,
                            title = e.title,
                            amount = e.amount,
                            month = e.month,
                            classId = e.classId,
                            date = e.date,
                            createdAtMillis = e.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                        )
                    }
            }
            .handleListenerErrors("users/$userId/expenses")

    fun observeOutbox(): Flow<List<OutboxEntity>> =
        userRoot.collection("outbox")
            .snapshots()
            .map { snap ->
                snap.toObjects(FsOutbox::class.java, estimate)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
                    .map { o ->
                        OutboxEntity(
                            id = o.id,
                            studentName = o.studentName,
                            parentName = o.parentName,
                            phone = o.phone,
                            category = o.category,
                            message = o.message,
                            status = o.status,
                            createdAt = o.createdAtLabel,
                            createdAtMillis = o.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                        )
                    }
            }
            .handleListenerErrors("users/$userId/outbox")

    fun observeExams(): Flow<List<ExamEntity>> =
        userRoot.collection("exams")
            .snapshots()
            .map { snap ->
                snap.toObjects(FsExam::class.java, estimate)
                    .sortedWith(compareBy<FsExam> { it.date }.thenBy { it.createdAt?.seconds ?: 0L })
                    .map { ExamEntity(it.id, it.classId, it.title, it.subject, it.date, it.maxMarks, it.passMarks) }
            }
            .handleListenerErrors("users/$userId/exams")

    fun observeExamMarks(): Flow<List<ExamMarkEntity>> =
        userRoot.collection("examMarks")
            .snapshots()
            .map { snap ->
                snap.toObjects(FsExamMark::class.java, estimate)
                    .map { ExamMarkEntity(it.id, it.examId, it.classId, it.studentId, it.marks, it.absent, it.note) }
            }
            .handleListenerErrors("users/$userId/examMarks")

    // ---- Initial Seed ----
    suspend fun ensureSeeded(): Result<Unit> = runMutation(OperationType.WRITE, "users/$userId") {
        val settingsSnap = userRoot.collection("settings").document("app").get().await()
        val classesSnap = userRoot.collection("classes").limit(1).get().await()
        if (!settingsSnap.exists() && classesSnap.isEmpty) {
            replaceAllInternal(DemoDataFactory.create())
        }
    }

    suspend fun resetToDemo(): Result<Unit> = runMutation(OperationType.WRITE, "users/$userId") {
        replaceAllInternal(DemoDataFactory.create())
    }

    suspend fun replaceAll(snapshot: AppSnapshot): Result<Unit> =
        runMutation(OperationType.WRITE, "users/$userId") {
            replaceAllInternal(snapshot)
        }

    private suspend fun replaceAllInternal(snapshot: AppSnapshot) {
        val collections = listOf("classes", "students", "payments", "attendance", "expenses", "outbox", "exams", "examMarks", "settings")
        val existingRefs = mutableListOf<DocumentReference>()
        collections.forEach { colName ->
            val snap = userRoot.collection(colName).get().await()
            snap.documents.forEach { existingRefs.add(it.reference) }
        }
        commitInChunks(existingRefs) { batch, ref -> batch.delete(ref) }

        val writes = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()
        writes.add(userRoot.collection("settings").document("app") to settingsCreateMap(snapshot.settings))
        snapshot.classes.forEach { c ->
            writes.add(userRoot.collection("classes").document(ExamGrading.sanitizeIdPart(c.id)) to classCreateMap(c))
        }
        snapshot.students.forEach { s ->
            writes.add(userRoot.collection("students").document(ExamGrading.sanitizeIdPart(s.id)) to studentCreateMap(s))
        }
        snapshot.payments.forEach { p ->
            writes.add(userRoot.collection("payments").document(ExamGrading.sanitizeIdPart(p.id)) to paymentCreateMap(p))
        }
        snapshot.attendance.forEach { a ->
            val id = ExamGrading.attendanceDocId(a.classId, a.date, a.studentId)
            writes.add(userRoot.collection("attendance").document(id) to attendanceCreateMap(a))
        }
        snapshot.expenses.forEach { e ->
            writes.add(userRoot.collection("expenses").document(ExamGrading.sanitizeIdPart(e.id)) to expenseCreateMap(e))
        }
        snapshot.outbox.forEach { o ->
            writes.add(userRoot.collection("outbox").document(ExamGrading.sanitizeIdPart(o.id)) to outboxCreateMap(o))
        }
        snapshot.exams.forEach { ex ->
            writes.add(userRoot.collection("exams").document(ExamGrading.sanitizeIdPart(ex.id)) to examCreateMap(ex))
        }
        snapshot.examMarks.forEach { mk ->
            val id = ExamGrading.examMarkDocId(mk.examId, mk.studentId)
            writes.add(userRoot.collection("examMarks").document(id) to examMarkCreateMap(mk))
        }
        commitInChunks(writes) { batch, (ref, data) -> batch.set(ref, data) }
    }

    private suspend fun <T> commitInChunks(items: List<T>, action: (com.google.firebase.firestore.WriteBatch, T) -> Unit) {
        if (items.isEmpty()) return
        items.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { action(batch, it) }
            batch.commit().await()
        }
    }

    // ---- Settings ----
    suspend fun upsertSettings(settings: SettingsEntity): Result<Unit> =
        runMutation(OperationType.WRITE, "users/$userId/settings/app") {
            val ref = userRoot.collection("settings").document("app")
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(settingsUpdateMap(settings)).await()
            } else {
                ref.set(settingsCreateMap(settings)).await()
            }
        }

    // ---- Classes ----
    suspend fun addClass(cls: ClassEntity): Result<Unit> =
        runMutation(OperationType.CREATE, "users/$userId/classes/${cls.id}") {
            val docId = ExamGrading.sanitizeIdPart(cls.id)
            userRoot.collection("classes").document(docId).set(classCreateMap(cls)).await()
        }

    suspend fun deleteClassCascade(classId: String, nextActiveClassId: String): Result<Unit> =
        runMutation(OperationType.DELETE, "users/$userId/classes/$classId") {
            val toDelete = mutableListOf<DocumentReference>()
            toDelete.add(userRoot.collection("classes").document(classId))
            listOf("students", "payments", "attendance", "exams", "examMarks").forEach { col ->
                val snap = userRoot.collection(col).whereEqualTo("classId", classId).get().await()
                snap.documents.forEach { toDelete.add(it.reference) }
            }
            commitInChunks(toDelete) { batch, ref -> batch.delete(ref) }
            val settingsRef = userRoot.collection("settings").document("app")
            val sSnap = settingsRef.get().await()
            if (sSnap.exists() && sSnap.getString("activeClassId") == classId) {
                settingsRef.update(
                    mapOf("activeClassId" to nextActiveClassId, "updatedAt" to FieldValue.serverTimestamp())
                ).await()
            }
        }

    // ---- Students ----
    suspend fun upsertStudent(student: StudentEntity): Result<Unit> =
        runMutation(OperationType.WRITE, "users/$userId/students/${student.id}") {
            val docId = ExamGrading.sanitizeIdPart(student.id)
            val ref = userRoot.collection("students").document(docId)
            if (ref.get().await().exists()) {
                ref.update(
                    mapOf(
                        "classId" to student.classId,
                        "name" to student.name.take(120),
                        "admissionNo" to student.admissionNo.trim().take(40),
                        "parentName" to student.parentName.take(120),
                        "phone" to student.phone.take(32),
                        "monthlyFee" to student.monthlyFee.coerceAtLeast(0.0),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(studentCreateMap(student)).await()
            }
        }

    suspend fun deleteStudentCascade(studentId: String): Result<Unit> =
        runMutation(OperationType.DELETE, "users/$userId/students/$studentId") {
            val toDelete = mutableListOf<DocumentReference>()
            toDelete.add(userRoot.collection("students").document(studentId))
            listOf("payments", "attendance", "examMarks").forEach { col ->
                val snap = userRoot.collection(col).whereEqualTo("studentId", studentId).get().await()
                snap.documents.forEach { toDelete.add(it.reference) }
            }
            commitInChunks(toDelete) { batch, ref -> batch.delete(ref) }
        }

    // ---- Payments ----
    suspend fun addPaymentAndAdvanceSeq(payment: PaymentEntity, nextSeq: Int): Result<Unit> =
        runMutation(OperationType.CREATE, "users/$userId/payments/${payment.id}") {
            val payRef = userRoot.collection("payments").document(ExamGrading.sanitizeIdPart(payment.id))
            val settingsRef = userRoot.collection("settings").document("app")
            val batch = db.batch()
            batch.set(payRef, paymentCreateMap(payment))
            batch.update(
                settingsRef,
                mapOf(
                    "nextReceiptSeq" to nextSeq.toLong(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
        }

    suspend fun deletePayment(paymentId: String): Result<Unit> =
        runMutation(OperationType.DELETE, "users/$userId/payments/$paymentId") {
            userRoot.collection("payments").document(paymentId).delete().await()
        }

    // ---- Attendance ----
    suspend fun upsertAttendance(entity: AttendanceEntity): Result<Unit> =
        upsertAttendanceList(listOf(entity))

    suspend fun upsertAttendanceList(entities: List<AttendanceEntity>): Result<Unit> =
        runMutation(OperationType.WRITE, "users/$userId/attendance") {
            if (entities.isEmpty()) return@runMutation
            val refs = entities.map { a ->
                val id = ExamGrading.attendanceDocId(a.classId, a.date, a.studentId)
                a to userRoot.collection("attendance").document(id)
            }
            val existingIds = if (refs.size == 1) {
                if (refs.first().second.get().await().exists()) setOf(refs.first().second.id) else emptySet()
            } else {
                val date = entities.first().date
                val classId = entities.first().classId
                userRoot.collection("attendance")
                    .whereEqualTo("classId", classId)
                    .whereEqualTo("date", date)
                    .get().await()
                    .documents.map { it.id }.toSet()
            }
            commitInChunks(refs) { batch, (a, ref) ->
                if (ref.id in existingIds) {
                    batch.update(
                        ref,
                        mapOf(
                            "classId" to a.classId,
                            "date" to a.date,
                            "studentId" to a.studentId,
                            "status" to if (a.status == "absent") "absent" else "present",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    batch.set(ref, attendanceCreateMap(a))
                }
            }
        }

    // ---- Expenses ----
    suspend fun addExpense(expense: ExpenseEntity): Result<Unit> =
        runMutation(OperationType.CREATE, "users/$userId/expenses/${expense.id}") {
            val id = ExamGrading.sanitizeIdPart(expense.id)
            userRoot.collection("expenses").document(id).set(expenseCreateMap(expense)).await()
        }

    suspend fun deleteExpense(expenseId: String): Result<Unit> =
        runMutation(OperationType.DELETE, "users/$userId/expenses/$expenseId") {
            userRoot.collection("expenses").document(expenseId).delete().await()
        }

    // ---- Outbox ----
    suspend fun addOutboxItem(item: OutboxEntity): Result<Unit> =
        runMutation(OperationType.CREATE, "users/$userId/outbox/${item.id}") {
            val id = ExamGrading.sanitizeIdPart(item.id)
            userRoot.collection("outbox").document(id).set(outboxCreateMap(item)).await()
        }

    suspend fun addOutboxBatch(items: List<OutboxEntity>): Result<Unit> =
        runMutation(OperationType.WRITE, "users/$userId/outbox") {
            if (items.isEmpty()) return@runMutation
            val writes = items.map { item ->
                val id = ExamGrading.sanitizeIdPart(item.id)
                userRoot.collection("outbox").document(id) to outboxCreateMap(item)
            }
            commitInChunks(writes) { batch, (ref, data) -> batch.set(ref, data) }
        }

    suspend fun updateOutboxStatus(id: String, status: String): Result<Unit> =
        runMutation(OperationType.UPDATE, "users/$userId/outbox/$id") {
            userRoot.collection("outbox").document(id).update(
                mapOf(
                    "status" to if (status == "sent") "sent" else "pending",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    suspend fun clearSentOutbox(): Result<Unit> =
        runMutation(OperationType.DELETE, "users/$userId/outbox") {
            val snap = userRoot.collection("outbox").whereEqualTo("status", "sent").get().await()
            commitInChunks(snap.documents.map { it.reference }) { batch, ref -> batch.delete(ref) }
        }

    // ---- Exams & Marks ----
    suspend fun upsertExam(exam: ExamEntity): Result<Unit> =
        runMutation(OperationType.WRITE, "users/$userId/exams/${exam.id}") {
            val id = ExamGrading.sanitizeIdPart(exam.id)
            val safeMax = exam.maxMarks.coerceIn(1.0, 10000.0)
            val safePass = exam.passMarks.coerceIn(0.0, safeMax)
            val safeExam = exam.copy(
                id = id,
                title = exam.title.trim().take(120),
                subject = exam.subject.trim().take(80),
                maxMarks = safeMax,
                passMarks = safePass
            )
            val ref = userRoot.collection("exams").document(id)
            if (ref.get().await().exists()) {
                ref.update(
                    mapOf(
                        "classId" to safeExam.classId,
                        "title" to safeExam.title,
                        "subject" to safeExam.subject,
                        "date" to safeExam.date,
                        "maxMarks" to safeExam.maxMarks,
                        "passMarks" to safeExam.passMarks,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(examCreateMap(safeExam)).await()
            }
        }

    suspend fun deleteExamCascade(examId: String): Result<Unit> =
        runMutation(OperationType.DELETE, "users/$userId/exams/$examId") {
            val toDelete = mutableListOf<DocumentReference>()
            toDelete.add(userRoot.collection("exams").document(examId))
            val marks = userRoot.collection("examMarks").whereEqualTo("examId", examId).get().await()
            marks.documents.forEach { toDelete.add(it.reference) }
            commitInChunks(toDelete) { batch, ref -> batch.delete(ref) }
        }

    suspend fun saveExamMarksBatch(examId: String, marks: List<ExamMarkEntity>): Result<Unit> =
        runMutation(OperationType.WRITE, "users/$userId/examMarks") {
            if (marks.isEmpty()) return@runMutation
            val existingIds = userRoot.collection("examMarks")
                .whereEqualTo("examId", examId)
                .get().await()
                .documents.map { it.id }.toSet()

            val pairs = marks.map { mk ->
                val id = ExamGrading.examMarkDocId(mk.examId, mk.studentId)
                mk.copy(id = id, marks = mk.marks.coerceIn(0.0, 10000.0), note = mk.note.take(240)) to
                    userRoot.collection("examMarks").document(id)
            }

            commitInChunks(pairs) { batch, (mk, ref) ->
                if (ref.id in existingIds) {
                    batch.update(
                        ref,
                        mapOf(
                            "examId" to mk.examId,
                            "classId" to mk.classId,
                            "studentId" to mk.studentId,
                            "marks" to mk.marks,
                            "absent" to mk.absent,
                            "note" to mk.note,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    batch.set(ref, examMarkCreateMap(mk))
                }
            }
        }

    // ---- Helpers ----
    private suspend fun runMutation(
        op: OperationType,
        path: String,
        block: suspend () -> Unit
    ): Result<Unit> = try {
        requireActiveUid()
        block()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, op, path)
        Result.failure(e)
    }

    private fun settingsCreateMap(s: SettingsEntity): Map<String, Any> = mapOf(
        "activeClassId" to s.activeClassId.ifBlank { "cls_g8_sci" }.take(128),
        "instituteName" to s.instituteName.ifBlank { "Science Tuition Academy" }.take(120),
        "countryCode" to s.countryCode.ifBlank { "94" }.take(8),
        "currency" to s.currency.ifBlank { "Rs." }.take(12),
        "autoOpenWa" to s.autoOpenWa,
        "nextReceiptSeq" to s.nextReceiptSeq.coerceAtLeast(1).toLong(),
        "themeMode" to s.themeMode.let { if (it in listOf("light", "dark", "system")) it else "system" },
        "tplPayment" to s.tplPayment.take(2000),
        "tplReminder" to s.tplReminder.take(2000),
        "tplAttendance" to s.tplAttendance.take(2000),
        "tplAttendanceAbsent" to s.tplAttendanceAbsent.take(2000),
        "tplMonthlyAttendance" to s.tplMonthlyAttendance.take(2000),
        "tplExamResult" to s.tplExamResult.ifBlank { DefaultTemplates.EXAM_RESULT }.take(2000),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun settingsUpdateMap(s: SettingsEntity): Map<String, Any> = mapOf(
        "activeClassId" to s.activeClassId.ifBlank { "cls_g8_sci" }.take(128),
        "instituteName" to s.instituteName.ifBlank { "Science Tuition Academy" }.take(120),
        "countryCode" to s.countryCode.ifBlank { "94" }.take(8),
        "currency" to s.currency.ifBlank { "Rs." }.take(12),
        "autoOpenWa" to s.autoOpenWa,
        "nextReceiptSeq" to s.nextReceiptSeq.coerceAtLeast(1).toLong(),
        "themeMode" to s.themeMode.let { if (it in listOf("light", "dark", "system")) it else "system" },
        "tplPayment" to s.tplPayment.take(2000),
        "tplReminder" to s.tplReminder.take(2000),
        "tplAttendance" to s.tplAttendance.take(2000),
        "tplAttendanceAbsent" to s.tplAttendanceAbsent.take(2000),
        "tplMonthlyAttendance" to s.tplMonthlyAttendance.take(2000),
        "tplExamResult" to s.tplExamResult.ifBlank { DefaultTemplates.EXAM_RESULT }.take(2000),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun classCreateMap(c: ClassEntity): Map<String, Any> = mapOf(
        "name" to c.name.trim().ifBlank { "Class" }.take(100),
        "defaultFee" to c.defaultFee.coerceAtLeast(0.0),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun studentCreateMap(s: StudentEntity): Map<String, Any> = mapOf(
        "classId" to s.classId.take(128),
        "name" to s.name.trim().ifBlank { "Student" }.take(120),
        "admissionNo" to s.admissionNo.trim().take(40),
        "parentName" to s.parentName.trim().take(120),
        "phone" to s.phone.trim().take(32),
        "monthlyFee" to s.monthlyFee.coerceAtLeast(0.0),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun paymentCreateMap(p: PaymentEntity): Map<String, Any> = mapOf(
        "receiptNo" to p.receiptNo.take(40),
        "studentId" to p.studentId.take(128),
        "classId" to p.classId.take(128),
        "month" to p.month.take(10),
        "amount" to p.amount.coerceAtLeast(0.01),
        "type" to p.type.ifBlank { "Payment" }.take(60),
        "date" to p.date.take(12),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun attendanceCreateMap(a: AttendanceEntity): Map<String, Any> = mapOf(
        "classId" to a.classId.take(128),
        "date" to a.date.take(12),
        "studentId" to a.studentId.take(128),
        "status" to if (a.status == "absent") "absent" else "present",
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun expenseCreateMap(e: ExpenseEntity): Map<String, Any> = mapOf(
        "title" to e.title.trim().ifBlank { "Expense" }.take(160),
        "amount" to e.amount.coerceAtLeast(0.01),
        "month" to e.month.take(10),
        "classId" to e.classId.ifBlank { "general" }.take(128),
        "date" to e.date.take(12),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun outboxCreateMap(o: OutboxEntity): Map<String, Any> = mapOf(
        "studentName" to o.studentName.take(120),
        "parentName" to o.parentName.take(120),
        "phone" to o.phone.take(32),
        "category" to o.category.take(60),
        "message" to o.message.take(3000),
        "status" to if (o.status == "sent") "sent" else "pending",
        "createdAtLabel" to o.createdAt.take(32),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun examCreateMap(ex: ExamEntity): Map<String, Any> = mapOf(
        "classId" to ex.classId.take(128),
        "title" to ex.title.trim().ifBlank { "Exam" }.take(120),
        "subject" to ex.subject.trim().take(80),
        "date" to ex.date.take(12),
        "maxMarks" to ex.maxMarks.coerceIn(1.0, 10000.0),
        "passMarks" to ex.passMarks.coerceIn(0.0, ex.maxMarks.coerceIn(1.0, 10000.0)),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun examMarkCreateMap(mk: ExamMarkEntity): Map<String, Any> = mapOf(
        "examId" to mk.examId.take(128),
        "classId" to mk.classId.take(128),
        "studentId" to mk.studentId.take(128),
        "marks" to mk.marks.coerceIn(0.0, 10000.0),
        "absent" to mk.absent,
        "note" to mk.note.take(240),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun FsSettings.toEntity(): SettingsEntity = SettingsEntity(
        id = 1,
        activeClassId = activeClassId,
        instituteName = instituteName.ifBlank { "Science Tuition Academy" },
        countryCode = countryCode.ifBlank { "94" },
        currency = currency.ifBlank { "Rs." },
        autoOpenWa = autoOpenWa,
        nextReceiptSeq = nextReceiptSeq.toInt().coerceAtLeast(1),
        tplPayment = DefaultTemplates.upgradePaymentTemplate(tplPayment.ifBlank { DefaultTemplates.PAYMENT }),
        tplReminder = tplReminder.ifBlank { DefaultTemplates.REMINDER },
        tplAttendance = tplAttendance.ifBlank { DefaultTemplates.ATTENDANCE },
        tplAttendanceAbsent = tplAttendanceAbsent.ifBlank { DefaultTemplates.ATTENDANCE_ABSENT },
        tplMonthlyAttendance = tplMonthlyAttendance.ifBlank { DefaultTemplates.MONTHLY_ATTENDANCE },
        tplExamResult = tplExamResult.ifBlank { DefaultTemplates.EXAM_RESULT },
        themeMode = if (themeMode in listOf("light", "dark", "system")) themeMode else "system"
    )
}
