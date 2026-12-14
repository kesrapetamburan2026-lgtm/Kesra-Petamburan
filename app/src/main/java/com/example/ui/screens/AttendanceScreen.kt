package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.AttendanceMethod
import com.example.data.AttendanceRecord
import com.example.data.AttendanceStatus
import com.example.data.CsvAndGeoUtils
import com.example.data.FingerprintImportRow
import com.example.data.GpsSnapshot
import com.example.data.MonthlyRecapRow
import com.example.data.Personnel
import com.example.data.PetamburanConstants
import com.example.data.WorkZone
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.PersonnelAvatar
import com.example.ui.components.StatusPillBadge
import com.example.ui.components.attendanceStatusColors
import com.example.ui.theme.LocalPpsuStatusColors
import com.example.ui.theme.MonoFontFamily
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import java.util.Locale

@Composable
fun AttendanceScreen(
    initialSubTab: Int = 0,
    personnel: List<Personnel>,
    attendance: List<AttendanceRecord>,
    monthlyRecap: List<MonthlyRecapRow>,
    zones: List<WorkZone>,
    selectedDate: String,
    selectedMonth: String,
    zoneFilter: String,
    gpsSnapshot: GpsSnapshot?,
    onShiftDate: (Int) -> Unit,
    onShiftMonth: (Int) -> Unit,
    onZoneFilterChange: (String) -> Unit,
    onMarkAttendance: (Personnel, String, AttendanceStatus, AttendanceMethod, String, String, GpsSnapshot?, String) -> Unit,
    onMarkAllPresent: (String, String) -> Unit,
    onUpdateGps: (GpsSnapshot?) -> Unit,
    onCommitFingerprintImport: (List<FingerprintImportRow>, () -> Unit) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeSubTab by remember(initialSubTab) { mutableIntStateOf(initialSubTab.coerceIn(0, 2)) }

    Column(modifier = modifier.fillMaxSize()) {
        TabRow(
            selectedTabIndex = activeSubTab,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary
        ) {
            Tab(
                selected = activeSubTab == 0,
                onClick = { activeSubTab = 0 },
                text = { Text("Harian", maxLines = 1) },
                icon = { Icon(Icons.Default.FactCheck, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("attendance_tab_daily")
            )
            Tab(
                selected = activeSubTab == 1,
                onClick = { activeSubTab = 1 },
                text = { Text("GPS", maxLines = 1) },
                icon = { Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("attendance_tab_gps")
            )
            Tab(
                selected = activeSubTab == 2,
                onClick = { activeSubTab = 2 },
                text = { Text("Rekap & FP", maxLines = 1) },
                icon = { Icon(Icons.Default.Fingerprint, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("attendance_tab_recap")
            )
        }

        when (activeSubTab) {
            0 -> DailyOperatorAttendanceTab(
                personnel = personnel,
                attendance = attendance,
                zones = zones,
                selectedDate = selectedDate,
                zoneFilter = zoneFilter,
                onShiftDate = onShiftDate,
                onZoneFilterChange = onZoneFilterChange,
                onMarkAttendance = onMarkAttendance,
                onMarkAllPresent = onMarkAllPresent
            )
            1 -> GpsCheckInTab(
                personnel = personnel,
                selectedDate = selectedDate,
                gpsSnapshot = gpsSnapshot,
                onUpdateGps = onUpdateGps,
                onMarkAttendance = onMarkAttendance,
                onNotify = onNotify
            )
            2 -> MonthlyRecapAndFingerprintTab(
                personnel = personnel,
                monthlyRecap = monthlyRecap,
                selectedDate = selectedDate,
                selectedMonth = selectedMonth,
                onShiftMonth = onShiftMonth,
                onCommitFingerprintImport = onCommitFingerprintImport,
                onNotify = onNotify
            )
        }
    }
}

@Composable
private fun DailyOperatorAttendanceTab(
    personnel: List<Personnel>,
    attendance: List<AttendanceRecord>,
    zones: List<WorkZone>,
    selectedDate: String,
    zoneFilter: String,
    onShiftDate: (Int) -> Unit,
    onZoneFilterChange: (String) -> Unit,
    onMarkAttendance: (Personnel, String, AttendanceStatus, AttendanceMethod, String, String, GpsSnapshot?, String) -> Unit,
    onMarkAllPresent: (String, String) -> Unit
) {
    val statusColors = LocalPpsuStatusColors.current
    val activePersonnel = remember(personnel, zoneFilter) {
        personnel.filter { p ->
            p.status == "Aktif" && (zoneFilter == "ALL" || p.zone == zoneFilter)
        }
    }
    val recordsByPerson = remember(attendance, selectedDate) {
        attendance.filter { it.date == selectedDate }.associateBy { it.personnelId }
    }
    val zoneChips = remember(zones, personnel) {
        (zones.map { it.code } + personnel.map { it.zone }).distinct().filter { it.isNotBlank() }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Date & Zone Bar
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
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { onShiftDate(-1) }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Hari sebelumnya")
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = CsvAndGeoUtils.formatDisplayDate(selectedDate),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = selectedDate,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onShiftDate(1) }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Hari berikutnya")
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = zoneFilter == "ALL",
                            onClick = { onZoneFilterChange("ALL") },
                            label = { Text("Semua Zona") }
                        )
                        zoneChips.forEach { z ->
                            FilterChip(
                                selected = zoneFilter == z,
                                onClick = { onZoneFilterChange(z) },
                                label = { Text(z) }
                            )
                        }
                    }

                    if (activePersonnel.isNotEmpty()) {
                        OutlinedButton(
                            onClick = { onMarkAllPresent(selectedDate, zoneFilter) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("mark_all_present_button")
                        ) {
                            Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Tandai Semua Hadir (${activePersonnel.size} Personil)")
                        }
                    }
                }
            }
        }

        if (activePersonnel.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Default.FactCheck,
                    title = "Belum Ada Personil Aktif",
                    description = "Tambahkan personil pada tab Personil terlebih dahulu untuk mulai mencatat absensi harian."
                )
            }
        } else {
            items(activePersonnel, key = { it.id }) { person ->
                val rec = recordsByPerson[person.id]
                val currentStatus = rec?.parsedStatus()
                Card(
                    shape = RoundedCornerShape(16.dp),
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
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            PersonnelAvatar(personnel = person, size = 42.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = person.name,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${person.pjlpCode} • ${person.zone}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (rec != null && currentStatus != null) {
                                val (bg, fg) = attendanceStatusColors(currentStatus)
                                Column(horizontalAlignment = Alignment.End) {
                                    StatusPillBadge(currentStatus.label, bg, fg)
                                    if (rec.checkInTime.isNotBlank()) {
                                        Text(
                                            text = "${rec.checkInTime} • ${rec.parsedMethod().label}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            } else {
                                StatusPillBadge(
                                    text = "Belum Absen",
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Quick 1-tap attendance buttons
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AttendanceStatus.entries.forEach { st ->
                                val selected = currentStatus == st
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        onMarkAttendance(
                                            person,
                                            selectedDate,
                                            st,
                                            AttendanceMethod.OPERATOR,
                                            CsvAndGeoUtils.currentTimeHm(),
                                            rec?.checkOutTime.orEmpty(),
                                            null,
                                            rec?.notes.orEmpty()
                                        )
                                    },
                                    label = { Text(st.label) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("MissingPermission")
@Composable
private fun GpsCheckInTab(
    personnel: List<Personnel>,
    selectedDate: String,
    gpsSnapshot: GpsSnapshot?,
    onUpdateGps: (GpsSnapshot?) -> Unit,
    onMarkAttendance: (Personnel, String, AttendanceStatus, AttendanceMethod, String, String, GpsSnapshot?, String) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val statusColors = LocalPpsuStatusColors.current
    val activePersonnel = remember(personnel) { personnel.filter { it.status == "Aktif" } }
    var selectedPersonId by remember(activePersonnel) { mutableStateOf(activePersonnel.firstOrNull()?.id.orEmpty()) }
    var selectedStatus by remember { mutableStateOf(AttendanceStatus.HADIR) }
    var notes by remember { mutableStateOf("") }
    var isFetchingGps by remember { mutableStateOf(false) }

    fun fetchLocationNow() {
        val fusedClient = LocationServices.getFusedLocationProviderClient(context)
        isFetchingGps = true
        val tokenSource = CancellationTokenSource()
        fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, tokenSource.token)
            .addOnSuccessListener { loc ->
                if (loc != null) {
                    val dist = CsvAndGeoUtils.haversineMeters(
                        loc.latitude,
                        loc.longitude,
                        PetamburanConstants.KELURAHAN_LAT,
                        PetamburanConstants.KELURAHAN_LNG
                    )
                    val label = if (dist <= 1500.0) {
                        "Area ${PetamburanConstants.KELURAHAN_LABEL}"
                    } else {
                        "Titik Lapangan (${String.format(Locale.US, "%.4f", loc.latitude)}, ${String.format(Locale.US, "%.4f", loc.longitude)})"
                    }
                    onUpdateGps(
                        GpsSnapshot(
                            latitude = loc.latitude,
                            longitude = loc.longitude,
                            accuracyMeters = loc.accuracy,
                            distanceFromKelurahanMeters = dist,
                            label = label,
                            capturedAtTime = CsvAndGeoUtils.currentTimeHm()
                        )
                    )
                    isFetchingGps = false
                } else {
                    fusedClient.lastLocation
                        .addOnSuccessListener { last ->
                            isFetchingGps = false
                            if (last != null) {
                                val dist = CsvAndGeoUtils.haversineMeters(
                                    last.latitude,
                                    last.longitude,
                                    PetamburanConstants.KELURAHAN_LAT,
                                    PetamburanConstants.KELURAHAN_LNG
                                )
                                onUpdateGps(
                                    GpsSnapshot(
                                        latitude = last.latitude,
                                        longitude = last.longitude,
                                        accuracyMeters = last.accuracy,
                                        distanceFromKelurahanMeters = dist,
                                        label = "Lokasi Terakhir (${PetamburanConstants.KELURAHAN_LABEL})",
                                        capturedAtTime = CsvAndGeoUtils.currentTimeHm()
                                    )
                                )
                            } else {
                                onNotify("Lokasi GPS belum tersedia. Pastikan GPS perangkat aktif.")
                            }
                        }
                        .addOnFailureListener {
                            isFetchingGps = false
                            onNotify("Gagal mengambil lokasi GPS: ${it.localizedMessage}")
                        }
                }
            }
            .addOnFailureListener {
                isFetchingGps = false
                onNotify("Gagal membaca sensor GPS: ${it.localizedMessage}")
            }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            fetchLocationNow()
        } else {
            onNotify("Izin lokasi ditolak. Aktifkan izin lokasi untuk menggunakan Check-in GPS.")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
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
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Default.MyLocation,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Verifikasi Absensi GPS Lapangan",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Mencatat koordinat aktual & jarak ke Kantor Kelurahan Petamburan.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val hasFine = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.ACCESS_FINE_LOCATION
                            ) == PackageManager.PERMISSION_GRANTED
                            val hasCoarse = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasFine || hasCoarse) {
                                fetchLocationNow()
                            } else {
                                permissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            }
                        },
                        enabled = !isFetchingGps,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("capture_gps_button")
                    ) {
                        if (isFetchingGps) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Mengambil Koordinat GPS...")
                        } else {
                            Icon(Icons.Default.LocationOn, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (gpsSnapshot == null) "Ambil Titik Lokasi GPS Sekarang" else "Perbarui Titik GPS")
                        }
                    }

                    if (gpsSnapshot != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(statusColors.successBg, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = statusColors.success,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Lokasi Terkunci • Pukul ${gpsSnapshot.capturedAtTime}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = statusColors.successOnBg
                                )
                            }
                            Text(
                                text = "Koordinat: ${String.format(Locale.US, "%.6f, %.6f", gpsSnapshot.latitude, gpsSnapshot.longitude)} (±${gpsSnapshot.accuracyMeters.toInt()} m)",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = statusColors.successOnBg
                            )
                            val distanceLabel = if (gpsSnapshot.distanceFromKelurahanMeters < 1000) {
                                "${gpsSnapshot.distanceFromKelurahanMeters.toInt()} meter"
                            } else {
                                String.format(Locale.US, "%.2f km", gpsSnapshot.distanceFromKelurahanMeters / 1000.0)
                            }
                            Text(
                                text = "Jarak ke Kantor Kelurahan Petamburan: $distanceLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = statusColors.successOnBg
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    if (activePersonnel.isEmpty()) {
                        Text(
                            text = "Tambahkan personil aktif terlebih dahulu di tab Personil untuk melakukan check-in GPS.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = "Pilih Personil",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            activePersonnel.forEach { p ->
                                FilterChip(
                                    selected = selectedPersonId == p.id,
                                    onClick = { selectedPersonId = p.id },
                                    label = { Text("${p.name} (${p.zone})") }
                                )
                            }
                        }

                        Text(
                            text = "Status Kehadiran",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(AttendanceStatus.HADIR, AttendanceStatus.TERLAMBAT).forEach { st ->
                                FilterChip(
                                    selected = selectedStatus == st,
                                    onClick = { selectedStatus = st },
                                    label = { Text(st.label) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text("Catatan Kegiatan Lapangan (Opsional)") },
                            placeholder = { Text("Contoh: Pembersihan saluran Jl. Petamburan III") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        val chosen = activePersonnel.firstOrNull { it.id == selectedPersonId }
                        Button(
                            onClick = {
                                if (chosen == null) {
                                    onNotify("Pilih personil terlebih dahulu.")
                                    return@Button
                                }
                                if (gpsSnapshot == null) {
                                    onNotify("Ambil titik lokasi GPS terlebih dahulu sebelum check-in.")
                                    return@Button
                                }
                                onMarkAttendance(
                                    chosen,
                                    selectedDate,
                                    selectedStatus,
                                    AttendanceMethod.GPS,
                                    gpsSnapshot.capturedAtTime,
                                    "",
                                    gpsSnapshot,
                                    notes.trim()
                                )
                                notes = ""
                            },
                            enabled = chosen != null && gpsSnapshot != null,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("submit_gps_checkin_button")
                        ) {
                            Text("Simpan Check-in GPS (${chosen?.name ?: "-"})")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthlyRecapAndFingerprintTab(
    personnel: List<Personnel>,
    monthlyRecap: List<MonthlyRecapRow>,
    selectedDate: String,
    selectedMonth: String,
    onShiftMonth: (Int) -> Unit,
    onCommitFingerprintImport: (List<FingerprintImportRow>, () -> Unit) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val statusColors = LocalPpsuStatusColors.current
    var fpPreview by remember { mutableStateOf<List<FingerprintImportRow>?>(null) }

    val importFpLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                val parsed = CsvAndGeoUtils.parseFingerprintCsv(raw, personnel, selectedDate)
                if (parsed.isEmpty()) {
                    onNotify("File fingerprint kosong atau format kolom tidak terbaca.")
                } else {
                    fpPreview = parsed
                }
            } catch (e: Exception) {
                onNotify("Gagal membaca file fingerprint: ${e.localizedMessage}")
            }
        }
    }

    val exportRecapLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            try {
                val csv = CsvAndGeoUtils.exportMonthlyAttendanceCsv(selectedMonth, monthlyRecap)
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(csv.toByteArray(Charsets.UTF_8))
                }
                onNotify("Rekap absensi bulan $selectedMonth berhasil diekspor ke CSV/Excel.")
            } catch (e: Exception) {
                onNotify("Gagal mengekspor rekap: ${e.localizedMessage}")
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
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
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { onShiftMonth(-1) }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Bulan sebelumnya")
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Rekap Bulanan",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = selectedMonth,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = { onShiftMonth(1) }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Bulan berikutnya")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                importFpLauncher.launch(arrayOf("text/*", "text/csv", "application/csv", "*/*"))
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("import_fingerprint_button")
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Impor Fingerprint", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = {
                                exportRecapLauncher.launch("rekap_absensi_ppsu_$selectedMonth.csv")
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_recap_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export Excel", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Text(
                        text = "Format CSV/TSV fingerprint yang didukung: kolom PIN/ID, Nama, Tanggal (YYYY-MM-DD / DD/MM/YYYY), Jam Masuk, Jam Pulang.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (monthlyRecap.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Default.Fingerprint,
                    title = "Belum Ada Data Rekap",
                    description = "Tambahkan personil dan catat absensi harian atau impor log mesin fingerprint untuk melihat rekap bulanan."
                )
            }
        } else {
            items(monthlyRecap, key = { it.personnel.id }) { row ->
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
                                    text = row.personnel.name,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "${row.personnel.pjlpCode} • ${row.personnel.zone}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPillBadge(
                                text = "Disiplin ${row.disciplinePercent}%",
                                containerColor = if (row.disciplinePercent >= 85) statusColors.successBg else statusColors.warningBg,
                                contentColor = if (row.disciplinePercent >= 85) statusColors.successOnBg else statusColors.warningOnBg
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            RecapCountPill("H", row.hadir, statusColors.successBg, statusColors.successOnBg)
                            RecapCountPill("T", row.terlambat, statusColors.warningBg, statusColors.warningOnBg)
                            RecapCountPill("I", row.izin, statusColors.infoBg, statusColors.infoOnBg)
                            RecapCountPill("S", row.sakit, statusColors.purpleBg, statusColors.purple)
                            RecapCountPill("C", row.cuti, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                            RecapCountPill("A", row.alfa, statusColors.dangerBg, statusColors.dangerOnBg)
                        }
                    }
                }
            }
        }
    }

    fpPreview?.let { rows ->
        val matchedCount = rows.count { it.matchedPersonnel != null }
        AlertDialog(
            onDismissRequest = { fpPreview = null },
            title = { Text("Pratinjau Impor Fingerprint") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Cocok dengan database: $matchedCount dari ${rows.size} baris.",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    rows.take(6).forEach { r ->
                        val statusText = if (r.matchedPersonnel != null) {
                            "✓ ${r.matchedPersonnel.name} (${r.date} ${r.checkInTime} - ${r.inferredStatus.label})"
                        } else {
                            "✕ Tidak cocok: ${r.rawNameOrPin}"
                        }
                        Text(text = statusText, style = MaterialTheme.typography.bodySmall)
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
                Button(
                    onClick = { onCommitFingerprintImport(rows) { fpPreview = null } },
                    enabled = matchedCount > 0
                ) {
                    Text("Simpan $matchedCount Absensi")
                }
            },
            dismissButton = {
                TextButton(onClick = { fpPreview = null }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun RecapCountPill(
    code: String,
    count: Int,
    bg: androidx.compose.ui.graphics.Color,
    fg: androidx.compose.ui.graphics.Color
) {
    Surface(color = bg, contentColor = fg, shape = RoundedCornerShape(8.dp)) {
        Text(
            text = "$code:$count",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold
            ),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
