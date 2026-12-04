package com.example.core

import com.example.data.model.EducationBoard
import com.example.data.model.Gender
import com.example.data.model.SchoolWing
import com.example.data.model.Student

data class CsvImportParseResult(
    val validStudents: List<Student>,
    val skippedRows: List<String>
)

object CsvStudentParser {
    const val SAMPLE_CSV_TEMPLATE =
        "admissionNo,fullName,gender,wing,className,section,parentName,parentPhone,emergencyContact,hostelRoomTag,transportRouteTag,allergies,aadhaar\n" +
        "ADM-101,Aarav Sharma,MALE,HOSTEL,Class 5,A,Rajesh Sharma,9876543210,9876543211,Block A - Rm 12,,Peanuts,123456789012\n" +
        "ADM-102,Ananya Kumari,FEMALE,DAY_SCHOLAR,Class 4,B,Sunita Devi,9123456789,9123456780,,Route 2 - Station Road,,987654321098"

    fun parseCsv(rawText: String, branchId: String): CsvImportParseResult {
        val lines = rawText.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }
        if (lines.isEmpty()) {
            return CsvImportParseResult(emptyList(), listOf("Empty CSV input"))
        }

        val startIndex = if (lines.first().lowercase().contains("admission")) 1 else 0
        val students = mutableListOf<Student>()
        val skipped = mutableListOf<String>()

        for (i in startIndex until lines.size) {
            val cols = splitCsvLine(lines[i])
            if (cols.size < 8) {
                skipped.add("Row ${i + 1}: Needs at least 8 columns (admissionNo..parentPhone)")
                continue
            }
            val adm = cols.getOrNull(0)?.trim().orEmpty()
            val name = cols.getOrNull(1)?.trim().orEmpty()
            val genderRaw = cols.getOrNull(2)?.trim().orEmpty()
            val wingRaw = cols.getOrNull(3)?.trim().orEmpty()
            val className = cols.getOrNull(4)?.trim().orEmpty()
            val section = cols.getOrNull(5)?.trim().orEmpty().ifBlank { "A" }
            val parentName = cols.getOrNull(6)?.trim().orEmpty()
            val parentPhone = cols.getOrNull(7)?.trim().orEmpty()
            val emergency = cols.getOrNull(8)?.trim().orEmpty().ifBlank { parentPhone }
            val hostelRoom = cols.getOrNull(9)?.trim().orEmpty()
            val routeTag = cols.getOrNull(10)?.trim().orEmpty()
            val allergies = cols.getOrNull(11)?.trim().orEmpty()
            val aadhaarRaw = cols.getOrNull(12)?.trim().orEmpty()

            if (adm.length < 2 || name.length < 2 || parentName.length < 2 || parentPhone.length < 6) {
                skipped.add("Row ${i + 1} ($name): Invalid admissionNo, name, or parent phone")
                continue
            }

            val wing = when {
                wingRaw.contains("HOSTEL", ignoreCase = true) ||
                    wingRaw.contains("BOARD", ignoreCase = true) ||
                    wingRaw.contains("ICSE", ignoreCase = true) -> SchoolWing.HOSTEL
                else -> SchoolWing.DAY_SCHOLAR
            }
            val board = if (wing == SchoolWing.HOSTEL) EducationBoard.ICSE else EducationBoard.CBSE
            val normalizedClass = className.ifBlank { "Nursery" }
            val classSlug = "${wing.name.lowercase()}_${normalizedClass.lowercase().replace(" ", "_")}"

            students.add(
                Student(
                    admissionNo = adm.take(30),
                    fullName = name.take(100),
                    gender = Gender.fromRaw(genderRaw).name,
                    maskedAadhaar = CryptoUtils.maskAadhaar(aadhaarRaw),
                    branchId = branchId,
                    wing = wing.name,
                    board = board.name,
                    classId = classSlug,
                    className = normalizedClass.take(40),
                    section = section.take(10),
                    hostelRoomTag = hostelRoom.take(40),
                    transportRouteTag = routeTag.take(60),
                    allergies = allergies.take(200),
                    parentName = parentName.take(100),
                    parentPhone = parentPhone.take(20),
                    emergencyContact = emergency.take(20)
                )
            )
        }
        return CsvImportParseResult(students, skipped)
    }

    private fun splitCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    result.add(current.toString())
                    current.clear()
                }
                else -> current.append(ch)
            }
        }
        result.add(current.toString())
        return result
    }
}
