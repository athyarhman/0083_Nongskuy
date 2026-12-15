package com.nongskuy.app.core

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

/**
 * Utilitas tanggal dan waktu.
 *
 * Server mengirim waktu dalam format ISO-8601 UTC (mis. 2026-11-25T03:30:00.000Z).
 * Semua fungsi di sini mengubahnya ke zona waktu perangkat dan menampilkannya
 * dalam bahasa Indonesia.
 */
object DateTimeUtils {

    private val INDONESIA: Locale = Locale("id", "ID")
    private val zone: ZoneId get() = ZoneId.systemDefault()

    private val dayFormatter = DateTimeFormatter.ofPattern("EEE, dd MMM yyyy", INDONESIA)
    private val timeFormatter = DateTimeFormatter.ofPattern("HH.mm", INDONESIA)
    private val dateTimeFormatter = DateTimeFormatter.ofPattern("EEE, dd MMM yyyy • HH.mm", INDONESIA)
    private val inputDateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)

    /** Mengurai waktu ISO dari server menjadi Instant. */
    fun parseInstant(value: String?): Instant? {
        if (value.isNullOrBlank()) return null
        return try {
            Instant.parse(value)
        } catch (error: DateTimeParseException) {
            // Sebagian server mengirim tanpa penanda zona waktu.
            try {
                LocalDateTime.parse(value).atZone(zone).toInstant()
            } catch (secondError: DateTimeParseException) {
                null
            }
        }
    }

    /** Contoh keluaran: "Sel, 25 Nov 2026". */
    fun formatDate(value: String?): String {
        val instant = parseInstant(value) ?: return "-"
        return instant.atZone(zone).format(dayFormatter)
    }

    /** Contoh keluaran: "Sel, 25 Nov 2026 • 10.30". */
    fun formatDateTime(value: String?): String {
        val instant = parseInstant(value) ?: return "-"
        return instant.atZone(zone).format(dateTimeFormatter)
    }

    /** Contoh keluaran: "10.30". */
    fun formatTime(value: String?): String {
        val instant = parseInstant(value) ?: return "-"
        return instant.atZone(zone).format(timeFormatter)
    }

    /** Jarak waktu relatif, mis. "2 jam lagi" atau "3 hari lalu". */
    fun relative(value: String?): String {
        val instant = parseInstant(value) ?: return "-"
        val duration = Duration.between(Instant.now(), instant)
        val future = !duration.isNegative
        val seconds = kotlin.math.abs(duration.seconds)

        val label = when {
            seconds < 60 -> "sebentar"
            seconds < 3_600 -> "${seconds / 60} menit"
            seconds < 86_400 -> "${seconds / 3_600} jam"
            seconds < 2_592_000 -> "${seconds / 86_400} hari"
            seconds < 31_536_000 -> "${seconds / 2_592_000} bulan"
            else -> "${seconds / 31_536_000} tahun"
        }
        return if (future) "$label lagi" else "$label lalu"
    }

    /** Tanggal hari ini dalam format input "yyyy-MM-dd". */
    fun todayInput(): String = LocalDate.now(zone).format(inputDateFormatter)

    /** Jam sekarang dalam format input "HH:mm". */
    fun nowTimeInput(): String {
        val time = LocalTime.now(zone).plusMinutes(30)
        return String.format(INDONESIA, "%02d:%02d", time.hour, time.minute)
    }

    /**
     * Menggabungkan input tanggal "yyyy-MM-dd" dan jam "HH:mm" menjadi
     * waktu ISO-8601 UTC yang siap dikirim ke REST API.
     *
     * @return null bila format atau kombinasinya tidak valid
     */
    fun toIsoFromInput(date: String, time: String): String? {
        return try {
            val localDate = LocalDate.parse(date.trim(), inputDateFormatter)
            val localTime = LocalTime.parse(time.trim(), DateTimeFormatter.ofPattern("HH:mm"))
            LocalDateTime.of(localDate, localTime).atZone(zone).toInstant().toString()
        } catch (error: DateTimeParseException) {
            null
        }
    }

    /**
     * Memecah waktu ISO menjadi pasangan (tanggal, jam) untuk mengisi form edit.
     */
    fun splitForInput(isoValue: String?): Pair<String, String> {
        val instant = parseInstant(isoValue) ?: return todayInput() to "10:00"
        val local = instant.atZone(zone)
        return local.toLocalDate().format(inputDateFormatter) to
            String.format(INDONESIA, "%02d:%02d", local.hour, local.minute)
    }

    /** Memastikan jadwal yang diisi tidak berada di masa lalu. */
    fun isInThePast(isoValue: String?): Boolean {
        val instant = parseInstant(isoValue) ?: return false
        return instant.isBefore(Instant.now().minusSeconds(60))
    }
}
