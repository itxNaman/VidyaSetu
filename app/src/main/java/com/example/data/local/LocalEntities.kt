package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.Student

@Entity(tableName = "cached_students")
data class CachedStudentEntity(
    @PrimaryKey val id: String,
    val admissionNo: String,
    val rollNo: String,
    val fullName: String,
    val dob: String,
    val gender: String,
    val bloodGroup: String,
    val maskedAadhaar: String,
    val branchId: String,
    val wing: String,
    val board: String,
    val classId: String,
    val className: String,
    val section: String,
    val houseName: String,
    val hostelRoomTag: String,
    val transportRouteTag: String,
    val allergies: String,
    val medicalNotes: String,
    val parentName: String,
    val parentPhone: String,
    val emergencyContact: String,
    val address: String,
    val status: String,
    val deleted: Boolean,
    val updatedAtMillis: Long
) {
    fun toDomain(): Student = Student(
        id = id,
        admissionNo = admissionNo,
        rollNo = rollNo,
        fullName = fullName,
        dob = dob,
        gender = gender,
        bloodGroup = bloodGroup,
        maskedAadhaar = maskedAadhaar,
        branchId = branchId,
        wing = wing,
        board = board,
        classId = classId,
        className = className,
        section = section,
        houseName = houseName,
        hostelRoomTag = hostelRoomTag,
        transportRouteTag = transportRouteTag,
        allergies = allergies,
        medicalNotes = medicalNotes,
        parentName = parentName,
        parentPhone = parentPhone,
        emergencyContact = emergencyContact,
        address = address,
        status = status,
        deleted = deleted
    )

    companion object {
        fun fromDomain(s: Student): CachedStudentEntity = CachedStudentEntity(
            id = s.id,
            admissionNo = s.admissionNo,
            rollNo = s.rollNo,
            fullName = s.fullName,
            dob = s.dob,
            gender = s.gender,
            bloodGroup = s.bloodGroup,
            maskedAadhaar = s.maskedAadhaar,
            branchId = s.branchId,
            wing = s.wing,
            board = s.board,
            classId = s.classId,
            className = s.className,
            section = s.section,
            houseName = s.houseName,
            hostelRoomTag = s.hostelRoomTag,
            transportRouteTag = s.transportRouteTag,
            allergies = s.allergies,
            medicalNotes = s.medicalNotes,
            parentName = s.parentName,
            parentPhone = s.parentPhone,
            emergencyContact = s.emergencyContact,
            address = s.address,
            status = s.status,
            deleted = s.deleted,
            updatedAtMillis = System.currentTimeMillis()
        )
    }
}

@Entity(tableName = "pending_sync_actions")
data class PendingSyncActionEntity(
    @PrimaryKey val id: String,
    val actionType: String, // CREATE_STUDENT, UPDATE_STUDENT, SOFT_DELETE_STUDENT, RESTORE_STUDENT
    val targetId: String,
    val payloadJson: String,
    val status: String = "PENDING", // PENDING, FAILED
    val errorMessage: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)
