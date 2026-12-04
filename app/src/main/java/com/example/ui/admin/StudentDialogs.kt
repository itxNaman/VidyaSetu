package com.example.ui.admin

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.CryptoUtils
import com.example.core.CsvImportParseResult
import com.example.core.CsvStudentParser
import com.example.core.tr
import com.example.data.model.AcademicClass
import com.example.data.model.EducationBoard
import com.example.data.model.Gender
import com.example.data.model.SchoolWing
import com.example.data.model.Student

@Composable
fun StudentFormDialog(
    initialStudent: Student?,
    classes: List<AcademicClass>,
    defaultBranchId: String,
    onDismiss: () -> Unit,
    onSave: (student: Student, queueOfflineOnly: Boolean) -> Unit
) {
    var admissionNo by remember { mutableStateOf(initialStudent?.admissionNo ?: "") }
    var rollNo by remember { mutableStateOf(initialStudent?.rollNo ?: "") }
    var fullName by remember { mutableStateOf(initialStudent?.fullName ?: "") }
    var dob by remember { mutableStateOf(initialStudent?.dob ?: "") }
    var gender by remember { mutableStateOf(Gender.fromRaw(initialStudent?.gender)) }
    var bloodGroup by remember { mutableStateOf(initialStudent?.bloodGroup ?: "") }
    var aadhaarInput by remember { mutableStateOf(initialStudent?.maskedAadhaar ?: "") }
    var wing by remember { mutableStateOf(SchoolWing.fromRaw(initialStudent?.wing)) }
    var className by remember { mutableStateOf(initialStudent?.className ?: "Class 1") }
    var section by remember { mutableStateOf(initialStudent?.section ?: "A") }
    var houseName by remember { mutableStateOf(initialStudent?.houseName ?: "Ashoka") }
    var hostelRoomTag by remember { mutableStateOf(initialStudent?.hostelRoomTag ?: "") }
    var transportRouteTag by remember { mutableStateOf(initialStudent?.transportRouteTag ?: "") }
    var allergies by remember { mutableStateOf(initialStudent?.allergies ?: "") }
    var parentName by remember { mutableStateOf(initialStudent?.parentName ?: "") }
    var parentPhone by remember { mutableStateOf(initialStudent?.parentPhone ?: "") }
    var emergencyContact by remember { mutableStateOf(initialStudent?.emergencyContact ?: "") }
    var address by remember { mutableStateOf(initialStudent?.address ?: "") }
    var saveOfflineOnly by remember { mutableStateOf(false) }

    val matchingClasses = classes.filter { it.wing == wing.name }.ifEmpty {
        listOf("Nursery", "LKG", "UKG", "Class 1", "Class 2", "Class 3", "Class 4", "Class 5", "Class 6", "Class 7", "Class 8")
            .map { AcademicClass(id = "${wing.name.lowercase()}_${it.lowercase().replace(" ", "_")}", className = it) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialStudent == null) tr("Enroll Student", "नया छात्र नामांकन")
                else tr("Edit Student", "छात्र विवरण संपादित करें"),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = tr("Wing & Curriculum", "विंग और बोर्ड"),
                    style = MaterialTheme.typography.labelLarge
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = wing == SchoolWing.HOSTEL,
                        onClick = { wing = SchoolWing.HOSTEL },
                        label = { Text(tr("ICSE Hostel", "ICSE हॉस्टल")) }
                    )
                    FilterChip(
                        selected = wing == SchoolWing.DAY_SCHOLAR,
                        onClick = { wing = SchoolWing.DAY_SCHOLAR },
                        label = { Text(tr("CBSE Day", "CBSE डे")) }
                    )
                }

                OutlinedTextField(
                    value = admissionNo,
                    onValueChange = { admissionNo = it.uppercase() },
                    label = { Text(tr("Admission No *", "प्रवेश संख्या *")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("student_adm_input")
                )
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text(tr("Student Full Name *", "छात्र का पूरा नाम *")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("student_name_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Gender.entries.forEach { g ->
                        FilterChip(
                            selected = gender == g,
                            onClick = { gender = g },
                            label = { Text(tr(g.labelEn, g.labelHi)) }
                        )
                    }
                }

                Text(tr("Class (Nursery–8)", "कक्षा (नर्सरी–8)"), style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val quickGrades = matchingClasses.take(6)
                    Column(modifier = Modifier.fillMaxWidth()) {
                        quickGrades.chunked(3).forEach { rowItems ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                rowItems.forEach { cls ->
                                    FilterChip(
                                        selected = className == cls.className,
                                        onClick = { className = cls.className },
                                        label = { Text(cls.className, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }
                        if (matchingClasses.size > 6) {
                            matchingClasses.drop(6).chunked(3).forEach { rowItems ->
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    rowItems.forEach { cls ->
                                        FilterChip(
                                            selected = className == cls.className,
                                            onClick = { className = cls.className },
                                            label = { Text(cls.className, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = section,
                        onValueChange = { section = it.uppercase().take(4) },
                        label = { Text(tr("Section", "सेक्शन")) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = rollNo,
                        onValueChange = { rollNo = it },
                        label = { Text(tr("Roll No", "रोल नं.")) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dob,
                        onValueChange = { dob = it },
                        label = { Text(tr("DOB (YYYY-MM-DD)", "जन्म तिथि")) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = bloodGroup,
                        onValueChange = { bloodGroup = it.uppercase() },
                        label = { Text(tr("Blood Group", "ब्लड ग्रुप")) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (wing == SchoolWing.HOSTEL) {
                    OutlinedTextField(
                        value = hostelRoomTag,
                        onValueChange = { hostelRoomTag = it },
                        label = { Text(tr("Hostel Block / Room / Bed", "हॉस्टल कमरा / बेड")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    OutlinedTextField(
                        value = transportRouteTag,
                        onValueChange = { transportRouteTag = it },
                        label = { Text(tr("Bus Route / Self Drop", "बस रूट")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = houseName,
                    onValueChange = { houseName = it },
                    label = { Text(tr("House", "हाउस")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = allergies,
                    onValueChange = { allergies = it },
                    label = { Text(tr("Allergies / Medical Notes", "एलर्जी / स्वास्थ्य नोट")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = aadhaarInput,
                    onValueChange = { aadhaarInput = it },
                    label = { Text(tr("Aadhaar (auto-masked)", "आधार (स्वतः मास्क होगा)")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = parentName,
                    onValueChange = { parentName = it },
                    label = { Text(tr("Parent / Guardian Name *", "अभिभावक का नाम *")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("student_parent_name_input")
                )
                OutlinedTextField(
                    value = parentPhone,
                    onValueChange = { parentPhone = it },
                    label = { Text(tr("Parent Mobile *", "अभिभावक मोबाइल *")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("student_parent_phone_input")
                )
                OutlinedTextField(
                    value = emergencyContact,
                    onValueChange = { emergencyContact = it },
                    label = { Text(tr("Emergency Contact", "आपातकालीन नंबर")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text(tr("Home Address", "पता")) },
                    modifier = Modifier.fillMaxWidth()
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = saveOfflineOnly, onCheckedChange = { saveOfflineOnly = it })
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = tr("Save to offline queue first (sync later)", "पहले ऑफ़लाइन सहेजें (बाद में सिंक करें)"),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val board = if (wing == SchoolWing.HOSTEL) EducationBoard.ICSE.name else EducationBoard.CBSE.name
                    val matchedClass = matchingClasses.firstOrNull { it.className == className }
                    val student = (initialStudent ?: Student()).copy(
                        admissionNo = admissionNo.trim(),
                        rollNo = rollNo.trim(),
                        fullName = fullName.trim(),
                        dob = dob.trim(),
                        gender = gender.name,
                        bloodGroup = bloodGroup.trim(),
                        maskedAadhaar = CryptoUtils.maskAadhaar(aadhaarInput),
                        branchId = initialStudent?.branchId ?: defaultBranchId,
                        wing = wing.name,
                        board = board,
                        classId = matchedClass?.id?.ifBlank { "${wing.name.lowercase()}_cls" } ?: "${wing.name.lowercase()}_cls",
                        className = className,
                        section = section.ifBlank { "A" },
                        houseName = houseName.trim(),
                        hostelRoomTag = hostelRoomTag.trim(),
                        transportRouteTag = transportRouteTag.trim(),
                        allergies = allergies.trim(),
                        parentName = parentName.trim(),
                        parentPhone = parentPhone.trim(),
                        emergencyContact = emergencyContact.trim().ifBlank { parentPhone.trim() },
                        address = address.trim()
                    )
                    onSave(student, saveOfflineOnly)
                },
                enabled = admissionNo.trim().length >= 2 &&
                    fullName.trim().length >= 2 &&
                    parentName.trim().length >= 2 &&
                    parentPhone.trim().length >= 6,
                modifier = Modifier.testTag("save_student_button")
            ) {
                Text(tr("Save", "सहेजें"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("Cancel", "रद्द करें"))
            }
        }
    )
}

@Composable
fun CsvImportDialog(
    branchId: String,
    onDismiss: () -> Unit,
    onImport: (List<Student>) -> Unit
) {
    val context = LocalContext.current
    var csvText by remember { mutableStateOf("") }
    var parseResult by remember { mutableStateOf<CsvImportParseResult?>(null) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val content = context.contentResolver.openInputStream(uri)
                ?.bufferedReader()
                ?.use { it.readText() }
                .orEmpty()
            csvText = content
            parseResult = CsvStudentParser.parseCsv(content, branchId)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Bulk Import Students (CSV/Excel)", "CSV/Excel से छात्र इम्पोर्ट करें")) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = tr(
                        "Export your Excel sheet as CSV, pick the file or paste rows below. Wing 'HOSTEL' auto-maps to ICSE and 'DAY_SCHOLAR' to CBSE.",
                        "अपनी Excel शीट को CSV में सहेजकर फ़ाइल चुनें या नीचे पेस्ट करें। HOSTEL अपने आप ICSE और DAY_SCHOLAR CBSE में जुड़ेंगे।"
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { filePicker.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*")) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(tr("Pick CSV File", "CSV फ़ाइल चुनें"))
                    }
                    OutlinedButton(
                        onClick = {
                            csvText = CsvStudentParser.SAMPLE_CSV_TEMPLATE
                            parseResult = CsvStudentParser.parseCsv(csvText, branchId)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(tr("Load Sample", "नमूना भरें"))
                    }
                }
                OutlinedTextField(
                    value = csvText,
                    onValueChange = {
                        csvText = it
                        parseResult = CsvStudentParser.parseCsv(it, branchId)
                    },
                    label = { Text(tr("CSV Data", "CSV डेटा")) },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
                parseResult?.let { res ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.small
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = tr(
                                    "Ready: ${res.validStudents.size} student(s) • Skipped: ${res.skippedRows.size}",
                                    "तैयार: ${res.validStudents.size} छात्र • छोड़े गए: ${res.skippedRows.size}"
                                ),
                                style = MaterialTheme.typography.labelLarge
                            )
                            res.validStudents.take(4).forEach { s ->
                                Text(
                                    text = "• ${s.admissionNo} — ${s.fullName} (${s.board} ${s.wing}, ${s.className})",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            res.skippedRows.take(3).forEach { err ->
                                Text(
                                    text = "! $err",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val ready = parseResult?.validStudents.orEmpty()
                    if (ready.isNotEmpty()) onImport(ready)
                },
                enabled = (parseResult?.validStudents?.isNotEmpty() == true),
                modifier = Modifier.testTag("confirm_csv_import_button")
            ) {
                Text(tr("Import Now", "अभी इम्पोर्ट करें"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("Cancel", "रद्द करें"))
            }
        }
    )
}
