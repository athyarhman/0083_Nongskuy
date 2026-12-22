package com.nongskuy.app

import com.nongskuy.app.core.Coordinates
import com.nongskuy.app.core.Validators
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit test untuk aturan validasi form.
 *
 * Pengujian ini berjalan murni di JVM (tanpa emulator) karena logika validasi
 * sengaja dipisahkan dari Composable dan ViewModel.
 */
class ValidatorsTest {

    @Test
    fun `email valid diterima`() {
        assertNull(Validators.validateEmail("gardian@nongskuy.id"))
        assertNull(Validators.validateEmail("nama.saya+tag@mail.co.id"))
    }

    @Test
    fun `email tidak valid ditolak`() {
        assertNotNull(Validators.validateEmail(""))
        assertNotNull(Validators.validateEmail("tanpa-at"))
        assertNotNull(Validators.validateEmail("spasi ada@mail.com"))
        assertNotNull(Validators.validateEmail("mail@com"))
    }

    @Test
    fun `password minimal delapan karakter dengan huruf dan angka`() {
        assertNull(Validators.validatePassword("Gardian123"))
        assertEquals("Password minimal 8 karakter", Validators.validatePassword("Ab1"))
        assertEquals("Password harus memuat angka", Validators.validatePassword("password"))
        assertEquals("Password harus memuat huruf", Validators.validatePassword("12345678"))
    }

    @Test
    fun `konfirmasi password harus sama`() {
        assertNull(Validators.validatePasswordConfirmation("Gardian123", "Gardian123"))
        assertEquals(
            "Konfirmasi password tidak sama",
            Validators.validatePasswordConfirmation("Gardian123", "Gardian124"),
        )
    }

    @Test
    fun `nama minimal tiga karakter`() {
        assertNull(Validators.validateName("Gardian"))
        assertEquals("Nama wajib diisi", Validators.validateName("   "))
        assertEquals("Nama minimal 3 karakter", Validators.validateName("Ga"))
    }

    @Test
    fun `nomor telepon opsional namun divalidasi panjangnya`() {
        assertNull(Validators.validatePhone(""))
        assertNull(Validators.validatePhone("081234567890"))
        assertNotNull(Validators.validatePhone("0812"))
    }

    @Test
    fun `koordinat tugu yogyakarta berada pada rentang valid`() {
        assertNull(Validators.validateLatitude("-7.7829"))
        assertNull(Validators.validateLongitude("110.3671"))
        assertNotNull(Validators.validateLatitude("-91"))
        assertNotNull(Validators.validateLongitude("181"))
    }

    @Test
    fun `format jam harus hh mm`() {
        assertNull(Validators.validateHourMinute("08:30"))
        assertNull(Validators.validateHourMinute("23:59"))
        assertNotNull(Validators.validateHourMinute("24:00"))
        assertNotNull(Validators.validateHourMinute("8:30"))
    }

    @Test
    fun `jumlah peserta antara dua sampai dua puluh`() {
        assertNull(Validators.validateMaxParticipants("4"))
        assertEquals("Minimal 2 peserta", Validators.validateMaxParticipants("1"))
        assertEquals("Maksimal 20 peserta", Validators.validateMaxParticipants("21"))
        assertEquals("Jumlah peserta harus berupa angka", Validators.validateMaxParticipants("abc"))
    }

    @Test
    fun `normalisasi pencarian mengabaikan huruf besar dan tanda baca`() {
        val normalized = Validators.normalizeForSearch("Kopi  Klotok!")
        assertTrue(normalized.contains("kopi"))
        assertTrue(normalized.contains("klotok"))
        assertEquals(normalized, normalized.lowercase())
    }
}

/**
 * Unit test perhitungan jarak (dasar fitur Location Based Service).
 */
class CoordinatesTest {

    @Test
    fun `jarak ke titik yang sama adalah nol`() {
        val point = Coordinates(-7.7829, 110.3671)
        assertEquals(0.0, point.distanceToKm(-7.7829, 110.3671), 0.0001)
    }

    @Test
    fun `jarak malioboro ke tugu sekitar satu koma lima km`() {
        val tugu = Coordinates(-7.7829, 110.3671)
        val malioboro = Coordinates(-7.7926, 110.3657)
        val distance = tugu.distanceToKm(malioboro.latitude, malioboro.longitude)
        // Toleransi lebar karena kedua titik hanya perkiraan koordinat.
        assertTrue("Jarak seharusnya di bawah 3 km, didapat $distance", distance in 0.1..3.0)
    }

    @Test
    fun `jarak yogyakarta ke jakarta lebih dari empat ratus km`() {
        val yogyakarta = Coordinates.YOGYAKARTA
        val jakarta = Coordinates(-6.2088, 106.8456)
        val distance = yogyakarta.distanceToKm(jakarta.latitude, jakarta.longitude)
        assertTrue("Jarak seharusnya lebih dari 400 km, didapat $distance", distance > 400)
    }
}
