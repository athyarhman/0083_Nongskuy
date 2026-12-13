package com.nongskuy.app.data.remote

import com.nongskuy.app.BuildConfig
import com.nongskuy.app.data.local.SessionManager
import com.nongskuy.app.data.model.RefreshTokenRequest
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.Authenticator
import okhttp3.Route
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.coroutines.runBlocking
import java.util.concurrent.TimeUnit

/**
 * Konfigurasi jaringan aplikasi.
 *
 * Tiga hal penting yang ditangani di sini:
 * 1. [AuthInterceptor] menempelkan access token JWT ke setiap request.
 * 2. [TokenAuthenticator] menangani respons 401 dengan memutar refresh token
 *    lalu mengulang request yang gagal (transparan bagi ViewModel).
 * 3. Logging body hanya aktif pada build debug agar token tidak ikut tercetak
 *    di build rilis.
 */
object ApiProvider {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        explicitNulls = false
        encodeDefaults = true
    }

    val jsonParser: Json get() = json

    private val baseUrl: String
        get() = if (BuildConfig.API_BASE_URL.endsWith("/")) {
            BuildConfig.API_BASE_URL
        } else {
            "${BuildConfig.API_BASE_URL}/"
        }

    /**
     * Retrofit "bersih" tanpa interceptor, khusus untuk memanggil endpoint
     * refresh token. Tanpa ini, kegagalan refresh akan memicu percobaan
     * refresh berulang tanpa henti.
     */
    private fun createRefreshApi(client: OkHttpClient): NongskuyApi = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(NongskuyApi::class.java)

    fun createApi(sessionManager: SessionManager): NongskuyApi {
        val bareClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .addInterceptor(AuthInterceptor(sessionManager))
            .build()

        val refreshApi = createRefreshApi(bareClient)

        val clientBuilder = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .addInterceptor(AuthInterceptor(sessionManager))
            .authenticator(TokenAuthenticator(sessionManager, refreshApi))

        if (BuildConfig.API_LOGGING_ENABLED) {
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
            clientBuilder.addInterceptor(logging)
        }

        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(clientBuilder.build())
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(NongskuyApi::class.java)
    }
}

/**
 * Menambahkan header `Authorization: Bearer <access token>` pada request
 * selain endpoint autentikasi.
 */
class AuthInterceptor(private val sessionManager: SessionManager) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val path = request.url.encodedPath

        // Endpoint publik tidak perlu (dan tidak boleh) membawa token.
        val isPublicEndpoint = path.endsWith("/auth/login") ||
            path.endsWith("/auth/register") ||
            path.endsWith("/auth/refresh")

        if (isPublicEndpoint) {
            return chain.proceed(request)
        }

        val token = runBlocking { sessionManager.accessToken() }
        val authorizedRequest = if (token.isNullOrBlank()) {
            request
        } else {
            request.newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        }
        return chain.proceed(authorizedRequest)
    }
}

/**
 * Menangani 401 Unauthorized.
 *
 * Alur:
 * 1. Bandingkan token pada request lama dengan token terbaru di penyimpanan.
 *    Bila sudah diperbarui thread lain, cukup ulangi request.
 * 2. Bila belum, tukar refresh token menjadi pasangan token baru.
 * 3. Bila refresh gagal, hapus sesi sehingga pengguna diarahkan ke halaman login.
 */
class TokenAuthenticator(
    private val sessionManager: SessionManager,
    private val refreshApi: NongskuyApi,
) : Authenticator {

    override fun authenticate(route: Route?, response: Response): Request? {
        val authorization = response.request.header("Authorization") ?: return null
        if (responseCount(response) >= 2) return null

        synchronized(REFRESH_LOCK) {
            val failedToken = authorization.removePrefix("Bearer").trim()
            val latestToken = runBlocking { sessionManager.accessToken() }

            // Token sudah diganti thread lain: cukup ulangi request.
            if (!latestToken.isNullOrBlank() && latestToken != failedToken) {
                return response.request.newBuilder()
                    .header("Authorization", "Bearer $latestToken")
                    .build()
            }

            val refreshToken = runBlocking { sessionManager.refreshToken() } ?: return null

            val newSession = runBlocking {
                runCatching { refreshApi.refreshToken(RefreshTokenRequest(refreshToken)) }.getOrNull()
            }
            val session = newSession?.takeIf { it.success }?.data
            if (session == null) {
                runBlocking { sessionManager.clear() }
                return null
            }

            runBlocking {
                sessionManager.updateTokens(session.accessToken, session.refreshToken)
                sessionManager.updateUser(session.user)
            }

            return response.request.newBuilder()
                .header("Authorization", "Bearer ${session.accessToken}")
                .build()
        }
    }

    /** Menghitung berapa kali request ini sudah diulang. */
    private fun responseCount(response: Response): Int {
        var count = 1
        var prior = response.priorResponse
        while (prior != null) {
            count++
            prior = prior.priorResponse
        }
        return count
    }

    private companion object {
        val REFRESH_LOCK = Any()
    }
}
