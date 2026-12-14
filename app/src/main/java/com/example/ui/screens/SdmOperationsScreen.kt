package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AdminUser
import com.example.data.ContractUrgency
import com.example.data.CsvAndGeoUtils
import com.example.data.LeaveRequest
import com.example.data.LeaveStatus
import com.example.data.LeaveType
import com.example.data.Personnel
import com.example.data.WarningLetter
import com.example.data.WarningLevel
import com.example.data.WarningStatus
import com.example.data.WorkZone
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusPillBadge
import com.example.ui.components.WarningBadge
import com.example.ui.theme.LocalPpsuStatusColors
import com.example.ui.theme.MonoFontFamily

@Composable
fun SdmOperationsScreen(
    admins: List<AdminUser>,
    personnel: List<Personnel>,
    zones: List<WorkZone>,
    leaveRequests: List<LeaveRequest>,
    warnings: List<WarningLetter>,
    onAddCoAdmin: (String, String, String, () -> Unit) -> Unit,
    onRemoveCoAdmin: (String) -> Unit,
    onLinkEmployeeEmail: (Personnel, String, () -> Unit) -> Unit,
    onSaveZone: (WorkZone, () -> Unit) -> Unit,
    onSeedDefaultZones: () -> Unit,
    onDeleteZone: (WorkZone) -> Unit,
    onCreateLeave: (Personnel, LeaveType, String, String, String, () -> Unit) -> Unit,
    onReviewLeave: (LeaveRequest, LeaveStatus, String) -> Unit,
    onDeleteLeave: (LeaveRequest) -> Unit,
    onIssueWarning: (Personnel, WarningLevel, String, String, String, String, () -> Unit) -> Unit,
    onResolveWarning: (WarningLetter) -> Unit,
    onDeleteWarning: (WarningLetter) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeSubTab by remember { mutableIntStateOf(0) }

    Column(modifier = modifier.fillMaxSize()) {
        ScrollableTabRow(
            selectedTabIndex = activeSubTab,
            edgePadding = 12.dp,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary
        ) {
            Tab(
                selected = activeSubTab == 0,
                onClick = { activeSubTab = 0 },
                text = { Text("Zona RW") },
                icon = { Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
            Tab(
                selected = activeSubTab == 1,
                onClick = { activeSubTab = 1 },
                text = { Text("Kontrak") },
                icon = { Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
            Tab(
                selected = activeSubTab == 2,
                onClick = { activeSubTab = 2 },
                text = { Text("Izin & Cuti (${leaveRequests.count { it.parsedStatus() == LeaveStatus.MENUNGGU }})") },
                icon = { Icon(Icons.Default.EventBusy, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
            Tab(
                selected = activeSubTab == 3,
                onClick = { activeSubTab = 3 },
                text = { Text("Pembinaan SP (${warnings.count { it.parsedStatus() == WarningStatus.AKTIF }})") },
                icon = { Icon(Icons.Default.ReportProblem, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
            Tab(
                selected = activeSubTab == 4,
                onClick = { activeSubTab = 4 },
                text = { Text("Akses & Role") },
                icon = { Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
        }

        when (activeSubTab) {
            0 -> ZonesSubTab(
                personnel = personnel,
                zones = zones,
                onSaveZone = onSaveZone,
                onSeedDefaultZones = onSeedDefaultZones,
                onDeleteZone = onDeleteZone
            )
            1 -> ContractsSubTab(personnel = personnel)
            2 -> LeaveRequestsSubTab(
                personnel = personnel,
                leaveRequests = leaveRequests,
                onCreateLeave = onCreateLeave,
                onReviewLeave = onReviewLeave,
                onDeleteLeave = onDeleteLeave
            )
            3 -> WarningLettersSubTab(
                personnel = personnel,
                warnings = warnings,
                onIssueWarning = onIssueWarning,
                onResolveWarning = onResolveWarning,
                onDeleteWarning = onDeleteWarning
            )
            4 -> AccessControlSubTab(
                admins = admins,
                personnel = personnel,
                onAddCoAdmin = onAddCoAdmin,
                onRemoveCoAdmin = onRemoveCoAdmin,
                onLinkEmployeeEmail = onLinkEmployeeEmail
            )
        }
    }
}

@Composable
private fun ZonesSubTab(
    personnel: List<Personnel>,
    zones: List<WorkZone>,
    onSaveZone: (WorkZone, () -> Unit) -> Unit,
    onSeedDefaultZones: () -> Unit,
    onDeleteZone: (WorkZone) -> Unit
) {
    val statusColors = LocalPpsuStatusColors.current
    var showAddZone by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { showAddZone = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).testTag("add_zone_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Tambah Zona")
                }
                OutlinedButton(
                    onClick = onSeedDefaultZones,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).testTag("seed_zones_button")
                ) {
                    Text("Buat RW 01–11")
                }
            }
        }

        if (zones.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Default.Map,
                    title = "Master Zona RW Belum Tersedia",
                    description = "Ketuk \"Buat RW 01–11\" untuk mengisi zona wilayah standar Kelurahan Petamburan secara otomatis.",
                    actionLabel = "Buat Zona Standar Petamburan",
                    onAction = onSeedDefaultZones
                )
            }
        } else {
            items(zones, key = { it.id }) { zone ->
                val assigned = personnel.filter {
                    it.zone.equals(zone.code, ignoreCase = true) || it.zone.equals(zone.name, ignoreCase = true)
                }
                val target = zone.targetHeadcount.coerceAtLeast(1L).toInt()
                val ratio = (assigned.size.toFloat() / target.toFloat()).coerceIn(0f, 1f)

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, statusColors.cardBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${zone.code} — ${zone.name}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                if (zone.coordinatorName.isNotBlank()) {
                                    Text(
                                        text = "Koordinator: ${zone.coordinatorName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(onClick = { onDeleteZone(zone) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Hapus zona", tint = MaterialTheme.colorScheme.error)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Personil bertugas: ${assigned.size} / ${zone.targetHeadcount} org",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.primary
                            )
                            val diff = assigned.size - zone.targetHeadcount.toInt()
                            StatusPillBadge(
                                text = when {
                                    diff < 0 -> "Kurang ${-diff}"
                                    diff == 0 -> "Ideal"
                                    else -> "+$diff"
                                },
                                containerColor = if (diff < 0) statusColors.warningBg else statusColors.successBg,
                                contentColor = if (diff < 0) statusColors.warningOnBg else statusColors.successOnBg
                            )
                        }

                        LinearProgressIndicator(
                            progress = { ratio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )

                        if (zone.areaNotes.isNotBlank()) {
                            Text(
                                text = zone.areaNotes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddZone) {
        var code by remember { mutableStateOf("") }
        var name by remember { mutableStateOf("") }
        var coord by remember { mutableStateOf("") }
        var target by remember { mutableStateOf("6") }
        var notes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddZone = false },
            title = { Text("Tambah Zona Wilayah") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Kode Zona (mis. RW 12) *") }, singleLine = true)
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama Wilayah *") }, singleLine = true)
                    OutlinedTextField(value = coord, onValueChange = { coord = it }, label = { Text("Koordinator Lapangan") }, singleLine = true)
                    OutlinedTextField(value = target, onValueChange = { target = it.filter { ch -> ch.isDigit() } }, label = { Text("Target Personil") }, singleLine = true)
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Catatan Titik Kerja") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (code.isNotBlank() && name.isNotBlank()) {
                            onSaveZone(
                                WorkZone(
                                    code = code.trim(),
                                    name = name.trim(),
                                    coordinatorName = coord.trim(),
                                    targetHeadcount = target.toLongOrNull() ?: 6L,
                                    areaNotes = notes.trim()
                                )
                            ) { showAddZone = false }
                        }
                    }
                ) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { showAddZone = false }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun ContractsSubTab(personnel: List<Personnel>) {
    val statusColors = LocalPpsuStatusColors.current
    val sorted = remember(personnel) {
        personnel.sortedBy { CsvAndGeoUtils.calculateContractTenure(it).daysRemaining ?: Long.MAX_VALUE }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (sorted.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Default.Description,
                    title = "Belum Ada Data Kontrak PJLP",
                    description = "Tambahkan tanggal mulai & berakhir kontrak pada profil personil untuk memantau masa kerja."
                )
            }
        } else {
            items(sorted, key = { it.id }) { p ->
                val tenure = CsvAndGeoUtils.calculateContractTenure(p)
                val (bg, fg) = when (tenure.urgency) {
                    ContractUrgency.SAFE -> statusColors.successBg to statusColors.successOnBg
                    ContractUrgency.EXPIRING_SOON -> statusColors.warningBg to statusColors.warningOnBg
                    ContractUrgency.EXPIRED -> statusColors.dangerBg to statusColors.dangerOnBg
                    ContractUrgency.UNSET -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
                }
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, statusColors.cardBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = p.name,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "${p.pjlpCode} • ${p.category} • ${p.zone}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Periode: ${p.contractStartDate.ifBlank { "-" }} s.d. ${p.contractEndDate.ifBlank { "-" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPillBadge(text = tenure.label, containerColor = bg, contentColor = fg)
                    }
                }
            }
        }
    }
}

@Composable
private fun LeaveRequestsSubTab(
    personnel: List<Personnel>,
    leaveRequests: List<LeaveRequest>,
    onCreateLeave: (Personnel, LeaveType, String, String, String, () -> Unit) -> Unit,
    onReviewLeave: (LeaveRequest, LeaveStatus, String) -> Unit,
    onDeleteLeave: (LeaveRequest) -> Unit
) {
    val statusColors = LocalPpsuStatusColors.current
    var showCreateDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Button(
                onClick = { showCreateDialog = true },
                enabled = personnel.isNotEmpty(),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_leave_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Ajukan Izin / Sakit / Cuti Baru")
            }
        }

        if (leaveRequests.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Default.EventBusy,
                    title = "Belum Ada Pengajuan Izin atau Cuti",
                    description = "Catat pengajuan izin, sakit, atau cuti tahunan personil. Pengajuan yang disetujui otomatis memperbarui data absensi."
                )
            }
        } else {
            items(leaveRequests, key = { it.id }) { req ->
                val st = req.parsedStatus()
                val (bg, fg) = when (st) {
                    LeaveStatus.MENUNGGU -> statusColors.warningBg to statusColors.warningOnBg
                    LeaveStatus.DISETUJUI -> statusColors.successBg to statusColors.successOnBg
                    LeaveStatus.DITOLAK -> statusColors.dangerBg to statusColors.dangerOnBg
                }
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, statusColors.cardBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = req.personnelName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "${req.parsedType().label} • ${req.startDate} s.d. ${req.endDate}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            StatusPillBadge(text = st.label, containerColor = bg, contentColor = fg)
                        }
                        Text(
                            text = req.reason,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (st == LeaveStatus.MENUNGGU) {
                                Button(
                                    onClick = { onReviewLeave(req, LeaveStatus.DISETUJUI, "Disetujui operator SDM") },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Setujui")
                                }
                                OutlinedButton(
                                    onClick = { onReviewLeave(req, LeaveStatus.DITOLAK, "Ditolak operator SDM") },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Tolak")
                                }
                            }
                            IconButton(onClick = { onDeleteLeave(req) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Hapus pengajuan", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog && personnel.isNotEmpty()) {
        var selectedPerson by remember { mutableStateOf(personnel.first()) }
        var leaveType by remember { mutableStateOf(LeaveType.IZIN) }
        var startDate by remember { mutableStateOf(CsvAndGeoUtils.todayIso()) }
        var endDate by remember { mutableStateOf(CsvAndGeoUtils.todayIso()) }
        var reason by remember { mutableStateOf("") }
        var error by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Pengajuan Izin / Sakit / Cuti") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (error != null) {
                        Text(error!!, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
                    }
                    Text("Pilih Personil", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        personnel.forEach { p ->
                            FilterChip(
                                selected = selectedPerson.id == p.id,
                                onClick = { selectedPerson = p },
                                label = { Text(p.name) }
                            )
                        }
                    }
                    Text("Jenis Pengajuan", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LeaveType.entries.forEach { t ->
                            FilterChip(
                                selected = leaveType == t,
                                onClick = { leaveType = t },
                                label = { Text(t.label) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = startDate, onValueChange = { startDate = it }, label = { Text("Mulai") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = endDate, onValueChange = { endDate = it }, label = { Text("Selesai") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it; error = null },
                        label = { Text("Keterangan / Alasan *") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (reason.trim().isEmpty()) {
                        error = "Alasan pengajuan wajib diisi."
                        return@Button
                    }
                    onCreateLeave(selectedPerson, leaveType, startDate.trim(), endDate.trim(), reason.trim()) {
                        showCreateDialog = false
                    }
                }) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun WarningLettersSubTab(
    personnel: List<Personnel>,
    warnings: List<WarningLetter>,
    onIssueWarning: (Personnel, WarningLevel, String, String, String, String, () -> Unit) -> Unit,
    onResolveWarning: (WarningLetter) -> Unit,
    onDeleteWarning: (WarningLetter) -> Unit
) {
    val statusColors = LocalPpsuStatusColors.current
    var showIssueDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Button(
                onClick = { showIssueDialog = true },
                enabled = personnel.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("issue_sp_top_button")
            ) {
                Icon(Icons.Default.ReportProblem, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Terbitkan Surat Peringatan (SP1–SP3)")
            }
        }

        if (warnings.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Default.ReportProblem,
                    title = "Belum Ada Catatan Surat Peringatan",
                    description = "Seluruh catatan pembinaan dan SP1–SP3 aktif akan muncul di sini serta terhubung otomatis ke kartu biodata personil."
                )
            }
        } else {
            items(warnings, key = { it.id }) { sp ->
                val isActive = sp.parsedStatus() == WarningStatus.AKTIF
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, if (isActive) statusColors.danger else statusColors.cardBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                WarningBadge(sp.parsedLevel())
                                Text(
                                    text = sp.personnelName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                            StatusPillBadge(
                                text = sp.parsedStatus().label,
                                containerColor = if (isActive) statusColors.dangerBg else statusColors.successBg,
                                contentColor = if (isActive) statusColors.dangerOnBg else statusColors.successOnBg
                            )
                        }
                        Text(
                            text = "${sp.violationCategory} • Terbit ${sp.issuedDate} s.d. ${sp.validUntilDate}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = sp.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isActive) {
                                OutlinedButton(
                                    onClick = { onResolveWarning(sp) },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Tandai Pembinaan Selesai")
                                }
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            IconButton(onClick = { onDeleteWarning(sp) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Hapus SP", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showIssueDialog && personnel.isNotEmpty()) {
        IssueWarningDialog(
            personnelList = personnel,
            onDismiss = { showIssueDialog = false },
            onSubmit = { person, level, cat, desc, issued, valid ->
                onIssueWarning(person, level, cat, desc, issued, valid) {
                    showIssueDialog = false
                }
            }
        )
    }
}
