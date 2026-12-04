package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class School(
    @DocumentId val id: String = "",
    val name: String = "",
    val hindiName: String = "",
    val motto: String = "",
    val address: String = "",
    val phone: String = "",
    val upiId: String = "",
    val activeAcademicYear: String = "2026-27",
    val ownerUid: String = "",
    val latestApkVersionCode: Long = 1L,
    val latestApkVersionName: String = "1.0.0",
    val githubReleaseUrl: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Branch(
    @DocumentId val id: String = "",
    val schoolId: String = "main_school",
    val name: String = "",
    val code: String = "",
    val city: String = "",
    val phone: String = "",
    val hostelBoard: String = "ICSE",
    val dayBoard: String = "CBSE",
    val active: Boolean = true,
    val ownerUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AcademicClass(
    @DocumentId val id: String = "",
    val branchId: String = "branch_main",
    val wing: String = "DAY_SCHOLAR",
    val board: String = "CBSE",
    val className: String = "",
    val sortOrder: Long = 0L,
    val sections: List<String> = listOf("A"),
    val houseNames: List<String> = listOf("Ashoka", "Tagore", "Raman", "Vivekananda"),
    val academicYear: String = "2026-27",
    val ownerUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RolePermission(
    @DocumentId val id: String = "",
    val roleName: String = "PARENT",
    val labelEn: String = "",
    val labelHi: String = "",
    val allowedModules: List<String> = emptyList(),
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val schoolUserId: String = "",
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val role: String = "PARENT",
    val branchIds: List<String> = listOf("branch_main"),
    val assignedWing: String = "ALL",
    val linkedStudentIds: List<String> = emptyList(),
    val preferredLanguage: String = "en",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AccountClaim(
    @DocumentId val id: String = "",
    val schoolUserId: String = "",
    val issuedPasswordHash: String = "",
    val passwordProof: String? = null,
    val role: String = "PARENT",
    val fullName: String = "",
    val phone: String = "",
    val branchIds: List<String> = listOf("branch_main"),
    val assignedWing: String = "ALL",
    val linkedStudentIds: List<String> = emptyList(),
    val claimedByUid: String = "",
    val active: Boolean = true,
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Student(
    @DocumentId val id: String = "",
    val admissionNo: String = "",
    val rollNo: String = "",
    val fullName: String = "",
    val dob: String = "",
    val gender: String = "MALE",
    val bloodGroup: String = "",
    val maskedAadhaar: String = "",
    val branchId: String = "branch_main",
    val wing: String = "DAY_SCHOLAR",
    val board: String = "CBSE",
    val classId: String = "",
    val className: String = "",
    val section: String = "A",
    val houseName: String = "",
    val hostelRoomTag: String = "",
    val transportRouteTag: String = "",
    val allergies: String = "",
    val medicalNotes: String = "",
    val parentName: String = "",
    val parentPhone: String = "",
    val emergencyContact: String = "",
    val address: String = "",
    val parentUids: List<String> = emptyList(),
    val linkedClaimIds: List<String> = emptyList(),
    val status: String = "ACTIVE",
    val deleted: Boolean = false,
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(creatorUid: String): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "admissionNo" to admissionNo.trim().take(30),
            "rollNo" to rollNo.trim().take(20),
            "fullName" to fullName.trim().take(100),
            "dob" to dob.trim().take(20),
            "gender" to Gender.fromRaw(gender).name,
            "bloodGroup" to bloodGroup.trim().take(10),
            "maskedAadhaar" to maskedAadhaar.trim().take(20),
            "branchId" to branchId.ifBlank { "branch_main" },
            "wing" to SchoolWing.fromRaw(wing).name,
            "board" to EducationBoard.fromRaw(board).name,
            "classId" to classId.ifBlank { "cls_default" },
            "className" to className.trim().ifBlank { "Nursery" }.take(40),
            "section" to section.trim().ifBlank { "A" }.take(10),
            "houseName" to houseName.trim().take(40),
            "hostelRoomTag" to hostelRoomTag.trim().take(40),
            "transportRouteTag" to transportRouteTag.trim().take(60),
            "allergies" to allergies.trim().take(200),
            "medicalNotes" to medicalNotes.trim().take(300),
            "parentName" to parentName.trim().take(100),
            "parentPhone" to parentPhone.trim().take(20),
            "emergencyContact" to emergencyContact.trim().ifBlank { parentPhone.trim() }.take(20),
            "address" to address.trim().take(250),
            "parentUids" to parentUids.take(5),
            "linkedClaimIds" to linkedClaimIds.take(5),
            "status" to StudentStatus.fromRaw(status).name,
            "deleted" to deleted,
            "createdByUid" to creatorUid,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }

    fun toUpdateMap(): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "admissionNo" to admissionNo.trim().take(30),
            "rollNo" to rollNo.trim().take(20),
            "fullName" to fullName.trim().take(100),
            "dob" to dob.trim().take(20),
            "gender" to Gender.fromRaw(gender).name,
            "bloodGroup" to bloodGroup.trim().take(10),
            "maskedAadhaar" to maskedAadhaar.trim().take(20),
            "branchId" to branchId.ifBlank { "branch_main" },
            "wing" to SchoolWing.fromRaw(wing).name,
            "board" to EducationBoard.fromRaw(board).name,
            "classId" to classId.ifBlank { "cls_default" },
            "className" to className.trim().ifBlank { "Nursery" }.take(40),
            "section" to section.trim().ifBlank { "A" }.take(10),
            "houseName" to houseName.trim().take(40),
            "hostelRoomTag" to hostelRoomTag.trim().take(40),
            "transportRouteTag" to transportRouteTag.trim().take(60),
            "allergies" to allergies.trim().take(200),
            "medicalNotes" to medicalNotes.trim().take(300),
            "parentName" to parentName.trim().take(100),
            "parentPhone" to parentPhone.trim().take(20),
            "emergencyContact" to emergencyContact.trim().ifBlank { parentPhone.trim() }.take(20),
            "address" to address.trim().take(250),
            "parentUids" to parentUids.take(5),
            "linkedClaimIds" to linkedClaimIds.take(5),
            "status" to StudentStatus.fromRaw(status).name,
            "deleted" to deleted,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val actorRole: String = "",
    val action: String = "CREATE",
    val targetCollection: String = "",
    val targetId: String = "",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val studentId: String = "",
    val admissionNo: String = "",
    val studentName: String = "",
    val branchId: String = "branch_main",
    val wing: String = "DAY_SCHOLAR",
    val board: String = "CBSE",
    val classId: String = "",
    val className: String = "",
    val section: String = "A",
    val dateKey: String = "", // YYYY-MM-DD
    val session: String = "DAILY", // DAILY, HOSTEL_MORNING, HOSTEL_EVENING, HOSTEL_NIGHT
    val status: String = "PRESENT", // PRESENT, ABSENT, LATE, ON_LEAVE
    val remarks: String = "",
    val parentUids: List<String> = emptyList(),
    val markedByUid: String = "",
    val markedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toWriteMap(markerUid: String, markerName: String, includeCreatedAt: Boolean): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "studentId" to studentId.trim().take(128),
            "admissionNo" to admissionNo.trim().take(30),
            "studentName" to studentName.trim().take(100),
            "branchId" to branchId.ifBlank { "branch_main" },
            "wing" to SchoolWing.fromRaw(wing).name,
            "board" to EducationBoard.fromRaw(board).name,
            "classId" to classId.ifBlank { "cls_default" },
            "className" to className.trim().ifBlank { "Nursery" }.take(40),
            "section" to section.trim().ifBlank { "A" }.take(10),
            "dateKey" to dateKey.trim().take(12),
            "session" to RollCallSession.fromRaw(session).name,
            "status" to AttendanceStatus.fromRaw(status).name,
            "remarks" to remarks.trim().take(200),
            "parentUids" to parentUids.take(5),
            "markedByUid" to markerUid,
            "markedByName" to markerName.trim().ifBlank { "Staff" }.take(100),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (includeCreatedAt) {
            map["createdAt"] = FieldValue.serverTimestamp()
        }
        return map
    }
}

@Keep
@IgnoreExtraProperties
data class LeaveRequest(
    @DocumentId val id: String = "",
    val studentId: String = "",
    val admissionNo: String = "",
    val studentName: String = "",
    val branchId: String = "branch_main",
    val wing: String = "DAY_SCHOLAR",
    val board: String = "CBSE",
    val className: String = "",
    val section: String = "A",
    val leaveType: String = "SICK_LEAVE",
    val startDate: String = "",
    val endDate: String = "",
    val reason: String = "",
    val outingEscortName: String = "",
    val status: String = "PENDING",
    val parentUids: List<String> = emptyList(),
    val requestedByUid: String = "",
    val requestedByName: String = "",
    val reviewedByUid: String = "",
    val reviewedByName: String = "",
    val reviewNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Announcement(
    @DocumentId val id: String = "",
    val title: String = "",
    val titleHi: String = "",
    val body: String = "",
    val bodyHi: String = "",
    val audience: String = "ALL", // ALL, HOSTEL, DAY_SCHOLAR, STAFF_ONLY
    val branchId: String = "ALL",
    val urgent: Boolean = false,
    val pinned: Boolean = false,
    val acknowledgedByUids: List<String> = emptyList(),
    val createdByUid: String = "",
    val createdByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
