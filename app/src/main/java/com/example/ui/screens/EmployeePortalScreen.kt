package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.AttendanceRecord
import com.example.data.AttendanceStatus
import com.example.data.CsvAndGeoUtils
import com.example.data.GpsSnapshot
import com.example.data.LeaveRequest
import com.example.data.LeaveStatus
import com.example.data.Personnel
import com.example.data.PetamburanConstants
import com.example.data.SdmFirestoreRepository
import com.example.data.UiState
import com.example.data.WarningLetter
import com.example.data.WarningStatus
import com.example.firebase.signOutGoogle
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.LoadingStatePanel
import com.example.ui.components.MetricKpiCard
import com.example.ui.components.PersonnelAvatar
import com.example.ui.components.StatusPillBadge
import com.example.ui.components.attendanceStatusColors
import com.example.ui.theme.LocalPpsuStatusColors
import com.example.ui.theme.MonoFontFamily
import com.example.viewmodel.EmployeePortalViewModel
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import java.util.Locale

private enum class EmployeeTab(
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME("Beranda", Icons.Filled.Home, Icons.Outlined.Home, "emp_nav_home"),
    ATTENDANCE("Absen GPS", Icons.Filled.LocationOn, Icons.Outlined.LocationOn, "emp_nav_attendance"),
    LEAVE("Izin & Cuti", Icons.Filled.EventNote, Icons.Outlined.EventNote, "emp_nav_leave"),
    PROFILE("Biodata & SP", Icons.Filled.Badge, Icons.Outlined.Badge, "emp_nav_profile")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmployeePortalShell(
    currentUserId: String,
    employeeEmail: String,
    displayName: String,
    canClaimInitialAdmin: Boolean,
    isClaimingAdmin: Boolean,
    claimAdminError: String?,
    onClaimInitialAdmin: () -> Unit,
    onRetryRoleCheck: () -> Unit,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val empViewModel: EmployeePortalViewModel = viewModel(
        key = "emp_$currentUserId",
        factory = viewModelFactory {
            initializer {
                EmployeePortalViewModel(SdmFirestoreRepository(context.applicationContext))
            }
        }
    )

    val profileState by empViewModel.myProfileState.collectAsStateWithLifecycle()
    val attendanceState by empViewModel.myAttendanceState.collectAsStateWithLifecycle()
    val leaveState by empViewModel.myLeaveState.collectAsStateWithLifecycle()
    val warningState by empViewModel.myWarningState.collectAsStateWithLifecycle()
    val gpsSnapshot by empViewModel.gpsSnapshot.collectAsStateWithLifecycle()
    val isBusy by empViewModel.isBusy.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(EmployeeTab.HOME) }
    var showSignOutDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = currentTab != EmployeeTab.HOME) {
        currentTab = EmployeeTab.HOME
    }

    LaunchedEffect(empViewModel) {
        empViewModel.snackbarMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val myProfile = (profileState as? UiState.Success)?.data
    val myAttendance = (attendanceState as? UiState.Success)?.data ?: emptyList()
    val myLeaves = (leaveState as? UiState.Success)?.data ?: emptyList()
    val myWarnings = (warningState as? UiState.Success)?.data ?: emptyList()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "Portal Personil PPSU",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Akses Pribadi Terisolasi • $employeeEmail",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { showSignOutDialog = true },
                            modifier = Modifier.testTag("employee_sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = stringResource(R.string.cd_sign_out),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            },
            bottomBar = {
                if (!isExpanded && myProfile != null) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        EmployeeTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.title
                                    )
                                },
                                label = { Text(tab.title, maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isExpanded && myProfile != null) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        EmployeeTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.title
                                    )
                                },
                                label = { Text(tab.title, maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val contentModifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 820.dp)

                    when (val pState = profileState) {
                        is UiState.Loading -> LoadingStatePanel("Memuat data pribadi Anda dari cloud...")
                        is UiState.Error -> EmptyStatePanel(
                            icon = Icons.Default.Lock,
                            title = "Gagal Memuat Profil Personil",
                            description = pState.message,
                            actionLabel = "Coba Muat Ulang",
                            onAction = onRetryRoleCheck
                        )
                        is UiState.Success -> {
                            val profile = pState.data
                            if (profile == null) {
                                UnlinkedEmployeeScreen(
                                    employeeEmail = employeeEmail,
                                    displayName = displayName,
                                    canClaimInitialAdmin = canClaimInitialAdmin,
                                    isClaimingAdmin = isClaimingAdmin,
                                    claimAdminError = claimAdminError,
                                    onClaimInitialAdmin = onClaimInitialAdmin,
                                    onCopyEmail = { empViewModel.notifyMessage("Email disalin ke papan klip.") },
                                    onRefresh = onRetryRoleCheck,
                                    onSignOutClick = { showSignOutDialog = true },
                                    modifier = contentModifier
                                )
                            } else {
                                when (currentTab) {
                                    EmployeeTab.HOME -> EmployeeHomeTab(
                                        profile = profile,
                                        myAttendance = myAttendance,
                                        myLeaves = myLeaves,
                                        myWarnings = myWarnings,
                                        onGoToGps = { currentTab = EmployeeTab.ATTENDANCE },
                                        onGoToLeave = { currentTab = EmployeeTab.LEAVE },
                                        onGoToProfile = { currentTab = EmployeeTab.PROFILE },
                                        modifier = contentModifier
                                    )
                                    EmployeeTab.ATTENDANCE -> EmployeeGpsAttendanceTab(
                                        profile = profile,
                                        myAttendance = myAttendance,
                                        gpsSnapshot = gpsSnapshot,
                                        isBusy = isBusy,
                                        onUpdateGps = empViewModel::updateGpsSnapshot,
                                        onSubmitGps = empViewModel::submitMyGpsAttendance,
                                        onNotify = empViewModel::notifyMessage,
                                        modifier = contentModifier
                                    )
                                    EmployeeTab.LEAVE -> EmployeeLeaveTab(
                                        profile = profile,
                                        myLeaves = myLeaves,
                                        onCreateLeave = empViewModel::submitMyLeaveRequest,
                                        onCancelPendingLeave = empViewModel::cancelPendingLeave,
                                        modifier = contentModifier
                                    )
                                    EmployeeTab.PROFILE -> EmployeeBiodataAndSpTab(
                                        profile = profile,
                                        myWarnings = myWarnings,
                                        onUpdateContact = empViewModel::updateMyContactProfile,
                                        modifier = contentModifier
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = { Text("Keluar dari Portal Personil?") },
            text = { Text("Anda masuk sebagai $employeeEmail. Anda dapat masuk kembali kapan saja dengan akun Google Anda.") },
            confirmButton = {
                Button(onClick = {
                    showSignOutDialog = false
                    signOutGoogle(
                        credentialManager = credentialManager,
                        scope = scope,
                        onSignOutComplete = onSignedOut
                    )
                }) {
                    Text(stringResource(R.string.sign_out))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun UnlinkedEmployeeScreen(
    employeeEmail: String,
    displayName: String,
    canClaimInitialAdmin: Boolean,
    isClaimingAdmin: Boolean,
    claimAdminError: String?,
    onClaimInitialAdmin: () -> Unit,
    onCopyEmail: () -> Unit,
    onRefresh: () -> Unit,
    onSignOutClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    val statusColors = LocalPpsuStatusColors.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (canClaimInitialAdmin) {
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primary,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AdminPanelSettings,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier
                                        .padding(10.dp)
                                        .size(24.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Apakah Anda Admin Pengelola?",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
                                )
                                Text(
                                    text = "Aktivasi satu kali untuk pengelola pertama di perangkat ini",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Text(
                            text = "Saat ini Anda masuk dengan akun $employeeEmail (Admin default adalah ${PetamburanConstants.PRIMARY_ADMIN_EMAIL}). Jika Anda pengelola Kelurahan Petamburan, ketuk tombol di bawah untuk mengaktifkan akun ini sebagai Admin Pengelola. Setelah diaktifkan, opsi ini akan terkunci permanen agar karyawan biasa tidak dapat mengakses Portal Admin.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        if (claimAdminError != null) {
                            Text(
                                text = claimAdminError,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        Button(
                            onClick = onClaimInitialAdmin,
                            enabled = !isClaimingAdmin,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("claim_initial_admin_button")
                        ) {
                            if (isClaimingAdmin) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Mengaktifkan Portal Admin...")
                            } else {
                                Icon(Icons.Default.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Aktifkan Akun Ini Sebagai Admin Pengelola")
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, statusColors.cardBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(14.dp)
                                .size(36.dp)
                        )
                    }

                    Text(
                        text = "Akun Belum Terhubung ke Data PPSU",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = "Halo ${displayName.ifBlank { "Personil PPSU" }}. Demi keamanan dan privasi, karyawan hanya dapat membuka data miliknya sendiri setelah Admin Pengelola Kelurahan Petamburan mendaftarkan email Google Anda pada profil personil.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Email Google Anda:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = employeeEmail.ifBlank { "(Email tidak terbaca)" },
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(employeeEmail))
                                    onCopyEmail()
                                },
                                modifier = Modifier.testTag("copy_employee_email_button")
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Salin email")
                            }
                        }
                    }

                    Text(
                        text = "Jika Anda karyawan/personil PPSU, berikan email di atas kepada Admin Kelurahan agar ditautkan ke data biodata Anda. Jika Anda Admin Utama, silakan masuk dengan akun ${PetamburanConstants.PRIMARY_ADMIN_EMAIL}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onRefresh,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("refresh_employee_link_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Cek Ulang")
                        }
                        OutlinedButton(
                            onClick = onSignOutClick,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Ganti Akun")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmployeeHomeTab(
    profile: Personnel,
    myAttendance: List<AttendanceRecord>,
    myLeaves: List<LeaveRequest>,
    myWarnings: List<WarningLetter>,
    onGoToGps: () -> Unit,
    onGoToLeave: () -> Unit,
    onGoToProfile: () -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalPpsuStatusColors.current
    val todayIso = remember { CsvAndGeoUtils.todayIso() }
    val monthKey = remember { CsvAndGeoUtils.currentMonthKey() }
    val todayRecord = myAttendance.firstOrNull { it.date == todayIso }
    val monthRecords = myAttendance.filter { it.monthKey == monthKey }
    val monthHadir = monthRecords.count {
        it.parsedStatus() == AttendanceStatus.HADIR || it.parsedStatus() == AttendanceStatus.TERLAMBAT
    }
    val pendingLeaves = myLeaves.count { it.parsedStatus() == LeaveStatus.MENUNGGU }
    val activeSp = myWarnings.count { it.parsedStatus() == WarningStatus.AKTIF }
    val tenure = remember(profile.contractEndDate) { CsvAndGeoUtils.calculateContractTenure(profile) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Personal Greeting Hero Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.secondary
                                )
                            )
                        )
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            PersonnelAvatar(personnel = profile, size = 56.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Surface(
                                    color = Color.White.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "${profile.pjlpCode} • ${profile.category}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = MonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = profile.name,
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                    color = Color.White
                                )
                                Text(
                                    text = "${profile.zone} • ${profile.shift}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.9f)
                                )
                            }
                        }

                        Surface(
                            color = Color.White.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Data Anda terisolasi pribadi & tersinkronisasi langsung ke Admin Kelurahan.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }

        // Today Attendance Status Card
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
                            text = "Absensi Hari Ini (${CsvAndGeoUtils.formatDisplayDate(todayIso)})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        if (todayRecord != null) {
                            val (bg, fg) = attendanceStatusColors(todayRecord.parsedStatus())
                            StatusPillBadge(todayRecord.parsedStatus().label, bg, fg)
                        } else {
                            StatusPillBadge("Belum Absen", statusColors.warningBg, statusColors.warningOnBg)
                        }
                    }

                    if (todayRecord != null) {
                        Text(
                            text = "Masuk: ${todayRecord.checkInTime.ifBlank { "-" }}  •  Pulang: ${todayRecord.checkOutTime.ifBlank { "Belum absen pulang" }}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Text(
                            text = "Silakan lakukan absen masuk berbasis GPS lapangan agar tercatat langsung di rekap Admin Kelurahan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Button(
                        onClick = onGoToGps,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("employee_quick_gps_button")
                    ) {
                        Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            when {
                                todayRecord == null -> "Absen Masuk GPS Sekarang"
                                todayRecord.checkOutTime.isBlank() -> "Catat Absen Pulang GPS"
                                else -> "Lihat Riwayat Absensi Saya"
                            }
                        )
                    }
                }
            }
        }

        // Personal KPI Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricKpiCard(
                    title = "Hadir Bulan Ini",
                    value = "$monthHadir Hari",
                    subtitle = "Periode $monthKey",
                    icon = Icons.Default.CheckCircle,
                    iconBg = statusColors.successBg,
                    iconTint = statusColors.success,
                    modifier = Modifier.weight(1f)
                )
                MetricKpiCard(
                    title = "Kontrak PJLP",
                    value = tenure.label,
                    subtitle = if (activeSp > 0) "$activeSp SP Aktif" else "Disiplin Aman",
                    icon = Icons.Default.Schedule,
                    iconBg = if (activeSp > 0) statusColors.dangerBg else statusColors.infoBg,
                    iconTint = if (activeSp > 0) statusColors.danger else statusColors.info,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Quick Links
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onGoToLeave,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Ajukan Izin/Cuti ($pendingLeaves)")
                }
                OutlinedButton(
                    onClick = onGoToProfile,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Biodata & SP Saya")
                }
            }
        }
    }
}

@SuppressLint("MissingPermission")
@Composable
private fun EmployeeGpsAttendanceTab(
    profile: Personnel,
    myAttendance: List<AttendanceRecord>,
    gpsSnapshot: GpsSnapshot?,
    isBusy: Boolean,
    onUpdateGps: (GpsSnapshot?) -> Unit,
    onSubmitGps: (Personnel, Boolean, GpsSnapshot, String) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val statusColors = LocalPpsuStatusColors.current
    val todayIso = remember { CsvAndGeoUtils.todayIso() }
    val todayRecord = myAttendance.firstOrNull { it.date == todayIso }
    var isLocating by remember { mutableStateOf(false) }
    var noteText by remember { mutableStateOf("") }

    fun fetchLocation() {
        isLocating = true
        val fused = LocationServices.getFusedLocationProviderClient(context)
        val cts = CancellationTokenSource()
        fused.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
            .addOnSuccessListener { loc ->
                isLocating = false
                if (loc != null) {
                    val dist = CsvAndGeoUtils.haversineMeters(
                        loc.latitude, loc.longitude,
                        PetamburanConstants.KELURAHAN_LAT, PetamburanConstants.KELURAHAN_LNG
                    )
                    val label = if (dist <= 500) {
                        "Area ${PetamburanConstants.KELURAHAN_LABEL}"
                    } else {
                        "Lapangan (${String.format(Locale.US, "%.0f", dist)} m dari Kelurahan)"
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
                    onNotify("Titik GPS Anda berhasil dikunci.")
                } else {
                    onNotify("Lokasi GPS belum terdeteksi. Pastikan GPS perangkat aktif.")
                }
            }
            .addOnFailureListener { err ->
                isLocating = false
                onNotify("Gagal membaca GPS: ${err.localizedMessage}")
            }
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        val ok = granted[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            granted[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (ok) fetchLocation() else onNotify("Izin lokasi diperlukan untuk absensi GPS mandiri.")
    }

    fun requestGps() {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (fine || coarse) {
            fetchLocation()
        } else {
            permLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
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
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Absensi GPS Mandiri — ${profile.name}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
                    )
                    Text(
                        text = "Zona tugas: ${profile.zone} • Shift: ${profile.shift}. Hasil absensi langsung masuk ke database Admin Kelurahan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Button(
                        onClick = { requestGps() },
                        enabled = !isLocating && !isBusy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("employee_lock_gps_button")
                    ) {
                        if (isLocating) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Mengunci Koordinat GPS...")
                        } else {
                            Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Ambil Lokasi GPS Saya")
                        }
                    }

                    if (gpsSnapshot != null) {
                        Surface(
                            color = statusColors.successBg,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = gpsSnapshot.label,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = statusColors.successOnBg
                                )
                                Text(
                                    text = "Lat ${String.format(Locale.US, "%.5f", gpsSnapshot.latitude)}, Lng ${String.format(Locale.US, "%.5f", gpsSnapshot.longitude)} • Pukul ${gpsSnapshot.capturedAtTime}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = statusColors.successOnBg
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        label = { Text("Catatan Kegiatan Lapangan (Opsional)") },
                        placeholder = { Text("Contoh: Pembersihan saluran Jl. Petamburan II") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    val canCheckIn = todayRecord == null && gpsSnapshot != null && !isBusy
                    val canCheckOut = todayRecord != null && todayRecord.checkOutTime.isBlank() && gpsSnapshot != null && !isBusy

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                gpsSnapshot?.let { snap ->
                                    onSubmitGps(profile, false, snap, noteText)
                                    noteText = ""
                                }
                            },
                            enabled = canCheckIn,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("employee_gps_checkin_button")
                        ) {
                            Text(if (todayRecord != null) "Sudah Masuk" else "Absen Masuk")
                        }
                        OutlinedButton(
                            onClick = {
                                gpsSnapshot?.let { snap ->
                                    onSubmitGps(profile, true, snap, noteText)
                                    noteText = ""
                                }
                            },
                            enabled = canCheckOut,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("employee_gps_checkout_button")
                        ) {
                            Text(
                                if (todayRecord?.checkOutTime?.isNotBlank() == true) "Sudah Pulang"
                                else "Absen Pulang"
                            )
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Riwayat Absensi Pribadi (${myAttendance.size} Catatan)",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
        }

        if (myAttendance.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Default.LocationOn,
                    title = "Belum Ada Riwayat Absensi",
                    description = "Catatan absensi Anda dari GPS mandiri, operator, atau fingerprint akan tampil di sini."
                )
            }
        } else {
            items(myAttendance, key = { it.id }) { rec ->
                val (bg, fg) = attendanceStatusColors(rec.parsedStatus())
                Card(
                    shape = RoundedCornerShape(14.dp),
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
                                text = CsvAndGeoUtils.formatDisplayDate(rec.date),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Masuk ${rec.checkInTime.ifBlank { "-" }} • Pulang ${rec.checkOutTime.ifBlank { "-" }} • ${rec.parsedMethod().label}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (rec.notes.isNotBlank()) {
                                Text(
                                    text = rec.notes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusPillBadge(rec.parsedStatus().label, bg, fg)
                    }
                }
            }
        }
    }
}
