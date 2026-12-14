package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale

class SdmFirestoreRepository(private val db: FirebaseFirestore) {

    // Always bind to the named Firestore database from firebase_applet_config.xml
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google sebelum mengakses data.")

    private fun currentUserNormalizedEmail(): String? {
        val user = auth.currentUser ?: return null
        val direct = user.email?.trim()?.takeIf { it.isNotEmpty() }
        val fromProvider = user.providerData
            .firstNotNullOfOrNull { it.email?.trim()?.takeIf { e -> e.isNotEmpty() } }
        return (direct ?: fromProvider)?.lowercase(Locale.ROOT)
    }

    private fun requireVerifiedEmail(): String {
        val email = currentUserNormalizedEmail()
        require(!email.isNullOrBlank()) { "Akun Google belum memiliki alamat email terverifikasi." }
        return email
    }

    private fun normalizeOptionalEmail(raw: String): String {
        val clean = raw.trim().lowercase(Locale.ROOT).take(160)
        if (clean.isEmpty()) return ""
        require(PetamburanConstants.EMAIL_REGEX.matches(clean)) {
            "Format email Google karyawan tidak valid."
        }
        return clean
    }

    /**
     * Resolves whether the currently authenticated Google user is an Admin Pengelola
     * or a PPSU Employee. If not yet an admin, also checks whether the one-time
     * /org_config/bootstrap claim is still available for initial setup.
     */
    suspend fun resolveCurrentUserAccess(): ResolvedUserAccess {
        val uid = auth.currentUser?.uid
        val email = currentUserNormalizedEmail()
        if (uid.isNullOrBlank() || email.isNullOrBlank()) {
            return ResolvedUserAccess(
                role = AppUserRole.EMPLOYEE,
                email = "",
                isPrimaryAdmin = false,
                canClaimInitialAdmin = false,
                errorMessage = "Sesi akun Google tidak memiliki email aktif."
            )
        }
        if (email == PetamburanConstants.PRIMARY_ADMIN_EMAIL) {
            return ResolvedUserAccess(
                role = AppUserRole.ADMIN,
                email = email,
                isPrimaryAdmin = true,
                canClaimInitialAdmin = false
            )
        }
        return try {
            val adminDoc = db.collection("admins").document(email).get().await()
            if (adminDoc.exists()) {
                ResolvedUserAccess(
                    role = AppUserRole.ADMIN,
                    email = email,
                    isPrimaryAdmin = false,
                    canClaimInitialAdmin = false
                )
            } else {
                val bootstrapExists = try {
                    db.collection("org_config").document("bootstrap").get().await().exists()
                } catch (_: Exception) {
                    true
                }
                ResolvedUserAccess(
                    role = AppUserRole.EMPLOYEE,
                    email = email,
                    isPrimaryAdmin = false,
                    canClaimInitialAdmin = !bootstrapExists
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "admins/$email")
            ResolvedUserAccess(
                role = AppUserRole.EMPLOYEE,
                email = email,
                isPrimaryAdmin = false,
                canClaimInitialAdmin = false
            )
        }
    }

    /**
     * One-time atomic organization bootstrap: registers the first non-default admin
     * and permanently locks /org_config/bootstrap so employees can never self-promote.
     */
    suspend fun claimInitialAdmin(displayName: String): Result<Unit> {
        val docPath = "org_config/bootstrap"
        return try {
            val uid = requireUserId()
            val email = requireVerifiedEmail()
            val cleanName = displayName.trim().take(120).ifBlank { email.substringBefore("@") }
            val batch = db.batch()
            batch.set(
                db.collection("org_config").document("bootstrap"),
                mapOf(
                    "ownerEmail" to email,
                    "ownerUid" to uid,
                    "claimedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("admins").document(email),
                mapOf(
                    "email" to email,
                    "name" to cleanName,
                    "roleTitle" to "Admin Pengelola Kelurahan",
                    "addedByEmail" to email,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    private fun <T> observeQuery(
        path: String,
        clazz: Class<T>,
        queryBuilder: () -> Query
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        emitAll(
            queryBuilder()
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    // ==================== ADMIN OBSERVERS (FULL ORGANIZATION DB) ====================

    fun observeAdmins(): Flow<List<AdminUser>> =
        observeQuery("admins", AdminUser::class.java) { db.collection("admins") }
            .map { list -> list.sortedBy { it.email } }

    fun observeAllPersonnel(): Flow<List<Personnel>> =
        observeQuery("personnel", Personnel::class.java) { db.collection("personnel") }
            .map { list -> list.sortedBy { it.pjlpCode.ifBlank { it.name } } }

    fun observeAllAttendance(): Flow<List<AttendanceRecord>> =
        observeQuery("attendance", AttendanceRecord::class.java) { db.collection("attendance") }

    fun observeAllLeaveRequests(): Flow<List<LeaveRequest>> =
        observeQuery("leave_requests", LeaveRequest::class.java) { db.collection("leave_requests") }
            .map { list -> list.sortedByDescending { it.startDate } }

    fun observeAllWarningLetters(): Flow<List<WarningLetter>> =
        observeQuery("warning_letters", WarningLetter::class.java) { db.collection("warning_letters") }
            .map { list -> list.sortedByDescending { it.issuedDate } }

    fun observeZones(): Flow<List<WorkZone>> =
        observeQuery("zones", WorkZone::class.java) { db.collection("zones") }
            .map { list -> list.sortedBy { it.code } }

    // ==================== EMPLOYEE ISOLATED OBSERVERS (OWN DATA ONLY) ====================

    fun observeMyPersonnel(): Flow<Personnel?> = flow {
        val myEmail = requireVerifiedEmail()
        emitAll(
            observeQuery("personnel(self:$myEmail)", Personnel::class.java) {
                db.collection("personnel").whereEqualTo("employeeEmail", myEmail)
            }.map { it.firstOrNull() }
        )
    }

    fun observeMyAttendance(): Flow<List<AttendanceRecord>> = flow {
        val myEmail = requireVerifiedEmail()
        emitAll(
            observeQuery("attendance(self:$myEmail)", AttendanceRecord::class.java) {
                db.collection("attendance").whereEqualTo("employeeEmail", myEmail)
            }.map { list -> list.sortedByDescending { it.date } }
        )
    }

    fun observeMyLeaveRequests(): Flow<List<LeaveRequest>> = flow {
        val myEmail = requireVerifiedEmail()
        emitAll(
            observeQuery("leave_requests(self:$myEmail)", LeaveRequest::class.java) {
                db.collection("leave_requests").whereEqualTo("employeeEmail", myEmail)
            }.map { list -> list.sortedByDescending { it.startDate } }
        )
    }

    fun observeMyWarningLetters(): Flow<List<WarningLetter>> = flow {
        val myEmail = requireVerifiedEmail()
        emitAll(
            observeQuery("warning_letters(self:$myEmail)", WarningLetter::class.java) {
                db.collection("warning_letters").whereEqualTo("employeeEmail", myEmail)
            }.map { list -> list.sortedByDescending { it.issuedDate } }
        )
    }

    // ==================== ADMIN ACCESS MANAGEMENT ====================

    suspend fun addCoAdmin(email: String, name: String, roleTitle: String): Result<Unit> {
        val cleanEmail = email.trim().lowercase(Locale.ROOT)
        val docPath = "admins/$cleanEmail"
        return try {
            val adminEmail = requireVerifiedEmail()
            require(PetamburanConstants.EMAIL_REGEX.matches(cleanEmail)) {
                "Masukkan alamat email Google yang valid."
            }
            require(cleanEmail != PetamburanConstants.PRIMARY_ADMIN_EMAIL) {
                "Email ini sudah terdaftar sebagai Admin Utama."
            }
            val cleanName = name.trim().take(120)
            require(cleanName.isNotEmpty()) { "Nama admin pengelola wajib diisi." }
            val cleanRole = roleTitle.trim().take(80).ifBlank { "Operator SDM Kelurahan" }

            val docRef = db.collection("admins").document(cleanEmail)
            val exists = docRef.get().await().exists()
            if (exists) {
                docRef.update(
                    mapOf(
                        "name" to cleanName,
                        "roleTitle" to cleanRole,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "email" to cleanEmail,
                        "name" to cleanName,
                        "roleTitle" to cleanRole,
                        "addedByEmail" to adminEmail,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun removeCoAdmin(email: String): Result<Unit> {
        val cleanEmail = email.trim().lowercase(Locale.ROOT)
        val docPath = "admins/$cleanEmail"
        return try {
            requireVerifiedEmail()
            require(cleanEmail != PetamburanConstants.PRIMARY_ADMIN_EMAIL) {
                "Admin Utama Kelurahan tidak dapat dihapus."
            }
            db.collection("admins").document(cleanEmail).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // ==================== ADMIN PERSONNEL CRUD ====================

    suspend fun savePersonnel(personnel: Personnel, previousEmployeeEmail: String? = null): Result<Unit> {
        var docPath = "personnel"
        return try {
            val uid = requireUserId()
            val cleanName = personnel.name.trim().take(120)
            require(cleanName.isNotEmpty()) { "Nama personil tidak boleh kosong." }
            val cleanEmail = normalizeOptionalEmail(personnel.employeeEmail)
            val cleanPjlp = personnel.pjlpCode.trim().take(40).ifBlank { "PJLP-001" }
            val cleanCat = if (personnel.category in PetamburanConstants.CATEGORIES) personnel.category else "PPSU"
            val cleanGender = if (personnel.gender in PetamburanConstants.GENDERS) personnel.gender else "Laki-laki"
            val cleanStatus = if (personnel.status in PetamburanConstants.STATUSES) personnel.status else "Aktif"
            val cleanRole = personnel.role.trim().take(80).ifBlank { "Petugas Kebersihan" }
            val cleanZone = personnel.zone.trim().take(80).ifBlank { "Belum Ditentukan" }
            val cleanShift = personnel.shift.trim().take(40).ifBlank { "Pagi (07:00-16:00)" }

            val mutableFields = mutableMapOf<String, Any?>(
                "employeeEmail" to cleanEmail,
                "pjlpCode" to cleanPjlp,
                "pin" to personnel.pin.trim().take(30),
                "name" to cleanName,
                "category" to cleanCat,
                "gender" to cleanGender,
                "role" to cleanRole,
                "zone" to cleanZone,
                "shift" to cleanShift,
                "status" to cleanStatus,
                "phone" to personnel.phone.trim().take(30),
                "nik" to personnel.nik.trim().take(30),
                "kkNumber" to personnel.kkNumber.trim().take(30),
                "bpjsKesehatan" to personnel.bpjsKesehatan.trim().take(40),
                "bpjsKetenagakerjaan" to personnel.bpjsKetenagakerjaan.trim().take(40),
                "address" to personnel.address.trim().take(300),
                "photoData" to personnel.photoData.take(200000),
                "contractStartDate" to personnel.contractStartDate.trim().take(20),
                "contractEndDate" to personnel.contractEndDate.trim().take(20),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val col = db.collection("personnel")
            if (personnel.id.isBlank()) {
                val docRef = col.document()
                docPath = docRef.path
                mutableFields["createdByUid"] = uid
                mutableFields["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(mutableFields.filterValues { it != null }).await()
            } else {
                val docRef = col.document(personnel.id)
                docPath = docRef.path
                docRef.update(mutableFields.filterValues { it != null }).await()

                // If Admin linked or changed this employee's Google email, sync it to historical records
                if (previousEmployeeEmail != null && previousEmployeeEmail.trim().lowercase(Locale.ROOT) != cleanEmail) {
                    syncLinkedEmailAcrossEmployeeRecords(personnel.id, cleanEmail)
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (personnel.id.isBlank()) OperationType.CREATE else OperationType.UPDATE,
                docPath
            )
            Result.failure(e)
        }
    }

    /**
     * Propagates updated employeeEmail to existing attendance, leave_requests, and warning_letters
     * so the linked employee immediately sees their historical records inside Portal Karyawan.
     */
    private suspend fun syncLinkedEmailAcrossEmployeeRecords(personnelId: String, newEmail: String) {
        val collections = listOf("attendance", "leave_requests", "warning_letters")
        for (colName in collections) {
            val docs = db.collection(colName)
                .whereEqualTo("personnelId", personnelId)
                .get()
                .await()
                .documents
            for (chunk in docs.chunked(400)) {
                val batch = db.batch()
                chunk.forEach { doc ->
                    batch.update(
                        doc.reference,
                        mapOf(
                            "employeeEmail" to newEmail,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
        }
    }

    suspend fun deletePersonnel(personnelId: String): Result<Unit> {
        val docPath = "personnel/$personnelId"
        return try {
            requireUserId()
            require(personnelId.isNotBlank()) { "ID personil tidak valid." }
            db.collection("personnel").document(personnelId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMultiplePersonnel(ids: Collection<String>): Result<Unit> {
        val docPath = "personnel"
        return try {
            requireUserId()
            val col = db.collection("personnel")
            val validIds = ids.filter { it.isNotBlank() }
            for (chunk in validIds.chunked(400)) {
                val batch = db.batch()
                chunk.forEach { id -> batch.delete(col.document(id)) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // ==================== EMPLOYEE SELF-SERVICE BIODATA UPDATE ====================

    suspend fun updateMyContactBiodata(
        personnelId: String,
        phone: String,
        address: String,
        photoData: String
    ): Result<Unit> {
        val docPath = "personnel/$personnelId"
        return try {
            requireVerifiedEmail()
            require(personnelId.isNotBlank()) { "Profil personil tidak ditemukan." }
            db.collection("personnel").document(personnelId).update(
                mapOf(
                    "phone" to phone.trim().take(30),
                    "address" to address.trim().take(300),
                    "photoData" to photoData.take(200000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // ==================== ATTENDANCE (ADMIN + EMPLOYEE GPS SELF-SERVICE) ====================

    suspend fun recordAttendance(
        personnel: Personnel,
        dateIso: String,
        status: AttendanceStatus,
        method: AttendanceMethod,
        checkInTime: String = "",
        checkOutTime: String = "",
        gps: GpsSnapshot? = null,
        notes: String = "",
        existingDocExists: Boolean? = null
    ): Result<Unit> {
        val safeDate = if (dateIso.length == 10) dateIso else CsvAndGeoUtils.todayIso()
        val safeDocId = "${safeDate}_${personnel.id}".replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val docPath = "attendance/$safeDocId"
        return try {
            val uid = requireUserId()
            require(personnel.id.isNotBlank()) { "Personil belum dipilih." }
            val linkedEmail = personnel.employeeEmail.trim().lowercase(Locale.ROOT)
            val docRef = db.collection("attendance").document(safeDocId)

            val exists = existingDocExists ?: docRef.get().await().exists()
            val fields = mutableMapOf<String, Any?>(
                "employeeEmail" to linkedEmail,
                "personnelName" to personnel.name.trim().take(120).ifBlank { "Personil" },
                "zone" to personnel.zone.trim().take(80).ifBlank { "Belum Ditentukan" },
                "status" to status.code,
                "method" to method.code,
                "checkInTime" to checkInTime.trim().take(16),
                "checkOutTime" to checkOutTime.trim().take(16),
                "locationLabel" to (gps?.label ?: "").take(160),
                "notes" to notes.trim().take(300),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (gps != null) {
                fields["latitude"] = gps.latitude.coerceIn(-90.0, 90.0)
                fields["longitude"] = gps.longitude.coerceIn(-180.0, 180.0)
                fields["distanceMeters"] = gps.distanceFromKelurahanMeters.coerceIn(0.0, 1_000_000.0)
            }

            if (exists) {
                docRef.update(fields.filterValues { it != null }).await()
            } else {
                fields["createdByUid"] = uid
                fields["personnelId"] = personnel.id
                fields["date"] = safeDate
                fields["monthKey"] = safeDate.take(7)
                fields["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(fields.filterValues { it != null }).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Employee-only GPS Check-In / Check-Out aligned strictly with Tier 2 security rules:
     * - Create: method == GPS, status in [HADIR, TERLAMBAT], employeeEmail == authEmail
     * - Update (Check-Out): affectedKeys only [checkOutTime, notes, updatedAt]
     */
    suspend fun recordMyGpsAttendance(
        personnel: Personnel,
        dateIso: String,
        isCheckOut: Boolean,
        gps: GpsSnapshot,
        notes: String = ""
    ): Result<Unit> {
        val safeDate = if (dateIso.length == 10) dateIso else CsvAndGeoUtils.todayIso()
        val safeDocId = "${safeDate}_${personnel.id}".replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val docPath = "attendance/$safeDocId"
        return try {
            val uid = requireUserId()
            val myEmail = requireVerifiedEmail()
            require(personnel.id.isNotBlank()) { "Profil personil belum terhubung." }
            val docRef = db.collection("attendance").document(safeDocId)

            if (isCheckOut) {
                docRef.update(
                    mapOf(
                        "checkOutTime" to gps.capturedAtTime.take(16),
                        "notes" to notes.trim().ifBlank { "Absen pulang GPS (${gps.distanceFromKelurahanMeters.toInt()} m)" }.take(300),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val status = if (gps.capturedAtTime > "07:30") AttendanceStatus.TERLAMBAT else AttendanceStatus.HADIR
                val payload = mapOf(
                    "createdByUid" to uid,
                    "employeeEmail" to myEmail,
                    "personnelId" to personnel.id,
                    "personnelName" to personnel.name.trim().take(120),
                    "zone" to personnel.zone.trim().take(80).ifBlank { "Belum Ditentukan" },
                    "date" to safeDate,
                    "monthKey" to safeDate.take(7),
                    "status" to status.code,
                    "method" to AttendanceMethod.GPS.code,
                    "checkInTime" to gps.capturedAtTime.take(16),
                    "checkOutTime" to "",
                    "latitude" to gps.latitude.coerceIn(-90.0, 90.0),
                    "longitude" to gps.longitude.coerceIn(-180.0, 180.0),
                    "distanceMeters" to gps.distanceFromKelurahanMeters.coerceIn(0.0, 1_000_000.0),
                    "locationLabel" to gps.label.take(160),
                    "notes" to notes.trim().ifBlank { "Absen masuk GPS mandiri" }.take(300),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // ==================== LEAVE REQUESTS (INTEGRATED ADMIN & EMPLOYEE) ====================

    suspend fun createLeaveRequest(
        personnel: Personnel,
        leaveType: LeaveType,
        startDate: String,
        endDate: String,
        reason: String
    ): Result<Unit> {
        var docPath = "leave_requests"
        return try {
            val uid = requireUserId()
            require(personnel.id.isNotBlank()) { "Personil wajib dipilih." }
            val cleanReason = reason.trim().take(400)
            require(cleanReason.isNotEmpty()) { "Alasan pengajuan wajib diisi." }
            val safeStart = if (startDate.length == 10) startDate else CsvAndGeoUtils.todayIso()
            val safeEnd = if (endDate.length == 10) endDate else safeStart
            val linkedEmail = personnel.employeeEmail.trim().lowercase(Locale.ROOT)

            val docRef = db.collection("leave_requests").document()
            docPath = docRef.path
            val payload = mapOf(
                "createdByUid" to uid,
                "employeeEmail" to linkedEmail,
                "personnelId" to personnel.id,
                "personnelName" to personnel.name.trim().take(120),
                "leaveType" to leaveType.code,
                "startDate" to safeStart,
                "endDate" to safeEnd,
                "reason" to cleanReason,
                "status" to LeaveStatus.MENUNGGU.code,
                "reviewerNote" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun reviewLeaveRequest(
        request: LeaveRequest,
        decision: LeaveStatus,
        reviewerNote: String,
        matchedPersonnel: Personnel?
    ): Result<Unit> {
        val docPath = "leave_requests/${request.id}"
        return try {
            requireUserId()
            require(request.id.isNotBlank()) { "ID pengajuan tidak valid." }
            require(decision == LeaveStatus.DISETUJUI || decision == LeaveStatus.DITOLAK) {
                "Keputusan harus Disetujui atau Ditolak."
            }
            db.collection("leave_requests").document(request.id).update(
                mapOf(
                    "status" to decision.code,
                    "reviewerNote" to reviewerNote.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Automatically sync approved leave dates into attendance records
            if (decision == LeaveStatus.DISETUJUI && matchedPersonnel != null) {
                val mappedStatus = when (request.parsedType()) {
                    LeaveType.IZIN -> AttendanceStatus.IZIN
                    LeaveType.SAKIT -> AttendanceStatus.SAKIT
                    LeaveType.CUTI -> AttendanceStatus.CUTI
                }
                val dates = CsvAndGeoUtils.expandDateRange(request.startDate, request.endDate)
                for (dateIso in dates) {
                    recordAttendance(
                        personnel = matchedPersonnel,
                        dateIso = dateIso,
                        status = mappedStatus,
                        method = AttendanceMethod.CUTI_SYNC,
                        notes = "Disetujui: ${request.reason.take(120)}"
                    )
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteLeaveRequest(leaveId: String): Result<Unit> {
        val docPath = "leave_requests/$leaveId"
        return try {
            requireUserId()
            db.collection("leave_requests").document(leaveId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // ==================== WARNING LETTERS (ADMIN WRITE, EMPLOYEE READ-ONLY) ====================

    suspend fun issueWarningLetter(
        personnel: Personnel,
        level: WarningLevel,
        violationCategory: String,
        description: String,
        issuedDate: String,
        validUntilDate: String
    ): Result<Unit> {
        var docPath = "warning_letters"
        return try {
            val uid = requireUserId()
            require(personnel.id.isNotBlank()) { "Personil wajib dipilih." }
            val cleanDesc = description.trim().take(500)
            require(cleanDesc.isNotEmpty()) { "Uraian pembinaan wajib diisi." }
            val safeIssued = if (issuedDate.length == 10) issuedDate else CsvAndGeoUtils.todayIso()
            val safeValid = if (validUntilDate.length == 10) validUntilDate else CsvAndGeoUtils.shiftIsoDate(safeIssued, 90)
            val linkedEmail = personnel.employeeEmail.trim().lowercase(Locale.ROOT)

            val docRef = db.collection("warning_letters").document()
            docPath = docRef.path
            val payload = mapOf(
                "createdByUid" to uid,
                "employeeEmail" to linkedEmail,
                "personnelId" to personnel.id,
                "personnelName" to personnel.name.trim().take(120),
                "level" to level.code,
                "violationCategory" to violationCategory.trim().take(100).ifBlank { "Pelanggaran Disiplin" },
                "description" to cleanDesc,
                "issuedDate" to safeIssued,
                "validUntilDate" to safeValid,
                "status" to WarningStatus.AKTIF.code,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun resolveWarningLetter(warningId: String): Result<Unit> {
        val docPath = "warning_letters/$warningId"
        return try {
            requireUserId()
            db.collection("warning_letters").document(warningId).update(
                mapOf(
                    "status" to WarningStatus.SELESAI.code,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteWarningLetter(warningId: String): Result<Unit> {
        val docPath = "warning_letters/$warningId"
        return try {
            requireUserId()
            db.collection("warning_letters").document(warningId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // ==================== WORK ZONES (ADMIN ONLY) ====================

    suspend fun saveZone(zone: WorkZone): Result<Unit> {
        var docPath = "zones"
        return try {
            val uid = requireUserId()
            val cleanCode = zone.code.trim().take(30)
            val cleanName = zone.name.trim().take(100)
            require(cleanCode.isNotEmpty() && cleanName.isNotEmpty()) { "Kode dan nama zona wajib diisi." }
            val safeTarget = zone.targetHeadcount.coerceIn(0L, 500L)

            val col = db.collection("zones")
            val fields = mutableMapOf<String, Any?>(
                "code" to cleanCode,
                "name" to cleanName,
                "coordinatorName" to zone.coordinatorName.trim().take(100),
                "targetHeadcount" to safeTarget,
                "areaNotes" to zone.areaNotes.trim().take(250),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            if (zone.id.isBlank()) {
                val docId = cleanCode.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "zona" }
                val docRef = col.document(docId)
                docPath = docRef.path
                val exists = docRef.get().await().exists()
                if (exists) {
                    docRef.update(fields.filterValues { it != null }).await()
                } else {
                    fields["createdByUid"] = uid
                    fields["createdAt"] = FieldValue.serverTimestamp()
                    docRef.set(fields.filterValues { it != null }).await()
                }
            } else {
                val docRef = col.document(zone.id)
                docPath = docRef.path
                docRef.update(fields.filterValues { it != null }).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun seedDefaultPetamburanZones(): Result<Int> {
        val docPath = "zones"
        return try {
            val uid = requireUserId()
            val col = db.collection("zones")
            val existingIds = col.get().await().documents.map { it.id }.toSet()
            var createdCount = 0
            val batch = db.batch()
            PetamburanConstants.DEFAULT_ZONES.forEach { (code, name, target) ->
                val docId = code.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "_").trim('_')
                if (docId !in existingIds) {
                    val payload = mapOf(
                        "createdByUid" to uid,
                        "code" to code,
                        "name" to name,
                        "coordinatorName" to "",
                        "targetHeadcount" to target,
                        "areaNotes" to "Wilayah kerja PPSU Kelurahan Petamburan",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    batch.set(col.document(docId), payload)
                    createdCount++
                }
            }
            if (createdCount > 0) {
                batch.commit().await()
            }
            Result.success(createdCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteZone(zoneId: String): Result<Unit> {
        val docPath = "zones/$zoneId"
        return try {
            requireUserId()
            db.collection("zones").document(zoneId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
