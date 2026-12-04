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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.tr
import com.example.data.model.AcademicClass
import com.example.data.model.AppModulePermission
import com.example.data.model.AuditLog
import com.example.data.model.Branch
import com.example.data.model.RolePermission
import com.example.data.model.School
import com.example.data.model.SchoolWing
import com.example.data.model.UserRole
import com.example.ui.components.WingBadge

@Composable
fun SchoolSetupScreen(
    allowedModules: Set<String>,
    school: School?,
    branches: List<Branch>,
    classes: List<AcademicClass>,
    rolePermissions: List<RolePermission>,
    auditLogs: List<AuditLog>,
    onUpdateSchool: (
        name: String,
        hindiName: String,
        phone: String,
        upiId: String,
        address: String,
        academicYear: String,
        githubReleaseUrl: String,
        latestApkVersionCode: Long,
        latestApkVersionName: String
    ) -> Unit,
    onCreateBranch: (name: String, code: String, city: String, phone: String) -> Unit,
    onUpsertClass: (
        existingId: String?,
        branchId: String,
        wing: SchoolWing,
        className: String,
        sortOrder: Long,
        sectionsCsv: String,
        academicYear: String
    ) -> Unit,
    onUpdateRolePermission: (RolePermission, List<String>) -> Unit,
    onReseedDefaults: () -> Unit
) {
    var activeTab by remember { mutableStateOf("SCHOOL") } // SCHOOL, CLASSES, RBAC, AUDIT
    var showBranchDialog by remember { mutableStateOf(false) }
    var editingClass by remember { mutableStateOf<AcademicClass?>(null) }
    var showClassDialog by remember { mutableStateOf(false) }
    var editingRole by remember { mutableStateOf<RolePermission?>(null) }

    val canRbac = AppModulePermission.RBAC_EDIT.name in allowedModules
    val canAudit = AppModulePermission.AUDIT_VIEW.name in allowedModules

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = activeTab == "SCHOOL",
                        onClick = { activeTab = "SCHOOL" },
                        label = { Text(tr("School & Branches", "स्कूल व शाखाएं")) }
                    )
                }
                item {
                    FilterChip(
                        selected = activeTab == "CLASSES",
                        onClick = { activeTab = "CLASSES" },
                        label = { Text(tr("ICSE / CBSE Classes", "ICSE / CBSE कक्षाएं")) }
                    )
                }
                if (canRbac) {
                    item {
                        FilterChip(
                            selected = activeTab == "RBAC",
                            onClick = { activeTab = "RBAC" },
                            label = { Text(tr("Role Matrix", "भूमिका अनुमतियाँ")) }
                        )
                    }
                }
                if (canAudit) {
                    item {
                        FilterChip(
                            selected = activeTab == "AUDIT",
                            onClick = { activeTab = "AUDIT" },
                            label = { Text(tr("Audit Logs", "ऑडिट लॉग")) }
                        )
                    }
                }
            }
        }

        when (activeTab) {
            "SCHOOL" -> {
                item {
                    var name by remember(school) { mutableStateOf(school?.name ?: "VidyaSetu Public School") }
                    var hindiName by remember(school) { mutableStateOf(school?.hindiName ?: "विद्यासेतु पब्लिक स्कूल") }
                    var phone by remember(school) { mutableStateOf(school?.phone ?: "") }
                    var upiId by remember(school) { mutableStateOf(school?.upiId ?: "") }
                    var address by remember(school) { mutableStateOf(school?.address ?: "") }
                    var session by remember(school) { mutableStateOf(school?.activeAcademicYear ?: "2026-27") }
                    var githubUrl by remember(school) { mutableStateOf(school?.githubReleaseUrl ?: "") }
                    var verCode by remember(school) { mutableStateOf((school?.latestApkVersionCode ?: 1L).toString()) }
                    var verName by remember(school) { mutableStateOf(school?.latestApkVersionName ?: "1.0.0") }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = tr("School Identity & GitHub Releases", "स्कूल पहचान व GitHub अपडेट"),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            OutlinedTextField(
                                value = name,
                                onValueChange = { name = it },
                                label = { Text(tr("School Name (English)", "स्कूल का नाम (अंग्रेजी)")) },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = hindiName,
                                onValueChange = { hindiName = it },
                                label = { Text(tr("School Name (Hindi)", "स्कूल का नाम (हिंदी)")) },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = phone,
                                    onValueChange = { phone = it },
                                    label = { Text(tr("Emergency Helpline", "आपातकालीन नंबर")) },
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = session,
                                    onValueChange = { session = it },
                                    label = { Text(tr("Academic Year", "सत्र")) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            OutlinedTextField(
                                value = upiId,
                                onValueChange = { upiId = it },
                                label = { Text(tr("School UPI ID (Zero-Fee)", "स्कूल UPI आईडी")) },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = address,
                                onValueChange = { address = it },
                                label = { Text(tr("Campus Address", "परिसर पता")) },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = githubUrl,
                                onValueChange = { githubUrl = it },
                                label = { Text(tr("GitHub Releases APK URL", "GitHub APK डाउनलोड लिंक")) },
                                placeholder = { Text("https://github.com/user/repo/releases/latest") },
                                supportingText = {
                                    Text(
                                        tr(
                                            "Push to GitHub → Actions builds APK → paste Releases/latest URL",
                                            "GitHub पर पुश करें → Actions से APK बनेगा → Releases लिंक यहाँ डालें"
                                        )
                                    )
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = verCode,
                                    onValueChange = { verCode = it.filter { ch -> ch.isDigit() } },
                                    label = { Text(tr("Latest APK Code", "नया वर्ज़न कोड")) },
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = verName,
                                    onValueChange = { verName = it },
                                    label = { Text(tr("Version Name", "वर्ज़न नाम")) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Button(
                                onClick = {
                                    onUpdateSchool(
                                        name, hindiName, phone, upiId, address, session,
                                        githubUrl, verCode.toLongOrNull() ?: 1L, verName
                                    )
                                },
                                enabled = name.trim().length >= 2,
                                modifier = Modifier.fillMaxWidth().testTag("save_school_profile_button")
                            ) {
                                Text(tr("Save School Profile", "स्कूल प्रोफ़ाइल सहेजें"))
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = tr("Branches (${branches.size})", "शाखाएं (${branches.size})"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedButton(onClick = { showBranchDialog = true }) {
                            Icon(Icons.Filled.Add, null)
                            Spacer(Modifier.width(4.dp))
                            Text(tr("Add Branch", "शाखा जोड़ें"))
                        }
                    }
                }

                items(branches, key = { it.id }) { branch ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                            Text("${branch.name} (${branch.code})", fontWeight = FontWeight.Bold)
                            Text(
                                text = "${branch.city} • Hostel: ${branch.hostelBoard} • Day: ${branch.dayBoard}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            "CLASSES" -> {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                editingClass = null
                                showClassDialog = true
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Add, null)
                            Spacer(Modifier.width(6.dp))
                            Text(tr("Add Class", "कक्षा जोड़ें"))
                        }
                        OutlinedButton(
                            onClick = onReseedDefaults,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(tr("Seed Nursery–8", "नर्सरी–8 भरें"))
                        }
                    }
                }

                items(classes, key = { it.id }) { cls ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(cls.className, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    WingBadge(wing = cls.wing)
                                }
                                Text(
                                    text = "${tr("Sections", "सेक्शन")}: ${cls.sections.joinToString(", ")} • ${cls.academicYear}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = {
                                editingClass = cls
                                showClassDialog = true
                            }) {
                                Icon(Icons.Filled.Edit, contentDescription = tr("Edit Class", "कक्षा संपादित करें"))
                            }
                        }
                    }
                }
            }

            "RBAC" -> {
                items(rolePermissions, key = { it.roleName }) { rp ->
                    val role = UserRole.fromRaw(rp.roleName)
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tr(role.labelEn, role.labelHi), fontWeight = FontWeight.Bold)
                                Text(
                                    text = if (rp.allowedModules.isEmpty()) tr("Parent Portal Only", "केवल अभिभावक पोर्टल")
                                    else rp.allowedModules.joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (role != UserRole.OWNER && role != UserRole.PARENT) {
                                OutlinedButton(onClick = { editingRole = rp }) {
                                    Text(tr("Edit", "बदलें"))
                                }
                            }
                        }
                    }
                }
            }

            "AUDIT" -> {
                items(auditLogs, key = { it.id }) { log ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        log.action,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    "${log.actorName} (${log.actorRole})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(log.summary, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }

    if (showBranchDialog) {
        var bName by remember { mutableStateOf("") }
        var bCode by remember { mutableStateOf("") }
        var bCity by remember { mutableStateOf("") }
        var bPhone by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showBranchDialog = false },
            title = { Text(tr("Add Campus Branch", "नई शाखा जोड़ें")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = bName, onValueChange = { bName = it }, label = { Text(tr("Branch Name", "शाखा नाम")) })
                    OutlinedTextField(value = bCode, onValueChange = { bCode = it.uppercase() }, label = { Text(tr("Branch Code", "कोड")) })
                    OutlinedTextField(value = bCity, onValueChange = { bCity = it }, label = { Text(tr("City", "शहर")) })
                    OutlinedTextField(value = bPhone, onValueChange = { bPhone = it }, label = { Text(tr("Phone", "फ़ोन")) })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateBranch(bName, bCode, bCity, bPhone)
                        showBranchDialog = false
                    },
                    enabled = bName.trim().length >= 2 && bCode.trim().length >= 2
                ) { Text(tr("Create", "जोड़ें")) }
            },
            dismissButton = { TextButton(onClick = { showBranchDialog = false }) { Text(tr("Cancel", "रद्द करें")) } }
        )
    }

    if (showClassDialog) {
        var wing by remember { mutableStateOf(SchoolWing.fromRaw(editingClass?.wing)) }
        var cName by remember { mutableStateOf(editingClass?.className ?: "") }
        var sortOrd by remember { mutableStateOf((editingClass?.sortOrder ?: 0L).toString()) }
        var sectionsCsv by remember { mutableStateOf(editingClass?.sections?.joinToString(",") ?: "A,B") }
        AlertDialog(
            onDismissRequest = { showClassDialog = false },
            title = { Text(if (editingClass == null) tr("Add Class", "कक्षा जोड़ें") else tr("Edit Class", "कक्षा संपादित करें")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (editingClass == null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = wing == SchoolWing.HOSTEL, onClick = { wing = SchoolWing.HOSTEL }, label = { Text("ICSE Hostel") })
                            FilterChip(selected = wing == SchoolWing.DAY_SCHOLAR, onClick = { wing = SchoolWing.DAY_SCHOLAR }, label = { Text("CBSE Day") })
                        }
                    }
                    OutlinedTextField(value = cName, onValueChange = { cName = it }, label = { Text(tr("Class Name (e.g. Class 6)", "कक्षा नाम")) })
                    OutlinedTextField(value = sectionsCsv, onValueChange = { sectionsCsv = it }, label = { Text(tr("Sections (e.g. A,B)", "सेक्शन")) })
                    OutlinedTextField(value = sortOrd, onValueChange = { sortOrd = it.filter { c -> c.isDigit() } }, label = { Text(tr("Order (0–20)", "क्रम")) })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpsertClass(
                            editingClass?.id?.ifBlank { null },
                            branches.firstOrNull()?.id ?: "branch_main",
                            wing,
                            cName,
                            sortOrd.toLongOrNull() ?: 0L,
                            sectionsCsv,
                            school?.activeAcademicYear ?: "2026-27"
                        )
                        showClassDialog = false
                    },
                    enabled = cName.trim().isNotEmpty()
                ) { Text(tr("Save", "सहेजें")) }
            },
            dismissButton = { TextButton(onClick = { showClassDialog = false }) { Text(tr("Cancel", "रद्द करें")) } }
        )
    }

    editingRole?.let { rp ->
        val checkedModules = remember(rp) {
            mutableStateListOf<String>().apply { addAll(rp.allowedModules) }
        }
        AlertDialog(
            onDismissRequest = { editingRole = null },
            title = { Text("${tr("Permissions", "अनुमतियाँ")}: ${rp.roleName}") },
            text = {
                Column {
                    AppModulePermission.entries.forEach { perm ->
                        val isChecked = perm.name in checkedModules
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { c ->
                                    if (c && perm.name !in checkedModules) checkedModules.add(perm.name)
                                    else checkedModules.remove(perm.name)
                                }
                            )
                            Text(tr(perm.labelEn, perm.labelHi), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateRolePermission(rp, checkedModules.toList())
                    editingRole = null
                }) { Text(tr("Save", "सहेजें")) }
            },
            dismissButton = { TextButton(onClick = { editingRole = null }) { Text(tr("Cancel", "रद्द करें")) } }
        )
    }
}
