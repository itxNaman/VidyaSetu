package com.example.ui.parent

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.LocalAppLanguage
import com.example.core.tr
import com.example.data.model.Announcement
import com.example.data.model.AnnouncementAudience
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.LeaveRequest
import com.example.data.model.LeaveStatus
import com.example.data.model.LeaveType
import com.example.data.model.RollCallSession
import com.example.data.model.SchoolWing
import com.example.data.model.Student
import com.example.data.repository.OperationsRepository
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun ParentAttendanceTab(
    selectedChild: Student?,
    records: List<AttendanceRecord>
) {
    val isHindi = LocalAppLanguage.current == "hi"
    val childRecords = remember(selectedChild, records) {
        if (selectedChild == null) emptyList()
        else records.filter { it.studentId == selectedChild.id }
    }

    val total = childRecords.size
    val present = childRecords.count { it.status == AttendanceStatus.PRESENT.name }
    val absent = childRecords.count { it.status == AttendanceStatus.ABSENT.name }
    val late = childRecords.count { it.status == AttendanceStatus.LATE.name }
    val pct = if (total > 0) ((present + late) * 100) / total else 100

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (selectedChild != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                        Text(
                            text = "${selectedChild.fullName} • ${tr("Attendance Pulse", "उपस्थिति सारांश")}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "$pct%  •  P: $present  |  A: $absent  |  L: $late",
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        if (childRecords.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.FactCheck,
                    title = tr("No Roll-Call Records Yet", "अभी कोई उपस्थिति रिकॉर्ड नहीं"),
                    subtitle = tr(
                        "Daily class attendance and hostel morning/evening/night roll-calls will appear here automatically.",
                        "दैनिक कक्षा और हॉस्टल हाज़िरी दर्ज होते ही यहाँ दिखाई देगी।"
                    )
                )
            }
        } else {
            items(childRecords, key = { it.id }) { rec ->
                val st = AttendanceStatus.fromRaw(rec.status)
                val sess = RollCallSession.fromRaw(rec.session)
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = rec.dateKey,
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isHindi) sess.labelHi else sess.labelEn,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (rec.remarks.isNotBlank()) {
                                Text(
                                    text = rec.remarks,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Surface(
                            color = when (st) {
                                AttendanceStatus.PRESENT -> MaterialTheme.colorScheme.primaryContainer
                                AttendanceStatus.ABSENT -> MaterialTheme.colorScheme.errorContainer
                                AttendanceStatus.LATE -> MaterialTheme.colorScheme.secondaryContainer
                                AttendanceStatus.ON_LEAVE -> MaterialTheme.colorScheme.tertiaryContainer
                            },
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (isHindi) st.labelHi else st.labelEn,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ParentLeavesTab(
    selectedChild: Student?,
    leaveRequests: List<LeaveRequest>,
    onSubmitLeave: (
        student: Student,
        leaveType: LeaveType,
        startDate: String,
        endDate: String,
        reason: String,
        escortName: String
    ) -> Unit
) {
    val isHindi = LocalAppLanguage.current == "hi"
    var showRequestDialog by remember { mutableStateOf(false) }

    val childLeaves = remember(selectedChild, leaveRequests) {
        if (selectedChild == null) leaveRequests
        else leaveRequests.filter { it.studentId == selectedChild.id }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (selectedChild != null) {
            item {
                Button(
                    onClick = { showRequestDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("parent_apply_leave_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (selectedChild.wing == SchoolWing.HOSTEL.name) {
                            tr("Apply for Hostel Leave / Outing", "हॉस्टल अवकाश / आउटिंग के लिए आवेदन करें")
                        } else {
                            tr("Apply for Student Leave", "अवकाश के लिए आवेदन करें")
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (childLeaves.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.EventBusy,
                    title = tr("No Leave Applications", "कोई अवकाश आवेदन नहीं"),
                    subtitle = tr(
                        "Submit a leave or hostel outing request above. You will see Warden/Principal approval status here.",
                        "ऊपर दिए बटन से अवकाश या हॉस्टल आउटिंग का अनुरोध भेजें।"
                    )
                )
            }
        } else {
            items(childLeaves, key = { it.id }) { req ->
                val lType = LeaveType.fromRaw(req.leaveType)
                val lStatus = LeaveStatus.fromRaw(req.status)
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isHindi) lType.labelHi else lType.labelEn,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                color = when (lStatus) {
                                    LeaveStatus.APPROVED -> MaterialTheme.colorScheme.primaryContainer
                                    LeaveStatus.REJECTED -> MaterialTheme.colorScheme.errorContainer
                                    LeaveStatus.PENDING -> MaterialTheme.colorScheme.secondaryContainer
                                },
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = if (isHindi) lStatus.labelHi else lStatus.labelEn,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${req.startDate} → ${req.endDate}",
                            style = MaterialTheme.typography.labelLarge,
                            fontFamily = JetBrainsMonoFamily
                        )
                        Text(text = req.reason, style = MaterialTheme.typography.bodySmall)
                        if (req.outingEscortName.isNotBlank()) {
                            Text(
                                text = "${tr("Escort", "अभिभावक")}: ${req.outingEscortName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (req.reviewNote.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${tr("School Remark", "स्कूल टिप्पणी")}: ${req.reviewNote}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRequestDialog && selectedChild != null) {
        ParentLeaveDialog(
            student = selectedChild,
            onDismiss = { showRequestDialog = false },
            onSubmit = { type, start, end, reason, escort ->
                onSubmitLeave(selectedChild, type, start, end, reason, escort)
                showRequestDialog = false
            }
        )
    }
}

@Composable
fun ParentNoticesTab(
    selectedChild: Student?,
    currentUid: String,
    announcements: List<Announcement>,
    onAcknowledge: (String) -> Unit
) {
    val isHindi = LocalAppLanguage.current == "hi"
    val relevant = remember(selectedChild, announcements) {
        announcements.filter { ann ->
            ann.audience == AnnouncementAudience.ALL.name ||
                selectedChild == null ||
                ann.audience == selectedChild.wing
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (relevant.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Campaign,
                    title = tr("No Notices Yet", "अभी कोई सूचना नहीं"),
                    subtitle = tr(
                        "School circulars, holiday announcements, and hostel updates will appear here.",
                        "स्कूल परिपत्र, छुट्टियों की सूचना और हॉस्टल अपडेट यहाँ दिखेंगे।"
                    )
                )
            }
        } else {
            items(relevant, key = { it.id }) { ann ->
                val titleDisplay = if (isHindi && ann.titleHi.isNotBlank()) ann.titleHi else ann.title
                val bodyDisplay = if (isHindi && ann.bodyHi.isNotBlank()) ann.bodyHi else ann.body
                val isAcked = currentUid in ann.acknowledgedByUids

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (ann.urgent) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.surface
                    ),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (ann.pinned) {
                                Icon(
                                    Icons.Filled.PushPin,
                                    contentDescription = "Pinned",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                            }
                            if (ann.urgent) {
                                Surface(
                                    color = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = tr("URGENT", "अत्यावश्यक"),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(
                                text = ann.createdByName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = titleDisplay,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(text = bodyDisplay, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(8.dp))

                        if (isAcked) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = tr("Acknowledged", "पढ़ा गया"),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        } else {
                            TextButton(
                                onClick = { onAcknowledge(ann.id) },
                                modifier = Modifier.testTag("ack_notice_${ann.id}")
                            ) {
                                Icon(Icons.Filled.DoneAll, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(tr("Mark as Read", "पढ़ा गया चिह्नित करें"))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ParentLeaveDialog(
    student: Student,
    onDismiss: () -> Unit,
    onSubmit: (LeaveType, String, String, String, String) -> Unit
) {
    val today = remember { OperationsRepository.todayDateKey() }
    var leaveType by remember {
        mutableStateOf(
            if (student.wing == SchoolWing.HOSTEL.name) LeaveType.HOME_VISIT else LeaveType.SICK_LEAVE
        )
    }
    var startDate by remember { mutableStateOf(today) }
    var endDate by remember { mutableStateOf(today) }
    var reason by remember { mutableStateOf("") }
    var escortName by remember { mutableStateOf(student.parentName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = tr("Leave / Outing Request", "अवकाश / आउटिंग आवेदन"),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("${student.fullName} (${student.board} ${student.className})")
                LeaveType.entries.forEach { t ->
                    FilterChip(
                        selected = leaveType == t,
                        onClick = { leaveType = t },
                        label = { Text(tr(t.labelEn, t.labelHi)) }
                    )
                }
                OutlinedTextField(
                    value = startDate,
                    onValueChange = { startDate = it },
                    label = { Text(tr("Start Date (YYYY-MM-DD)", "आरंभ तिथि")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = endDate,
                    onValueChange = { endDate = it },
                    label = { Text(tr("End Date (YYYY-MM-DD)", "अंतिम तिथि")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text(tr("Reason *", "कारण *")) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("parent_leave_reason_input")
                )
                if (student.wing == SchoolWing.HOSTEL.name) {
                    OutlinedTextField(
                        value = escortName,
                        onValueChange = { escortName = it },
                        label = { Text(tr("Escort / Guardian Pickup Name", "साथ ले जाने वाले अभिभावक")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(leaveType, startDate, endDate, reason, escortName) },
                enabled = reason.trim().length >= 2 && startDate.length >= 8 && endDate.length >= 8,
                modifier = Modifier.testTag("submit_leave_button")
            ) {
                Text(tr("Submit", "जमा करें"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("Cancel", "रद्द करें"))
            }
        }
    )
}
