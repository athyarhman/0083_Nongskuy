package com.nongskuy.app.core

/** Titik koordinat bumi yang dipakai fitur berbasis lokasi. */
data class Coordinates(
    val latitude: Double,
    val longitude: Double,
) {
    /**
     * Jarak ke koordinat lain memakai rumus Haversine (dalam kilometer).
     * Perhitungan yang sama dipakai server; versi lokal ini berguna untuk
     * menampilkan jarak tanpa menunggu respons jaringan.
     */
    fun distanceToKm(otherLatitude: Double, otherLongitude: Double): Double {
        val earthRadiusKm = 6371.0
        val dLat = Math.toRadians(otherLatitude - latitude)
        val dLng = Math.toRadians(otherLongitude - longitude)
        val a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
            Math.cos(Math.toRadians(latitude)) * Math.cos(Math.toRadians(otherLatitude)) *
            Math.sin(dLng / 2) * Math.sin(dLng / 2)
        val c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
        return earthRadiusKm * c
    }

    companion object {
        /** Titik tengah Yogyakarta (Tugu Yogyakarta) sebagai cadangan. */
        val YOGYAKARTA = Coordinates(-7.7829, 110.3671)
    }
}

/** Memformat jarak menjadi teks yang mudah dibaca. */
fun Double.toDistanceLabel(): String = when {
    this < 1.0 -> "${(this * 1000).toInt()} m"
    this < 10.0 -> String.format(java.util.Locale.US, "%.1f km", this)
    else -> String.format(java.util.Locale.US, "%.0f km", this)
}
