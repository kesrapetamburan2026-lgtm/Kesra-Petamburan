package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CsvAndGeoUtils
import com.example.data.Personnel
import com.example.data.PersonnelFilterState
import com.example.data.PersonnelViewMode
import com.example.data.PetamburanConstants
import com.example.data.WarningLevel
import com.example.data.WorkZone
import com.example.data.ZoneRosterImportRow
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.MetricKpiCard
import com.example.ui.components.PersonnelAvatar
import com.example.ui.components.StatusPillBadge
import com.example.ui.components.WarningBadge
import com.example.ui.theme.LocalPpsuStatusColors
import com.example.ui.theme.MonoFontFamily

@Composable
fun PersonnelScreen(
    allPersonnel: List<Personnel>,
    filteredPersonnel: List<Personnel>,
    filterState: PersonnelFilterState,
    selectedIds: Set<String>,
    duplicateOrdinals: Map<String, Int>,
    activeWarningsByPerson: Map<String, WarningLevel>,
    zones: List<WorkZone>,
    onSearchChange: (String) -> Unit,
    onZoneFilterChange: (String) -> Unit,
    onGenderFilterChange: (String) -> Unit,
    onCategoryFilterChange: (String) -> Unit,
    onViewModeChange: (PersonnelViewMode) -> Unit,
    onToggleSelect: (String) -> Unit,
    onDeleteSelected: () -> Unit,
    onSavePersonnel: (Personnel, () -> Unit) -> Unit,
    onDeletePersonnel: (Personnel) -> Unit,
    onIssueWarning: (Personnel, WarningLevel, String, String, String, String, () -> Unit) -> Unit,
    onImportZoneRoster: (List<ZoneRosterImportRow>, () -> Unit) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val statusColors = LocalPpsuStatusColors.current

    var editingPersonnel by remember { mutableStateOf<Personnel?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var detailPersonnel by remember { mutableStateOf<Personnel?>(null) }
    var warningTarget by remember { mutableStateOf<Personnel?>(null) }
    var deleteConfirmTarget by remember { mutableStateOf<Personnel?>(null) }
    var rosterPreview by remember { mutableStateOf<List<ZoneRosterImportRow>?>(null) }

    val zoneOptions = remember(zones) {
        val base = zones.map { it.code }.ifEmpty { PetamburanConstants.DEFAULT_ZONES.map { it.first } }
        (listOf("Belum Ditentukan") + base).distinct()
    }

    // Export Biodata CSV launcher (UTF-8 BOM Excel-compatible)
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            try {
                val csv = CsvAndGeoUtils.exportPersonnelBiodataCsv(allPersonnel)
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(csv.toByteArray(Charsets.UTF_8))
                }
                onNotify("Biodata ${allPersonnel.size} personil berhasil diekspor ke CSV/Excel.")
            } catch (e: Exception) {
                onNotify("Gagal mengekspor CSV: ${e.localizedMessage}")
            }
        }
    }

    // Import Schedule Zone Roster CSV launcher
    val importRosterLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                val parsed = CsvAndGeoUtils.parseZoneRosterCsv(text, allPersonnel)
                if (parsed.isEmpty()) {
                    onNotify("Tidak ditemukan baris valid pada file jadwal zona.")
                } else {
                    rosterPreview = parsed
                }
            } catch (e: Exception) {
                onNotify("Gagal membaca file jadwal zona: ${e.localizedMessage}")
            }
        }
    }

    val totalMale = allPersonnel.count { it.gender == "Laki-laki" }
    val totalFemale = allPersonnel.count { it.gender == "Perempuan" }
    val completeBio = allPersonnel.count { it.hasCompleteBiodata() }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // KPI Summary Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricKpiCard(
                    title = "Terdaftar",
                    value = "${allPersonnel.size} Org",
                    subtitle = "$totalMale L • $totalFemale P",
                    icon = Icons.Default.Groups,
                    iconBg = MaterialTheme.colorScheme.primaryContainer,
                    iconTint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                MetricKpiCard(
                    title = "KTP & BPJS",
                    value = "$completeBio/${allPersonnel.size}",
                    subtitle = "Tampil: ${filteredPersonnel.size} org",
                    icon = Icons.Default.Badge,
                    iconBg = statusColors.successBg,
                    iconTint = statusColors.success,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Action Toolbar (View Toggle, Add, Import Roster, Export Excel, Batch Delete)
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, statusColors.cardBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { showAddDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("add_personnel_button")
                        ) {
                            Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Tambah Personil", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }

                        // View Mode Toggle
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(modifier = Modifier.padding(2.dp)) {
                                IconButton(
                                    onClick = { onViewModeChange(PersonnelViewMode.BIODATA_CARDS) },
                                    modifier = Modifier.testTag("view_mode_cards")
                                ) {
                                    Icon(
                                        Icons.Default.GridView,
                                        contentDescription = "Tampilan Kartu Biodata",
                                        tint = if (filterState.viewMode == PersonnelViewMode.BIODATA_CARDS) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                                IconButton(
                                    onClick = { onViewModeChange(PersonnelViewMode.COMPACT_LIST) },
                                    modifier = Modifier.testTag("view_mode_table")
                                ) {
                                    Icon(
                                        Icons.Default.ViewList,
                                        contentDescription = "Tampilan Tabel Ringkas",
                                        tint = if (filterState.viewMode == PersonnelViewMode.COMPACT_LIST) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                exportLauncher.launch("biodata_ppsu_petamburan_${CsvAndGeoUtils.todayIso()}.csv")
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("export_biodata_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export Excel (CSV)")
                        }
                        OutlinedButton(
                            onClick = {
                                importRosterLauncher.launch(arrayOf("text/*", "text/csv", "application/csv", "*/*"))
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("import_zone_roster_button")
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Impor Jadwal Zona")
                        }
                        if (selectedIds.isNotEmpty()) {
                            Button(
                                onClick = onDeleteSelected,
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("delete_selected_personnel_button")
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Hapus (${selectedIds.size})")
                            }
                        }
                    }

                    // Search Bar
                    OutlinedTextField(
                        value = filterState.query,
                        onValueChange = onSearchChange,
                        placeholder = { Text("Cari nama, ID PJLP, PIN, NIK, KK, BPJS, alamat...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (filterState.query.isNotEmpty()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(Icons.Default.Close, contentDescription = "Bersihkan pencarian")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("personnel_search_input")
                    )

                    // Category & Gender Filter Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.FilterList,
                            contentDescription = "Filter",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        listOf("ALL" to "Semua Kategori", "PPSU" to "PPSU", "PPPK PW" to "PPPK PW").forEach { (key, label) ->
                            FilterChip(
                                selected = filterState.category == key,
                                onClick = { onCategoryFilterChange(key) },
                                label = { Text(label) }
                            )
                        }
                        listOf("ALL" to "Semua Gender", "Laki-laki" to "Laki-laki", "Perempuan" to "Perempuan").forEach { (key, label) ->
                            FilterChip(
                                selected = filterState.gender == key,
                                onClick = { onGenderFilterChange(key) },
                                label = { Text(label) }
                            )
                        }
                    }

                    // Zone Filter Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = filterState.zone == "ALL",
                            onClick = { onZoneFilterChange("ALL") },
                            label = { Text("Semua Zona") }
                        )
                        zoneOptions.forEach { z ->
                            FilterChip(
                                selected = filterState.zone == z,
                                onClick = { onZoneFilterChange(z) },
                                label = { Text(z) }
                            )
                        }
                    }
                }
            }
        }

        // Empty State or Personnel Items
        if (filteredPersonnel.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Default.Groups,
                    title = if (allPersonnel.isEmpty()) "Belum Ada Data Personil" else "Tidak Ada Hasil yang Cocok",
                    description = if (allPersonnel.isEmpty()) {
                        "Tambahkan data personil PPSU / PPPK PW Kelurahan Petamburan lengkap dengan KTP, KK, BPJS, dan zona penugasan."
                    } else {
                        "Ubah kata kunci pencarian atau reset filter zona/kategori di atas."
                    },
                    actionLabel = if (allPersonnel.isEmpty()) "Tambah Personil Pertama" else null,
                    onAction = if (allPersonnel.isEmpty()) ({ showAddDialog = true }) else null
                )
            }
        } else {
            itemsIndexed(filteredPersonnel, key = { _, p -> p.id }) { idx, person ->
                val dupNo = duplicateOrdinals[person.id]
                val spLevel = activeWarningsByPerson[person.id]
                val isSelected = person.id in selectedIds
                if (filterState.viewMode == PersonnelViewMode.BIODATA_CARDS) {
                    PersonnelBiodataCard(
                        index = idx + 1,
                        personnel = person,
                        duplicateNo = dupNo,
                        activeWarning = spLevel,
                        checked = isSelected,
                        onToggleChecked = { onToggleSelect(person.id) },
                        onOpenDetail = { detailPersonnel = person },
                        onEdit = { editingPersonnel = person },
                        onIssueSp = { warningTarget = person },
                        onDelete = { deleteConfirmTarget = person }
                    )
                } else {
                    PersonnelCompactRowCard(
                        index = idx + 1,
                        personnel = person,
                        duplicateNo = dupNo,
                        activeWarning = spLevel,
                        checked = isSelected,
                        onToggleChecked = { onToggleSelect(person.id) },
                        onOpenDetail = { detailPersonnel = person },
                        onEdit = { editingPersonnel = person },
                        onIssueSp = { warningTarget = person },
                        onDelete = { deleteConfirmTarget = person }
                    )
                }
            }
        }
    }

    // Add Personnel Modal
    if (showAddDialog) {
        val nextCode = remember(allPersonnel) { CsvAndGeoUtils.generateNextPjlpCode(allPersonnel) }
        PersonnelFormDialog(
            title = "Tambah Personil PJLP & Biodata",
            initial = Personnel(
                pjlpCode = nextCode,
                contractStartDate = "${CsvAndGeoUtils.todayIso().take(4)}-01-01",
                contractEndDate = "${CsvAndGeoUtils.todayIso().take(4)}-12-31"
            ),
            zoneOptions = zoneOptions,
            onDismiss = { showAddDialog = false },
            onSave = { updated ->
                onSavePersonnel(updated) { showAddDialog = false }
            }
        )
    }

    // Edit Personnel Modal
    editingPersonnel?.let { target ->
        PersonnelFormDialog(
            title = "Edit Biodata — ${target.name}",
            initial = target,
            zoneOptions = zoneOptions,
            onDismiss = { editingPersonnel = null },
            onSave = { updated ->
                onSavePersonnel(updated) { editingPersonnel = null }
            }
        )
    }

    // Full Biodata Detail Modal
    detailPersonnel?.let { target ->
        PersonnelDetailDialog(
            personnel = target,
            activeWarning = activeWarningsByPerson[target.id],
            onDismiss = { detailPersonnel = null },
            onEdit = {
                detailPersonnel = null
                editingPersonnel = target
            },
            onIssueSp = {
                detailPersonnel = null
                warningTarget = target
            }
        )
    }

    // Issue SP Quick Modal
    warningTarget?.let { target ->
        IssueWarningDialog(
            personnelList = listOf(target),
            preselected = target,
            onDismiss = { warningTarget = null },
            onSubmit = { person, level, category, desc, issued, validUntil ->
                onIssueWarning(person, level, category, desc, issued, validUntil) {
                    warningTarget = null
                }
            }
        )
    }

    // Delete Confirmation
    deleteConfirmTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteConfirmTarget = null },
            title = { Text("Hapus Personil?") },
            text = { Text("Yakin ingin menghapus ${target.name} (${target.pjlpCode}) dari daftar personil?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePersonnel(target)
                        deleteConfirmTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmTarget = null }) { Text("Batal") }
            }
        )
    }

    // Zone Roster CSV Import Preview
    rosterPreview?.let { rows ->
        AlertDialog(
            onDismissRequest = { rosterPreview = null },
            title = { Text("Pratinjau Impor Jadwal Zona (${rows.size} Baris)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Baris yang cocok akan memperbarui zona & shift personil. Nama baru akan ditambahkan otomatis.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    rows.take(6).forEach { r ->
                        Text(
                            text = "• ${r.name} → ${r.zone} (${r.shift})",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    if (rows.size > 6) {
                        Text(
                            text = "...dan ${rows.size - 6} baris lainnya",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onImportZoneRoster(rows) { rosterPreview = null }
                }) {
                    Text("Simpan ke Cloud")
                }
            },
            dismissButton = {
                TextButton(onClick = { rosterPreview = null }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun PersonnelBiodataCard(
    index: Int,
    personnel: Personnel,
    duplicateNo: Int?,
    activeWarning: WarningLevel?,
    checked: Boolean,
    onToggleChecked: () -> Unit,
    onOpenDetail: () -> Unit,
    onEdit: () -> Unit,
    onIssueSp: () -> Unit,
    onDelete: () -> Unit
) {
    val statusColors = LocalPpsuStatusColors.current
    val tenure = remember(personnel.contractEndDate) { CsvAndGeoUtils.calculateContractTenure(personnel) }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, statusColors.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("personnel_card_${personnel.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Checkbox(
                    checked = checked,
                    onCheckedChange = { onToggleChecked() },
                    modifier = Modifier.size(28.dp)
                )
                PersonnelAvatar(personnel = personnel, size = 48.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "#$index",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = personnel.pjlpCode,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                        StatusPillBadge(
                            text = personnel.category,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = personnel.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .clickable { onOpenDetail() }
                        )
                        if (duplicateNo != null) {
                            StatusPillBadge(
                                text = "Orang #$duplicateNo",
                                containerColor = statusColors.infoBg,
                                contentColor = statusColors.infoOnBg
                            )
                        }
                        if (activeWarning != null) {
                            WarningBadge(level = activeWarning)
                        }
                    }
                    Text(
                        text = "${personnel.gender} • PIN ${personnel.pin.ifBlank { "-" }} • ${personnel.role}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StatusPillBadge(
                    text = personnel.status,
                    containerColor = if (personnel.status == "Aktif") statusColors.successBg else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (personnel.status == "Aktif") statusColors.successOnBg else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Biodata Box (KTP, KK, BPJS, Alamat)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background, RoundedCornerShape(12.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                BioRow(
                    "Akun Karyawan",
                    personnel.employeeEmail.ifBlank { "Belum ditautkan" },
                    if (personnel.hasLinkedAccount()) statusColors.successOnBg else MaterialTheme.colorScheme.onSurfaceVariant
                )
                BioRow("NIK (KTP)", personnel.nik.ifBlank { "-" })
                BioRow("No. KK", personnel.kkNumber.ifBlank { "-" })
                BioRow("BPJS Kes", personnel.bpjsKesehatan.ifBlank { "-" }, statusColors.successOnBg)
                BioRow("BPJS TK", personnel.bpjsKetenagakerjaan.ifBlank { "-" }, statusColors.infoOnBg)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 2.dp))
                Text(
                    text = "Alamat: ${personnel.address.ifBlank { "Belum diisi" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!personnel.hasCompleteBiodata()) {
                    Text(
                        text = "+ Lengkapi Data KTP / KK / BPJS",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clickable { onEdit() }
                            .padding(top = 2.dp)
                    )
                }
            }

            // Zone + Contract footer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${personnel.zone} • ${personnel.shift}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                StatusPillBadge(
                    text = tenure.label,
                    containerColor = statusColors.infoBg,
                    contentColor = statusColors.infoOnBg
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenDetail,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Biodata", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onEdit,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit", modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Edit", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onIssueSp,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Warning, contentDescription = "Beri SP", modifier = Modifier.size(14.dp), tint = statusColors.danger)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("+SP", style = MaterialTheme.typography.labelMedium, color = statusColors.danger)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Hapus personil", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun PersonnelCompactRowCard(
    index: Int,
    personnel: Personnel,
    duplicateNo: Int?,
    activeWarning: WarningLevel?,
    checked: Boolean,
    onToggleChecked: () -> Unit,
    onOpenDetail: () -> Unit,
    onEdit: () -> Unit,
    onIssueSp: () -> Unit,
    onDelete: () -> Unit
) {
    val statusColors = LocalPpsuStatusColors.current
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, statusColors.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpenDetail() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = { onToggleChecked() },
                modifier = Modifier.size(28.dp)
            )
            PersonnelAvatar(personnel = personnel, size = 40.dp)
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "$index. ${personnel.name}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (duplicateNo != null) {
                        StatusPillBadge("#$duplicateNo", statusColors.infoBg, statusColors.infoOnBg)
                    }
                    if (activeWarning != null) {
                        WarningBadge(activeWarning)
                    }
                }
                Text(
                    text = "${personnel.pjlpCode} • ${personnel.zone} • ${personnel.category}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Default.Edit, contentDescription = "Edit", tint = MaterialTheme.colorScheme.primary)
            }
            IconButton(onClick = onIssueSp) {
                Icon(Icons.Default.Warning, contentDescription = "Terbitkan SP", tint = statusColors.danger)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Hapus", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun BioRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.SemiBold
            ),
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
