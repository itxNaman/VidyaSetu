package com.example.data.model

enum class UserRole(val labelEn: String, val labelHi: String) {
    OWNER("Owner / Admin", "स्कूल स्वामी / एडमिन"),
    PRINCIPAL("Principal", "प्रधानाचार्य"),
    TEACHER("Teacher", "शिक्षक"),
    ACCOUNTANT("Accountant", "लेखाकार"),
    WARDEN("Hostel Warden", "हॉस्टल वार्डन"),
    RECEPTIONIST("Receptionist", "रिसेप्शनिस्ट"),
    DRIVER("Transport Driver", "बस चालक"),
    PARENT("Parent", "अभिभावक");

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.name == raw?.uppercase() } ?: PARENT
    }
}

enum class SchoolWing(val labelEn: String, val labelHi: String, val defaultBoard: EducationBoard) {
    HOSTEL("Hostel (ICSE)", "हॉस्टल (ICSE)", EducationBoard.ICSE),
    DAY_SCHOLAR("Day Scholar (CBSE)", "डे स्कॉलर (CBSE)", EducationBoard.CBSE);

    companion object {
        fun fromRaw(raw: String?): SchoolWing =
            entries.firstOrNull { it.name == raw?.uppercase() } ?: DAY_SCHOLAR
    }
}

enum class EducationBoard(val label: String) {
    ICSE("ICSE"),
    CBSE("CBSE");

    companion object {
        fun fromRaw(raw: String?): EducationBoard =
            entries.firstOrNull { it.name == raw?.uppercase() } ?: CBSE
    }
}

enum class StudentStatus(val labelEn: String, val labelHi: String) {
    ACTIVE("Active", "सक्रिय"),
    ALUMNI("Alumni", "पूर्व छात्र"),
    ARCHIVED("Archived", "संग्रहीत");

    companion object {
        fun fromRaw(raw: String?): StudentStatus =
            entries.firstOrNull { it.name == raw?.uppercase() } ?: ACTIVE
    }
}

enum class Gender(val labelEn: String, val labelHi: String) {
    MALE("Boy", "छात्र"),
    FEMALE("Girl", "छात्रा"),
    OTHER("Other", "अन्य");

    companion object {
        fun fromRaw(raw: String?): Gender =
            entries.firstOrNull { it.name == raw?.uppercase() } ?: MALE
    }
}

enum class AppModulePermission(val labelEn: String, val labelHi: String) {
    DASHBOARD_VIEW("View Dashboard", "डैशबोर्ड देखें"),
    STUDENTS_VIEW("View Students", "छात्र सूची देखें"),
    STUDENTS_EDIT("Add / Edit Students", "छात्र जोड़ें / संपादित करें"),
    EXCEL_IMPORT("Excel / CSV Import", "एक्सेल / CSV इम्पोर्ट"),
    ATTENDANCE_MARK("Mark Daily / Hostel Attendance", "दैनिक / हॉस्टल उपस्थिति दर्ज करें"),
    LEAVES_APPROVE("Approve Leaves & Outings", "अवकाश / आउटिंग स्वीकृत करें"),
    ANNOUNCEMENTS_POST("Post Notices & Circulars", "सूचनाएं प्रकाशित करें"),
    USERS_MANAGE("Manage Staff & Parent IDs", "स्टाफ व अभिभावक आईडी प्रबंधन"),
    SETUP_MANAGE("School, Branch & Class Setup", "स्कूल, शाखा व कक्षा सेटअप"),
    RBAC_EDIT("Edit Role Permissions", "भूमिका अनुमतियाँ बदलें"),
    AUDIT_VIEW("View Audit Logs & Restore", "ऑडिट लॉग व रीस्टोर देखें");

    companion object {
        fun defaultPermissionsFor(role: UserRole): List<String> = when (role) {
            UserRole.OWNER -> entries.map { it.name }
            UserRole.PRINCIPAL -> listOf(
                DASHBOARD_VIEW.name,
                STUDENTS_VIEW.name,
                STUDENTS_EDIT.name,
                EXCEL_IMPORT.name,
                ATTENDANCE_MARK.name,
                LEAVES_APPROVE.name,
                ANNOUNCEMENTS_POST.name,
                USERS_MANAGE.name,
                SETUP_MANAGE.name,
                AUDIT_VIEW.name
            )
            UserRole.TEACHER -> listOf(
                DASHBOARD_VIEW.name,
                STUDENTS_VIEW.name,
                STUDENTS_EDIT.name,
                ATTENDANCE_MARK.name,
                LEAVES_APPROVE.name,
                ANNOUNCEMENTS_POST.name
            )
            UserRole.WARDEN -> listOf(
                DASHBOARD_VIEW.name,
                STUDENTS_VIEW.name,
                STUDENTS_EDIT.name,
                ATTENDANCE_MARK.name,
                LEAVES_APPROVE.name,
                ANNOUNCEMENTS_POST.name
            )
            UserRole.RECEPTIONIST -> listOf(
                DASHBOARD_VIEW.name,
                STUDENTS_VIEW.name,
                STUDENTS_EDIT.name,
                EXCEL_IMPORT.name,
                ANNOUNCEMENTS_POST.name
            )
            UserRole.ACCOUNTANT -> listOf(DASHBOARD_VIEW.name, STUDENTS_VIEW.name)
            UserRole.DRIVER -> listOf(DASHBOARD_VIEW.name, STUDENTS_VIEW.name)
            UserRole.PARENT -> emptyList()
        }
    }
}

enum class AttendanceStatus(val labelEn: String, val labelHi: String, val shortCode: String) {
    PRESENT("Present", "उपस्थित", "P"),
    ABSENT("Absent", "अनुपस्थित", "A"),
    LATE("Late", "देर से", "L"),
    ON_LEAVE("On Leave", "अवकाश", "LV");

    companion object {
        fun fromRaw(raw: String?): AttendanceStatus =
            entries.firstOrNull { it.name == raw?.uppercase() } ?: PRESENT
    }
}

enum class RollCallSession(
    val labelEn: String,
    val labelHi: String,
    val wing: SchoolWing
) {
    DAILY("Daily Class Roll-Call", "दैनिक कक्षा हाज़िरी", SchoolWing.DAY_SCHOLAR),
    HOSTEL_MORNING("Hostel Morning Roll-Call", "हॉस्टल सुबह हाज़िरी", SchoolWing.HOSTEL),
    HOSTEL_EVENING("Hostel Evening Roll-Call", "हॉस्टल शाम हाज़िरी", SchoolWing.HOSTEL),
    HOSTEL_NIGHT("Hostel Night Roll-Call", "हॉस्टल रात्रि हाज़िरी", SchoolWing.HOSTEL);

    companion object {
        fun fromRaw(raw: String?): RollCallSession =
            entries.firstOrNull { it.name == raw?.uppercase() } ?: DAILY

        fun forWing(wing: SchoolWing): List<RollCallSession> = when (wing) {
            SchoolWing.HOSTEL -> listOf(HOSTEL_MORNING, HOSTEL_EVENING, HOSTEL_NIGHT)
            SchoolWing.DAY_SCHOLAR -> listOf(DAILY)
        }
    }
}

enum class LeaveStatus(val labelEn: String, val labelHi: String) {
    PENDING("Pending", "लंबित"),
    APPROVED("Approved", "स्वीकृत"),
    REJECTED("Rejected", "अस्वीकृत");

    companion object {
        fun fromRaw(raw: String?): LeaveStatus =
            entries.firstOrNull { it.name == raw?.uppercase() } ?: PENDING
    }
}

enum class LeaveType(val labelEn: String, val labelHi: String) {
    SICK_LEAVE("Medical / Sick Leave", "बीमारी अवकाश"),
    HOME_VISIT("Home Visit / Hostel Outing", "घर / हॉस्टल आउटिंग"),
    FAMILY_EVENT("Family Function / Urgent", "पारिवारिक / आवश्यक कार्य");

    companion object {
        fun fromRaw(raw: String?): LeaveType =
            entries.firstOrNull { it.name == raw?.uppercase() } ?: SICK_LEAVE
    }
}

enum class AnnouncementAudience(val labelEn: String, val labelHi: String) {
    ALL("All Wings (Parents & Staff)", "सभी (अभिभावक व स्टाफ)"),
    HOSTEL("ICSE Hostel Wing Only", "केवल ICSE हॉस्टल"),
    DAY_SCHOLAR("CBSE Day Wing Only", "केवल CBSE डे-स्कॉलर"),
    STAFF_ONLY("Staff Internal Only", "केवल स्टाफ हेतु");

    companion object {
        fun fromRaw(raw: String?): AnnouncementAudience =
            entries.firstOrNull { it.name == raw?.uppercase() } ?: ALL
    }
}
