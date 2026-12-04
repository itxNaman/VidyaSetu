package com.example.data.repository

import com.example.core.CryptoUtils
import com.example.core.ExternalActions
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.local.CachedStudentEntity
import com.example.data.local.PendingSyncActionEntity
import com.example.data.local.SchoolDao
import com.example.data.model.AcademicClass
import com.example.data.model.AccountClaim
import com.example.data.model.AuditLog
import com.example.data.model.Branch
import com.example.data.model.EducationBoard
import com.example.data.model.RolePermission
import com.example.data.model.School
import com.example.data.model.SchoolWing
import com.example.data.model.Student
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class SchoolRepository(
    private val db: FirebaseFirestore,
    private val schoolDao: SchoolDao,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeSchool(): Flow<School?> = flow {
        requireUserId()
        val path = "schools/main_school"
        db.collection("schools").document("main_school")
            .snapshots()
            .catch { error -> handleStreamError(error, OperationType.GET, path) }
            .collect { snap ->
                emit(
                    if (snap.exists()) {
                        snap.toObject(School::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                )
            }
    }

    fun observeBranches(): Flow<List<Branch>> = flow {
        requireUserId()
        val path = "branches"
        db.collection("branches")
            .snapshots()
            .catch { error -> handleStreamError(error, OperationType.LIST, path) }
            .collect { snap ->
                emit(snap.toObjects(Branch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
            }
    }

    fun observeAcademicClasses(): Flow<List<AcademicClass>> = flow {
        requireUserId()
        val path = "academicClasses"
        db.collection("academicClasses")
            .orderBy("sortOrder", Query.Direction.ASCENDING)
            .snapshots()
            .catch { error -> handleStreamError(error, OperationType.LIST, path) }
            .collect { snap ->
                emit(snap.toObjects(AcademicClass::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
            }
    }

    fun observeStudentsForParent(parentUid: String): Flow<List<Student>> = flow {
        require(parentUid.isNotBlank()) { "Parent UID required" }
        val path = "students"
        db.collection("students")
            .whereArrayContains("parentUids", parentUid)
            .whereEqualTo("deleted", false)
            .snapshots()
            .catch { error -> handleStreamError(error, OperationType.LIST, path) }
            .collect { snap ->
                val list = snap.toObjects(Student::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.fullName }
                emit(list)
            }
    }

    fun observeStudentsForStaff(): Flow<List<Student>> = flow {
        requireUserId()
        val path = "students"
        db.collection("students")
            .snapshots()
            .catch { error -> handleStreamError(error, OperationType.LIST, path) }
            .collect { snap ->
                val list = snap.toObjects(Student::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.fullName }
                schoolDao.upsertStudents(list.map { CachedStudentEntity.fromDomain(it) })
                emit(list)
            }
    }

    fun observeOfflineCachedStudents(): Flow<List<Student>> =
        schoolDao.observeActiveCachedStudents().map { list -> list.map { it.toDomain() } }

    fun observePendingSyncActions(): Flow<List<PendingSyncActionEntity>> =
        schoolDao.observePendingActions()

    fun observeUsers(): Flow<List<UserProfile>> = flow {
        requireUserId()
        db.collection("users")
            .snapshots()
            .catch { error -> handleStreamError(error, OperationType.LIST, "users") }
            .collect { snap ->
                emit(snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
            }
    }

    fun observeAccountClaims(): Flow<List<AccountClaim>> = flow {
        requireUserId()
        db.collection("accountClaims")
            .snapshots()
            .catch { error -> handleStreamError(error, OperationType.LIST, "accountClaims") }
            .collect { snap ->
                emit(snap.toObjects(AccountClaim::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
            }
    }

    fun observeRolePermissions(): Flow<List<RolePermission>> = flow {
        requireUserId()
        db.collection("rolePermissions")
            .snapshots()
            .catch { error -> handleStreamError(error, OperationType.LIST, "rolePermissions") }
            .collect { snap ->
                emit(snap.toObjects(RolePermission::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
            }
    }

    fun observeAuditLogs(): Flow<List<AuditLog>> = flow {
        requireUserId()
        db.collection("auditLogs")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(80)
            .snapshots()
            .catch { error -> handleStreamError(error, OperationType.LIST, "auditLogs") }
            .collect { snap ->
                emit(snap.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
            }
    }

    suspend fun saveStudentOfflineCapable(
        student: Student,
        actor: UserProfile,
        queueOfflineOnly: Boolean = false
    ): Result<Boolean> {
        val uid = requireUserId()
        val isNew = student.id.isBlank()
        val docId = student.id.ifBlank { db.collection("students").document().id }
        val normalized = student.copy(
            id = docId,
            board = if (student.wing == SchoolWing.HOSTEL.name) EducationBoard.ICSE.name else EducationBoard.CBSE.name
        )

        // Always update local Room cache immediately for instant UI responsiveness
        schoolDao.upsertStudents(listOf(CachedStudentEntity.fromDomain(normalized)))

        if (queueOfflineOnly) {
            enqueueStudentSync(
                actionType = if (isNew) "CREATE_STUDENT" else "UPDATE_STUDENT",
                student = normalized
            )
            return Result.success(false) // false = queued offline
        }

        val docPath = "students/$docId"
        return try {
            val docRef = db.collection("students").document(docId)
            if (isNew) {
                docRef.set(normalized.toCreateMap(uid)).await()
                writeAuditLog(
                    actor = actor,
                    action = "CREATE",
                    targetCollection = "students",
                    targetId = docId,
                    summary = "Enrolled ${normalized.fullName} (${normalized.wing}/${normalized.board} - ${normalized.className})"
                )
            } else {
                docRef.update(normalized.toUpdateMap()).await()
                writeAuditLog(
                    actor = actor,
                    action = "UPDATE",
                    targetCollection = "students",
                    targetId = docId,
                    summary = "Updated student ${normalized.fullName} (${normalized.admissionNo})"
                )
            }
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val fsCode = (e as? FirebaseFirestoreException)?.code
            if (fsCode == FirebaseFirestoreException.Code.UNAVAILABLE ||
                fsCode == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
            ) {
                enqueueStudentSync(
                    actionType = if (isNew) "CREATE_STUDENT" else "UPDATE_STUDENT",
                    student = normalized
                )
                Result.success(false)
            } else {
                handleFirestoreError(e, OperationType.WRITE, docPath)
                Result.failure(e)
            }
        }
    }

    suspend fun setStudentSoftDeleted(
        student: Student,
        deleted: Boolean,
        actor: UserProfile
    ): Result<Unit> {
        val docPath = "students/${student.id}"
        return try {
            requireUserId()
            require(student.id.isNotBlank())
            db.collection("students").document(student.id).update(
                mapOf(
                    "deleted" to deleted,
                    "status" to if (deleted) "ARCHIVED" else "ACTIVE",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            schoolDao.upsertStudents(
                listOf(
                    CachedStudentEntity.fromDomain(
                        student.copy(deleted = deleted, status = if (deleted) "ARCHIVED" else "ACTIVE")
                    )
                )
            )
            writeAuditLog(
                actor = actor,
                action = if (deleted) "SOFT_DELETE" else "RESTORE",
                targetCollection = "students",
                targetId = student.id,
                summary = "${if (deleted) "Archived" else "Restored"} student ${student.fullName} (${student.admissionNo})"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun importStudentsBatch(
        students: List<Student>,
        actor: UserProfile
    ): Result<Int> {
        return try {
            val uid = requireUserId()
            require(students.isNotEmpty()) { "No valid rows to import" }
            val batch = db.batch()
            val cached = mutableListOf<CachedStudentEntity>()
            students.take(100).forEach { s ->
                val docRef = db.collection("students").document()
                val normalized = s.copy(
                    id = docRef.id,
                    board = if (s.wing == SchoolWing.HOSTEL.name) EducationBoard.ICSE.name else EducationBoard.CBSE.name
                )
                batch.set(docRef, normalized.toCreateMap(uid))
                cached.add(CachedStudentEntity.fromDomain(normalized))
            }
            batch.commit().await()
            schoolDao.upsertStudents(cached)
            writeAuditLog(
                actor = actor,
                action = "IMPORT",
                targetCollection = "students",
                targetId = "batch_${cached.size}",
                summary = "Bulk imported ${cached.size} students via CSV/Excel"
            )
            Result.success(cached.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "students")
            Result.failure(e)
        }
    }

    suspend fun issueAccountClaim(
        rawSchoolUserId: String,
        rawPassword: String,
        fullName: String,
        phone: String,
        role: UserRole,
        branchIds: List<String>,
        assignedWing: String,
        linkedStudentIds: List<String>,
        actor: UserProfile
    ): Result<String> {
        val cleanId = rawSchoolUserId.trim().uppercase().replace(" ", "-")
        val path = "accountClaims/$cleanId"
        return try {
            val uid = requireUserId()
            require(cleanId.matches(Regex("^[A-Za-z0-9_\\-]{3,40}$"))) {
                "User ID must be 3–40 letters, digits, or hyphens (e.g. PAR-2026-001)"
            }
            require(fullName.trim().length >= 2) { "Full name is required" }

            val claimRef = db.collection("accountClaims").document(cleanId)
            val existing = claimRef.get().await()
            val cleanLinked = linkedStudentIds.distinct().take(10)

            if (!existing.exists()) {
                require(rawPassword.trim().length >= 4) { "Password must be at least 4 characters" }
                val hash = CryptoUtils.hashIssuedPassword(cleanId, rawPassword)
                claimRef.set(
                    mapOf(
                        "schoolUserId" to cleanId,
                        "issuedPasswordHash" to hash,
                        "role" to role.name,
                        "fullName" to fullName.trim().take(100),
                        "phone" to phone.trim().take(20),
                        "branchIds" to branchIds.ifEmpty { listOf("branch_main") },
                        "assignedWing" to assignedWing.ifBlank { "ALL" },
                        "linkedStudentIds" to cleanLinked,
                        "claimedByUid" to "",
                        "active" to true,
                        "createdByUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val existingClaim = existing.toObject(AccountClaim::class.java)
                val newHash = if (rawPassword.isNotBlank()) {
                    require(rawPassword.trim().length >= 4) { "Password must be at least 4 characters" }
                    CryptoUtils.hashIssuedPassword(cleanId, rawPassword)
                } else {
                    existingClaim?.issuedPasswordHash.orEmpty()
                }
                claimRef.update(
                    mapOf(
                        "issuedPasswordHash" to newHash,
                        "role" to role.name,
                        "fullName" to fullName.trim().take(100),
                        "phone" to phone.trim().take(20),
                        "branchIds" to branchIds.ifEmpty { listOf("branch_main") },
                        "assignedWing" to assignedWing.ifBlank { "ALL" },
                        "linkedStudentIds" to cleanLinked,
                        "active" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

                val claimedUid = existingClaim?.claimedByUid.orEmpty()
                if (claimedUid.isNotBlank()) {
                    db.collection("users").document(claimedUid).update(
                        mapOf(
                            "fullName" to fullName.trim().take(100),
                            "phone" to phone.trim().take(20),
                            "role" to role.name,
                            "branchIds" to branchIds.ifEmpty { listOf("branch_main") },
                            "assignedWing" to assignedWing.ifBlank { "ALL" },
                            "linkedStudentIds" to cleanLinked,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    if (role == UserRole.PARENT) {
                        for (studentId in cleanLinked) {
                            db.collection("students").document(studentId).update(
                                mapOf(
                                    "parentUids" to FieldValue.arrayUnion(claimedUid),
                                    "linkedClaimIds" to FieldValue.arrayUnion(cleanId),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                        }
                    }
                }
            }

            if (role == UserRole.PARENT) {
                for (studentId in cleanLinked) {
                    db.collection("students").document(studentId).update(
                        mapOf(
                            "linkedClaimIds" to FieldValue.arrayUnion(cleanId),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            writeAuditLog(
                actor = actor,
                action = if (existing.exists()) "UPDATE" else "CREATE",
                targetCollection = "accountClaims",
                targetId = cleanId,
                summary = "Issued/updated ${role.name} login ($cleanId) linked to ${cleanLinked.size} student(s)"
            )
            Result.success(cleanId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleUserActive(
        targetUser: UserProfile,
        active: Boolean,
        actor: UserProfile
    ): Result<Unit> {
        val path = "users/${targetUser.id}"
        return try {
            requireUserId()
            db.collection("users").document(targetUser.id).update(
                mapOf(
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            writeAuditLog(
                actor = actor,
                action = "UPDATE",
                targetCollection = "users",
                targetId = targetUser.id,
                summary = "${if (active) "Activated" else "Suspended"} ${targetUser.fullName} (${targetUser.schoolUserId})"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateRolePermission(
        rolePermission: RolePermission,
        allowedModules: List<String>,
        actor: UserProfile
    ): Result<Unit> {
        val path = "rolePermissions/${rolePermission.roleName}"
        return try {
            val uid = requireUserId()
            db.collection("rolePermissions").document(rolePermission.roleName).update(
                mapOf(
                    "allowedModules" to allowedModules.distinct(),
                    "updatedByUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            writeAuditLog(
                actor = actor,
                action = "RBAC_CHANGE",
                targetCollection = "rolePermissions",
                targetId = rolePermission.roleName,
                summary = "Updated ${rolePermission.roleName} permissions (${allowedModules.size} modules)"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSchoolProfile(
        name: String,
        hindiName: String,
        phone: String,
        upiId: String,
        address: String,
        academicYear: String,
        githubReleaseUrl: String,
        latestApkVersionCode: Long,
        latestApkVersionName: String,
        actor: UserProfile
    ): Result<Unit> {
        val path = "schools/main_school"
        return try {
            requireUserId()
            require(name.trim().length >= 2) { "School name must be at least 2 characters" }
            db.collection("schools").document("main_school").update(
                mapOf(
                    "name" to name.trim().take(120),
                    "hindiName" to hindiName.trim().take(120),
                    "phone" to phone.trim().take(20),
                    "upiId" to upiId.trim().take(80),
                    "address" to address.trim().take(250),
                    "activeAcademicYear" to academicYear.trim().take(20),
                    "githubReleaseUrl" to ExternalActions.normalizeWebUrl(githubReleaseUrl).orEmpty().take(300),
                    "latestApkVersionCode" to latestApkVersionCode.coerceAtLeast(1L),
                    "latestApkVersionName" to latestApkVersionName.trim().ifBlank { "1.0.0" }.take(20),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            writeAuditLog(
                actor = actor,
                action = "UPDATE",
                targetCollection = "schools",
                targetId = "main_school",
                summary = "Updated school profile ($name, session $academicYear)"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createBranch(
        name: String,
        code: String,
        city: String,
        phone: String,
        actor: UserProfile
    ): Result<Unit> {
        val uid = requireUserId()
        val branchId = "branch_${code.trim().lowercase().replace(Regex("[^a-z0-9]"), "_")}"
        val path = "branches/$branchId"
        return try {
            require(name.trim().length >= 2 && code.trim().length >= 2) {
                "Branch name and code required"
            }
            db.collection("branches").document(branchId).set(
                mapOf(
                    "schoolId" to "main_school",
                    "name" to name.trim().take(100),
                    "code" to code.trim().uppercase().take(20),
                    "city" to city.trim().take(80),
                    "phone" to phone.trim().take(20),
                    "hostelBoard" to EducationBoard.ICSE.name,
                    "dayBoard" to EducationBoard.CBSE.name,
                    "active" to true,
                    "ownerUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            writeAuditLog(
                actor = actor,
                action = "CREATE",
                targetCollection = "branches",
                targetId = branchId,
                summary = "Added branch $name ($code)"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertAcademicClass(
        existingId: String?,
        branchId: String,
        wing: SchoolWing,
        className: String,
        sortOrder: Long,
        sectionsCsv: String,
        academicYear: String,
        actor: UserProfile
    ): Result<Unit> {
        val uid = requireUserId()
        val sections = sectionsCsv.split(",").map { it.trim().uppercase() }.filter { it.isNotBlank() }
            .ifEmpty { listOf("A") }.take(10)
        val board = if (wing == SchoolWing.HOSTEL) EducationBoard.ICSE.name else EducationBoard.CBSE.name
        val docId = existingId ?: "${wing.name.lowercase()}_${board.lowercase()}_${className.trim().lowercase().replace(" ", "_")}_${System.currentTimeMillis() % 10000}"
        val path = "academicClasses/$docId"
        return try {
            if (existingId == null) {
                db.collection("academicClasses").document(docId).set(
                    mapOf(
                        "branchId" to branchId,
                        "wing" to wing.name,
                        "board" to board,
                        "className" to className.trim().take(40),
                        "sortOrder" to sortOrder.coerceIn(0L, 20L),
                        "sections" to sections,
                        "houseNames" to listOf("Ashoka", "Tagore", "Raman", "Vivekananda"),
                        "academicYear" to academicYear.ifBlank { "2026-27" },
                        "ownerUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                db.collection("academicClasses").document(docId).update(
                    mapOf(
                        "className" to className.trim().take(40),
                        "sortOrder" to sortOrder.coerceIn(0L, 20L),
                        "sections" to sections,
                        "academicYear" to academicYear.ifBlank { "2026-27" },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            writeAuditLog(
                actor = actor,
                action = if (existingId == null) "CREATE" else "UPDATE",
                targetCollection = "academicClasses",
                targetId = docId,
                summary = "${if (existingId == null) "Added" else "Updated"} ${wing.name} ($board) class $className"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncPendingQueue(actor: UserProfile): Result<Int> {
        val uid = requireUserId()
        val pending = schoolDao.getPendingActionsOnce()
        var syncedCount = 0
        for (item in pending) {
            try {
                val json = JSONObject(item.payloadJson)
                if (item.actionType == "MARK_ATTENDANCE") {
                    val parentUidsList = mutableListOf<String>()
                    json.optJSONArray("parentUids")?.let { arr ->
                        for (i in 0 until arr.length()) {
                            arr.optString(i).takeIf { it.isNotBlank() }?.let { parentUidsList.add(it) }
                        }
                    }
                    val record = com.example.data.model.AttendanceRecord(
                        id = item.targetId,
                        studentId = json.optString("studentId"),
                        admissionNo = json.optString("admissionNo"),
                        studentName = json.optString("studentName"),
                        branchId = json.optString("branchId", "branch_main"),
                        wing = json.optString("wing", "DAY_SCHOLAR"),
                        board = json.optString("board", "CBSE"),
                        classId = json.optString("classId", "cls_default"),
                        className = json.optString("className", "Nursery"),
                        section = json.optString("section", "A"),
                        dateKey = json.optString("dateKey"),
                        session = json.optString("session", "DAILY"),
                        status = json.optString("status", "PRESENT"),
                        remarks = json.optString("remarks"),
                        parentUids = parentUidsList
                    )
                    val attRef = db.collection("attendanceRecords").document(item.targetId)
                    val exists = attRef.get().await().exists()
                    val markerName = actor.fullName.ifBlank { "Staff" }.take(100)
                    if (!exists) {
                        attRef.set(record.toWriteMap(uid, markerName, includeCreatedAt = true)).await()
                    } else {
                        attRef.update(
                            mapOf(
                                "status" to record.status,
                                "remarks" to record.remarks,
                                "parentUids" to record.parentUids.take(5),
                                "markedByUid" to uid,
                                "markedByName" to markerName,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                    writeAuditLog(
                        actor = actor,
                        action = "ATTENDANCE",
                        targetCollection = "attendanceRecords",
                        targetId = item.targetId,
                        summary = "Synced offline attendance for ${record.studentName} (${record.dateKey})"
                    )
                } else {
                    val parentUidsList = mutableListOf<String>()
                    json.optJSONArray("parentUids")?.let { arr ->
                        for (i in 0 until arr.length()) {
                            arr.optString(i).takeIf { it.isNotBlank() }?.let { parentUidsList.add(it) }
                        }
                    }
                    val claimIdsList = mutableListOf<String>()
                    json.optJSONArray("linkedClaimIds")?.let { arr ->
                        for (i in 0 until arr.length()) {
                            arr.optString(i).takeIf { it.isNotBlank() }?.let { claimIdsList.add(it) }
                        }
                    }
                    val student = Student(
                        id = item.targetId,
                        admissionNo = json.optString("admissionNo"),
                        rollNo = json.optString("rollNo"),
                        fullName = json.optString("fullName"),
                        dob = json.optString("dob"),
                        gender = json.optString("gender", "MALE"),
                        bloodGroup = json.optString("bloodGroup"),
                        maskedAadhaar = json.optString("maskedAadhaar"),
                        branchId = json.optString("branchId", "branch_main"),
                        wing = json.optString("wing", "DAY_SCHOLAR"),
                        board = json.optString("board", "CBSE"),
                        classId = json.optString("classId"),
                        className = json.optString("className"),
                        section = json.optString("section", "A"),
                        houseName = json.optString("houseName"),
                        hostelRoomTag = json.optString("hostelRoomTag"),
                        transportRouteTag = json.optString("transportRouteTag"),
                        allergies = json.optString("allergies"),
                        medicalNotes = json.optString("medicalNotes"),
                        parentName = json.optString("parentName"),
                        parentPhone = json.optString("parentPhone"),
                        emergencyContact = json.optString("emergencyContact"),
                        address = json.optString("address"),
                        parentUids = parentUidsList,
                        linkedClaimIds = claimIdsList,
                        status = json.optString("status", "ACTIVE"),
                        deleted = json.optBoolean("deleted", false)
                    )
                    val docRef = db.collection("students").document(item.targetId)
                    if (item.actionType == "CREATE_STUDENT") {
                        docRef.set(student.toCreateMap(uid)).await()
                    } else {
                        docRef.update(student.toUpdateMap()).await()
                    }
                    writeAuditLog(
                        actor = actor,
                        action = if (item.actionType == "CREATE_STUDENT") "CREATE" else "UPDATE",
                        targetCollection = "students",
                        targetId = item.targetId,
                        summary = "Synced offline record for ${student.fullName}"
                    )
                }
                schoolDao.removeAction(item.id)
                syncedCount++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                schoolDao.markActionStatus(item.id, "FAILED", e.localizedMessage ?: "Sync error")
            }
        }
        return Result.success(syncedCount)
    }

    private suspend fun enqueueStudentSync(actionType: String, student: Student) {
        val payload = JSONObject().apply {
            put("admissionNo", student.admissionNo)
            put("rollNo", student.rollNo)
            put("fullName", student.fullName)
            put("dob", student.dob)
            put("gender", student.gender)
            put("bloodGroup", student.bloodGroup)
            put("maskedAadhaar", student.maskedAadhaar)
            put("branchId", student.branchId)
            put("wing", student.wing)
            put("board", student.board)
            put("classId", student.classId)
            put("className", student.className)
            put("section", student.section)
            put("houseName", student.houseName)
            put("hostelRoomTag", student.hostelRoomTag)
            put("transportRouteTag", student.transportRouteTag)
            put("allergies", student.allergies)
            put("medicalNotes", student.medicalNotes)
            put("parentName", student.parentName)
            put("parentPhone", student.parentPhone)
            put("emergencyContact", student.emergencyContact)
            put("address", student.address)
            put("parentUids", JSONArray(student.parentUids))
            put("linkedClaimIds", JSONArray(student.linkedClaimIds))
            put("status", student.status)
            put("deleted", student.deleted)
        }.toString()

        schoolDao.enqueueAction(
            PendingSyncActionEntity(
                id = UUID.randomUUID().toString(),
                actionType = actionType,
                targetId = student.id,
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
        val logRef = db.collection("auditLogs").document()
        logRef.set(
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
}
