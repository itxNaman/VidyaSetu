package com.example.data.repository

import com.example.core.CryptoUtils
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.AccountClaim
import com.example.data.model.AppModulePermission
import com.example.data.model.EducationBoard
import com.example.data.model.RolePermission
import com.example.data.model.SchoolWing
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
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
import kotlinx.coroutines.tasks.await

class AuthAndSessionRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$uid"
        db.collection("users").document(uid)
            .snapshots()
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(fsError ?: error, OperationType.GET, path)
                }
                throw error
            }
            .collect { snap ->
                val profile = if (snap.exists()) {
                    snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else null
                emit(profile)
            }
    }

    fun observeRolePermission(roleName: String): Flow<RolePermission?> = flow {
        val cleanRole = UserRole.fromRaw(roleName).name
        val path = "rolePermissions/$cleanRole"
        db.collection("rolePermissions").document(cleanRole)
            .snapshots()
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                if (auth.currentUser != null) {
                    handleFirestoreError(fsError ?: error, OperationType.GET, path)
                }
                throw error
            }
            .collect { snap ->
                emit(
                    if (snap.exists()) {
                        snap.toObject(RolePermission::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                )
            }
    }

    suspend fun bootstrapOwnerAndDefaultsIfEligible(): Result<Boolean> {
        return try {
            val user = auth.currentUser ?: return Result.success(false)
            val email = user.email?.lowercase() ?: return Result.success(false)
            if (email != OWNER_EMAIL || !user.isEmailVerified) {
                return Result.success(false)
            }

            val uid = user.uid
            val userRef = db.collection("users").document(uid)
            val existingUser = userRef.get().await()
            if (!existingUser.exists()) {
                val userPayload = mapOf(
                    "schoolUserId" to "OWN-001",
                    "fullName" to (user.displayName?.takeIf { it.isNotBlank() } ?: "School Owner"),
                    "email" to email,
                    "phone" to (user.phoneNumber ?: ""),
                    "role" to UserRole.OWNER.name,
                    "branchIds" to listOf("branch_main"),
                    "assignedWing" to "ALL",
                    "linkedStudentIds" to emptyList<String>(),
                    "preferredLanguage" to "en",
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userRef.set(userPayload).await()
            }

            seedDefaultSchoolStructuresIfMissing(uid)
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}")
            Result.failure(e)
        }
    }

    suspend fun seedDefaultSchoolStructuresIfMissing(ownerUid: String): Result<Unit> {
        return try {
            val schoolRef = db.collection("schools").document("main_school")
            if (!schoolRef.get().await().exists()) {
                schoolRef.set(
                    mapOf(
                        "name" to "VidyaSetu Public School",
                        "hindiName" to "विद्यासेतु पब्लिक स्कूल",
                        "motto" to "Excellence in Hostel & Day Learning",
                        "address" to "Main Campus Road",
                        "phone" to "+919876543210",
                        "upiId" to "school@upi",
                        "activeAcademicYear" to "2026-27",
                        "ownerUid" to ownerUid,
                        "latestApkVersionCode" to 1L,
                        "latestApkVersionName" to "1.0.0",
                        "githubReleaseUrl" to "",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val branchRef = db.collection("branches").document("branch_main")
            if (!branchRef.get().await().exists()) {
                branchRef.set(
                    mapOf(
                        "schoolId" to "main_school",
                        "name" to "Main Campus",
                        "code" to "MAIN",
                        "city" to "Patna",
                        "phone" to "+919876543210",
                        "hostelBoard" to EducationBoard.ICSE.name,
                        "dayBoard" to EducationBoard.CBSE.name,
                        "active" to true,
                        "ownerUid" to ownerUid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // Seed default 8-role permission matrix (and upgrade unedited Phase 1 defaults with Phase 2 modules)
            val phase2Modules = setOf(
                AppModulePermission.ATTENDANCE_MARK.name,
                AppModulePermission.LEAVES_APPROVE.name,
                AppModulePermission.ANNOUNCEMENTS_POST.name
            )
            for (role in UserRole.entries) {
                val roleRef = db.collection("rolePermissions").document(role.name)
                val roleSnap = roleRef.get().await()
                if (!roleSnap.exists()) {
                    roleRef.set(
                        mapOf(
                            "roleName" to role.name,
                            "labelEn" to role.labelEn,
                            "labelHi" to role.labelHi,
                            "allowedModules" to AppModulePermission.defaultPermissionsFor(role),
                            "updatedByUid" to ownerUid,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    val existingPerm = roleSnap.toObject(RolePermission::class.java)
                    val existingSet = existingPerm?.allowedModules?.toSet().orEmpty()
                    val defaults = AppModulePermission.defaultPermissionsFor(role)
                    val needsUpgrade = defaults.any { it in phase2Modules && it !in existingSet } &&
                        existingSet.none { it in phase2Modules }
                    if (needsUpgrade || (role == UserRole.OWNER && existingSet.size < defaults.size)) {
                        roleRef.update(
                            mapOf(
                                "allowedModules" to (existingSet + defaults).distinct(),
                                "updatedByUid" to ownerUid,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            }

            // Seed Nursery to Class 8 for BOTH ICSE Hostel Wing & CBSE Day Scholar Wing if empty
            val existingClasses = db.collection("academicClasses").limit(1).get().await()
            if (existingClasses.isEmpty) {
                val gradeNames = listOf(
                    "Nursery", "LKG", "UKG",
                    "Class 1", "Class 2", "Class 3", "Class 4",
                    "Class 5", "Class 6", "Class 7", "Class 8"
                )
                val batch = db.batch()
                gradeNames.forEachIndexed { idx, className ->
                    val slug = className.lowercase().replace(" ", "_")
                    val hostelDoc = db.collection("academicClasses").document("hostel_icse_$slug")
                    batch.set(
                        hostelDoc,
                        mapOf(
                            "branchId" to "branch_main",
                            "wing" to SchoolWing.HOSTEL.name,
                            "board" to EducationBoard.ICSE.name,
                            "className" to className,
                            "sortOrder" to idx.toLong(),
                            "sections" to listOf("A"),
                            "houseNames" to listOf("Ashoka", "Tagore", "Raman", "Vivekananda"),
                            "academicYear" to "2026-27",
                            "ownerUid" to ownerUid,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    val dayDoc = db.collection("academicClasses").document("day_cbse_$slug")
                    batch.set(
                        dayDoc,
                        mapOf(
                            "branchId" to "branch_main",
                            "wing" to SchoolWing.DAY_SCHOLAR.name,
                            "board" to EducationBoard.CBSE.name,
                            "className" to className,
                            "sortOrder" to idx.toLong(),
                            "sections" to listOf("A", "B"),
                            "houseNames" to listOf("Ashoka", "Tagore", "Raman", "Vivekananda"),
                            "academicYear" to "2026-27",
                            "ownerUid" to ownerUid,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "schools/main_school")
            Result.failure(e)
        }
    }

    suspend fun claimAndActivateAccount(
        rawSchoolUserId: String,
        rawPassword: String
    ): Result<UserProfile> {
        val cleanId = rawSchoolUserId.trim().uppercase()
        var currentStepPath = "accountClaims/$cleanId"
        return try {
            val uid = requireUserId()
            require(cleanId.matches(Regex("^[A-Za-z0-9_\\-]{3,40}$"))) {
                "Invalid School User ID format. Example: PAR-2026-001"
            }
            require(rawPassword.trim().length >= 4) {
                "Password must be at least 4 characters"
            }

            val passwordHash = CryptoUtils.hashIssuedPassword(cleanId, rawPassword)
            val claimRef = db.collection("accountClaims").document(cleanId)

            // Step 1: Prove password hash & claim token (server verifies without exposing hash)
            claimRef.update(
                mapOf(
                    "claimedByUid" to uid,
                    "passwordProof" to passwordHash,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Step 2: Now that claimedByUid == uid, read the verified claim metadata
            val claimSnap = claimRef.get().await()
            val claim = claimSnap.toObject(AccountClaim::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: error("Account claim could not be read after verification.")

            // Step 3: Create users/{uid} matching claim fields 1:1
            currentStepPath = "users/$uid"
            val email = auth.currentUser?.email ?: ""
            val userPayload = mapOf(
                "schoolUserId" to claim.schoolUserId,
                "fullName" to claim.fullName,
                "email" to email,
                "phone" to claim.phone,
                "role" to claim.role,
                "branchIds" to claim.branchIds.ifEmpty { listOf("branch_main") },
                "assignedWing" to claim.assignedWing.ifBlank { "ALL" },
                "linkedStudentIds" to claim.linkedStudentIds,
                "preferredLanguage" to "en",
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).set(userPayload).await()

            // Step 4: If PARENT, link uid onto each pre-linked student for zero-trust query isolation
            if (claim.role == UserRole.PARENT.name) {
                for (studentId in claim.linkedStudentIds) {
                    currentStepPath = "students/$studentId"
                    db.collection("students").document(studentId).update(
                        mapOf(
                            "parentUids" to FieldValue.arrayUnion(uid),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            // Step 5: Record immutable audit log
            currentStepPath = "auditLogs"
            val logId = db.collection("auditLogs").document().id
            db.collection("auditLogs").document(logId).set(
                mapOf(
                    "actorUid" to uid,
                    "actorName" to claim.fullName,
                    "actorRole" to claim.role,
                    "action" to "CLAIM_ACCOUNT",
                    "targetCollection" to "accountClaims",
                    "targetId" to claim.schoolUserId,
                    "summary" to "Activated ${claim.role} account (${claim.schoolUserId})",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val createdSnap = db.collection("users").document(uid).get().await()
            val profile = createdSnap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: UserProfile(
                    id = uid,
                    schoolUserId = claim.schoolUserId,
                    fullName = claim.fullName,
                    email = email,
                    phone = claim.phone,
                    role = claim.role,
                    branchIds = claim.branchIds,
                    assignedWing = claim.assignedWing,
                    linkedStudentIds = claim.linkedStudentIds,
                    preferredLanguage = "en",
                    active = true
                )
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentStepPath)
            Result.failure(e)
        }
    }

    suspend fun updatePreferredLanguage(language: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        return try {
            val lang = if (language == "hi") "hi" else "en"
            db.collection("users").document(uid).update(
                mapOf(
                    "preferredLanguage" to lang,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    companion object {
        const val OWNER_EMAIL = "itx.naman@gmail.com"
    }
}
