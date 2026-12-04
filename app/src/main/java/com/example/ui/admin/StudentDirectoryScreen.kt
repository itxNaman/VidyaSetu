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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import com.example.core.ExternalActions
import com.example.core.LocalAppLanguage
import com.example.core.UiState
import com.example.core.tr
import com.example.data.local.PendingSyncActionEntity
import com.example.data.model.AcademicClass
import com.example.data.model.AppModulePermission
import com.example.data.model.SchoolWing
import com.example.data.model.Student
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.OfflineSyncBanner
import com.example.ui.components.WingBadge

@Composable
fun StudentDirectoryScreen(
    allowedModules: Set<String>,
    studentsState: UiState<List<Student>>,
    cachedStudents: List<Student>,
    classes: List<AcademicClass>,
    pendingActions: List<PendingSyncActionEntity>,
    selectedBranchId: String,
    selectedWingFilter: String,
    openAddDialogTrigger: Boolean,
    openCsvDialogTrigger: Boolean,
    onConsumeTriggers: () -> Unit,
    onSelectWing: (String) -> Unit,
    onSyncNow: () -> Unit,
    onSaveStudent: (Student, Boolean) -> Unit,
    onArchiveOrRestore: (Student, Boolean) -> Unit,
    onImportCsv: (List<Student>) -> Unit
) {
    val context = LocalContext.current
    val isHindi = LocalAppLanguage.current == "hi"
    val canEdit = AppModulePermission.STUDENTS_EDIT.name in allowedModules
    val canImport = AppModulePermission.EXCEL_IMPORT.name in allowedModules
    val canRestore = AppModulePermission.AUDIT_VIEW.name in allowedModules

    var searchQuery by remember { mutableStateOf("") }
    var showArchived by remember { mutableStateOf(false) }
    var editingStudent by remember { mutableStateOf<Student?>(null) }
    var showFormDialog by remember(openAddDialogTrigger) { mutableStateOf(openAddDialogTrigger) }
    var showCsvDialog by remember(openCsvDialogTrigger) { mutableStateOf(openCsvDialogTrigger) }

    if (openAddDialogTrigger || openCsvDialogTrigger) {
        onConsumeTriggers()
    }

    val sourceList = (studentsState as? UiState.Success)?.data ?: cachedStudents
    val filtered = remember(sourceList, searchQuery, selectedBranchId, selectedWingFilter, showArchived) {
        sourceList.filter { s ->
            val matchesTrash = if (showArchived) s.deleted else !s.deleted
            val matchesBranch = selectedBranchId == "ALL" || s.branchId == selectedBranchId
            val matchesWing = selectedWingFilter == "ALL" || s.wing == selectedWingFilter
            val q = searchQuery.trim().lowercase()
            val matchesSearch = q.isEmpty() ||
                s.fullName.lowercase().contains(q) ||
                s.admissionNo.lowercase().contains(q) ||
                s.parentName.lowercase().contains(q) ||
                s.parentPhone.contains(q) ||
                s.className.lowercase().contains(q)
            matchesTrash && matchesBranch && matchesWing && matchesSearch
        }
    }

    Scaffold(
        floatingActionButton = {
            if (canEdit && !showArchived) {
                FloatingActionButton(
                    onClick = {
                        editingStudent = null
                        showFormDialog = true
                    },
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary,
                    modifier = Modifier.testTag("add_student_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = tr("Enroll Student", "नया छात्र जोड़ें"))
                }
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
                OfflineSyncBanner(pendingCount = pendingActions.size, onSyncNow = onSyncNow)
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(tr("Search name, adm no, phone...", "नाम, प्रवेश नं., फ़ोन खोजें...")) },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("student_search_input")
                    )
                    if (canImport) {
                        IconButton(
                            onClick = { showCsvDialog = true },
                            modifier = Modifier.testTag("open_csv_import_button")
                        ) {
                            Icon(Icons.Filled.UploadFile, contentDescription = tr("Import CSV", "CSV इम्पोर्ट"))
                        }
                    }
                }
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = !showArchived && selectedWingFilter == "ALL",
                            onClick = {
                                showArchived = false
                                onSelectWing("ALL")
                            },
                            label = { Text(tr("All Active", "सभी सक्रिय")) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = !showArchived && selectedWingFilter == SchoolWing.HOSTEL.name,
                            onClick = {
                                showArchived = false
                                onSelectWing(SchoolWing.HOSTEL.name)
                            },
                            label = { Text(tr("ICSE Hostel", "ICSE हॉस्टल")) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = !showArchived && selectedWingFilter == SchoolWing.DAY_SCHOLAR.name,
                            onClick = {
                                showArchived = false
                                onSelectWing(SchoolWing.DAY_SCHOLAR.name)
                            },
                            label = { Text(tr("CBSE Day", "CBSE डे")) }
                        )
                    }
                    if (canRestore) {
                        item {
                            FilterChip(
                                selected = showArchived,
                                onClick = { showArchived = !showArchived },
                                label = { Text(tr("Archived / Trash", "संग्रहीत / ट्रैश")) }
                            )
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.Search,
                        title = if (showArchived) tr("Trash is Empty", "ट्रैश खाली है")
                        else tr("No Students Found", "कोई छात्र नहीं मिला"),
                        subtitle = tr(
                            "Tap + to enroll a student in ICSE Hostel or CBSE Day Scholar wing, or bulk import via CSV.",
                            "ICSE हॉस्टल या CBSE डे-स्कॉलर में छात्र जोड़ने के लिए + दबाएं या CSV से इम्पोर्ट करें।"
                        ),
                        actionLabel = if (canEdit && !showArchived) tr("Enroll Student", "नया छात्र जोड़ें") else null,
                        onAction = if (canEdit && !showArchived) {
                            {
                                editingStudent = null
                                showFormDialog = true
                            }
                        } else null
                    )
                }
            } else {
                items(filtered, key = { it.id }) { student ->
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
                                        text = student.fullName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${student.admissionNo} • ${student.className} (${student.section})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                WingBadge(wing = student.wing)
                            }

                            Spacer(Modifier.height(8.dp))

                            val tagLine = if (student.wing == SchoolWing.HOSTEL.name) {
                                student.hostelRoomTag.ifBlank { tr("Hostel room unassigned", "कमरा आवंटित नहीं") }
                            } else {
                                student.transportRouteTag.ifBlank { tr("Self / Parent drop", "स्वयं आना-जाना") }
                            }
                            Text(
                                text = "${tr("Guardian", "अभिभावक")}: ${student.parentName} (${student.parentPhone})",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = tagLine + if (student.bloodGroup.isNotBlank()) " • ${student.bloodGroup}" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (student.allergies.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Filled.Warning, null, Modifier.size(14.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "${tr("Allergy", "एलर्जी")}: ${student.allergies}",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(
                                    onClick = {
                                        val msg = if (isHindi) {
                                            "नमस्ते ${student.parentName} जी, ${student.fullName} (${student.className}) के संबंध में स्कूल कार्यालय से संदेश।"
                                        } else {
                                            "Hello ${student.parentName}, update from school regarding ${student.fullName} (${student.className})."
                                        }
                                        ExternalActions.shareViaWhatsApp(context, student.parentPhone, msg)
                                    }
                                ) {
                                    Icon(Icons.Filled.Chat, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("WhatsApp")
                                }
                                if (canEdit && !student.deleted) {
                                    IconButton(
                                        onClick = {
                                            editingStudent = student
                                            showFormDialog = true
                                        }
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = tr("Edit", "संपादित करें"))
                                    }
                                    IconButton(onClick = { onArchiveOrRestore(student, true) }) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = tr("Archive", "संग्रहीत करें"))
                                    }
                                } else if (canRestore && student.deleted) {
                                    TextButton(onClick = { onArchiveOrRestore(student, false) }) {
                                        Icon(Icons.Filled.Restore, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(tr("Restore", "रीस्टोर करें"))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFormDialog) {
        StudentFormDialog(
            initialStudent = editingStudent,
            classes = classes,
            defaultBranchId = if (selectedBranchId == "ALL") "branch_main" else selectedBranchId,
            onDismiss = { showFormDialog = false },
            onSave = { student, queueOffline ->
                onSaveStudent(student, queueOffline)
                showFormDialog = false
            }
        )
    }

    if (showCsvDialog) {
        CsvImportDialog(
            branchId = if (selectedBranchId == "ALL") "branch_main" else selectedBranchId,
            onDismiss = { showCsvDialog = false },
            onImport = { list ->
                onImportCsv(list)
                showCsvDialog = false
            }
        )
    }
}
