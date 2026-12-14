package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AppUserRole
import com.example.data.ResolvedUserAccess
import com.example.data.SdmFirestoreRepository
import com.example.data.UiState
import com.example.firebase.configureAppCheck
import com.example.firebase.signOutGoogle
import com.example.ui.components.LoadingStatePanel
import com.example.ui.screens.AiAdvisorScreen
import com.example.ui.screens.AttendanceScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EmployeePortalShell
import com.example.ui.screens.PersonnelScreen
import com.example.ui.screens.SdmOperationsScreen
import com.example.ui.theme.PpsuPetamburanTheme
import com.example.viewmodel.AiAdvisorViewModel
import com.example.viewmodel.SdmViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

private enum class AdminMainTab(
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    DASHBOARD("Beranda", Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "nav_dashboard"),
    PERSONNEL("Personil", Icons.Filled.Groups, Icons.Outlined.Groups, "nav_personnel"),
    ATTENDANCE("Absensi", Icons.Filled.FactCheck, Icons.Outlined.FactCheck, "nav_attendance"),
    SDM("SDM & Akses", Icons.Filled.AdminPanelSettings, Icons.Outlined.AdminPanelSettings, "nav_sdm"),
    AI("AI SDM", Icons.Filled.Psychology, Icons.Outlined.Psychology, "nav_ai")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent BEFORE UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            PpsuPetamburanTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    PpsuAppRoot()
                }
            }
        }
    }
}

@Composable
private fun PpsuAppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = user.uid
        // Scope role resolution & portals strictly to authenticated UID
        key(uid) {
            RoleRoutedShell(
                currentUserId = uid,
                displayName = user.displayName ?: user.email.orEmpty(),
                rawEmail = user.email.orEmpty(),
                onSignedOut = { currentUser = null }
            )
        }
    }
}

/**
 * Resolves the user's verified role against Firestore before instantiating either:
 * - Portal Admin Pengelola (full organization database)
 * - Portal Karyawan / Personil PPSU (strictly isolated own-data queries only)
 */
@Composable
private fun RoleRoutedShell(
    currentUserId: String,
    displayName: String,
    rawEmail: String,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember(context) { SdmFirestoreRepository(context.applicationContext) }
    var roleCheckNonce by remember { mutableIntStateOf(0) }
    var resolvedAccess by remember { mutableStateOf(ResolvedUserAccess(role = AppUserRole.CHECKING)) }
    var isClaimingAdmin by remember { mutableStateOf(false) }
    var claimAdminError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(currentUserId, roleCheckNonce) {
        resolvedAccess = ResolvedUserAccess(role = AppUserRole.CHECKING)
        resolvedAccess = repository.resolveCurrentUserAccess()
    }

    when (resolvedAccess.role) {
        AppUserRole.CHECKING -> {
            LoadingStatePanel("Memverifikasi hak akses Portal Admin / Karyawan...")
        }
        AppUserRole.ADMIN -> {
            PpsuAdminShell(
                currentUserId = currentUserId,
                operatorName = displayName,
                operatorEmail = resolvedAccess.email.ifBlank { rawEmail },
                isPrimaryAdmin = resolvedAccess.isPrimaryAdmin,
                onSignedOut = onSignedOut
            )
        }
        AppUserRole.EMPLOYEE -> {
            EmployeePortalShell(
                currentUserId = currentUserId,
                employeeEmail = resolvedAccess.email.ifBlank { rawEmail.trim().lowercase() },
                displayName = displayName,
                canClaimInitialAdmin = resolvedAccess.canClaimInitialAdmin,
                isClaimingAdmin = isClaimingAdmin,
                claimAdminError = claimAdminError,
                onClaimInitialAdmin = {
                    claimAdminError = null
                    isClaimingAdmin = true
                    scope.launch {
                        val res = repository.claimInitialAdmin(displayName)
                        isClaimingAdmin = false
                        res.onSuccess {
                            roleCheckNonce++
                        }.onFailure { err ->
                            claimAdminError = err.localizedMessage ?: "Gagal mengaktifkan admin pengelola."
                        }
                    }
                },
                onRetryRoleCheck = { roleCheckNonce++ },
                onSignedOut = onSignedOut
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PpsuAdminShell(
    currentUserId: String,
    operatorName: String,
    operatorEmail: String,
    isPrimaryAdmin: Boolean,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val sdmViewModel: SdmViewModel = viewModel(
        key = "sdm_admin_$currentUserId",
        factory = viewModelFactory {
            initializer {
                SdmViewModel(SdmFirestoreRepository(context.applicationContext))
            }
        }
    )
    val aiViewModel: AiAdvisorViewModel = viewModel(key = "ai_admin_$currentUserId")

    val adminsState by sdmViewModel.adminsState.collectAsStateWithLifecycle()
    val personnelState by sdmViewModel.personnelState.collectAsStateWithLifecycle()
    val attendanceState by sdmViewModel.attendanceState.collectAsStateWithLifecycle()
    val leaveState by sdmViewModel.leaveState.collectAsStateWithLifecycle()
    val warningState by sdmViewModel.warningState.collectAsStateWithLifecycle()
    val zonesState by sdmViewModel.zonesState.collectAsStateWithLifecycle()

    val filteredPersonnel by sdmViewModel.filteredPersonnel.collectAsStateWithLifecycle()
    val personnelFilter by sdmViewModel.personnelFilter.collectAsStateWithLifecycle()
    val selectedIds by sdmViewModel.selectedPersonnelIds.collectAsStateWithLifecycle()
    val duplicateOrdinals by sdmViewModel.duplicateOrdinals.collectAsStateWithLifecycle()
    val activeWarningsByPerson by sdmViewModel.activeHighestWarningByPerson.collectAsStateWithLifecycle()
    val monthlyRecap by sdmViewModel.monthlyRecapRows.collectAsStateWithLifecycle()

    val selectedDate by sdmViewModel.selectedDate.collectAsStateWithLifecycle()
    val selectedMonth by sdmViewModel.selectedMonth.collectAsStateWithLifecycle()
    val attendanceZoneFilter by sdmViewModel.attendanceZoneFilter.collectAsStateWithLifecycle()
    val gpsSnapshot by sdmViewModel.gpsSnapshot.collectAsStateWithLifecycle()
    val aiUiState by aiViewModel.uiState.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(AdminMainTab.DASHBOARD) }
    var attendanceSubTabRequest by remember { mutableIntStateOf(0) }
    var showSignOutDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = currentTab != AdminMainTab.DASHBOARD) {
        currentTab = AdminMainTab.DASHBOARD
    }

    LaunchedEffect(sdmViewModel) {
        sdmViewModel.snackbarMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val allAdmins = (adminsState as? UiState.Success)?.data ?: emptyList()
    val allPersonnel = (personnelState as? UiState.Success)?.data ?: emptyList()
    val allAttendance = (attendanceState as? UiState.Success)?.data ?: emptyList()
    val allLeaves = (leaveState as? UiState.Success)?.data ?: emptyList()
    val allWarnings = (warningState as? UiState.Success)?.data ?: emptyList()
    val allZones = (zonesState as? UiState.Success)?.data ?: emptyList()

    val isInitialLoading = personnelState is UiState.Loading && allPersonnel.isEmpty()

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
                                text = when (currentTab) {
                                    AdminMainTab.DASHBOARD -> "Portal Admin • PPSU Petamburan"
                                    AdminMainTab.PERSONNEL -> "Direktori & Biodata Personil"
                                    AdminMainTab.ATTENDANCE -> "Absensi & Rekap Bulanan"
                                    AdminMainTab.SDM -> "Zona RW, Cuti, SP & Akses"
                                    AdminMainTab.AI -> "Asisten AI Evaluasi SDM"
                                },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${if (isPrimaryAdmin) "Admin Utama" else "Admin Pengelola"} • $operatorEmail",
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
                            modifier = Modifier.testTag("sign_out_button")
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
                if (!isExpanded) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        AdminMainTab.entries.forEach { tab ->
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
                if (isExpanded) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        AdminMainTab.entries.forEach { tab ->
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
                        .widthIn(max = 880.dp)

                    if (isInitialLoading) {
                        LoadingStatePanel("Memuat database terpadu SIM-SDM PPSU Petamburan...")
                    } else {
                        when (currentTab) {
                            AdminMainTab.DASHBOARD -> DashboardScreen(
                                operatorName = operatorName,
                                personnel = allPersonnel,
                                attendance = allAttendance,
                                leaveRequests = allLeaves,
                                warnings = allWarnings,
                                zones = allZones,
                                onNavigateToPersonnel = { currentTab = AdminMainTab.PERSONNEL },
                                onNavigateToAttendance = {
                                    attendanceSubTabRequest = 0
                                    currentTab = AdminMainTab.ATTENDANCE
                                },
                                onNavigateToGps = {
                                    attendanceSubTabRequest = 1
                                    currentTab = AdminMainTab.ATTENDANCE
                                },
                                onNavigateToSdm = { currentTab = AdminMainTab.SDM },
                                onNavigateToAi = { currentTab = AdminMainTab.AI },
                                onSeedDefaultZones = { sdmViewModel.seedDefaultZones() },
                                modifier = contentModifier
                            )
                            AdminMainTab.PERSONNEL -> PersonnelScreen(
                                allPersonnel = allPersonnel,
                                filteredPersonnel = filteredPersonnel,
                                filterState = personnelFilter,
                                selectedIds = selectedIds,
                                duplicateOrdinals = duplicateOrdinals,
                                activeWarningsByPerson = activeWarningsByPerson,
                                zones = allZones,
                                onSearchChange = sdmViewModel::updateSearchQuery,
                                onZoneFilterChange = sdmViewModel::updateZoneFilter,
                                onGenderFilterChange = sdmViewModel::updateGenderFilter,
                                onCategoryFilterChange = sdmViewModel::updateCategoryFilter,
                                onViewModeChange = sdmViewModel::updateViewMode,
                                onToggleSelect = sdmViewModel::toggleSelectPersonnel,
                                onDeleteSelected = sdmViewModel::deleteSelectedPersonnel,
                                onSavePersonnel = sdmViewModel::savePersonnel,
                                onDeletePersonnel = sdmViewModel::deletePersonnel,
                                onIssueWarning = sdmViewModel::issueWarningLetter,
                                onImportZoneRoster = sdmViewModel::commitZoneRosterImport,
                                onNotify = sdmViewModel::notifyMessage,
                                modifier = contentModifier
                            )
                            AdminMainTab.ATTENDANCE -> AttendanceScreen(
                                initialSubTab = attendanceSubTabRequest,
                                personnel = allPersonnel,
                                attendance = allAttendance,
                                monthlyRecap = monthlyRecap,
                                zones = allZones,
                                selectedDate = selectedDate,
                                selectedMonth = selectedMonth,
                                zoneFilter = attendanceZoneFilter,
                                gpsSnapshot = gpsSnapshot,
                                onShiftDate = sdmViewModel::shiftAttendanceDate,
                                onShiftMonth = sdmViewModel::shiftRecapMonth,
                                onZoneFilterChange = sdmViewModel::setAttendanceZoneFilter,
                                onMarkAttendance = sdmViewModel::markAttendance,
                                onMarkAllPresent = sdmViewModel::markAllActivePresent,
                                onUpdateGps = sdmViewModel::updateGpsSnapshot,
                                onCommitFingerprintImport = sdmViewModel::commitFingerprintImport,
                                onNotify = sdmViewModel::notifyMessage,
                                modifier = contentModifier
                            )
                            AdminMainTab.SDM -> SdmOperationsScreen(
                                admins = allAdmins,
                                personnel = allPersonnel,
                                zones = allZones,
                                leaveRequests = allLeaves,
                                warnings = allWarnings,
                                onAddCoAdmin = sdmViewModel::addCoAdmin,
                                onRemoveCoAdmin = sdmViewModel::removeCoAdmin,
                                onLinkEmployeeEmail = { target, email, onDone ->
                                    sdmViewModel.savePersonnel(target.copy(employeeEmail = email), onDone)
                                },
                                onSaveZone = sdmViewModel::saveZone,
                                onSeedDefaultZones = sdmViewModel::seedDefaultZones,
                                onDeleteZone = sdmViewModel::deleteZone,
                                onCreateLeave = sdmViewModel::createLeaveRequest,
                                onReviewLeave = sdmViewModel::reviewLeaveRequest,
                                onDeleteLeave = sdmViewModel::deleteLeaveRequest,
                                onIssueWarning = sdmViewModel::issueWarningLetter,
                                onResolveWarning = sdmViewModel::resolveWarningLetter,
                                onDeleteWarning = sdmViewModel::deleteWarningLetter,
                                modifier = contentModifier
                            )
                            AdminMainTab.AI -> AiAdvisorScreen(
                                uiState = aiUiState,
                                onRunAnalysis = { title, question ->
                                    val summary = sdmViewModel.buildOperationalSummaryForAi()
                                    aiViewModel.analyzeSdm(title, question, summary)
                                },
                                onReset = aiViewModel::reset,
                                onNotify = sdmViewModel::notifyMessage,
                                modifier = contentModifier
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = { Text("Keluar dari Portal Admin?") },
            text = { Text("Anda masuk sebagai $operatorName ($operatorEmail). Data tetap tersimpan aman di cloud Firestore.") },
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
