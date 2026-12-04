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
                USERS_MANAGE.name,
                SETUP_MANAGE.name,
                AUDIT_VIEW.name
            )
            UserRole.TEACHER -> listOf(DASHBOARD_VIEW.name, STUDENTS_VIEW.name, STUDENTS_EDIT.name)
            UserRole.WARDEN -> listOf(DASHBOARD_VIEW.name, STUDENTS_VIEW.name, STUDENTS_EDIT.name)
            UserRole.RECEPTIONIST -> listOf(
                DASHBOARD_VIEW.name,
                STUDENTS_VIEW.name,
                STUDENTS_EDIT.name,
                EXCEL_IMPORT.name
            )
            UserRole.ACCOUNTANT -> listOf(DASHBOARD_VIEW.name, STUDENTS_VIEW.name)
            UserRole.DRIVER -> listOf(DASHBOARD_VIEW.name, STUDENTS_VIEW.name)
            UserRole.PARENT -> emptyList()
        }
    }
}
