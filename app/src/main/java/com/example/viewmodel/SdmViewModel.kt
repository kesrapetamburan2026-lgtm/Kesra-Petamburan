package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AttendanceMethod
import com.example.data.AttendanceRecord
import com.example.data.AttendanceStatus
import com.example.data.ContractUrgency
import com.example.data.CsvAndGeoUtils
import com.example.data.FingerprintImportRow
import com.example.data.GpsSnapshot
import com.example.data.LeaveRequest
import com.example.data.LeaveStatus
import com.example.data.LeaveType
import com.example.data.MonthlyRecapRow
import com.example.data.Personnel
import com.example.data.PersonnelFilterState
import com.example.data.PersonnelViewMode
import com.example.data.SdmFirestoreRepository
import com.example.data.UiState
import com.example.data.WarningLetter
import com.example.data.WarningLevel
import com.example.data.WarningStatus
import com.example.data.WorkZone
import com.example.data.ZoneRosterImportRow
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SdmViewModel(
    private val repository: SdmFirestoreRepository
) : ViewModel() {

    private fun <T> Flow<T>.toUiState(defaultError: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                emit(UiState.Error(rootError.localizedMessage ?: defaultError))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val adminsState: StateFlow<UiState<List<com.example.data.AdminUser>>> =
        repository.observeAdmins().toUiState("Gagal memuat daftar admin pengelola")

    val personnelState: StateFlow<UiState<List<Personnel>>> =
        repository.observeAllPersonnel().toUiState("Gagal memuat daftar personil")

    val attendanceState: StateFlow<UiState<List<AttendanceRecord>>> =
        repository.observeAllAttendance().toUiState("Gagal memuat data absensi")

    val leaveState: StateFlow<UiState<List<LeaveRequest>>> =
        repository.observeAllLeaveRequests().toUiState("Gagal memuat data izin & cuti")

    val warningState: StateFlow<UiState<List<WarningLetter>>> =
        repository.observeAllWarningLetters().toUiState("Gagal memuat data Surat Peringatan")

    val zonesState: StateFlow<UiState<List<WorkZone>>> =
        repository.observeZones().toUiState("Gagal memuat data zona wilayah")

    private val _personnelFilter = MutableStateFlow(PersonnelFilterState())
    val personnelFilter: StateFlow<PersonnelFilterState> = _personnelFilter.asStateFlow()

    private val _selectedPersonnelIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedPersonnelIds: StateFlow<Set<String>> = _selectedPersonnelIds.asStateFlow()

    private val _selectedDate = MutableStateFlow(CsvAndGeoUtils.todayIso())
    val selectedDate: StateFlow<String> = _selectedDate.asStateFlow()

    private val _selectedMonth = MutableStateFlow(CsvAndGeoUtils.currentMonthKey())
    val selectedMonth: StateFlow<String> = _selectedMonth.asStateFlow()

    private val _attendanceZoneFilter = MutableStateFlow("ALL")
    val attendanceZoneFilter: StateFlow<String> = _attendanceZoneFilter.asStateFlow()

    private val _gpsSnapshot = MutableStateFlow<GpsSnapshot?>(null)
    val gpsSnapshot: StateFlow<GpsSnapshot?> = _gpsSnapshot.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    val filteredPersonnel: StateFlow<List<Personnel>> = combine(
        personnelState,
        personnelFilter
    ) { state, filter ->
        val list = (state as? UiState.Success)?.data ?: emptyList()
        list.filter { p ->
            if (filter.zone != "ALL" && p.zone != filter.zone) return@filter false
            if (filter.gender != "ALL" && p.gender != filter.gender) return@filter false
            if (filter.category != "ALL" && p.category != filter.category) return@filter false
            if (filter.status != "ALL" && p.status != filter.status) return@filter false
            if (filter.query.isNotBlank()) {
                val q = filter.query.trim().lowercase()
                val matches = p.name.lowercase().contains(q) ||
                    p.employeeEmail.lowercase().contains(q) ||
                    p.pjlpCode.lowercase().contains(q) ||
                    p.pin.lowercase().contains(q) ||
                    p.nik.lowercase().contains(q) ||
                    p.kkNumber.lowercase().contains(q) ||
                    p.bpjsKesehatan.lowercase().contains(q) ||
                    p.bpjsKetenagakerjaan.lowercase().contains(q) ||
                    p.address.lowercase().contains(q) ||
                    p.zone.lowercase().contains(q)
                if (!matches) return@filter false
            }
            true
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val duplicateOrdinals: StateFlow<Map<String, Int>> = personnelState.map { state ->
        val list = (state as? UiState.Success)?.data ?: emptyList()
        CsvAndGeoUtils.computeDuplicateNameOrdinals(list)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    val activeHighestWarningByPerson: StateFlow<Map<String, WarningLevel>> = warningState.map { state ->
        val warnings = (state as? UiState.Success)?.data ?: emptyList()
        warnings
            .filter { it.parsedStatus() == WarningStatus.AKTIF }
            .groupBy { it.personnelId }
            .mapValues { (_, items) ->
                items.maxBy { it.parsedLevel().severityRank }.parsedLevel()
            }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    val monthlyRecapRows: StateFlow<List<MonthlyRecapRow>> = combine(
        personnelState,
        attendanceState,
        selectedMonth
    ) { pState, aState, month ->
        val personnel = (pState as? UiState.Success)?.data ?: emptyList()
        val records = ((aState as? UiState.Success)?.data ?: emptyList())
            .filter { it.monthKey == month }
            .groupBy { it.personnelId }

        personnel.map { p ->
            val pRecs = records[p.id] ?: emptyList()
            MonthlyRecapRow(
                personnel = p,
                hadir = pRecs.count { it.parsedStatus() == AttendanceStatus.HADIR },
                terlambat = pRecs.count { it.parsedStatus() == AttendanceStatus.TERLAMBAT },
                izin = pRecs.count { it.parsedStatus() == AttendanceStatus.IZIN },
                sakit = pRecs.count { it.parsedStatus() == AttendanceStatus.SAKIT },
                cuti = pRecs.count { it.parsedStatus() == AttendanceStatus.CUTI },
                alfa = pRecs.count { it.parsedStatus() == AttendanceStatus.ALFA }
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    fun updateSearchQuery(query: String) = _personnelFilter.update { it.copy(query = query) }
    fun updateZoneFilter(zone: String) = _personnelFilter.update { it.copy(zone = zone) }
    fun updateGenderFilter(gender: String) = _personnelFilter.update { it.copy(gender = gender) }
    fun updateCategoryFilter(category: String) = _personnelFilter.update { it.copy(category = category) }
    fun updateStatusFilter(status: String) = _personnelFilter.update { it.copy(status = status) }
    fun updateViewMode(mode: PersonnelViewMode) = _personnelFilter.update { it.copy(viewMode = mode) }

    fun toggleSelectPersonnel(id: String) {
        _selectedPersonnelIds.update { current ->
            if (id in current) current - id else current + id
        }
    }

    fun clearSelection() {
        _selectedPersonnelIds.value = emptySet()
    }

    fun setAttendanceDate(iso: String) {
        _selectedDate.value = iso
    }

    fun shiftAttendanceDate(daysDelta: Int) {
        _selectedDate.value = CsvAndGeoUtils.shiftIsoDate(_selectedDate.value, daysDelta)
    }

    fun shiftRecapMonth(monthsDelta: Int) {
        _selectedMonth.value = CsvAndGeoUtils.shiftMonthKey(_selectedMonth.value, monthsDelta)
    }

    fun setAttendanceZoneFilter(zone: String) {
        _attendanceZoneFilter.value = zone
    }

    fun updateGpsSnapshot(snapshot: GpsSnapshot?) {
        _gpsSnapshot.value = snapshot
    }

    fun notifyMessage(msg: String) {
        _snackbarMessages.tryEmit(msg)
    }

    fun savePersonnel(personnel: Personnel, onSuccess: () -> Unit = {}) {
        val currentList = (personnelState.value as? UiState.Success)?.data ?: emptyList()
        val previousEmail = if (personnel.id.isNotBlank()) {
            currentList.firstOrNull { it.id == personnel.id }?.employeeEmail
        } else {
            null
        }
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.savePersonnel(personnel, previousEmail)
            _isBusy.value = false
            result.onSuccess {
                _snackbarMessages.tryEmit(
                    if (personnel.id.isBlank()) "Personil ${personnel.name} ditambahkan."
                    else "Biodata ${personnel.name} diperbarui."
                )
                onSuccess()
            }.onFailure { err ->
                _snackbarMessages.tryEmit("Gagal menyimpan: ${err.localizedMessage ?: "Terjadi kesalahan"}")
            }
        }
    }

    fun addCoAdmin(email: String, name: String, roleTitle: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.addCoAdmin(email, name, roleTitle)
            _isBusy.value = false
            res.onSuccess {
                _snackbarMessages.tryEmit("Admin pengelola $name ($email) berhasil ditambahkan.")
                onSuccess()
            }.onFailure { err ->
                _snackbarMessages.tryEmit("Gagal menambahkan admin: ${err.localizedMessage}")
            }
        }
    }

    fun removeCoAdmin(email: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.removeCoAdmin(email)
            _isBusy.value = false
            res.onSuccess {
                _snackbarMessages.tryEmit("Akses admin $email dicabut.")
            }.onFailure { err ->
                _snackbarMessages.tryEmit("Gagal mencabut akses admin: ${err.localizedMessage}")
            }
        }
    }

    fun deletePersonnel(personnel: Personnel) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deletePersonnel(personnel.id)
            _isBusy.value = false
            result.onSuccess {
                _selectedPersonnelIds.update { it - personnel.id }
                _snackbarMessages.tryEmit("Personil ${personnel.name} dihapus.")
            }.onFailure { err ->
                _snackbarMessages.tryEmit("Gagal menghapus: ${err.localizedMessage}")
            }
        }
    }

    fun deleteSelectedPersonnel() {
        val ids = _selectedPersonnelIds.value
        if (ids.isEmpty()) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteMultiplePersonnel(ids)
            _isBusy.value = false
            result.onSuccess {
                _selectedPersonnelIds.value = emptySet()
                _snackbarMessages.tryEmit("${ids.size} personil terpilih berhasil dihapus.")
            }.onFailure { err ->
                _snackbarMessages.tryEmit("Gagal menghapus pilihan: ${err.localizedMessage}")
            }
        }
    }

    fun markAttendance(
        personnel: Personnel,
        dateIso: String,
        status: AttendanceStatus,
        method: AttendanceMethod,
        checkInTime: String = CsvAndGeoUtils.currentTimeHm(),
        checkOutTime: String = "",
        gps: GpsSnapshot? = null,
        notes: String = ""
    ) {
        viewModelScope.launch {
            val result = repository.recordAttendance(
                personnel = personnel,
                dateIso = dateIso,
                status = status,
                method = method,
                checkInTime = checkInTime,
                checkOutTime = checkOutTime,
                gps = gps,
                notes = notes
            )
            result.onSuccess {
                _snackbarMessages.tryEmit("Absen ${personnel.name}: ${status.label} (${method.label})")
            }.onFailure { err ->
                _snackbarMessages.tryEmit("Gagal mencatat absen: ${err.localizedMessage}")
            }
        }
    }

    fun markAllActivePresent(dateIso: String, zoneFilter: String) {
        val allPersonnel = (personnelState.value as? UiState.Success)?.data ?: return
        val targets = allPersonnel.filter { p ->
            p.status == "Aktif" && (zoneFilter == "ALL" || p.zone == zoneFilter)
        }
        if (targets.isEmpty()) {
            _snackbarMessages.tryEmit("Tidak ada personil aktif pada filter ini.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val nowTime = CsvAndGeoUtils.currentTimeHm()
            var okCount = 0
            for (p in targets) {
                val res = repository.recordAttendance(
                    personnel = p,
                    dateIso = dateIso,
                    status = AttendanceStatus.HADIR,
                    method = AttendanceMethod.OPERATOR,
                    checkInTime = nowTime
                )
                if (res.isSuccess) okCount++
            }
            _isBusy.value = false
            _snackbarMessages.tryEmit("$okCount personil ditandai Hadir pada $dateIso.")
        }
    }

    fun commitFingerprintImport(rows: List<FingerprintImportRow>, onDone: () -> Unit = {}) {
        val matchedRows = rows.filter { it.matchedPersonnel != null }
        if (matchedRows.isEmpty()) {
            _snackbarMessages.tryEmit("Tidak ada baris fingerprint yang cocok dengan daftar personil.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            var saved = 0
            for (row in matchedRows) {
                val person = row.matchedPersonnel ?: continue
                val res = repository.recordAttendance(
                    personnel = person,
                    dateIso = row.date,
                    status = row.inferredStatus,
                    method = AttendanceMethod.FINGERPRINT,
                    checkInTime = row.checkInTime,
                    checkOutTime = row.checkOutTime,
                    notes = "Impor log fingerprint"
                )
                if (res.isSuccess) saved++
            }
            _isBusy.value = false
            _snackbarMessages.tryEmit("Berhasil mengimpor $saved catatan absensi fingerprint.")
            onDone()
        }
    }

    fun commitZoneRosterImport(rows: List<ZoneRosterImportRow>, onDone: () -> Unit = {}) {
        if (rows.isEmpty()) {
            _snackbarMessages.tryEmit("File jadwal zona kosong.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val existing = (personnelState.value as? UiState.Success)?.data ?: emptyList()
            val mutableExisting = existing.toMutableList()
            var updatedOrCreated = 0
            for (row in rows) {
                val current = mutableExisting.firstOrNull { it.id == row.matchedPersonnelId }
                val target = if (current != null) {
                    current.copy(zone = row.zone, shift = row.shift, role = row.role)
                } else {
                    val code = CsvAndGeoUtils.generateNextPjlpCode(mutableExisting)
                    val newPerson = Personnel(
                        pjlpCode = code,
                        name = row.name,
                        zone = row.zone,
                        shift = row.shift,
                        role = row.role
                    )
                    mutableExisting.add(newPerson)
                    newPerson
                }
                val res = repository.savePersonnel(target)
                if (res.isSuccess) updatedOrCreated++
            }
            _isBusy.value = false
            _snackbarMessages.tryEmit("$updatedOrCreated jadwal penugasan zona berhasil diimpor.")
            onDone()
        }
    }

    fun createLeaveRequest(
        personnel: Personnel,
        type: LeaveType,
        startDate: String,
        endDate: String,
        reason: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createLeaveRequest(personnel, type, startDate, endDate, reason)
            _isBusy.value = false
            res.onSuccess {
                _snackbarMessages.tryEmit("Pengajuan ${type.label} untuk ${personnel.name} tersimpan.")
                onSuccess()
            }.onFailure { err ->
                _snackbarMessages.tryEmit("Gagal menyimpan pengajuan: ${err.localizedMessage}")
            }
        }
    }

    fun reviewLeaveRequest(request: LeaveRequest, decision: LeaveStatus, note: String) {
        val allPersonnel = (personnelState.value as? UiState.Success)?.data ?: emptyList()
        val matched = allPersonnel.firstOrNull { it.id == request.personnelId }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.reviewLeaveRequest(request, decision, note, matched)
            _isBusy.value = false
            res.onSuccess {
                val extra = if (decision == LeaveStatus.DISETUJUI) " & absensi disinkronkan." else "."
                _snackbarMessages.tryEmit("Pengajuan ${request.personnelName} ${decision.label}$extra")
            }.onFailure { err ->
                _snackbarMessages.tryEmit("Gagal memproses pengajuan: ${err.localizedMessage}")
            }
        }
    }

    fun deleteLeaveRequest(request: LeaveRequest) {
        viewModelScope.launch {
            repository.deleteLeaveRequest(request.id).onSuccess {
                _snackbarMessages.tryEmit("Pengajuan ${request.personnelName} dihapus.")
            }.onFailure { err ->
                _snackbarMessages.tryEmit("Gagal menghapus: ${err.localizedMessage}")
            }
        }
    }

    fun issueWarningLetter(
        personnel: Personnel,
        level: WarningLevel,
        category: String,
        description: String,
        issuedDate: String,
        validUntilDate: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.issueWarningLetter(
                personnel, level, category, description, issuedDate, validUntilDate
            )
            _isBusy.value = false
            res.onSuccess {
                _snackbarMessages.tryEmit("${level.label} untuk ${personnel.name} diterbitkan.")
                onSuccess()
            }.onFailure { err ->
                _snackbarMessages.tryEmit("Gagal menerbitkan SP: ${err.localizedMessage}")
            }
        }
    }

    fun resolveWarningLetter(warning: WarningLetter) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.resolveWarningLetter(warning.id)
            _isBusy.value = false
            res.onSuccess {
                _snackbarMessages.tryEmit("${warning.level} ${warning.personnelName} ditandai Selesai.")
            }.onFailure { err ->
                _snackbarMessages.tryEmit("Gagal memperbarui SP: ${err.localizedMessage}")
            }
        }
    }

    fun deleteWarningLetter(warning: WarningLetter) {
        viewModelScope.launch {
            repository.deleteWarningLetter(warning.id).onSuccess {
                _snackbarMessages.tryEmit("Catatan ${warning.level} dihapus.")
            }.onFailure { err ->
                _snackbarMessages.tryEmit("Gagal menghapus: ${err.localizedMessage}")
            }
        }
    }

    fun saveZone(zone: WorkZone, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveZone(zone)
            _isBusy.value = false
            res.onSuccess {
                _snackbarMessages.tryEmit("Zona ${zone.code} berhasil disimpan.")
                onSuccess()
            }.onFailure { err ->
                _snackbarMessages.tryEmit("Gagal menyimpan zona: ${err.localizedMessage}")
            }
        }
    }

    fun seedDefaultZones() {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.seedDefaultPetamburanZones()
            _isBusy.value = false
            res.onSuccess { count ->
                _snackbarMessages.tryEmit(
                    if (count > 0) "$count zona standar RW 01–RW 11 & Posko Kelurahan ditambahkan."
                    else "Seluruh zona standar Petamburan sudah tersedia."
                )
            }.onFailure { err ->
                _snackbarMessages.tryEmit("Gagal membuat zona standar: ${err.localizedMessage}")
            }
        }
    }

    fun deleteZone(zone: WorkZone) {
        viewModelScope.launch {
            repository.deleteZone(zone.id).onSuccess {
                _snackbarMessages.tryEmit("Zona ${zone.code} dihapus.")
            }.onFailure { err ->
                _snackbarMessages.tryEmit("Gagal menghapus zona: ${err.localizedMessage}")
            }
        }
    }

    /**
     * Builds a grounded, privacy-safe operational summary for the AI SDM Advisor
     * (excludes raw NIK/KK numbers while preserving actionable SDM metrics).
     */
    fun buildOperationalSummaryForAi(): String {
        val personnel = (personnelState.value as? UiState.Success)?.data ?: emptyList()
        val attendance = (attendanceState.value as? UiState.Success)?.data ?: emptyList()
        val leaves = (leaveState.value as? UiState.Success)?.data ?: emptyList()
        val warnings = (warningState.value as? UiState.Success)?.data ?: emptyList()
        val zones = (zonesState.value as? UiState.Success)?.data ?: emptyList()
        val month = selectedMonth.value

        val activeCount = personnel.count { it.status == "Aktif" }
        val ppsuCount = personnel.count { it.category == "PPSU" }
        val pppkCount = personnel.count { it.category == "PPPK PW" }
        val completeBio = personnel.count { it.hasCompleteBiodata() }

        val monthAttendance = attendance.filter { it.monthKey == month }
        val hadir = monthAttendance.count { it.parsedStatus() == AttendanceStatus.HADIR }
        val telat = monthAttendance.count { it.parsedStatus() == AttendanceStatus.TERLAMBAT }
        val izin = monthAttendance.count { it.parsedStatus() == AttendanceStatus.IZIN }
        val sakit = monthAttendance.count { it.parsedStatus() == AttendanceStatus.SAKIT }
        val cuti = monthAttendance.count { it.parsedStatus() == AttendanceStatus.CUTI }
        val alfa = monthAttendance.count { it.parsedStatus() == AttendanceStatus.ALFA }

        val activeSps = warnings.filter { it.parsedStatus() == WarningStatus.AKTIF }
        val pendingLeaves = leaves.filter { it.parsedStatus() == LeaveStatus.MENUNGGU }
        val expiringContracts = personnel.filter {
            val u = CsvAndGeoUtils.calculateContractTenure(it).urgency
            u == ContractUrgency.EXPIRING_SOON || u == ContractUrgency.EXPIRED
        }

        val zoneSummary = if (zones.isNotEmpty()) {
            zones.joinToString("\n") { z ->
                val actual = personnel.count { it.zone == z.code || it.zone == z.name }
                "- ${z.code} (${z.name}): $actual/${z.targetHeadcount} personil"
            }
        } else {
            personnel.groupBy { it.zone }.entries.joinToString("\n") { (z, list) ->
                "- $z: ${list.size} personil"
            }
        }

        val spDetails = activeSps.take(15).joinToString("\n") { sp ->
            "- ${sp.personnelName} (${sp.level} - ${sp.violationCategory}, berlaku s.d. ${sp.validUntilDate})"
        }.ifBlank { "- Tidak ada SP aktif." }

        val contractDetails = expiringContracts.take(15).joinToString("\n") { p ->
            val info = CsvAndGeoUtils.calculateContractTenure(p)
            "- ${p.name} (${p.pjlpCode}, ${p.zone}): ${info.label} (akhir ${p.contractEndDate})"
        }.ifBlank { "- Tidak ada kontrak kadaluarsa atau mendekati 30 hari." }

        return """
            RINGKASAN DATA OPERASIONAL PPSU KELURAHAN PETAMBURAN (Periode $month):
            - Total Personil: ${personnel.size} orang ($activeCount Aktif; PPSU: $ppsuCount, PPPK PW: $pppkCount)
            - Kelengkapan Biodata (KTP/KK/BPJS/Alamat): $completeBio / ${personnel.size} personil
            - Rekap Absensi Bulan $month: Hadir=$hadir, Terlambat=$telat, Izin=$izin, Sakit=$sakit, Cuti=$cuti, Alfa=$alfa
            - Pengajuan Izin/Sakit/Cuti Menunggu Persetujuan: ${pendingLeaves.size}
            - Surat Peringatan (SP) Aktif: ${activeSps.size}
            
            DISTRIBUSI ZONA WILAYAH:
            ${zoneSummary.ifBlank { "- Belum ada data zona." }}
            
            DAFTAR SP AKTIF:
            $spDetails
            
            KONTRAK MENDEKATI BERAKHIR / KADALUARSA:
            $contractDetails
        """.trimIndent()
    }
}
