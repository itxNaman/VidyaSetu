package com.example.data.repository

import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.local.CachedAttendanceEntity
import com.example.data.local.PendingSyncActionEntity
import com.example.data.local.SchoolDao
import com.example.data.model.Announcement
import com.example.data.model.AnnouncementAudience
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.EducationBoard
import com.example.data.model.LeaveRequest
import com.example.data.model.LeaveStatus
import com.example.data.model.LeaveType
import com.example.data.model.RollCallSession
import com.example.data.model.SchoolWing
import com.example.data.model.Student
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class OperationsRepository(
    private val db: FirebaseFirestore,
    private val schoolDao: SchoolDao,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before accessing school records.")
    }

    fun observeAttendanceByDate(dateKey: String): Flow<List<AttendanceRecord>> = flow {
        requireUserId()
        val path = "attendanceRecords"
        db.collection("attendanceRecords")
            .whereEqualTo("dateKey", dateKey)
            .snapshots()
            .catch { error -> handleStreamError(error, OperationType.LIST, path) }
            .collect { snap ->
                val list = snap.toObjects(
                    AttendanceRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedBy { it.studentName }
                schoolDao.upsertAttendance(list.map { CachedAttendanceEntity.fromDomain(it) })
                emit(list)
            }
    }

    fun observeOfflineCachedAttendance(dateKey: String): Flow<List<AttendanceRecord>> =
        schoolDao.observeCachedAttendanceByDate(dateKey).map { items -> items.map { it.toDomain() } }

    fun observeAttendanceForParent(parentUid: String): Flow<List<AttendanceRecord>> = flow {
        require(parentUid.isNotBlank()) { "Parent UID required" }
        val path = "attendanceRecords"
        db.collection("attendanceRecords")
            .whereArrayContains("parentUids", parentUid)
            .snapshots()
            .catch { error -> handleStreamError(error, OperationType.LIST, path) }
            .collect { snap ->
                val list = snap.toObjects(
                    AttendanceRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedWith(
                    compareByDescending<AttendanceRecord> { it.dateKey }.thenBy { it.studentName }
                )
                emit(list)
            }
    }

    suspend fun saveAttendanceBatchOfflineCapable(
        records: List<AttendanceRecord>,
        actor: UserProfile,
        queueOfflineOnly: Boolean = false
    ): Result<Boolean> {
        if (records.isEmpty()) return Result.success(true)
        val uid = requireUserId()
        val markerName = actor.fullName.ifBlank { "Staff" }
        val normalized = records.map { r ->
            val cleanId = "${r.dateKey}_${r.session}_${r.studentId}".take(128)
            r.copy(
                id = cleanId,
                board = if (r.wing == SchoolWing.HOSTEL.name) EducationBoard.ICSE.name else EducationBoard.CBSE.name,
                markedByUid = uid,
                markedByName = markerName
            )
        }

        // Always update local Room cache immediately for instant classroom/hostel feedback
        schoolDao.upsertAttendance(normalized.map { CachedAttendanceEntity.fromDomain(it) })

        if (queueOfflineOnly) {
            normalized.forEach { enqueueAttendanceSync(it) }
            return Result.success(false)
        }

        var syncedAll = true
        return try {
            for (record in normalized) {
                val docRef = db.collection("attendanceRecords").document(record.id)
                try {
                    val exists = docRef.get().await().exists()
                    if (!exists) {
                        docRef.set(record.toWriteMap(uid, markerName, includeCreatedAt = true)).await()
                    } else {
                        docRef.update(
                            mapOf(
                                "status" to AttendanceStatus.fromRaw(record.status).name,
                                "remarks" to record.remarks.trim().take(200),
                                "parentUids" to record.parentUids.take(5),
                                "markedByUid" to uid,
                                "markedByName" to markerName.trim().take(100),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                } catch (e: Exception) {
                    val code = (e as? FirebaseFirestoreException)?.code
                    if (code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                        code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
                    ) {
                        enqueueAttendanceSync(record)
                        syncedAll = false
                    } else {
                        throw e
                    }
                }
            }

            if (syncedAll) {
                val sample = normalized.first()
                val absentCount = normalized.count { it.status == AttendanceStatus.ABSENT.name }
                writeAuditLog(
                    actor = actor,
                    action = "ATTENDANCE",
                    targetCollection = "attendanceRecords",
                    targetId = "${sample.dateKey}_${sample.session}",
                    summary = "Marked ${normalized.size} ${sample.wing} (${sample.session}) attendance on ${sample.dateKey} ($absentCount absent)"
                )
            }
            Result.success(syncedAll)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "attendanceRecords")
            Result.failure(e)
        }
    }

    fun observeLeaveRequestsForStaff(): Flow<List<LeaveRequest>> = flow {
        requireUserId()
        db.collection("leaveRequests")
            .snapshots()
            .catch { error -> handleStreamError(error, OperationType.LIST, "leaveRequests") }
            .collect { snap ->
                val list = snap.toObjects(
                    LeaveRequest::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                emit(list)
            }
    }

    fun observeLeaveRequestsForParent(parentUid: String): Flow<List<LeaveRequest>> = flow {
        require(parentUid.isNotBlank()) { "Parent UID required" }
        db.collection("leaveRequests")
            .whereArrayContains("parentUids", parentUid)
            .snapshots()
            .catch { error -> handleStreamError(error, OperationType.LIST, "leaveRequests") }
            .collect { snap ->
                val list = snap.toObjects(
                    LeaveRequest::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                emit(list)
            }
    }

    suspend fun submitLeaveRequest(
        student: Student,
        leaveType: LeaveType,
        startDate: String,
        endDate: String,
        reason: String,
        outingEscortName: String,
        actor: UserProfile
    ): Result<String> {
        val docRef = db.collection("leaveRequests").document()
        val path = "leaveRequests/${docRef.id}"
        return try {
            val uid = requireUserId()
            require(reason.trim().length >= 2) { "Please enter a brief reason (2+ characters)" }
            require(startDate.trim().length >= 8 && endDate.trim().length >= 8) {
                "Valid start and end dates (YYYY-MM-DD) are required"
            }

            val parentUids = if (student.parentUids.isNotEmpty()) {
                student.parentUids.take(5)
            } else if (actor.role == "PARENT") {
                listOf(uid)
            } else {
                emptyList()
            }

            val payload = mapOf(
                "studentId" to student.id,
                "admissionNo" to student.admissionNo.take(30),
                "studentName" to student.fullName.take(100),
                "branchId" to student.branchId.ifBlank { "branch_main" },
                "wing" to SchoolWing.fromRaw(student.wing).name,
                "board" to EducationBoard.fromRaw(student.board).name,
                "className" to student.className.ifBlank { "Nursery" }.take(40),
                "section" to student.section.ifBlank { "A" }.take(10),
                "leaveType" to leaveType.name,
                "startDate" to startDate.trim().take(15),
                "endDate" to endDate.trim().take(15),
                "reason" to reason.trim().take(300),
                "outingEscortName" to outingEscortName.trim().take(100),
                "status" to LeaveStatus.PENDING.name,
                "parentUids" to parentUids,
                "requestedByUid" to uid,
                "requestedByName" to actor.fullName.ifBlank { student.parentName }.take(100),
                "reviewedByUid" to "",
                "reviewedByName" to "",
                "reviewNote" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            writeAuditLog(
                actor = actor,
                action = "CREATE",
                targetCollection = "leaveRequests",
                targetId = docRef.id,
                summary = "Submitted ${leaveType.name} request for ${student.fullName} ($startDate to $endDate)"
            )
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun reviewLeaveRequest(
        request: LeaveRequest,
        newStatus: LeaveStatus,
        reviewNote: String,
        actor: UserProfile
    ): Result<Unit> {
        val path = "leaveRequests/${request.id}"
        return try {
            val uid = requireUserId()
            db.collection("leaveRequests").document(request.id).update(
                mapOf(
                    "status" to newStatus.name,
                    "reviewedByUid" to uid,
                    "reviewedByName" to actor.fullName.ifBlank { "Staff" }.take(100),
                    "reviewNote" to reviewNote.trim().take(250),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // If approved, also mark today's attendance ON_LEAVE automatically if startDate == today
            if (newStatus == LeaveStatus.APPROVED && request.startDate == todayDateKey()) {
                val session = if (request.wing == SchoolWing.HOSTEL.name) {
                    RollCallSession.HOSTEL_MORNING.name
                } else {
                    RollCallSession.DAILY.name
                }
                val recordId = "${request.startDate}_${session}_${request.studentId}"
                val attRef = db.collection("attendanceRecords").document(recordId)
                val record = AttendanceRecord(
                    id = recordId,
                    studentId = request.studentId,
                    admissionNo = request.admissionNo,
                    studentName = request.studentName,
                    branchId = request.branchId,
                    wing = request.wing,
                    board = request.board,
                    classId = "${request.wing.lowercase()}_${request.className.lowercase().replace(" ", "_")}",
                    className = request.className,
                    section = request.section.ifBlank { "A" },
                    dateKey = request.startDate,
                    session = session,
                    status = AttendanceStatus.ON_LEAVE.name,
                    remarks = "Approved ${request.leaveType}",
                    parentUids = request.parentUids
                )
                runCatching {
                    val exists = attRef.get().await().exists()
                    if (!exists) {
                        attRef.set(record.toWriteMap(uid, actor.fullName, includeCreatedAt = true)).await()
                    } else {
                        attRef.update(
                            mapOf(
                                "status" to AttendanceStatus.ON_LEAVE.name,
                                "remarks" to record.remarks,
                                "markedByUid" to uid,
                                "markedByName" to actor.fullName.ifBlank { "Staff" }.take(100),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            }

            writeAuditLog(
                actor = actor,
                action = "LEAVE_REVIEW",
                targetCollection = "leaveRequests",
                targetId = request.id,
                summary = "${newStatus.name} leave/outing for ${request.studentName} (${request.startDate})"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeAnnouncementsForStaff(): Flow<List<Announcement>> = flow {
        requireUserId()
        db.collection("announcements")
            .snapshots()
            .catch { error -> handleStreamError(error, OperationType.LIST, "announcements") }
            .collect { snap ->
                val list = snap.toObjects(
                    Announcement::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedWith(
                    compareByDescending<Announcement> { it.pinned }
                        .thenByDescending { it.createdAt?.seconds ?: 0L }
                )
                emit(list)
            }
    }

    fun observeAnnouncementsForParent(): Flow<List<Announcement>> = flow {
        requireUserId()
        db.collection("announcements")
            .whereIn("audience", listOf("ALL", "HOSTEL", "DAY_SCHOLAR"))
            .snapshots()
            .catch { error -> handleStreamError(error, OperationType.LIST, "announcements") }
            .collect { snap ->
                val list = snap.toObjects(
                    Announcement::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedWith(
                    compareByDescending<Announcement> { it.pinned }
                        .thenByDescending { it.createdAt?.seconds ?: 0L }
                )
                emit(list)
            }
    }

    suspend fun postAnnouncement(
        title: String,
        titleHi: String,
        body: String,
        bodyHi: String,
        audience: AnnouncementAudience,
        branchId: String,
        urgent: Boolean,
        pinned: Boolean,
        actor: UserProfile
    ): Result<String> {
        val docRef = db.collection("announcements").document()
        val path = "announcements/${docRef.id}"
        return try {
            val uid = requireUserId()
            require(title.trim().length >= 2 && body.trim().length >= 2) {
                "Title and notice text are required"
            }
            docRef.set(
                mapOf(
                    "title" to title.trim().take(140),
                    "titleHi" to titleHi.trim().take(140),
                    "body" to body.trim().take(1000),
                    "bodyHi" to bodyHi.trim().take(1000),
                    "audience" to audience.name,
                    "branchId" to branchId.ifBlank { "ALL" },
                    "urgent" to urgent,
                    "pinned" to pinned,
                    "acknowledgedByUids" to emptyList<String>(),
                    "createdByUid" to uid,
                    "createdByName" to actor.fullName.ifBlank { "School Office" }.take(100),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            writeAuditLog(
                actor = actor,
                action = "ANNOUNCEMENT",
                targetCollection = "announcements",
                targetId = docRef.id,
                summary = "Published notice '${title.trim().take(60)}' (${audience.name})"
            )
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun acknowledgeAnnouncement(announcementId: String): Result<Unit> {
        val path = "announcements/$announcementId"
        return try {
            val uid = requireUserId()
            db.collection("announcements").document(announcementId).update(
                "acknowledgedByUids",
                FieldValue.arrayUnion(uid)
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAnnouncement(announcementId: String, title: String, actor: UserProfile): Result<Unit> {
        val path = "announcements/$announcementId"
        return try {
            requireUserId()
            db.collection("announcements").document(announcementId).delete().await()
            writeAuditLog(
                actor = actor,
                action = "ANNOUNCEMENT",
                targetCollection = "announcements",
                targetId = announcementId,
                summary = "Removed notice '${title.take(60)}'"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private suspend fun enqueueAttendanceSync(record: AttendanceRecord) {
        val payload = JSONObject().apply {
            put("studentId", record.studentId)
            put("admissionNo", record.admissionNo)
            put("studentName", record.studentName)
            put("branchId", record.branchId)
            put("wing", record.wing)
            put("board", record.board)
            put("classId", record.classId)
            put("className", record.className)
            put("section", record.section)
            put("dateKey", record.dateKey)
            put("session", record.session)
            put("status", record.status)
            put("remarks", record.remarks)
            put("parentUids", JSONArray(record.parentUids))
        }.toString()

        schoolDao.enqueueAction(
            PendingSyncActionEntity(
                id = "att_${record.id}",
                actionType = "MARK_ATTENDANCE",
                targetId = record.id,
                payloadJson = payload
            )
        )
    }

    private suspend fun writeAuditLog(
        actor: UserProfile,
        action: String,
        targetCollection: String,
        targetId: String,
        summary: String
    ) {
        val uid = auth.currentUser?.uid ?: return
        db.collection("auditLogs").document().set(
            mapOf(
                "actorUid" to uid,
                "actorName" to actor.fullName.ifBlank { "Staff" }.take(100),
                "actorRole" to actor.role.ifBlank { "OWNER" }.take(30),
                "action" to action,
                "targetCollection" to targetCollection,
                "targetId" to targetId,
                "summary" to summary.take(300),
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    private fun handleStreamError(error: Throwable, op: OperationType, path: String) {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        if (auth.currentUser != null) {
            handleFirestoreError(fsError ?: error, op, path)
        }
        throw error
    }

    companion object {
        fun todayDateKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }
}
