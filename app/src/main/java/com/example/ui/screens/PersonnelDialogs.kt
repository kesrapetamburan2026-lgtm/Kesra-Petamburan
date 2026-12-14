package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.example.data.Personnel
import com.example.data.PetamburanConstants
import com.example.data.WarningLevel
import com.example.ui.components.PersonnelAvatar
import com.example.ui.components.StatusPillBadge
import com.example.ui.components.WarningBadge
import com.example.ui.theme.LocalPpsuStatusColors
import com.example.ui.theme.MonoFontFamily

@Composable
fun PersonnelFormDialog(
    title: String,
    initial: Personnel,
    zoneOptions: List<String>,
    onDismiss: () -> Unit,
    onSave: (Personnel) -> Unit
) {
    val context = LocalContext.current
    var pjlpCode by remember { mutableStateOf(initial.pjlpCode) }
    var employeeEmail by remember { mutableStateOf(initial.employeeEmail) }
    var pin by remember { mutableStateOf(initial.pin) }
    var name by remember { mutableStateOf(initial.name) }
    var category by remember { mutableStateOf(initial.category) }
    var gender by remember { mutableStateOf(initial.gender) }
    var role by remember { mutableStateOf(initial.role) }
    var zone by remember { mutableStateOf(initial.zone) }
    var shift by remember { mutableStateOf(initial.shift) }
    var status by remember { mutableStateOf(initial.status) }
    var phone by remember { mutableStateOf(initial.phone) }
    var nik by remember { mutableStateOf(initial.nik) }
    var kkNumber by remember { mutableStateOf(initial.kkNumber) }
    var bpjsKes by remember { mutableStateOf(initial.bpjsKesehatan) }
    var bpjsTk by remember { mutableStateOf(initial.bpjsKetenagakerjaan) }
    var address by remember { mutableStateOf(initial.address) }
    var photoData by remember { mutableStateOf(initial.photoData) }
    var contractStart by remember { mutableStateOf(initial.contractStartDate) }
    var contractEnd by remember { mutableStateOf(initial.contractEndDate) }
    var validationError by remember { mutableStateOf<String?>(null) }

    // Zero-permission Android Photo Picker (Play Policy compliant)
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val compressed = CsvAndGeoUtils.compressPhotoUriToDataUri(context, uri)
            if (compressed != null) {
                photoData = compressed
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Photo section
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PersonnelAvatar(
                        personnel = initial.copy(name = name.ifBlank { "PS" }, photoData = photoData),
                        size = 56.dp
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("pick_personnel_photo_button")
                        ) {
                            Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (photoData.isBlank()) "Pilih Foto Galeri" else "Ganti Foto")
                        }
                        if (photoData.isNotBlank()) {
                            TextButton(onClick = { photoData = "" }) {
                                Text("Hapus Foto", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                SectionLabel("Identitas Utama")
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; validationError = null },
                    label = { Text("Nama Lengkap *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("personnel_name_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pjlpCode,
                        onValueChange = { pjlpCode = it },
                        label = { Text("ID PJLP") },
                        singleLine = true,
                        modifier = Modifier.weight(1.2f)
                    )
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { pin = it },
                        label = { Text("PIN Absen") },
                        singleLine = true,
                        modifier = Modifier.weight(0.8f)
                    )
                }
                OutlinedTextField(
                    value = employeeEmail,
                    onValueChange = { employeeEmail = it; validationError = null },
                    label = { Text("Email Google Akun Karyawan (Portal Karyawan)") },
                    placeholder = { Text("contoh: nama.ppsu@gmail.com") },
                    supportingText = {
                        Text("Karyawan login dengan email ini untuk membuka datanya sendiri.")
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("personnel_email_input")
                )

                SectionLabel("Kategori, Gender & Status")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PetamburanConstants.CATEGORIES.forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PetamburanConstants.GENDERS.forEach { g ->
                        FilterChip(selected = gender == g, onClick = { gender = g }, label = { Text(g) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PetamburanConstants.STATUSES.forEach { st ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st) })
                    }
                }

                SectionLabel("Penugasan Zona, Tugas & Shift")
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    zoneOptions.forEach { z ->
                        FilterChip(selected = zone == z, onClick = { zone = z }, label = { Text(z) })
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PetamburanConstants.ROLES.forEach { r ->
                        FilterChip(selected = role == r, onClick = { role = r }, label = { Text(r) })
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PetamburanConstants.SHIFTS.forEach { s ->
                        FilterChip(selected = shift == s, onClick = { shift = s }, label = { Text(s) })
                    }
                }

                SectionLabel("Biodata Kependudukan & BPJS")
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("No. HP / WhatsApp") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = nik,
                    onValueChange = { nik = it },
                    label = { Text("NIK (16 Digit KTP)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = kkNumber,
                    onValueChange = { kkNumber = it },
                    label = { Text("Nomor Kartu Keluarga (KK)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = bpjsKes,
                    onValueChange = { bpjsKes = it },
                    label = { Text("No. BPJS Kesehatan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = bpjsTk,
                    onValueChange = { bpjsTk = it },
                    label = { Text("No. BPJS Ketenagakerjaan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Alamat Lengkap Domisili") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                SectionLabel("Masa Kontrak PJLP (YYYY-MM-DD)")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = contractStart,
                        onValueChange = { contractStart = it },
                        label = { Text("Mulai") },
                        placeholder = { Text("2026-01-01") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = contractEnd,
                        onValueChange = { contractEnd = it },
                        label = { Text("Berakhir") },
                        placeholder = { Text("2026-12-31") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.trim().isEmpty()) {
                        validationError = "Nama lengkap personil wajib diisi."
                        return@Button
                    }
                    val normalizedEmail = employeeEmail.trim().lowercase()
                    if (normalizedEmail.isNotEmpty() && !PetamburanConstants.EMAIL_REGEX.matches(normalizedEmail)) {
                        validationError = "Format email Google karyawan tidak valid."
                        return@Button
                    }
                    onSave(
                        initial.copy(
                            employeeEmail = normalizedEmail,
                            pjlpCode = pjlpCode.trim().ifBlank { "PJLP-001" },
                            pin = pin.trim(),
                            name = name.trim(),
                            category = category,
                            gender = gender,
                            role = role,
                            zone = zone,
                            shift = shift,
                            status = status,
                            phone = phone.trim(),
                            nik = nik.trim(),
                            kkNumber = kkNumber.trim(),
                            bpjsKesehatan = bpjsKes.trim(),
                            bpjsKetenagakerjaan = bpjsTk.trim(),
                            address = address.trim(),
                            photoData = photoData,
                            contractStartDate = contractStart.trim(),
                            contractEndDate = contractEnd.trim()
                        )
                    )
                },
                modifier = Modifier.testTag("save_personnel_button")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
fun PersonnelDetailDialog(
    personnel: Personnel,
    activeWarning: WarningLevel?,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onIssueSp: () -> Unit
) {
    val statusColors = LocalPpsuStatusColors.current
    val tenure = remember(personnel.contractEndDate) { CsvAndGeoUtils.calculateContractTenure(personnel) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PersonnelAvatar(personnel = personnel, size = 50.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = personnel.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = personnel.pjlpCode,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.primary
                        )
                        StatusPillBadge(
                            text = personnel.category,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        if (activeWarning != null) WarningBadge(activeWarning)
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DetailPair("Status", personnel.status)
                DetailPair("Email Portal Karyawan", personnel.employeeEmail.ifBlank { "Belum ditautkan" })
                DetailPair("Jenis Kelamin", personnel.gender)
                DetailPair("PIN Fingerprint", personnel.pin.ifBlank { "-" })
                DetailPair("Bidang Tugas", personnel.role)
                DetailPair("Zona Wilayah", personnel.zone)
                DetailPair("Shift Kerja", personnel.shift)
                DetailPair("No. Telepon", personnel.phone.ifBlank { "-" })
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                DetailPair("NIK (KTP)", personnel.nik.ifBlank { "-" })
                DetailPair("No. KK", personnel.kkNumber.ifBlank { "-" })
                DetailPair("BPJS Kesehatan", personnel.bpjsKesehatan.ifBlank { "-" })
                DetailPair("BPJS Ketenagakerjaan", personnel.bpjsKetenagakerjaan.ifBlank { "-" })
                DetailPair("Alamat", personnel.address.ifBlank { "Belum diisi" })
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                DetailPair("Mulai Kontrak", personnel.contractStartDate.ifBlank { "-" })
                DetailPair("Akhir Kontrak", personnel.contractEndDate.ifBlank { "-" })
                DetailPair("Status Kontrak", tenure.label)
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(
                    onClick = onIssueSp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Terbitkan Surat Peringatan (SP)", color = statusColors.danger)
                }
            }
        },
        confirmButton = {
            Button(onClick = onEdit) { Text("Edit Biodata") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}

@Composable
fun IssueWarningDialog(
    personnelList: List<Personnel>,
    preselected: Personnel? = null,
    onDismiss: () -> Unit,
    onSubmit: (Personnel, WarningLevel, String, String, String, String) -> Unit
) {
    var selectedPerson by remember { mutableStateOf(preselected ?: personnelList.firstOrNull()) }
    var level by remember { mutableStateOf(WarningLevel.SP1) }
    var category by remember { mutableStateOf(PetamburanConstants.VIOLATION_CATEGORIES.first()) }
    var description by remember { mutableStateOf("") }
    var issuedDate by remember { mutableStateOf(CsvAndGeoUtils.todayIso()) }
    var validUntilDate by remember { mutableStateOf(CsvAndGeoUtils.shiftIsoDate(CsvAndGeoUtils.todayIso(), 90)) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Terbitkan Surat Peringatan (SP)") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (error != null) {
                    Text(error!!, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
                }

                if (personnelList.size > 1) {
                    SectionLabel("Pilih Personil")
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        personnelList.forEach { p ->
                            FilterChip(
                                selected = selectedPerson?.id == p.id,
                                onClick = { selectedPerson = p },
                                label = { Text(p.name) }
                            )
                        }
                    }
                } else if (selectedPerson != null) {
                    Text(
                        text = "Personil: ${selectedPerson!!.name} (${selectedPerson!!.pjlpCode})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }

                SectionLabel("Tingkat SP")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WarningLevel.entries.forEach { lvl ->
                        FilterChip(
                            selected = level == lvl,
                            onClick = { level = lvl },
                            label = { Text(lvl.label) }
                        )
                    }
                }

                SectionLabel("Kategori Pelanggaran")
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PetamburanConstants.VIOLATION_CATEGORIES.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it; error = null },
                    label = { Text("Uraian Pelanggaran & Pembinaan *") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("sp_description_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = issuedDate,
                        onValueChange = { issuedDate = it },
                        label = { Text("Tanggal Terbit") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = validUntilDate,
                        onValueChange = { validUntilDate = it },
                        label = { Text("Berlaku s.d.") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val target = selectedPerson
                    if (target == null) {
                        error = "Pilih personil terlebih dahulu."
                        return@Button
                    }
                    if (description.trim().isEmpty()) {
                        error = "Uraian pembinaan wajib diisi."
                        return@Button
                    }
                    onSubmit(target, level, category, description.trim(), issuedDate.trim(), validUntilDate.trim())
                },
                modifier = Modifier.testTag("submit_sp_button")
            ) {
                Text("Terbitkan SP")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun DetailPair(label: String, value: String) {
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
