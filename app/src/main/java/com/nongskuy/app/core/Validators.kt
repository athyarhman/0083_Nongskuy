package com.nongskuy.app.core

import java.text.Normalizer
import java.util.Locale

/**
 * Kumpulan aturan validasi form.
 *
 * Dipisahkan dari Composable dan ViewModel supaya bisa diuji lewat unit test
 * (lihat ValidationUtilsTest) dan dipakai ulang di beberapa layar.
 */
object Validators {

    private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    /** Memastikan email tidak kosong dan formatnya wajar. */
    fun validateEmail(value: String): String? = when {
        value.isBlank() -> "Email wajib diisi"
        !EMAIL_REGEX.matches(value.trim()) -> "Format email tidak valid, contoh: nama@email.com"
        else -> null
    }

    /** Password minimal 8 karakter dan memuat huruf serta angka. */
    fun validatePassword(value: String): String? = when {
        value.isEmpty() -> "Password wajib diisi"
        value.length < 8 -> "Password minimal 8 karakter"
        !value.any { it.isLetter() } -> "Password harus memuat huruf"
        !value.any { it.isDigit() } -> "Password harus memuat angka"
        else -> null
    }

    /** Konfirmasi password harus sama dengan password utama. */
    fun validatePasswordConfirmation(password: String, confirmation: String): String? = when {
        confirmation.isEmpty() -> "Konfirmasi password wajib diisi"
        confirmation != password -> "Konfirmasi password tidak sama"
        else -> null
    }

    /** Nama orang/objek: 3 sampai 100 karakter. */
    fun validateName(value: String, label: String = "Nama"): String? = when {
        value.isBlank() -> "$label wajib diisi"
        value.trim().length < 3 -> "$label minimal 3 karakter"
        value.trim().length > 100 -> "$label maksimal 100 karakter"
        else -> null
    }

    /** Nomor telepon Indonesia sederhana: 9-15 digit, boleh diawali +62. */
    fun validatePhone(value: String): String? {
        if (value.isBlank()) return null // opsional
        val digits = value.filter { it.isDigit() }
        return when {
            digits.length < 9 -> "Nomor telepon minimal 9 digit"
            digits.length > 15 -> "Nomor telepon maksimal 15 digit"
            else -> null
        }
    }

    /**
     * Mengubah teks menjadi kunci pencarian: huruf kecil tanpa tanda baca.
     * Dipakai untuk pencarian lokal (mis. daftar kafe yang sudah dimuat).
     */
    fun normalizeForSearch(value: String): String {
        val cleaned = Normalizer.normalize(value, Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
        return cleaned.lowercase(Locale.getDefault()).trim()
    }

    /** Judul rencana nongkrong: 5 sampai 150 karakter. */
    fun validatePlanTitle(value: String): String? = when {
        value.isBlank() -> "Judul rencana wajib diisi"
        value.trim().length < 5 -> "Judul minimal 5 karakter"
        value.trim().length > 150 -> "Judul maksimal 150 karakter"
        else -> null
    }

    /** Jumlah peserta rencana: 2 sampai 20. */
    fun validateMaxParticipants(value: String): String? {
        if (value.isBlank()) return "Jumlah peserta wajib diisi"
        val number = value.trim().toIntOrNull() ?: return "Jumlah peserta harus berupa angka"
        return when {
            number < 2 -> "Minimal 2 peserta"
            number > 20 -> "Maksimal 20 peserta"
            else -> null
        }
    }

    /** Latitude valid: -90 sampai 90. */
    fun validateLatitude(value: String): String? {
        if (value.isBlank()) return "Latitude wajib diisi"
        val number = value.trim().toDoubleOrNull() ?: return "Latitude harus berupa angka"
        return if (number < -90 || number > 90) "Latitude harus antara -90 dan 90" else null
    }

    /** Longitude valid: -180 sampai 180. */
    fun validateLongitude(value: String): String? {
        if (value.isBlank()) return "Longitude wajib diisi"
        val number = value.trim().toDoubleOrNull() ?: return "Longitude harus berupa angka"
        return if (number < -180 || number > 180) "Longitude harus antara -180 dan 180" else null
    }

    /** Format jam HH:mm. */
    fun validateHourMinute(value: String): String? {
        if (value.isBlank()) return null // opsional
        return if (Regex("^([01]\\d|2[0-3]):[0-5]\\d$").matches(value.trim())) {
            null
        } else {
            "Format jam harus HH:mm, contoh 08:30"
        }
    }

    /** Rating 1 sampai 5. */
    fun validateRating(value: Int): String? =
        if (value in 1..5) null else "Rating harus antara 1 sampai 5"
}
