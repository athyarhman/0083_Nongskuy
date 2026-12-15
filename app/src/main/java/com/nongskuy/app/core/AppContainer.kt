package com.nongskuy.app.core

import android.content.Context
import com.nongskuy.app.data.local.LocalFileRepository
import com.nongskuy.app.data.local.SessionManager
import com.nongskuy.app.data.remote.ApiProvider
import com.nongskuy.app.data.repository.AuthRepository
import com.nongskuy.app.data.repository.CafeRepository
import com.nongskuy.app.data.repository.PlanRepository
import com.nongskuy.app.data.repository.ReviewRepository
import com.nongskuy.app.data.repository.UserRepository

/**
 * Wadah dependensi aplikasi (manual dependency injection).
 *
 * Dibuat sekali pada [com.nongskuy.app.NongskuyApplication] lalu dipakai oleh
 * seluruh ViewModel. Dengan cara ini tidak diperlukan library DI tambahan,
 * tetapi ketergantungan antar lapisan tetap jelas dan mudah diganti saat
 * pengujian.
 */
object AppContainer {

    private lateinit var applicationContext: Context

    lateinit var sessionManager: SessionManager
        private set

    lateinit var locationProvider: LocationProvider
        private set

    lateinit var authRepository: AuthRepository
        private set

    lateinit var cafeRepository: CafeRepository
        private set

    lateinit var planRepository: PlanRepository
        private set

    lateinit var reviewRepository: ReviewRepository
        private set

    lateinit var userRepository: UserRepository
        private set

    lateinit var localFileRepository: LocalFileRepository
        private set

    /** True setelah [initialize] dipanggil. */
    val isReady: Boolean get() = this::sessionManager.isInitialized

    fun initialize(context: Context) {
        if (isReady) return

        applicationContext = context.applicationContext
        sessionManager = SessionManager(applicationContext)
        locationProvider = LocationProvider(applicationContext)

        val api = ApiProvider.createApi(sessionManager)
        authRepository = AuthRepository(api, sessionManager, applicationContext)
        cafeRepository = CafeRepository(api)
        planRepository = PlanRepository(api)
        reviewRepository = ReviewRepository(api)
        userRepository = UserRepository(api)
        localFileRepository = LocalFileRepository(applicationContext)
    }

    /** Posisi perangkat, atau null bila izin belum diberikan. */
    suspend fun currentLocation(forceRefresh: Boolean = false): Coordinates? =
        locationProvider.currentLocation(forceRefresh)

    /** Posisi terakhir yang diketahui tanpa meminta pembaruan. */
    fun lastKnownLocation(): Coordinates? = locationProvider.lastKnownLocation()

    fun hasLocationPermission(): Boolean = locationProvider.hasLocationPermission()
}
