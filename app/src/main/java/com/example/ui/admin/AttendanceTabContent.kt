package com.example.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.ExternalActions
import com.example.core.LocalAppLanguage
import com.example.core.tr
import com.example.data.local.PendingSyncActionEntity
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.RollCallSession
import com.example.data.model.SchoolWing
import com.example.data.model.Student
import com.example.data.repository.OperationsRepository
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.OfflineSyncBanner
import com.example.ui.components.WingBadge
import com.example.ui.theme.JetBrainsMonoFamily
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun AttendanceRollCallScreen(
    selectedDateKey: String,
    selectedBranchId: String,
    students: List<Student>,
    existingRecords: List<AttendanceRecord>,
    pendingActions: List<PendingSyncActionEntity>,
    onChangeDate: (String) -> Unit,
    onSyncNow: () -> Unit,
    onSaveBatch: (records: List<AttendanceRecord>, queueOfflineOnly: Boolean) -> Unit
) {
    val context = LocalContext.current
    val isHindi = LocalAppLanguage.current == "hi"

    var activeWing by remember { mutableStateOf(SchoolWing.HOSTEL) }
    var activeSession by remember { mutableStateOf(RollCallSession.HOSTEL_MORNING) }
    var selectedClassFilter by remember { mutableStateOf("ALL") }
    var saveOfflineOnly by remember { mutableStateOf(false) }

    // Keep activeSession aligned with activeWing
    LaunchedEffect(activeWing) {
        val validSessions = RollCallSession.forWing(activeWing)
        if (activeSession !in validSessions) {
            activeSession = validSessions.first()
        }
        selectedClassFilter = "ALL"
    }

    val wingStudents = remember(students, selectedBranchId, activeWing, selectedClassFilter) {
        students.filter { s ->
            !s.deleted &&
                s.wing == activeWing.name &&
                (selectedBranchId == "ALL" || s.branchId == selectedBranchId) &&
                (selectedClassFilter == "ALL" || s.className == selectedClassFilter)
        }.sortedWith(compareBy<Student> { it.className }.thenBy { it.section }.thenBy { it.fullName })
    }

    val classOptions = remember(students, selectedBranchId, activeWing) {
        students.filter {
            !it.deleted && it.wing == activeWing.name && (selectedBranchId == "ALL" || it.branchId == selectedBranchId)
        }.map { it.className }.distinct().sorted()
    }

    val existingByStudentId = remember(existingRecords, activeSession) {
        existingRecords
            .filter { it.session == activeSession.name }
            .associateBy { it.studentId }
    }

    val draftStatuses = remember { mutableStateMapOf<String, AttendanceStatus>() }
    val draftRemarks = remember { mutableStateMapOf<String, String>() }

    LaunchedEffect(selectedDateKey, activeSession, existingByStudentId) {
        draftStatuses.clear()
        draftRemarks.clear()
        existingByStudentId.forEach { (stuId, rec) ->
            draftStatuses[stuId] = AttendanceStatus.fromRaw(rec.status)
            if (rec.remarks.isNotBlank()) draftRemarks[stuId] = rec.remarks
        }
    }

    val presentCount = wingStudents.count {
        (draftStatuses[it.id] ?: AttendanceStatus.PRESENT) == AttendanceStatus.PRESENT
    }
    val absentStudents = wingStudents.filter {
        draftStatuses[it.id] == AttendanceStatus.ABSENT
    }
    val lateCount = wingStudents.count { draftStatuses[it.id] == AttendanceStatus.LATE }
    val leaveCount = wingStudents.count { draftStatuses[it.id] == AttendanceStatus.ON_LEAVE }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OfflineSyncBanner(
                pendingCount = pendingActions.size,
                onSyncNow = onSyncNow
            )
        }

        // Date & Wing Switcher Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { onChangeDate(shiftDateKey(selectedDateKey, -1)) }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous Day")
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = selectedDateKey,
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (selectedDateKey == OperationsRepository.todayDateKey()) {
                                    tr("Today", "आज")
                                } else {
                                    tr("Selected Date", "चयनित तिथि")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = { onChangeDate(shiftDateKey(selectedDateKey, +1)) }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next Day")
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = activeWing == SchoolWing.HOSTEL,
                            onClick = { activeWing = SchoolWing.HOSTEL },
                            label = { Text(tr("ICSE Hostel Roll-Call", "ICSE हॉस्टल हाज़िरी")) },
                            modifier = Modifier.weight(1f).testTag("att_wing_hostel")
                        )
                        FilterChip(
                            selected = activeWing == SchoolWing.DAY_SCHOLAR,
                            onClick = { activeWing = SchoolWing.DAY_SCHOLAR },
                            label = { Text(tr("CBSE Day Roll-Call", "CBSE डे हाज़िरी")) },
                            modifier = Modifier.weight(1f).testTag("att_wing_day")
                        )
                    }

                    // Session Selector (Morning/Evening/Night for Hostel, Daily for Day Scholar)
                    val sessions = RollCallSession.forWing(activeWing)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(sessions) { sess ->
                            FilterChip(
                                selected = activeSession == sess,
                                onClick = { activeSession = sess },
                                label = { Text(if (isHindi) sess.labelHi else sess.labelEn) }
                            )
                        }
                    }

                    if (classOptions.isNotEmpty()) {
                        val allLabel = tr("All Classes", "सभी कक्षाएं")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedClassFilter == "ALL",
                                    onClick = { selectedClassFilter = "ALL" },
                                    label = { Text(allLabel) }
                                )
                            }
                            items(classOptions) { clsName ->
                                FilterChip(
                                    selected = selectedClassFilter == clsName,
                                    onClick = { selectedClassFilter = clsName },
                                    label = { Text(clsName) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick Pulse + Mark All Present
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "P: $presentCount • A: ${absentStudents.size} • L: $lateCount • LV: $leaveCount",
                            style = MaterialTheme.typography.titleSmall,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = tr(
                                "${existingByStudentId.size}/${wingStudents.size} saved for this session",
                                "इस सत्र में ${existingByStudentId.size}/${wingStudents.size} दर्ज"
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            wingStudents.forEach { stu ->
                                draftStatuses[stu.id] = AttendanceStatus.PRESENT
                            }
                        }
                    ) {
                        Icon(Icons.Filled.DoneAll, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(tr("All P", "सभी P"))
                    }
                }
            }
        }

        if (wingStudents.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.FactCheck,
                    title = tr("No Students in This Wing", "इस विंग में कोई छात्र नहीं"),
                    subtitle = tr(
                        "Enroll students in this wing or switch between ICSE Hostel and CBSE Day Scholar above.",
                        "इस विंग में छात्र जोड़ें या ऊपर से दूसरी विंग चुनें।"
                    )
                )
            }
        } else {
            items(wingStudents, key = { it.id }) { student ->
                val currentStatus = draftStatuses[student.id] ?: AttendanceStatus.PRESENT
                val alreadySaved = existingByStudentId[student.id] != null

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = student.fullName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (alreadySaved) {
                                        Spacer(Modifier.width(6.dp))
                                        Icon(
                                            Icons.Filled.CheckCircle,
                                            contentDescription = "Saved",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "${student.admissionNo} • ${student.className}-${student.section}" +
                                        if (student.hostelRoomTag.isNotBlank()) " • ${student.hostelRoomTag}" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            WingBadge(wing = student.wing)
                        }

                        Spacer(Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AttendanceStatus.entries.forEach { statusOpt ->
                                val selected = currentStatus == statusOpt
                                val selectedContainer = when (statusOpt) {
                                    AttendanceStatus.PRESENT -> MaterialTheme.colorScheme.primaryContainer
                                    AttendanceStatus.ABSENT -> MaterialTheme.colorScheme.errorContainer
                                    AttendanceStatus.LATE -> MaterialTheme.colorScheme.secondaryContainer
                                    AttendanceStatus.ON_LEAVE -> MaterialTheme.colorScheme.tertiaryContainer
                                }
                                FilterChip(
                                    selected = selected,
                                    onClick = { draftStatuses[student.id] = statusOpt },
                                    label = {
                                        Text(
                                            text = "${statusOpt.shortCode} ${if (isHindi) statusOpt.labelHi else statusOpt.labelEn}",
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = selectedContainer
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        if (currentStatus == AttendanceStatus.ABSENT && student.parentPhone.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = {
                                    val sessLabel = if (isHindi) activeSession.labelHi else activeSession.labelEn
                                    val msg = if (isHindi) {
                                        "नमस्ते ${student.parentName} जी,\nसूचित किया जाता है कि ${student.fullName} (${student.className}-${student.section}) आज $selectedDateKey को $sessLabel में अनुपस्थित (Absent) हैं। कृपया कारण बताएं।"
                                    } else {
                                        "Dear ${student.parentName},\nThis is to inform you that ${student.fullName} (${student.className}-${student.section}) was marked ABSENT for $sessLabel on $selectedDateKey. Please update the school office."
                                    }
                                    ExternalActions.shareViaWhatsApp(context, student.parentPhone, msg)
                                },
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Chat, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(tr("Send WhatsApp Absence Alert", "व्हाट्सएप पर अनुपस्थिति सूचना भेजें"))
                            }
                        }
                    }
                }
            }

            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = saveOfflineOnly,
                                onCheckedChange = { saveOfflineOnly = it }
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = tr(
                                    "Save offline first (auto-sync when network returns)",
                                    "पहले ऑफ़लाइन सहेजें (नेटवर्क मिलने पर सिंक होगा)"
                                ),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = {
                                val records = wingStudents.map { stu ->
                                    val chosen = draftStatuses[stu.id] ?: AttendanceStatus.PRESENT
                                    AttendanceRecord(
                                        id = "${selectedDateKey}_${activeSession.name}_${stu.id}",
                                        studentId = stu.id,
                                        admissionNo = stu.admissionNo,
                                        studentName = stu.fullName,
                                        branchId = stu.branchId,
                                        wing = stu.wing,
                                        board = stu.board,
                                        classId = stu.classId.ifBlank { "${stu.wing.lowercase()}_cls" },
                                        className = stu.className,
                                        section = stu.section,
                                        dateKey = selectedDateKey,
                                        session = activeSession.name,
                                        status = chosen.name,
                                        remarks = draftRemarks[stu.id].orEmpty(),
                                        parentUids = stu.parentUids
                                    )
                                }
                                onSaveBatch(records, saveOfflineOnly)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("save_attendance_button")
                        ) {
                            Text(
                                text = tr(
                                    "Save Roll-Call (${wingStudents.size} Students)",
                                    "हाज़िरी सहेजें (${wingStudents.size} छात्र)"
                                ),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun shiftDateKey(dateKey: String, deltaDays: Int): String {
    return try {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val parsed = fmt.parse(dateKey) ?: return dateKey
        val cal = Calendar.getInstance().apply {
            time = parsed
            add(Calendar.DAY_OF_YEAR, deltaDays)
        }
        fmt.format(cal.time)
    } catch (_: Exception) {
        dateKey
    }
}
