package com.example

import com.example.core.CryptoUtils
import com.example.core.CsvStudentParser
import com.example.core.ExternalActions
import com.example.data.model.AppModulePermission
import com.example.data.model.AttendanceStatus
import com.example.data.model.EducationBoard
import com.example.data.model.RollCallSession
import com.example.data.model.SchoolWing
import com.example.data.model.UserRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest

class Phase1DomainTests {

    @Test
    fun csvParser_mapsHostelToIcseAndDayToCbseAndMasksAadhaar() {
        val csv = """
            admissionNo,fullName,gender,wing,className,section,parentName,parentPhone,emergencyContact,hostelRoomTag,transportRouteTag,allergies,aadhaar
            ADM-201,Rohan Verma,MALE,HOSTEL,Class 6,A,Vikram Verma,9876543210,9876543211,Block B - 104,,Dust,123456789012
            ADM-202,Kavya Singh,FEMALE,DAY_SCHOLAR,Class 3,B,Meera Singh,9123456789,,,Route 4,,987654321098
            X,Invalid,MALE,HOSTEL,Class 1,A,P,123
        """.trimIndent()

        val result = CsvStudentParser.parseCsv(csv, branchId = "branch_main")
        assertEquals(2, result.validStudents.size)
        assertEquals(1, result.skippedRows.size)

        val hostelStudent = result.validStudents[0]
        assertEquals(SchoolWing.HOSTEL.name, hostelStudent.wing)
        assertEquals(EducationBoard.ICSE.name, hostelStudent.board)
        assertEquals("XXXX-XXXX-9012", hostelStudent.maskedAadhaar)
        assertEquals("Block B - 104", hostelStudent.hostelRoomTag)

        val dayStudent = result.validStudents[1]
        assertEquals(SchoolWing.DAY_SCHOLAR.name, dayStudent.wing)
        assertEquals(EducationBoard.CBSE.name, dayStudent.board)
        assertEquals("XXXX-XXXX-1098", dayStudent.maskedAadhaar)
        assertEquals("9123456789", dayStudent.emergencyContact)
    }

    @Test
    fun cryptoUtils_hashIssuedPassword_matchesCanonicalUpperCaseColonFormat() {
        val rawId = " par-2026-001 "
        val rawPass = " Pass@123 "
        val actual = CryptoUtils.hashIssuedPassword(rawId, rawPass)

        val expectedBytes = MessageDigest.getInstance("SHA-256")
            .digest("PAR-2026-001:Pass@123".toByteArray(Charsets.UTF_8))
        val expected = expectedBytes.joinToString("") { "%02x".format(it) }

        assertEquals(64, actual.length)
        assertEquals(expected, actual)
    }

    @Test
    fun rbacDefaults_enforceOwnerFullAccessAndParentZeroAdminModules() {
        val ownerModules = AppModulePermission.defaultPermissionsFor(UserRole.OWNER)
        assertEquals(AppModulePermission.entries.size, ownerModules.size)

        val parentModules = AppModulePermission.defaultPermissionsFor(UserRole.PARENT)
        assertTrue(parentModules.isEmpty())

        val wardenModules = AppModulePermission.defaultPermissionsFor(UserRole.WARDEN)
        assertTrue(AppModulePermission.STUDENTS_EDIT.name in wardenModules)
        assertTrue(AppModulePermission.ATTENDANCE_MARK.name in wardenModules)
        assertTrue(AppModulePermission.LEAVES_APPROVE.name in wardenModules)
        assertFalse(AppModulePermission.RBAC_EDIT.name in wardenModules)

        val accountantModules = AppModulePermission.defaultPermissionsFor(UserRole.ACCOUNTANT)
        assertTrue(AppModulePermission.STUDENTS_VIEW.name in accountantModules)
        assertFalse(AppModulePermission.ATTENDANCE_MARK.name in accountantModules)
    }

    @Test
    fun rollCallSessions_separateHostelThreeSessionsAndDaySingleSession() {
        val hostelSessions = RollCallSession.forWing(SchoolWing.HOSTEL)
        assertEquals(
            listOf(
                RollCallSession.HOSTEL_MORNING,
                RollCallSession.HOSTEL_EVENING,
                RollCallSession.HOSTEL_NIGHT
            ),
            hostelSessions
        )

        val daySessions = RollCallSession.forWing(SchoolWing.DAY_SCHOLAR)
        assertEquals(listOf(RollCallSession.DAILY), daySessions)
        assertEquals(AttendanceStatus.ON_LEAVE, AttendanceStatus.fromRaw("on_leave"))
    }

    @Test
    fun externalActions_normalizeWebUrl_handlesGitHubLinksSafely() {
        assertEquals(
            "https://github.com/school/vidyasetu/releases/latest",
            ExternalActions.normalizeWebUrl("  github.com/school/vidyasetu/releases/latest  ")
        )
        assertEquals(
            "https://github.com/school/vidyasetu/releases/latest",
            ExternalActions.normalizeWebUrl("HTTPS://github.com/school/vidyasetu/releases/latest")
        )
        assertNull(ExternalActions.normalizeWebUrl("   "))
        assertNull(ExternalActions.normalizeWebUrl("javascript:alert(1)"))
        assertNull(ExternalActions.normalizeWebUrl("ftp://example.com/app.apk"))
    }
}
