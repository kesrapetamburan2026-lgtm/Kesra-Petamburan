package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AppUserRole {
    CHECKING,
    ADMIN,
    EMPLOYEE
}

data class ResolvedUserAccess(
    val role: AppUserRole = AppUserRole.CHECKING,
    val email: String = "",
    val isPrimaryAdmin: Boolean = false,
    val canClaimInitialAdmin: Boolean = false,
    val errorMessage: String? = null
)

@Keep
@IgnoreExtraProperties
data class AdminUser(
    @DocumentId val id: String = "",
    val email: String = "",
    val name: String = "",
    val roleTitle: String = "Operator SDM",
    val addedByEmail: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class AttendanceStatus(val code: String, val label: String, val shortLabel: String) {
    HADIR("HADIR", "Hadir", "H"),
    TERLAMBAT("TERLAMBAT", "Terlambat", "T"),
    IZIN("IZIN", "Izin", "I"),
    SAKIT("SAKIT", "Sakit", "S"),
    CUTI("CUTI", "Cuti", "C"),
    ALFA("ALFA", "Alfa", "A");

    companion object {
        fun fromCode(raw: String?): AttendanceStatus =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: HADIR
    }
}

enum class AttendanceMethod(val code: String, val label: String) {
    OPERATOR("OPERATOR", "Operator"),
    GPS("GPS", "GPS Lapangan"),
    FINGERPRINT("FINGERPRINT", "Fingerprint"),
    CUTI_SYNC("CUTI_SYNC", "Sinkron Cuti");

    companion object {
        fun fromCode(raw: String?): AttendanceMethod =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: OPERATOR
    }
}

enum class LeaveType(val code: String, val label: String) {
    IZIN("IZIN", "Izin"),
    SAKIT("SAKIT", "Sakit"),
    CUTI("CUTI", "Cuti Tahunan");

    companion object {
        fun fromCode(raw: String?): LeaveType =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: IZIN
    }
}

enum class LeaveStatus(val code: String, val label: String) {
    MENUNGGU("MENUNGGU", "Menunggu"),
    DISETUJUI("DISETUJUI", "Disetujui"),
    DITOLAK("DITOLAK", "Ditolak");

    companion object {
        fun fromCode(raw: String?): LeaveStatus =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: MENUNGGU
    }
}

enum class WarningLevel(val code: String, val label: String, val severityRank: Int) {
    SP1("SP1", "SP 1", 1),
    SP2("SP2", "SP 2", 2),
    SP3("SP3", "SP 3", 3);

    companion object {
        fun fromCode(raw: String?): WarningLevel =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: SP1
    }
}

enum class WarningStatus(val code: String, val label: String) {
    AKTIF("AKTIF", "Aktif"),
    SELESAI("SELESAI", "Selesai");

    companion object {
        fun fromCode(raw: String?): WarningStatus =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: AKTIF
    }
}

@Keep
@IgnoreExtraProperties
data class Personnel(
    @DocumentId val id: String = "",
    val createdByUid: String = "",
    val employeeEmail: String = "",
    val pjlpCode: String = "",
    val pin: String = "",
    val name: String = "",
    val category: String = "PPSU",
    val gender: String = "Laki-laki",
    val role: String = "Petugas Kebersihan",
    val zone: String = "Belum Ditentukan",
    val shift: String = "Pagi (07:00-16:00)",
    val status: String = "Aktif",
    val phone: String = "",
    val nik: String = "",
    val kkNumber: String = "",
    val bpjsKesehatan: String = "",
    val bpjsKetenagakerjaan: String = "",
    val address: String = "",
    val photoData: String = "",
    val contractStartDate: String = "",
    val contractEndDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun hasCompleteBiodata(): Boolean =
        nik.isNotBlank() &&
            kkNumber.isNotBlank() &&
            bpjsKesehatan.isNotBlank() &&
            bpjsKetenagakerjaan.isNotBlank() &&
            address.isNotBlank()

    fun hasLinkedAccount(): Boolean = employeeEmail.isNotBlank()

    fun initials(): String {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        return when {
            parts.isEmpty() -> "PS"
            parts.size == 1 -> parts[0].take(2).uppercase()
            else -> "${parts.first().first()}${parts.last().first()}".uppercase()
        }
    }
}

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val createdByUid: String = "",
    val employeeEmail: String = "",
    val personnelId: String = "",
    val personnelName: String = "",
    val zone: String = "Belum Ditentukan",
    val date: String = "",
    val monthKey: String = "",
    val status: String = AttendanceStatus.HADIR.code,
    val method: String = AttendanceMethod.OPERATOR.code,
    val checkInTime: String = "",
    val checkOutTime: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val distanceMeters: Double? = null,
    val locationLabel: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedStatus(): AttendanceStatus = AttendanceStatus.fromCode(status)
    fun parsedMethod(): AttendanceMethod = AttendanceMethod.fromCode(method)
}

@Keep
@IgnoreExtraProperties
data class LeaveRequest(
    @DocumentId val id: String = "",
    val createdByUid: String = "",
    val employeeEmail: String = "",
    val personnelId: String = "",
    val personnelName: String = "",
    val leaveType: String = LeaveType.IZIN.code,
    val startDate: String = "",
    val endDate: String = "",
    val reason: String = "",
    val status: String = LeaveStatus.MENUNGGU.code,
    val reviewerNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedType(): LeaveType = LeaveType.fromCode(leaveType)
    fun parsedStatus(): LeaveStatus = LeaveStatus.fromCode(status)
}

@Keep
@IgnoreExtraProperties
data class WarningLetter(
    @DocumentId val id: String = "",
    val createdByUid: String = "",
    val employeeEmail: String = "",
    val personnelId: String = "",
    val personnelName: String = "",
    val level: String = WarningLevel.SP1.code,
    val violationCategory: String = "",
    val description: String = "",
    val issuedDate: String = "",
    val validUntilDate: String = "",
    val status: String = WarningStatus.AKTIF.code,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedLevel(): WarningLevel = WarningLevel.fromCode(level)
    fun parsedStatus(): WarningStatus = WarningStatus.fromCode(status)
}

@Keep
@IgnoreExtraProperties
data class WorkZone(
    @DocumentId val id: String = "",
    val createdByUid: String = "",
    val code: String = "",
    val name: String = "",
    val coordinatorName: String = "",
    val targetHeadcount: Long = 6L,
    val areaNotes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class PersonnelViewMode { COMPACT_LIST, BIODATA_CARDS }

data class PersonnelFilterState(
    val query: String = "",
    val zone: String = "ALL",
    val gender: String = "ALL",
    val category: String = "ALL",
    val status: String = "ALL",
    val viewMode: PersonnelViewMode = PersonnelViewMode.BIODATA_CARDS
)

data class ContractTenureInfo(
    val label: String,
    val daysRemaining: Long?,
    val urgency: ContractUrgency
)

enum class ContractUrgency { SAFE, EXPIRING_SOON, EXPIRED, UNSET }

data class MonthlyRecapRow(
    val personnel: Personnel,
    val hadir: Int,
    val terlambat: Int,
    val izin: Int,
    val sakit: Int,
    val cuti: Int,
    val alfa: Int
) {
    val totalRecorded: Int get() = hadir + terlambat + izin + sakit + cuti + alfa
    val disciplinePercent: Int
        get() = if (totalRecorded == 0) 0 else (((hadir + terlambat * 0.7) / totalRecorded) * 100).toInt()
}

data class FingerprintImportRow(
    val rawNameOrPin: String,
    val matchedPersonnel: Personnel?,
    val date: String,
    val checkInTime: String,
    val checkOutTime: String,
    val inferredStatus: AttendanceStatus
)

data class ZoneRosterImportRow(
    val name: String,
    val zone: String,
    val shift: String,
    val role: String,
    val matchedPersonnelId: String?
)

data class GpsSnapshot(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    val distanceFromKelurahanMeters: Double,
    val label: String,
    val capturedAtTime: String
)

object PetamburanConstants {
    // Admin Pengelola Utama Kelurahan Petamburan (bootstrapped di Firestore Rules)
    const val PRIMARY_ADMIN_EMAIL = "kesra.petamburan2026@gmail.com"

    // Koordinat Kantor Kelurahan Petamburan, Tanah Abang, Jakarta Pusat
    const val KELURAHAN_LAT = -6.1973
    const val KELURAHAN_LNG = 106.8065
    const val KELURAHAN_LABEL = "Kelurahan Petamburan, Tanah Abang"

    val CATEGORIES = listOf("PPSU", "PPPK PW")
    val GENDERS = listOf("Laki-laki", "Perempuan")
    val STATUSES = listOf("Aktif", "Nonaktif")
    val SHIFTS = listOf("Pagi (07:00-16:00)", "Siang (13:00-21:00)", "Malam (21:00-06:00)", "Siaga")
    val ROLES = listOf(
        "Petugas Kebersihan",
        "Saluran & Drainase",
        "Taman & RTH",
        "Tim Cepat Tanggap",
        "Perbaikan Jalan/Sarana",
        "Koordinator Lapangan"
    )
    val VIOLATION_CATEGORIES = listOf(
        "Keterlambatan Berulang",
        "Alfa Tanpa Keterangan",
        "Tidak Memakai Atribut/APD",
        "Pelanggaran Disiplin Lapangan",
        "Kelalaian Tugas Zona"
    )
    val ADMIN_TITLES = listOf(
        "Operator SDM Kelurahan",
        "Kasi Ekbang",
        "Kasi Kesra",
        "Sekretaris Kelurahan",
        "Lurah Petamburan"
    )

    val DEFAULT_ZONES = listOf(
        Triple("RW 01", "Zona RW 01 Petamburan", 6L),
        Triple("RW 02", "Zona RW 02 Petamburan", 6L),
        Triple("RW 03", "Zona RW 03 Petamburan", 6L),
        Triple("RW 04", "Zona RW 04 Petamburan", 6L),
        Triple("RW 05", "Zona RW 05 Petamburan", 6L),
        Triple("RW 06", "Zona RW 06 Petamburan", 6L),
        Triple("RW 07", "Zona RW 07 Petamburan", 6L),
        Triple("RW 08", "Zona RW 08 Petamburan", 6L),
        Triple("RW 09", "Zona RW 09 Petamburan", 6L),
        Triple("RW 10", "Zona RW 10 Petamburan", 6L),
        Triple("RW 11", "Zona RW 11 Petamburan", 6L),
        Triple("Posko", "Posko Kantor Kelurahan Petamburan", 8L)
    )

    val EMAIL_REGEX = Regex("^[a-z0-9._%+\\-]+@[a-z0-9.\\-]+\\.[a-z]{2,}$")
}
