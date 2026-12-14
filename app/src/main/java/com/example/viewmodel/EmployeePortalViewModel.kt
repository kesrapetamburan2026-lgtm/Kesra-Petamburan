package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AttendanceRecord
import com.example.data.CsvAndGeoUtils
import com.example.data.GpsSnapshot
import com.example.data.LeaveRequest
import com.example.data.LeaveType
import com.example.data.Personnel
import com.example.data.SdmFirestoreRepository
import com.example.data.UiState
import com.example.data.WarningLetter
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Isolated ViewModel strictly for Portal Karyawan / Personil PPSU.
 * Queries ONLY documents owned by the signed-in employee's verified Google email.
 */
class EmployeePortalViewModel(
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

    val myProfileState: StateFlow<UiState<Personnel?>> =
        repository.observeMyPersonnel().toUiState("Gagal memuat profil personil Anda")

    val myAttendanceState: StateFlow<UiState<List<AttendanceRecord>>> =
        repository.observeMyAttendance().toUiState("Gagal memuat riwayat absensi Anda")

    val myLeaveState: StateFlow<UiState<List<LeaveRequest>>> =
        repository.observeMyLeaveRequests().toUiState("Gagal memuat riwayat pengajuan izin & cuti Anda")

    val myWarningState: StateFlow<UiState<List<WarningLetter>>> =
        repository.observeMyWarningLetters().toUiState("Gagal memuat catatan pembinaan Anda")

    private val _gpsSnapshot = MutableStateFlow<GpsSnapshot?>(null)
    val gpsSnapshot: StateFlow<GpsSnapshot?> = _gpsSnapshot.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    fun updateGpsSnapshot(snapshot: GpsSnapshot?) {
        _gpsSnapshot.value = snapshot
    }

    fun notifyMessage(message: String) {
        _snackbarMessages.tryEmit(message)
    }

    fun submitMyGpsAttendance(
        profile: Personnel,
        isCheckOut: Boolean,
        gps: GpsSnapshot,
        notes: String = ""
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.recordMyGpsAttendance(
                personnel = profile,
                dateIso = CsvAndGeoUtils.todayIso(),
                isCheckOut = isCheckOut,
                gps = gps,
                notes = notes
            )
            _isBusy.value = false
            res.onSuccess {
                _snackbarMessages.tryEmit(
                    if (isCheckOut) "Absen pulang GPS (${gps.capturedAtTime}) tercatat & tersinkron ke Admin."
                    else "Absen masuk GPS (${gps.capturedAtTime}) tercatat & tersinkron ke Admin."
                )
            }.onFailure { err ->
                _snackbarMessages.tryEmit("Gagal mencatat absen GPS: ${err.localizedMessage}")
            }
        }
    }

    fun submitMyLeaveRequest(
        profile: Personnel,
        leaveType: LeaveType,
        startDate: String,
        endDate: String,
        reason: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createLeaveRequest(
                personnel = profile,
                leaveType = leaveType,
                startDate = startDate,
                endDate = endDate,
                reason = reason
            )
            _isBusy.value = false
            res.onSuccess {
                _snackbarMessages.tryEmit("Pengajuan ${leaveType.label} berhasil dikirim ke Admin Pengelola.")
                onSuccess()
            }.onFailure { err ->
                _snackbarMessages.tryEmit("Gagal mengirim pengajuan: ${err.localizedMessage}")
            }
        }
    }

    fun cancelPendingLeave(request: LeaveRequest) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.deleteLeaveRequest(request.id)
            _isBusy.value = false
            res.onSuccess {
                _snackbarMessages.tryEmit("Pengajuan ${request.parsedType().label} dibatalkan.")
            }.onFailure { err ->
                _snackbarMessages.tryEmit("Gagal membatalkan pengajuan: ${err.localizedMessage}")
            }
        }
    }

    fun updateMyContactProfile(
        profile: Personnel,
        phone: String,
        address: String,
        photoData: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateMyContactBiodata(
                personnelId = profile.id,
                phone = phone,
                address = address,
                photoData = photoData
            )
            _isBusy.value = false
            res.onSuccess {
                _snackbarMessages.tryEmit("Kontak, alamat, dan foto profil Anda diperbarui & tersinkron ke Admin.")
                onSuccess()
            }.onFailure { err ->
                _snackbarMessages.tryEmit("Gagal memperbarui profil: ${err.localizedMessage}")
            }
        }
    }
}
