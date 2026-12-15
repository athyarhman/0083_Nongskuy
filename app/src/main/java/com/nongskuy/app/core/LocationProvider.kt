package com.nongskuy.app.core

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Penyedia lokasi perangkat (Location Based Service).
 *
 * Strategi berlapis agar kafe terdekat tetap bisa ditampilkan:
 * 1. Fused Location Provider (akurat, menggabungkan GPS + WiFi + seluler).
 * 2. Permintaan satu kali ke LocationManager selama beberapa detik. Langkah ini
 *    penting karena provider GPS baru aktif ketika ada permintaan, sehingga
 *    lokasi terakhir saja sering kosong.
 * 3. Lokasi terakhir yang diketahui sistem.
 * 4. Hasil terakhir yang pernah berhasil dibaca (cache di memori).
 */
class LocationProvider(private val context: Context) {

    private val fusedClient by lazy { LocationServices.getFusedLocationProviderClient(context) }

    private val locationManager by lazy {
        context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    }

    /** Lokasi terakhir yang berhasil dibaca selama aplikasi berjalan. */
    @Volatile
    private var cachedLocation: Coordinates? = null

    /** Waktu (epoch ms) kapan lokasi cache diperbarui. */
    @Volatile
    private var cachedAtMillis: Long = 0L

    /** Apakah izin lokasi sudah diberikan pengguna. */
    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    /**
     * Lokasi hasil pembacaan sebelumnya yang masih dianggap segar.
     * Menghindari permintaan GPS berulang saat berpindah halaman.
     */
    fun cached(maxAgeMillis: Long = CACHE_MAX_AGE_MS): Coordinates? {
        val location = cachedLocation ?: return null
        return if (System.currentTimeMillis() - cachedAtMillis <= maxAgeMillis) location else null
    }

    private fun remember(coordinates: Coordinates): Coordinates {
        cachedLocation = coordinates
        cachedAtMillis = System.currentTimeMillis()
        return coordinates
    }

    /**
     * Mengambil posisi terkini.
     * @return koordinat perangkat, atau null bila izin belum diberikan / tidak ada fix
     */
    @SuppressLint("MissingPermission")
    suspend fun currentLocation(forceRefresh: Boolean = false): Coordinates? {
        if (!hasLocationPermission()) return null
        if (!forceRefresh) cached()?.let { return it }

        val fromFused = withTimeoutOrNull(FUSED_TIMEOUT_MS) { requestFromFused() }
        if (fromFused != null) return remember(fromFused)

        val fromManager = withTimeoutOrNull(LOCATION_MANAGER_TIMEOUT_MS) { requestSingleUpdate() }
        if (fromManager != null) return remember(fromManager)

        return lastKnownLocation() ?: cachedLocation
    }

    /** Lokasi terakhir yang tersimpan, tanpa menunggu pembaruan. */
    @SuppressLint("MissingPermission")
    fun lastKnownLocation(): Coordinates? {
        cachedLocation?.let { return it }
        if (!hasLocationPermission()) return null

        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER,
        )
        var best: Location? = null
        for (provider in providers) {
            val candidate = runCatching { locationManager.getLastKnownLocation(provider) }.getOrNull()
            if (candidate != null && (best == null || candidate.time > best.time)) {
                best = candidate
            }
        }
        return best?.toCoordinates()?.also { cachedLocation = it }
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestFromFused(): Coordinates? = suspendCancellableCoroutine { continuation ->        val cancellation = CancellationTokenSource()
        try {
            fusedClient.getCurrentLocation(
                Priority.PRIORITY_HIGH_ACCURACY,
                cancellation.token,
            ).addOnSuccessListener { location ->
                if (continuation.isActive) continuation.resume(location?.toCoordinates())
            }.addOnFailureListener { error ->
                Log.w(TAG, "Fused location gagal: ${error.message}")
                if (continuation.isActive) continuation.resume(null)
            }
        } catch (error: SecurityException) {
            Log.w(TAG, "Izin lokasi dicabut saat meminta posisi", error)
            if (continuation.isActive) continuation.resume(null)
        }
        continuation.invokeOnCancellation { cancellation.cancel() }
    }

    /**
     * Meminta satu pembaruan posisi dari LocationManager.
     * Permintaan ini yang mengaktifkan provider GPS pada emulator/perangkat
     * sehingga lokasi yang diinjeksi langsung diterima.
     */
    @SuppressLint("MissingPermission")
    private suspend fun requestSingleUpdate(): Coordinates? = suspendCancellableCoroutine { continuation ->
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                if (continuation.isActive) continuation.resume(location.toCoordinates())
            }

            override fun onProviderEnabled(provider: String) = Unit

            override fun onProviderDisabled(provider: String) = Unit

            @Deprecated("Diperlukan agar kompatibel dengan Android 11")
            override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) = Unit
        }

        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER,
        ).filter { provider ->
            runCatching { locationManager.isProviderEnabled(provider) }.getOrDefault(false)
        }

        if (providers.isEmpty()) {
            continuation.resume(null)
            return@suspendCancellableCoroutine
        }

        providers.forEach { provider ->
            runCatching {
                locationManager.requestLocationUpdates(
                    provider,
                    0L,
                    0f,
                    listener,
                    Looper.getMainLooper(),
                )
            }.onFailure { error -> Log.w(TAG, "Gagal mendaftar $provider: ${error.message}") }
        }

        continuation.invokeOnCancellation {
            runCatching { locationManager.removeUpdates(listener) }
        }
    }

    private fun Location.toCoordinates() = Coordinates(latitude, longitude)

    private companion object {
        const val TAG = "LocationProvider"
        const val FUSED_TIMEOUT_MS = 5_000L
        const val LOCATION_MANAGER_TIMEOUT_MS = 8_000L
        const val CACHE_MAX_AGE_MS = 90_000L
    }
}
