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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.model.Announcement
import com.example.data.model.AnnouncementAudience
import com.example.data.model.AppModulePermission
import com.example.data.model.LeaveRequest
import com.example.data.model.LeaveStatus
import com.example.data.model.LeaveType
import com.example.data.model.Student
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.WingBadge

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeavesAndNoticesScreen(
    currentProfile: UserProfile,
    currentRole: UserRole,
    allowedModules: Set<String>,
    selectedBranchId: String,
    students: List<Student>,
    leaveRequests: List<LeaveRequest>,
    announcements: List<Announcement>,
    initialSubTab: Int = 0,
    onReviewLeave: (LeaveRequest, LeaveStatus, String) -> Unit,
    onPostAnnouncement: (
        title: String,
        titleHi: String,
        body: String,
        bodyHi: String,
        audience: AnnouncementAudience,
        branchId: String,
        urgent: Boolean,
        pinned: Boolean
    ) -> Unit,
    onAcknowledgeAnnouncement: (String) -> Unit,
    onDeleteAnnouncement: (String, String) -> Unit
) {
    val context = LocalContext.current
    val isHindi = LocalAppLanguage.current == "hi"
    var activeTab by remember(initialSubTab) { mutableIntStateOf(initialSubTab) }
    var leaveFilter by remember { mutableStateOf("PENDING") }
    var reviewingRequest by remember { mutableStateOf<Pair<LeaveRequest, LeaveStatus>?>(null) }
    var showNewNoticeDialog by remember { mutableStateOf(false) }

    val canApproveLeaves = AppModulePermission.LEAVES_APPROVE.name in allowedModules
    val canPostNotices = AppModulePermission.ANNOUNCEMENTS_POST.name in allowedModules
    val canDeleteNotices = currentRole == UserRole.OWNER || currentRole == UserRole.PRINCIPAL

    val studentById = remember(students) { students.associateBy { it.id } }

    Scaffold(
        floatingActionButton = {
            if (activeTab == 1 && canPostNotices) {
                FloatingActionButton(
                    onClick = { showNewNoticeDialog = true },
                    modifier = Modifier.testTag("add_notice_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = tr("Publish Notice", "नई सूचना"))
                }
            }
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            SecondaryTabRow(selectedTabIndex = activeTab) {
                val pendingCount = leaveRequests.count { it.status == LeaveStatus.PENDING.name }
                Tab(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    text = {
                        Text(tr("Leaves ($pendingCount)", "अवकाश ($pendingCount)"))
                    }
                )
                Tab(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    text = {
                        Text(tr("Notices (${announcements.size})", "सूचनाएं (${announcements.size})"))
                    }
                )
            }

            if (activeTab == 0) {
                val filteredLeaves = leaveRequests.filter { req ->
                    (selectedBranchId == "ALL" || req.branchId == selectedBranchId) &&
                        (leaveFilter == "ALL" || req.status == leaveFilter)
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        val filters = listOf(
                            "PENDING" to tr("Pending", "लंबित"),
                            "APPROVED" to tr("Approved", "स्वीकृत"),
                            "REJECTED" to tr("Rejected", "अस्वीकृत"),
                            "ALL" to tr("All", "सभी")
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(filters) { (key, label) ->
                                FilterChip(
                                    selected = leaveFilter == key,
                                    onClick = { leaveFilter = key },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }

                    if (filteredLeaves.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Filled.EventBusy,
                                title = tr("No Leave Requests", "कोई अवकाश अनुरोध नहीं"),
                                subtitle = tr(
                                    "Parents can submit medical leave or hostel outing requests directly from their portal.",
                                    "अभिभावक अपने पोर्टल से अवकाश या हॉस्टल आउटिंग अनुरोध भेज सकते हैं।"
                                )
                            )
                        }
                    } else {
                        items(filteredLeaves, key = { it.id }) { req ->
                            val leaveType = LeaveType.fromRaw(req.leaveType)
                            val leaveStatus = LeaveStatus.fromRaw(req.status)
                            val studentPhone = studentById[req.studentId]?.parentPhone.orEmpty()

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
                                            Text(
                                                text = req.studentName,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "${req.className}-${req.section} • ${if (isHindi) leaveType.labelHi else leaveType.labelEn}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        WingBadge(wing = req.wing)
                                    }

                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = "${tr("Dates", "तिथि")}: ${req.startDate} → ${req.endDate}",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    Text(
                                        text = "${tr("Reason", "कारण")}: ${req.reason}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    if (req.outingEscortName.isNotBlank()) {
                                        Text(
                                            text = "${tr("Escort / Guardian", "साथ ले जाने वाले")}: ${req.outingEscortName}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }

                                    Spacer(Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            color = when (leaveStatus) {
                                                LeaveStatus.APPROVED -> MaterialTheme.colorScheme.primaryContainer
                                                LeaveStatus.REJECTED -> MaterialTheme.colorScheme.errorContainer
                                                LeaveStatus.PENDING -> MaterialTheme.colorScheme.secondaryContainer
                                            },
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = if (isHindi) leaveStatus.labelHi else leaveStatus.labelEn,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }

                                        if (studentPhone.isNotBlank()) {
                                            IconButton(onClick = {
                                                val msg = if (isHindi) {
                                                    "नमस्ते,\n${req.studentName} (${req.startDate} से ${req.endDate}) का अवकाश अनुरोध वर्तमान में ${leaveStatus.labelHi} है। ${req.reviewNote}"
                                                } else {
                                                    "Hello,\nLeave/Outing request for ${req.studentName} (${req.startDate} to ${req.endDate}) is currently ${leaveStatus.labelEn}. ${req.reviewNote}"
                                                }
                                                ExternalActions.shareViaWhatsApp(context, studentPhone, msg)
                                            }) {
                                                Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = "WhatsApp Parent")
                                            }
                                        }
                                    }

                                    if (req.reviewNote.isNotBlank()) {
                                        Text(
                                            text = "${tr("Note", "टिप्पणी")} (${req.reviewedByName}): ${req.reviewNote}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    if (canApproveLeaves && leaveStatus == LeaveStatus.PENDING) {
                                        Spacer(Modifier.height(10.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = { reviewingRequest = req to LeaveStatus.APPROVED },
                                                modifier = Modifier.weight(1f).testTag("approve_leave_${req.id}")
                                            ) {
                                                Icon(Icons.Filled.Check, null, Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(tr("Approve", "स्वीकृत करें"))
                                            }
                                            OutlinedButton(
                                                onClick = { reviewingRequest = req to LeaveStatus.REJECTED },
                                                colors = ButtonDefaults.outlinedButtonColors(
                                                    contentColor = MaterialTheme.colorScheme.error
                                                ),
                                                modifier = Modifier.weight(1f).testTag("reject_leave_${req.id}")
                                            ) {
                                                Icon(Icons.Filled.Close, null, Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(tr("Reject", "अस्वीकार करें"))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 84.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (announcements.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Filled.Campaign,
                                title = tr("No Notices Published", "अभी कोई सूचना नहीं"),
                                subtitle = tr(
                                    "Publish bilingual circulars for All Wings, ICSE Hostel, CBSE Day, or Staff Only.",
                                    "सभी छात्रों, हॉस्टल, डे-स्कॉलर या स्टाफ के लिए द्विभाषी सूचनाएं प्रकाशित करें।"
                                ),
                                actionLabel = if (canPostNotices) tr("Publish Notice", "नई सूचना") else null,
                                onAction = if (canPostNotices) { { showNewNoticeDialog = true } } else null
                            )
                        }
                    } else {
                        items(announcements, key = { it.id }) { ann ->
                            val aud = AnnouncementAudience.fromRaw(ann.audience)
                            val titleDisplay = if (isHindi && ann.titleHi.isNotBlank()) ann.titleHi else ann.title
                            val bodyDisplay = if (isHindi && ann.bodyHi.isNotBlank()) ann.bodyHi else ann.body
                            val isAcked = currentProfile.id in ann.acknowledgedByUids

                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = if (ann.urgent) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                                    else MaterialTheme.colorScheme.surface
                                ),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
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
                                            Surface(
                                                color = MaterialTheme.colorScheme.secondaryContainer,
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = if (isHindi) aud.labelHi else aud.labelEn,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                            if (ann.urgent) {
                                                Spacer(Modifier.width(6.dp))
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
                                            }
                                        }
                                        if (canDeleteNotices) {
                                            IconButton(onClick = { onDeleteAnnouncement(ann.id, ann.title) }) {
                                                Icon(Icons.Filled.Delete, contentDescription = "Delete Notice")
                                            }
                                        }
                                    }

                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = titleDisplay,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = bodyDisplay,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Spacer(Modifier.height(8.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${ann.createdByName} • ${tr("Read by", "पढ़ा गया")}: ${ann.acknowledgedByUids.size}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Row {
                                            IconButton(onClick = {
                                                ExternalActions.shareViaWhatsApp(
                                                    context,
                                                    null,
                                                    "📢 *$titleDisplay*\n\n$bodyDisplay\n\n— ${ann.createdByName}"
                                                )
                                            }) {
                                                Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = "Share WhatsApp")
                                            }
                                            if (!isAcked && currentProfile.id.isNotBlank()) {
                                                TextButton(onClick = { onAcknowledgeAnnouncement(ann.id) }) {
                                                    Icon(Icons.Filled.DoneAll, null, Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(tr("Ack", "पढ़ा"))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    reviewingRequest?.let { (req, targetStatus) ->
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { reviewingRequest = null },
            title = {
                Text(
                    text = if (targetStatus == LeaveStatus.APPROVED) tr("Approve Leave / Outing", "अवकाश स्वीकृत करें")
                    else tr("Reject Leave / Outing", "अवकाश अस्वीकार करें"),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${req.studentName} (${req.startDate} → ${req.endDate})")
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text(tr("Remarks / Gate Pass Note", "टिप्पणी / गेट पास नोट")) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onReviewLeave(req, targetStatus, note)
                    reviewingRequest = null
                }) {
                    Text(tr("Confirm", "पुष्टि करें"))
                }
            },
            dismissButton = {
                TextButton(onClick = { reviewingRequest = null }) {
                    Text(tr("Cancel", "रद्द करें"))
                }
            }
        )
    }

    if (showNewNoticeDialog) {
        PublishAnnouncementDialog(
            defaultBranchId = selectedBranchId,
            onDismiss = { showNewNoticeDialog = false },
            onPublish = { t, tHi, b, bHi, aud, br, urg, pin ->
                onPostAnnouncement(t, tHi, b, bHi, aud, br, urg, pin)
                showNewNoticeDialog = false
            }
        )
    }
}

@Composable
private fun PublishAnnouncementDialog(
    defaultBranchId: String,
    onDismiss: () -> Unit,
    onPublish: (
        title: String,
        titleHi: String,
        body: String,
        bodyHi: String,
        audience: AnnouncementAudience,
        branchId: String,
        urgent: Boolean,
        pinned: Boolean
    ) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var titleHi by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var bodyHi by remember { mutableStateOf("") }
    var audience by remember { mutableStateOf(AnnouncementAudience.ALL) }
    var urgent by remember { mutableStateOf(false) }
    var pinned by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Publish Notice", "नई सूचना प्रकाशित करें"), fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(tr("Title (English) *", "शीर्षक (English) *")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("notice_title_input")
                )
                OutlinedTextField(
                    value = titleHi,
                    onValueChange = { titleHi = it },
                    label = { Text(tr("Title (Hindi optional)", "शीर्षक (हिंदी - वैकल्पिक)")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text(tr("Notice Message (English) *", "संदेश (English) *")) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("notice_body_input")
                )
                OutlinedTextField(
                    value = bodyHi,
                    onValueChange = { bodyHi = it },
                    label = { Text(tr("Message (Hindi optional)", "संदेश (हिंदी - वैकल्पिक)")) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(tr("Audience", "किसके लिए"), style = MaterialTheme.typography.labelLarge)
                Column {
                    AnnouncementAudience.entries.forEach { aud ->
                        FilterChip(
                            selected = audience == aud,
                            onClick = { audience = aud },
                            label = { Text(tr(aud.labelEn, aud.labelHi)) }
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = urgent, onCheckedChange = { urgent = it })
                    Text(tr("Mark Urgent", "अत्यावश्यक"))
                    Spacer(Modifier.width(12.dp))
                    Checkbox(checked = pinned, onCheckedChange = { pinned = it })
                    Text(tr("Pin Top", "ऊपर पिन करें"))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onPublish(title, titleHi, body, bodyHi, audience, defaultBranchId, urgent, pinned)
                },
                enabled = title.trim().length >= 2 && body.trim().length >= 2,
                modifier = Modifier.testTag("publish_notice_button")
            ) {
                Text(tr("Publish", "प्रकाशित करें"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("Cancel", "रद्द करें"))
            }
        }
    )
}
