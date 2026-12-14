package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object CsvAndGeoUtils {

    private val isoDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val monthFormat = SimpleDateFormat("yyyy-MM", Locale.US)
    private val timeFormat = SimpleDateFormat("HH:mm", Locale.US)
    private val displayDateFormat = SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag("id-ID"))

    fun todayIso(): String = isoDateFormat.format(Date())
    fun currentMonthKey(): String = monthFormat.format(Date())
    fun currentTimeHm(): String = timeFormat.format(Date())

    fun formatDisplayDate(iso: String): String {
        return try {
            val d = isoDateFormat.parse(iso)
            if (d != null) displayDateFormat.format(d) else iso
        } catch (_: Exception) {
            iso
        }
    }

    fun shiftIsoDate(iso: String, daysDelta: Int): String {
        val cal = Calendar.getInstance()
        try {
            val parsed = isoDateFormat.parse(iso)
            if (parsed != null) cal.time = parsed
        } catch (_: Exception) {
            // Keep today
        }
        cal.add(Calendar.DAY_OF_MONTH, daysDelta)
        return isoDateFormat.format(cal.time)
    }

    fun shiftMonthKey(monthKey: String, monthsDelta: Int): String {
        val cal = Calendar.getInstance()
        try {
            val parsed = monthFormat.parse(monthKey)
            if (parsed != null) cal.time = parsed
        } catch (_: Exception) {
            // Keep current month
        }
        cal.add(Calendar.MONTH, monthsDelta)
        return monthFormat.format(cal.time)
    }

    fun expandDateRange(startIso: String, endIso: String, maxDays: Int = 14): List<String> {
        val start = try { isoDateFormat.parse(startIso) } catch (_: Exception) { null } ?: return emptyList()
        val end = try { isoDateFormat.parse(endIso) } catch (_: Exception) { null } ?: start
        if (end.before(start)) return listOf(startIso)
        val dates = mutableListOf<String>()
        val cal = Calendar.getInstance().apply { time = start }
        while (!cal.time.after(end) && dates.size < maxDays) {
            dates.add(isoDateFormat.format(cal.time))
            cal.add(Calendar.DAY_OF_MONTH, 1)
        }
        return dates
    }

    fun calculateContractTenure(personnel: Personnel): ContractTenureInfo {
        if (personnel.contractEndDate.isBlank()) {
            return ContractTenureInfo(
                label = "Kontrak belum diatur",
                daysRemaining = null,
                urgency = ContractUrgency.UNSET
            )
        }
        return try {
            val end = isoDateFormat.parse(personnel.contractEndDate)
            val today = isoDateFormat.parse(todayIso())
            if (end == null || today == null) {
                ContractTenureInfo("Format tanggal", null, ContractUrgency.UNSET)
            } else {
                val diffDays = (end.time - today.time) / (1000L * 60 * 60 * 24)
                when {
                    diffDays < 0 -> ContractTenureInfo(
                        label = "Berakhir ${-diffDays} hari lalu",
                        daysRemaining = diffDays,
                        urgency = ContractUrgency.EXPIRED
                    )
                    diffDays <= 30 -> ContractTenureInfo(
                        label = "Sisa $diffDays hari",
                        daysRemaining = diffDays,
                        urgency = ContractUrgency.EXPIRING_SOON
                    )
                    else -> {
                        val months = diffDays / 30
                        ContractTenureInfo(
                            label = if (months >= 1) "Sisa ${months} bln" else "Sisa $diffDays hari",
                            daysRemaining = diffDays,
                            urgency = ContractUrgency.SAFE
                        )
                    }
                }
            }
        } catch (_: Exception) {
            ContractTenureInfo("Kontrak belum valid", null, ContractUrgency.UNSET)
        }
    }

    fun computeDuplicateNameOrdinals(personnel: List<Personnel>): Map<String, Int> {
        val counts = mutableMapOf<String, Int>()
        personnel.forEach { p ->
            val key = p.name.trim().lowercase(Locale.ROOT)
            if (key.isNotEmpty()) counts[key] = (counts[key] ?: 0) + 1
        }
        val running = mutableMapOf<String, Int>()
        val result = mutableMapOf<String, Int>()
        personnel.forEach { p ->
            val key = p.name.trim().lowercase(Locale.ROOT)
            if ((counts[key] ?: 0) > 1) {
                val next = (running[key] ?: 0) + 1
                running[key] = next
                result[p.id] = next
            }
        }
        return result
    }

    fun generateNextPjlpCode(existing: List<Personnel>): String {
        val year = todayIso().take(4)
        val maxNum = existing.mapNotNull { p ->
            Regex("(\\d+)$").find(p.pjlpCode)?.groupValues?.getOrNull(1)?.toIntOrNull()
        }.maxOrNull() ?: 0
        val next = (maxNum + 1).toString().padStart(3, '0')
        return "PJLP-$year-$next"
    }

    fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val earthRadius = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return earthRadius * c
    }

    fun compressPhotoUriToDataUri(context: Context, uri: Uri): String? {
        return try {
            val input = context.contentResolver.openInputStream(uri) ?: return null
            val original = input.use { BitmapFactory.decodeStream(it) } ?: return null
            val maxDim = 220
            val scale = minOf(
                maxDim.toFloat() / original.width.coerceAtLeast(1),
                maxDim.toFloat() / original.height.coerceAtLeast(1),
                1f
            )
            val targetW = (original.width * scale).toInt().coerceAtLeast(1)
            val targetH = (original.height * scale).toInt().coerceAtLeast(1)
            val resized = Bitmap.createScaledBitmap(original, targetW, targetH, true)
            if (resized != original) original.recycle()

            val baos = ByteArrayOutputStream()
            resized.compress(Bitmap.CompressFormat.JPEG, 78, baos)
            resized.recycle()
            val bytes = baos.toByteArray()
            val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
            "data:image/jpeg;base64,$encoded"
        } catch (_: Exception) {
            null
        }
    }

    fun decodePhotoDataToBitmap(photoData: String): Bitmap? {
        if (!photoData.startsWith("data:image")) return null
        return try {
            val base64Part = photoData.substringAfter("base64,", "")
            if (base64Part.isBlank()) return null
            val bytes = Base64.decode(base64Part, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    fun parseCsvLine(line: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                c == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                c == delimiter && !inQuotes -> {
                    result.add(current.toString().trim())
                    current.clear()
                }
                else -> current.append(c)
            }
            i++
        }
        result.add(current.toString().trim())
        return result
    }

    private fun detectDelimiter(headerLine: String): Char {
        val candidates = listOf(';', '\t', ',')
        return candidates.maxByOrNull { delim -> headerLine.count { it == delim } } ?: ','
    }

    fun normalizeDateString(raw: String, fallbackDate: String): String {
        val trimmed = raw.trim().take(10)
        if (Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(trimmed)) return trimmed
        val dmyMatch = Regex("^(\\d{1,2})[/-](\\d{1,2})[/-](\\d{4})").find(raw.trim())
        if (dmyMatch != null) {
            val d = dmyMatch.groupValues[1].padStart(2, '0')
            val m = dmyMatch.groupValues[2].padStart(2, '0')
            val y = dmyMatch.groupValues[3]
            return "$y-$m-$d"
        }
        return fallbackDate
    }

    /**
     * Parses CSV/TSV fingerprint attendance exports.
     * Supports flexible headers such as: PIN, Nama, Tanggal, Jam Masuk, Jam Pulang, Status.
     */
    fun parseFingerprintCsv(
        rawContent: String,
        personnel: List<Personnel>,
        defaultDate: String
    ): List<FingerprintImportRow> {
        val lines = rawContent.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.isEmpty()) return emptyList()

        val delimiter = detectDelimiter(lines.first())
        val firstCells = parseCsvLine(lines.first(), delimiter).map { it.lowercase(Locale.ROOT) }
        val hasHeader = firstCells.any {
            it.contains("nama") || it.contains("pin") || it.contains("tanggal") || it.contains("date") || it.contains("jam")
        }

        val pinIdx = if (hasHeader) firstCells.indexOfFirst { it.contains("pin") || it.contains("id") } else 0
        val nameIdx = if (hasHeader) firstCells.indexOfFirst { it.contains("nama") || it.contains("name") } else 1
        val dateIdx = if (hasHeader) firstCells.indexOfFirst { it.contains("tanggal") || it.contains("tgl") || it.contains("date") } else 2
        val inIdx = if (hasHeader) firstCells.indexOfFirst { it.contains("masuk") || it.contains("in") || it.contains("jam") || it.contains("time") } else 3
        val outIdx = if (hasHeader) firstCells.indexOfFirst { it.contains("pulang") || it.contains("keluar") || it.contains("out") } else 4
        val statusIdx = if (hasHeader) firstCells.indexOfFirst { it.contains("status") || it.contains("ket") } else -1

        val startRow = if (hasHeader) 1 else 0
        val rows = mutableListOf<FingerprintImportRow>()

        for (i in startRow until lines.size) {
            val cells = parseCsvLine(lines[i], delimiter)
            if (cells.all { it.isBlank() }) continue

            val pinVal = cells.getOrNull(pinIdx).orEmpty().trim()
            val nameVal = cells.getOrNull(nameIdx).orEmpty().trim()
            val rawDate = cells.getOrNull(dateIdx).orEmpty().trim()
            val checkIn = cells.getOrNull(inIdx).orEmpty().trim().take(5)
            val checkOut = cells.getOrNull(outIdx).orEmpty().trim().take(5)
            val rawStatus = cells.getOrNull(statusIdx).orEmpty().trim()

            val matched = personnel.firstOrNull { p ->
                (pinVal.isNotBlank() && (p.pin.equals(pinVal, ignoreCase = true) || p.pjlpCode.equals(pinVal, ignoreCase = true))) ||
                    (nameVal.isNotBlank() && p.name.equals(nameVal, ignoreCase = true))
            } ?: personnel.firstOrNull { p ->
                nameVal.length >= 3 && p.name.contains(nameVal, ignoreCase = true)
            }

            val dateIso = normalizeDateString(rawDate, defaultDate)
            val status = when {
                rawStatus.contains("alfa", true) -> AttendanceStatus.ALFA
                rawStatus.contains("sakit", true) -> AttendanceStatus.SAKIT
                rawStatus.contains("izin", true) -> AttendanceStatus.IZIN
                rawStatus.contains("cuti", true) -> AttendanceStatus.CUTI
                rawStatus.contains("telat", true) || rawStatus.contains("terlambat", true) -> AttendanceStatus.TERLAMBAT
                checkIn.isNotBlank() && checkIn > "07:30" -> AttendanceStatus.TERLAMBAT
                else -> AttendanceStatus.HADIR
            }

            val displayKey = listOf(pinVal, nameVal).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "Baris ${i + 1}" }
            rows.add(
                FingerprintImportRow(
                    rawNameOrPin = displayKey,
                    matchedPersonnel = matched,
                    date = dateIso,
                    checkInTime = checkIn.ifBlank { "07:00" },
                    checkOutTime = checkOut,
                    inferredStatus = status
                )
            )
        }
        return rows
    }

    /**
     * Parses CSV schedule zone roster (Nama, Zona, Shift, Tugas).
     */
    fun parseZoneRosterCsv(
        rawContent: String,
        existingPersonnel: List<Personnel>
    ): List<ZoneRosterImportRow> {
        val lines = rawContent.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.isEmpty()) return emptyList()
        val delimiter = detectDelimiter(lines.first())
        val firstCells = parseCsvLine(lines.first(), delimiter).map { it.lowercase(Locale.ROOT) }
        val hasHeader = firstCells.any { it.contains("nama") || it.contains("zona") || it.contains("rw") }

        val nameIdx = if (hasHeader) firstCells.indexOfFirst { it.contains("nama") || it.contains("name") }.takeIf { it >= 0 } ?: 0 else 0
        val zoneIdx = if (hasHeader) firstCells.indexOfFirst { it.contains("zona") || it.contains("rw") || it.contains("wilayah") }.takeIf { it >= 0 } ?: 1 else 1
        val shiftIdx = if (hasHeader) firstCells.indexOfFirst { it.contains("shift") } else 2
        val roleIdx = if (hasHeader) firstCells.indexOfFirst { it.contains("tugas") || it.contains("role") || it.contains("jabatan") } else 3

        val rows = mutableListOf<ZoneRosterImportRow>()
        for (i in (if (hasHeader) 1 else 0) until lines.size) {
            val cells = parseCsvLine(lines[i], delimiter)
            val name = cells.getOrNull(nameIdx).orEmpty().trim()
            if (name.isBlank() || name.equals("nama ppsu", ignoreCase = true)) continue
            val zone = cells.getOrNull(zoneIdx).orEmpty().trim().ifBlank { "Belum Ditentukan" }
            val shift = cells.getOrNull(shiftIdx).orEmpty().trim().ifBlank { "Pagi (07:00-16:00)" }
            val role = cells.getOrNull(roleIdx).orEmpty().trim().ifBlank { "Petugas Kebersihan" }
            val matched = existingPersonnel.firstOrNull { it.name.equals(name, ignoreCase = true) }
            rows.add(
                ZoneRosterImportRow(
                    name = name,
                    zone = zone,
                    shift = shift,
                    role = role,
                    matchedPersonnelId = matched?.id
                )
            )
        }
        return rows
    }

    private fun csvEscape(value: String): String {
        val clean = value.replace("\r", " ").replace("\n", " ")
        return if (clean.contains(",") || clean.contains("\"") || clean.contains(";")) {
            "\"${clean.replace("\"", "\"\"")}\""
        } else {
            clean
        }
    }

    fun exportPersonnelBiodataCsv(personnel: List<Personnel>): String {
        val sb = StringBuilder("\uFEFF") // UTF-8 BOM for Microsoft Excel
        sb.appendLine("No,ID PJLP,PIN,Nama Lengkap,Email Akun Karyawan,Kategori,Jenis Kelamin,Tugas,Zona Wilayah,Shift,Status,No HP,NIK KTP,No KK,BPJS Kesehatan,BPJS Ketenagakerjaan,Alamat,Mulai Kontrak,Akhir Kontrak")
        personnel.forEachIndexed { index, p ->
            val cols = listOf(
                (index + 1).toString(),
                p.pjlpCode,
                p.pin,
                p.name,
                p.employeeEmail,
                p.category,
                p.gender,
                p.role,
                p.zone,
                p.shift,
                p.status,
                p.phone,
                "'${p.nik}",
                "'${p.kkNumber}",
                "'${p.bpjsKesehatan}",
                "'${p.bpjsKetenagakerjaan}",
                p.address,
                p.contractStartDate,
                p.contractEndDate
            )
            sb.appendLine(cols.joinToString(",") { csvEscape(it) })
        }
        return sb.toString()
    }

    fun exportMonthlyAttendanceCsv(monthKey: String, rows: List<MonthlyRecapRow>): String {
        val sb = StringBuilder("\uFEFF")
        sb.appendLine("Periode,No,ID PJLP,Nama Personil,Kategori,Zona Wilayah,Hadir,Terlambat,Izin,Sakit,Cuti,Alfa,Total Tercatat,Disiplin (%)")
        rows.forEachIndexed { index, r ->
            val cols = listOf(
                monthKey,
                (index + 1).toString(),
                r.personnel.pjlpCode,
                r.personnel.name,
                r.personnel.category,
                r.personnel.zone,
                r.hadir.toString(),
                r.terlambat.toString(),
                r.izin.toString(),
                r.sakit.toString(),
                r.cuti.toString(),
                r.alfa.toString(),
                r.totalRecorded.toString(),
                "${r.disciplinePercent}%"
            )
            sb.appendLine(cols.joinToString(",") { csvEscape(it) })
        }
        return sb.toString()
    }
}
