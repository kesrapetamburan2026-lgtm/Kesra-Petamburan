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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AdminUser
import com.example.data.Personnel
import com.example.data.PetamburanConstants
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.LocalPpsuStatusColors
import com.example.ui.theme.MonoFontFamily

@Composable
fun AccessControlSubTab(
    admins: List<AdminUser>,
    personnel: List<Personnel>,
    onAddCoAdmin: (String, String, String, () -> Unit) -> Unit,
    onRemoveCoAdmin: (String) -> Unit,
    onLinkEmployeeEmail: (Personnel, String, () -> Unit) -> Unit
) {
    val statusColors = LocalPpsuStatusColors.current
    var showAddAdminDialog by remember { mutableStateOf(false) }
    var linkingTarget by remember { mutableStateOf<Personnel?>(null) }

    val linkedCount = personnel.count { it.hasLinkedAccount() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Architecture Isolation Info Banner
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                border = BorderStroke(1.dp, statusColors.cardBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier
                                .padding(10.dp)
                                .size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Isolasi Portal Admin vs Portal Karyawan Aktif",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold)
                        )
                        Text(
                            text = "Setiap karyawan PPSU yang login dengan email Google tertaut hanya dapat membuka biodata, absen GPS, cuti, dan SP miliknya sendiri. Database karyawan lain dikunci langsung oleh aturan server Firestore, sementara seluruh data terintegrasi otomatis ke Portal Admin ini.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Section 1: Admin Pengelola Registry
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Admin Pengelola (${admins.size + 1})",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
                Button(
                    onClick = { showAddAdminDialog = true },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("add_coadmin_button")
                ) {
                    Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Tambah Admin")
                }
            }
        }

        // Primary Admin (Immutable)
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AdminPanelSettings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = "Admin Utama Kelurahan Petamburan",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = PetamburanConstants.PRIMARY_ADMIN_EMAIL,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    StatusPillBadge("Utama", statusColors.successBg, statusColors.successOnBg)
                }
            }
        }

        // Registered Co-Admins
        items(admins, key = { it.email.ifBlank { it.id } }) { admin ->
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
                            text = admin.name.ifBlank { admin.email },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "${admin.email} • ${admin.roleTitle}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = { onRemoveCoAdmin(admin.email) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Cabut akses admin", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        // Section 2: Employee Account Linking Status
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Tautan Akun Portal Karyawan",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
                StatusPillBadge(
                    text = "$linkedCount / ${personnel.size} Terhubung",
                    containerColor = statusColors.infoBg,
                    contentColor = statusColors.infoOnBg
                )
            }
        }

        if (personnel.isEmpty()) {
            item {
                Text(
                    text = "Tambahkan personil di tab Personil terlebih dahulu untuk menautkan email Google karyawan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(personnel, key = { "link_${it.id}" }) { p ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, statusColors.cardBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = p.name,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = p.employeeEmail.ifBlank { "Belum ditautkan ke akun Google" },
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = if (p.hasLinkedAccount()) statusColors.successOnBg else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = { linkingTarget = p },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (p.hasLinkedAccount()) "Ubah" else "Tautkan", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }

    // Add Co-Admin Dialog
    if (showAddAdminDialog) {
        var email by remember { mutableStateOf("") }
        var name by remember { mutableStateOf("") }
        var roleTitle by remember { mutableStateOf(PetamburanConstants.ADMIN_TITLES.first()) }
        var error by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showAddAdminDialog = false },
            title = { Text("Tambah Admin Pengelola") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (error != null) {
                        Text(error!!, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
                    }
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it; error = null },
                        label = { Text("Nama Lengkap Admin *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it; error = null },
                        label = { Text("Email Google Admin *") },
                        placeholder = { Text("operator.petamburan@gmail.com") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Jabatan Pengelola", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PetamburanConstants.ADMIN_TITLES.forEach { t ->
                            FilterChip(
                                selected = roleTitle == t,
                                onClick = { roleTitle = t },
                                label = { Text(t) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val cleanEmail = email.trim().lowercase()
                    if (name.trim().isEmpty()) {
                        error = "Nama admin wajib diisi."
                        return@Button
                    }
                    if (!PetamburanConstants.EMAIL_REGEX.matches(cleanEmail)) {
                        error = "Format email Google tidak valid."
                        return@Button
                    }
                    onAddCoAdmin(cleanEmail, name.trim(), roleTitle) {
                        showAddAdminDialog = false
                    }
                }) { Text("Simpan Admin") }
            },
            dismissButton = {
                TextButton(onClick = { showAddAdminDialog = false }) { Text("Batal") }
            }
        )
    }

    // Quick Link Employee Email Dialog
    linkingTarget?.let { target ->
        var email by remember(target.id) { mutableStateOf(target.employeeEmail) }
        var error by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { linkingTarget = null },
            title = { Text("Tautkan Email Portal Karyawan") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Personil: ${target.name} (${target.pjlpCode})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    if (error != null) {
                        Text(error!!, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
                    }
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it; error = null },
                        label = { Text("Email Google Karyawan") },
                        placeholder = { Text("Kosongkan untuk melepas tautan") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Riwayat absensi, cuti, dan SP personil ini akan otomatis disinkronkan agar hanya bisa dibuka oleh email tersebut.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val clean = email.trim().lowercase()
                    if (clean.isNotEmpty() && !PetamburanConstants.EMAIL_REGEX.matches(clean)) {
                        error = "Format email Google tidak valid."
                        return@Button
                    }
                    onLinkEmployeeEmail(target, clean) {
                        linkingTarget = null
                    }
                }) { Text("Simpan Tautan") }
            },
            dismissButton = {
                TextButton(onClick = { linkingTarget = null }) { Text("Batal") }
            }
        )
    }
}
