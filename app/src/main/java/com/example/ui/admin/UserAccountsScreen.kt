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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import com.example.core.UiState
import com.example.core.tr
import com.example.data.model.AccountClaim
import com.example.data.model.Branch
import com.example.data.model.School
import com.example.data.model.Student
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenBg

@Composable
fun UserAccountsScreen(
    school: School?,
    branches: List<Branch>,
    students: List<Student>,
    usersState: UiState<List<UserProfile>>,
    claimsState: UiState<List<AccountClaim>>,
    onIssueClaim: (
        schoolUserId: String,
        password: String,
        fullName: String,
        phone: String,
        role: UserRole,
        branchIds: List<String>,
        assignedWing: String,
        linkedStudentIds: List<String>,
        onSuccess: (String, String) -> Unit
    ) -> Unit,
    onToggleUserActive: (UserProfile, Boolean) -> Unit
) {
    val context = LocalContext.current
    val isHindi = LocalAppLanguage.current == "hi"
    val users = (usersState as? UiState.Success)?.data.orEmpty()
    val claims = (claimsState as? UiState.Success)?.data.orEmpty()
    val activeStudents = students.filter { !it.deleted }

    var showIssueDialog by remember { mutableStateOf(false) }
    var editingClaim by remember { mutableStateOf<AccountClaim?>(null) }
    var showCredentialsShareDialog by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    var filterTab by remember { mutableStateOf("CLAIMS") } // CLAIMS vs ACTIVE

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingClaim = null
                    showIssueDialog = true
                },
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary,
                modifier = Modifier.testTag("issue_account_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = tr("Issue User ID", "नया यूज़र आईडी बनाएं"))
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = filterTab == "CLAIMS",
                        onClick = { filterTab = "CLAIMS" },
                        label = { Text(tr("Issued IDs (${claims.size})", "जारी आईडी (${claims.size})")) }
                    )
                    FilterChip(
                        selected = filterTab == "ACTIVE",
                        onClick = { filterTab = "ACTIVE" },
                        label = { Text(tr("Active Logins (${users.size})", "सक्रिय लॉगिन (${users.size})")) }
                    )
                }
            }

            if (filterTab == "CLAIMS") {
                if (claims.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.Badge,
                            title = tr("No Issued IDs Yet", "अभी कोई यूज़र आईडी जारी नहीं हुई"),
                            subtitle = tr(
                                "Create a User ID and Password for Parents, Teachers, Wardens, Accountant, or Drivers and share directly on WhatsApp.",
                                "अभिभावक, शिक्षक, वार्डन, लेखाकार या ड्राइवर के लिए यूज़र आईडी और पासवर्ड बनाएं और WhatsApp पर भेजें।"
                            ),
                            actionLabel = tr("Issue First ID", "पहली आईडी बनाएं"),
                            onAction = {
                                editingClaim = null
                                showIssueDialog = true
                            }
                        )
                    }
                } else {
                    items(claims, key = { it.schoolUserId }) { claim ->
                        val isClaimed = claim.claimedByUid.isNotBlank()
                        val role = UserRole.fromRaw(claim.role)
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
                                            text = claim.schoolUserId,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = "${claim.fullName} • ${tr(role.labelEn, role.labelHi)}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                    Surface(
                                        color = if (isClaimed) SuccessGreenBg else MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = if (isClaimed) SuccessGreen else MaterialTheme.colorScheme.onSecondaryContainer,
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = if (isClaimed) Icons.Filled.CheckCircle else Icons.Filled.HourglassEmpty,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = if (isClaimed) tr("Claimed", "सक्रिय") else tr("Pending", "लंबित"),
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "${tr("Wing", "विंग")}: ${claim.assignedWing} • ${tr("Linked children", "जुड़े छात्र")}: ${claim.linkedStudentIds.size}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        onClick = {
                                            editingClaim = claim
                                            showIssueDialog = true
                                        }
                                    ) {
                                        Text(tr("Edit / Link Child / Reset Pass", "संपादित करें / पासवर्ड रीसेट"))
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                if (users.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.PersonOff,
                            title = tr("No Active Accounts", "कोई सक्रिय खाता नहीं"),
                            subtitle = tr("Once parents or staff verify their ID, they appear here.", "जब अभिभावक/स्टाफ लॉगिन करेंगे तो यहाँ दिखेंगे।")
                        )
                    }
                } else {
                    items(users, key = { it.id }) { user ->
                        val role = UserRole.fromRaw(user.role)
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${user.fullName} (${user.schoolUserId})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${tr(role.labelEn, role.labelHi)} • ${user.email.ifBlank { user.phone }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (user.linkedStudentIds.isNotEmpty()) {
                                        Text(
                                            text = tr("${user.linkedStudentIds.size} linked student(s)", "${user.linkedStudentIds.size} जुड़े छात्र"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                if (role != UserRole.OWNER) {
                                    Switch(
                                        checked = user.active,
                                        onCheckedChange = { checked -> onToggleUserActive(user, checked) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showIssueDialog) {
        IssueCredentialDialog(
            existingClaim = editingClaim,
            branches = branches,
            students = activeStudents,
            nextSuggestedIndex = claims.size + 1,
            onDismiss = { showIssueDialog = false },
            onSave = { id, pass, name, phone, role, branchIds, wing, studentIds ->
                onIssueClaim(id, pass, name, phone, role, branchIds, wing, studentIds) { issuedId, issuedPass ->
                    showIssueDialog = false
                    if (issuedPass.isNotBlank()) {
                        showCredentialsShareDialog = Triple(issuedId, issuedPass, phone)
                    }
                }
            }
        )
    }

    showCredentialsShareDialog?.let { (id, pass, phone) ->
        AlertDialog(
            onDismissRequest = { showCredentialsShareDialog = null },
            title = { Text(tr("Share Login Credentials", "लॉगिन विवरण भेजें")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("User ID: $id", "यूज़र आईडी: $id"), fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold)
                    Text(tr("Password: $pass", "पासवर्ड: $pass"), fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold)
                    Text(
                        text = tr(
                            "Send these login details directly to the parent/staff member via WhatsApp.",
                            "ये लॉगिन विवरण WhatsApp के माध्यम से सीधे भेजें।"
                        ),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val schoolName = school?.name ?: "VidyaSetu School"
                        val apkLink = school?.githubReleaseUrl.orEmpty()
                        val msg = if (isHindi) {
                            "नमस्ते! $schoolName के VidyaSetu ऐप में लॉगिन विवरण:\nयूज़र आईडी: $id\nपासवर्ड: $pass\n" +
                                (if (apkLink.isNotBlank()) "ऐप डाउनलोड लिंक: $apkLink\n" else "") +
                                "कृपया Google से साइन-इन करने के बाद ऊपर दिए गए आईडी और पासवर्ड दर्ज करें।"
                        } else {
                            "Hello! Your $schoolName VidyaSetu App login:\nUser ID: $id\nPassword: $pass\n" +
                                (if (apkLink.isNotBlank()) "App Download: $apkLink\n" else "") +
                                "Sign in with Google, then enter this User ID and Password."
                        }
                        ExternalActions.shareViaWhatsApp(context, phone, msg)
                        showCredentialsShareDialog = null
                    }
                ) {
                    Icon(Icons.Filled.Chat, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("Share on WhatsApp", "WhatsApp पर भेजें"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCredentialsShareDialog = null }) {
                    Text(tr("Done", "हो गया"))
                }
            }
        )
    }
}

@Composable
private fun IssueCredentialDialog(
    existingClaim: AccountClaim?,
    branches: List<Branch>,
    students: List<Student>,
    nextSuggestedIndex: Int,
    onDismiss: () -> Unit,
    onSave: (
        schoolUserId: String,
        password: String,
        fullName: String,
        phone: String,
        role: UserRole,
        branchIds: List<String>,
        assignedWing: String,
        linkedStudentIds: List<String>
    ) -> Unit
) {
    var role by remember { mutableStateOf(UserRole.fromRaw(existingClaim?.role ?: UserRole.PARENT.name)) }
    var userId by remember {
        mutableStateOf(
            existingClaim?.schoolUserId ?: "PAR-2026-${nextSuggestedIndex.toString().padStart(3, '0')}"
        )
    }
    var password by remember { mutableStateOf(if (existingClaim == null) "School@${100 + nextSuggestedIndex}" else "") }
    var fullName by remember { mutableStateOf(existingClaim?.fullName ?: "") }
    var phone by remember { mutableStateOf(existingClaim?.phone ?: "") }
    var assignedWing by remember { mutableStateOf(existingClaim?.assignedWing ?: "ALL") }
    var studentFilter by remember { mutableStateOf("") }
    val selectedStudentIds = remember {
        mutableStateListOf<String>().apply {
            addAll(existingClaim?.linkedStudentIds.orEmpty())
        }
    }

    val assignableRoles = UserRole.entries.filter { it != UserRole.OWNER }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (existingClaim == null) tr("Issue User ID & Password", "नया यूज़र आईडी व पासवर्ड")
                else tr("Update Account & Links", "खाता और लिंक अपडेट करें")
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(tr("Role", "भूमिका"), style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(assignableRoles) { r ->
                        FilterChip(
                            selected = role == r,
                            onClick = {
                                role = r
                                if (existingClaim == null) {
                                    val prefix = when (r) {
                                        UserRole.PARENT -> "PAR"
                                        UserRole.TEACHER -> "TCH"
                                        UserRole.WARDEN -> "WRD"
                                        UserRole.ACCOUNTANT -> "ACC"
                                        UserRole.PRINCIPAL -> "PRN"
                                        UserRole.RECEPTIONIST -> "RCP"
                                        UserRole.DRIVER -> "DRV"
                                        UserRole.OWNER -> "OWN"
                                    }
                                    userId = "$prefix-2026-${nextSuggestedIndex.toString().padStart(3, '0')}"
                                }
                            },
                            label = { Text(tr(r.labelEn, r.labelHi), style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                OutlinedTextField(
                    value = userId,
                    onValueChange = { if (existingClaim == null) userId = it.uppercase() },
                    enabled = existingClaim == null,
                    label = { Text(tr("School User ID *", "स्कूल यूज़र आईडी *")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("issue_user_id_input")
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = {
                        Text(
                            if (existingClaim == null) tr("Password * (min 4 chars)", "पासवर्ड * (कम से कम 4 अक्षर)")
                            else tr("New Password (leave blank to keep)", "नया पासवर्ड (खाली छोड़ें यदि न बदलना हो)")
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("issue_password_input")
                )

                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text(tr("Full Name *", "पूरा नाम *")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("issue_name_input")
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(tr("WhatsApp / Mobile", "WhatsApp / मोबाइल")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(tr("Wing Scope", "विंग सीमा"), style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("ALL" to tr("Both", "दोनों"), "HOSTEL" to "ICSE Hostel", "DAY_SCHOLAR" to "CBSE Day").forEach { (w, lbl) ->
                        FilterChip(
                            selected = assignedWing == w,
                            onClick = { assignedWing = w },
                            label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                if (role == UserRole.PARENT) {
                    Text(
                        text = tr(
                            "Link Child(ren) (${selectedStudentIds.size} selected)",
                            "बच्चे लिंक करें (${selectedStudentIds.size} चयनित)"
                        ),
                        style = MaterialTheme.typography.labelLarge
                    )
                    OutlinedTextField(
                        value = studentFilter,
                        onValueChange = { studentFilter = it },
                        placeholder = { Text(tr("Filter students...", "छात्र खोजें...")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    val matchingStudents = students.filter {
                        studentFilter.isBlank() ||
                            it.fullName.contains(studentFilter, ignoreCase = true) ||
                            it.admissionNo.contains(studentFilter, ignoreCase = true)
                    }.take(12)

                    if (matchingStudents.isEmpty()) {
                        Text(
                            text = tr("Enroll students first to link them here.", "यहाँ लिंक करने के लिए पहले छात्र जोड़ें।"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        matchingStudents.forEach { stu ->
                            val checked = stu.id in selectedStudentIds
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isChecked ->
                                        if (isChecked && stu.id !in selectedStudentIds) {
                                            selectedStudentIds.add(stu.id)
                                        } else {
                                            selectedStudentIds.remove(stu.id)
                                        }
                                    }
                                )
                                Column {
                                    Text(stu.fullName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text(
                                        "${stu.admissionNo} • ${stu.board} ${stu.className}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            val passwordValid = if (existingClaim == null) password.trim().length >= 4
            else (password.isBlank() || password.trim().length >= 4)
            Button(
                onClick = {
                    val branchIds = branches.map { it.id }.ifEmpty { listOf("branch_main") }
                    onSave(
                        userId.trim().uppercase(),
                        password.trim(),
                        fullName.trim(),
                        phone.trim(),
                        role,
                        branchIds,
                        assignedWing,
                        if (role == UserRole.PARENT) selectedStudentIds.toList() else emptyList()
                    )
                },
                enabled = userId.trim().length >= 3 && fullName.trim().length >= 2 && passwordValid,
                modifier = Modifier.testTag("save_issued_claim_button")
            ) {
                Text(tr("Save & Issue", "सहेजें"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("Cancel", "रद्द करें"))
            }
        }
    )
}
