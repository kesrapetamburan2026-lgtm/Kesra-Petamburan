package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AttendanceRecord
import com.example.data.AttendanceStatus
import com.example.data.ContractUrgency
import com.example.data.CsvAndGeoUtils
import com.example.data.LeaveRequest
import com.example.data.LeaveStatus
import com.example.data.Personnel
import com.example.data.WarningLetter
import com.example.data.WarningStatus
import com.example.data.WorkZone
import com.example.ui.components.MetricKpiCard
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.LocalPpsuStatusColors
import com.example.ui.theme.MonoFontFamily

@Composable
fun DashboardScreen(
    operatorName: String,
    personnel: List<Personnel>,
    attendance: List<AttendanceRecord>,
    leaveRequests: List<LeaveRequest>,
    warnings: List<WarningLetter>,
    zones: List<WorkZone>,
    onNavigateToPersonnel: () -> Unit,
    onNavigateToAttendance: () -> Unit,
    onNavigateToGps: () -> Unit,
    onNavigateToSdm: () -> Unit,
    onNavigateToAi: () -> Unit,
    onSeedDefaultZones: () -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalPpsuStatusColors.current
    val today = CsvAndGeoUtils.todayIso()
    val todayRecords = attendance.filter { it.date == today }
    val activePersonnel = personnel.filter { it.status == "Aktif" }
    val presentToday = todayRecords.count {
        it.parsedStatus() == AttendanceStatus.HADIR || it.parsedStatus() == AttendanceStatus.TERLAMBAT
    }
    val completeBiodata = personnel.count { it.hasCompleteBiodata() }
    val activeWarnings = warnings.filter { it.parsedStatus() == WarningStatus.AKTIF }
    val pendingLeaves = leaveRequests.filter { it.parsedStatus() == LeaveStatus.MENUNGGU }
    val expiringContracts = personnel.filter {
        val u = CsvAndGeoUtils.calculateContractTenure(it).urgency
        u == ContractUrgency.EXPIRING_SOON || u == ContractUrgency.EXPIRED
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Command Banner
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, statusColors.cardBorder),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(152.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_petamburan_hero_1797212809658),
                        contentDescription = stringResource(R.string.cd_hero_banner),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.92f),
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = Color.White.copy(alpha = 0.2f),
                                contentColor = Color.White,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = CsvAndGeoUtils.formatDisplayDate(today),
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.primary,
                                contentColor = Color.White,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "PPSU PETAMBURAN",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Column {
                            Text(
                                text = "Halo, ${operatorName.ifBlank { "Operator SDM" }}",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Pantau absensi harian, biodata PJLP/PPPK PW, zona RW, dan pembinaan.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.92f)
                            )
                        }
                    }
                }
            }
        }

        // 2x2 KPI Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricKpiCard(
                        title = "Total Personil",
                        value = "${personnel.size}",
                        subtitle = "${activePersonnel.size} Aktif • ${personnel.count { it.category == "PPPK PW" }} PPPK",
                        icon = Icons.Default.Groups,
                        iconBg = MaterialTheme.colorScheme.primaryContainer,
                        iconTint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    MetricKpiCard(
                        title = "Hadir Hari Ini",
                        value = "$presentToday/${activePersonnel.size}",
                        subtitle = if (activePersonnel.isEmpty()) "Belum ada data" else "${(presentToday * 100 / activePersonnel.size)}% terabsen",
                        icon = Icons.Default.FactCheck,
                        iconBg = statusColors.successBg,
                        iconTint = statusColors.success,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricKpiCard(
                        title = "Biodata Lengkap",
                        value = "$completeBiodata/${personnel.size}",
                        subtitle = "KTP, KK, BPJS & Alamat",
                        icon = Icons.Default.Badge,
                        iconBg = statusColors.infoBg,
                        iconTint = statusColors.info,
                        modifier = Modifier.weight(1f)
                    )
                    MetricKpiCard(
                        title = "SP & Izin Pending",
                        value = "${activeWarnings.size} SP",
                        subtitle = "${pendingLeaves.size} Izin • ${expiringContracts.size} Kontrak",
                        icon = Icons.Default.ReportProblem,
                        iconBg = if (activeWarnings.isEmpty()) statusColors.warningBg else statusColors.dangerBg,
                        iconTint = if (activeWarnings.isEmpty()) statusColors.warning else statusColors.danger,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Quick Actions Strip
        item {
            Text(
                text = "Aksi Cepat Operasional",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(
                    icon = Icons.Default.PersonAdd,
                    label = "Personil",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = onNavigateToPersonnel,
                    modifier = Modifier.weight(1f).testTag("quick_action_personnel")
                )
                QuickActionTile(
                    icon = Icons.Default.FactCheck,
                    label = "Absen Harian",
                    containerColor = statusColors.successBg,
                    contentColor = statusColors.successOnBg,
                    onClick = onNavigateToAttendance,
                    modifier = Modifier.weight(1f).testTag("quick_action_attendance")
                )
                QuickActionTile(
                    icon = Icons.Default.LocationOn,
                    label = "Check-in GPS",
                    containerColor = statusColors.infoBg,
                    contentColor = statusColors.infoOnBg,
                    onClick = onNavigateToGps,
                    modifier = Modifier.weight(1f).testTag("quick_action_gps")
                )
                QuickActionTile(
                    icon = Icons.Default.Psychology,
                    label = "AI SDM",
                    containerColor = statusColors.purpleBg,
                    contentColor = statusColors.purple,
                    onClick = onNavigateToAi,
                    modifier = Modifier.weight(1f).testTag("quick_action_ai")
                )
            }
        }

        // Alerts Panel (Contracts, Pending Leaves, Active SP)
        if (pendingLeaves.isNotEmpty() || activeWarnings.isNotEmpty() || expiringContracts.isNotEmpty()) {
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
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Perlu Perhatian SDM",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Lihat Semua",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clickable { onNavigateToSdm() }
                                    .padding(4.dp)
                            )
                        }
                        if (pendingLeaves.isNotEmpty()) {
                            AlertLine(
                                badge = "${pendingLeaves.size} Menunggu",
                                badgeBg = statusColors.warningBg,
                                badgeFg = statusColors.warningOnBg,
                                message = "Pengajuan izin/sakit/cuti menunggu persetujuan verifikator."
                            )
                        }
                        if (activeWarnings.isNotEmpty()) {
                            AlertLine(
                                badge = "${activeWarnings.size} SP Aktif",
                                badgeBg = statusColors.dangerBg,
                                badgeFg = statusColors.dangerOnBg,
                                message = "Personil dalam masa pembinaan Surat Peringatan aktif."
                            )
                        }
                        if (expiringContracts.isNotEmpty()) {
                            AlertLine(
                                badge = "${expiringContracts.size} Kontrak",
                                badgeBg = statusColors.infoBg,
                                badgeFg = statusColors.infoOnBg,
                                message = "Kontrak PJLP mendekati 30 hari berakhir atau sudah habis."
                            )
                        }
                    }
                }
            }
        }

        // Zone Distribution Snapshot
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
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Map,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Sebaran Zona RW Petamburan",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                        Text(
                            text = if (zones.isEmpty()) "Buat RW 01–11" else "Kelola",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clickable {
                                    if (zones.isEmpty()) onSeedDefaultZones() else onNavigateToSdm()
                                }
                                .padding(4.dp)
                        )
                    }

                    if (zones.isEmpty()) {
                        Text(
                            text = "Belum ada master zona wilayah. Ketuk \"Buat RW 01–11\" untuk membuat pembagian zona standar Kelurahan Petamburan secara otomatis.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        zones.take(6).forEach { zone ->
                            val assigned = personnel.count {
                                it.zone.equals(zone.code, ignoreCase = true) ||
                                    it.zone.equals(zone.name, ignoreCase = true)
                            }
                            val target = zone.targetHeadcount.coerceAtLeast(1L).toInt()
                            val progress = (assigned.toFloat() / target.toFloat()).coerceIn(0f, 1f)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${zone.code} • ${zone.name}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "$assigned / $target org",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.primaryContainer
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .height(78.dp)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(imageVector = icon, contentDescription = label, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun AlertLine(badge: String, badgeBg: Color, badgeFg: Color, message: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StatusPillBadge(text = badge, containerColor = badgeBg, contentColor = badgeFg)
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
    }
}
