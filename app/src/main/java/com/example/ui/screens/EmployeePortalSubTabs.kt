package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.unit.dp
import com.example.data.CsvAndGeoUtils
import com.example.data.LeaveRequest
import com.example.data.LeaveStatus
import com.example.data.LeaveType
import com.example.data.Personnel
import com.example.data.WarningLetter
import com.example.data.WarningStatus
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.PersonnelAvatar
import com.example.ui.components.StatusPillBadge
import com.example.ui.components.WarningBadge
import com.example.ui.theme.LocalPpsuStatusColors
import com.example.ui.theme.MonoFontFamily

@Composable
fun EmployeeLeaveTab(
    profile: Personnel,
    myLeaves: List<LeaveRequest>,
    onCreateLeave: (Personnel, LeaveType, String, String, String, () -> Unit) -> Unit,
    onCancelPendingLeave: (LeaveRequest) -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalPpsuStatusColors.current
    var showCreateDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Button(
                onClick = { showCreateDialog = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("employee_create_leave_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Ajukan Izin / Sakit / Cuti")
            }
        }

        if (myLeaves.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Default.EventBusy,
                    title = "Belum Ada Pengajuan Izin/Cuti",
                    description = "Pengajuan yang Anda kirim langsung masuk ke Portal Admin Kelurahan untuk diverifikasi dan otomatis disinkronkan ke absensi."
                )
            }
        } else {
            items(myLeaves, key = { it.id }) { req ->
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
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = req.parsedType().label,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "${req.startDate} s.d. ${req.endDate}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            StatusPillBadge(st.label, bg, fg)
                        }
                        Text(
                            text = req.reason,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (req.reviewerNote.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.background,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Catatan Admin: ${req.reviewerNote}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                        if (st == LeaveStatus.MENUNGGU) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = { onCancelPendingLeave(req) }) {
                                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Batalkan Pengajuan", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var leaveType by remember { mutableStateOf(LeaveType.IZIN) }
        var startDate by remember { mutableStateOf(CsvAndGeoUtils.todayIso()) }
        var endDate by remember { mutableStateOf(CsvAndGeoUtils.todayIso()) }
        var reason by remember { mutableStateOf("") }
        var error by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Ajukan Izin / Sakit / Cuti") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (error != null) {
                        Text(error!!, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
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
                        OutlinedTextField(
                            value = startDate,
                            onValueChange = { startDate = it },
                            label = { Text("Mulai") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = endDate,
                            onValueChange = { endDate = it },
                            label = { Text("Selesai") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it; error = null },
                        label = { Text("Alasan Pengajuan *") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (reason.trim().isEmpty()) {
                        error = "Alasan wajib diisi."
                        return@Button
                    }
                    onCreateLeave(profile, leaveType, startDate.trim(), endDate.trim(), reason.trim()) {
                        showCreateDialog = false
                    }
                }) { Text("Kirim ke Admin") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Batal") }
            }
        )
    }
}

@Composable
fun EmployeeBiodataAndSpTab(
    profile: Personnel,
    myWarnings: List<WarningLetter>,
    onUpdateContact: (Personnel, String, String, String, () -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val statusColors = LocalPpsuStatusColors.current
    val tenure = remember(profile.contractEndDate) { CsvAndGeoUtils.calculateContractTenure(profile) }
    var showEditContact by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Personal Biodata Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, statusColors.cardBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        PersonnelAvatar(personnel = profile, size = 56.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile.name,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
                            )
                            Text(
                                text = "${profile.pjlpCode} • ${profile.category} • ${profile.status}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = { showEditContact = true },
                            modifier = Modifier.testTag("employee_edit_contact_button")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "Perbarui kontak & foto", tint = MaterialTheme.colorScheme.primary)
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    EmployeeBioPair("Email Akun", profile.employeeEmail.ifBlank { "-" })
                    EmployeeBioPair("PIN Absen", profile.pin.ifBlank { "-" })
                    EmployeeBioPair("Bidang Tugas", profile.role)
                    EmployeeBioPair("Zona Wilayah", profile.zone)
                    EmployeeBioPair("Shift Kerja", profile.shift)
                    EmployeeBioPair("No. HP / WA", profile.phone.ifBlank { "Belum diisi" })
                    EmployeeBioPair("Alamat", profile.address.ifBlank { "Belum diisi" })
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    EmployeeBioPair("NIK (KTP)", profile.nik.ifBlank { "-" })
                    EmployeeBioPair("No. Kartu Keluarga", profile.kkNumber.ifBlank { "-" })
                    EmployeeBioPair("BPJS Kesehatan", profile.bpjsKesehatan.ifBlank { "-" })
                    EmployeeBioPair("BPJS Ketenagakerjaan", profile.bpjsKetenagakerjaan.ifBlank { "-" })
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    EmployeeBioPair("Masa Kontrak", "${profile.contractStartDate.ifBlank { "-" }} s.d. ${profile.contractEndDate.ifBlank { "-" }}")
                    EmployeeBioPair("Status Kontrak", tenure.label)

                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = { showEditContact = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Perbarui No. HP, Alamat & Foto Profil")
                    }
                    Text(
                        text = "Catatan: Data kepegawaian (NIK, KK, BPJS, Zona, Shift, Kontrak) dikelola resmi oleh Admin Pengelola Kelurahan.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Personal Warning Letters (Read-only)
        item {
            Text(
                text = "Catatan Pembinaan & Surat Peringatan (${myWarnings.size})",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
        }

        if (myWarnings.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Default.ReportProblem,
                    title = "Tidak Ada Surat Peringatan",
                    description = "Rekam disiplin Anda bersih. Seluruh catatan pembinaan pribadi akan tampil di sini secara tertutup."
                )
            }
        } else {
            items(myWarnings, key = { it.id }) { sp ->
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
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            WarningBadge(sp.parsedLevel())
                            StatusPillBadge(
                                text = sp.parsedStatus().label,
                                containerColor = if (isActive) statusColors.dangerBg else statusColors.successBg,
                                contentColor = if (isActive) statusColors.dangerOnBg else statusColors.successOnBg
                            )
                        }
                        Text(
                            text = "${sp.violationCategory} • ${sp.issuedDate} s.d. ${sp.validUntilDate}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = sp.description,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }

    if (showEditContact) {
        var phone by remember { mutableStateOf(profile.phone) }
        var address by remember { mutableStateOf(profile.address) }
        var photoData by remember { mutableStateOf(profile.photoData) }

        val photoPicker = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia()
        ) { uri ->
            if (uri != null) {
                val compressed = CsvAndGeoUtils.compressPhotoUriToDataUri(context, uri)
                if (compressed != null) photoData = compressed
            }
        }

        AlertDialog(
            onDismissRequest = { showEditContact = false },
            title = { Text("Perbarui Kontak & Foto Profil") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        PersonnelAvatar(personnel = profile.copy(photoData = photoData), size = 54.dp)
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Pilih Foto")
                        }
                    }
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("No. HP / WhatsApp") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Alamat Domisili") },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateContact(profile, phone, address, photoData) {
                        showEditContact = false
                    }
                }) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { showEditContact = false }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun EmployeeBioPair(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 12.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
