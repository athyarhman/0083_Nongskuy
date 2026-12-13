package com.nongskuy.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.nongskuy.app.data.model.AuthSession
import com.nongskuy.app.data.model.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

/** Satu-satunya DataStore untuk menyimpan sesi login. */
private val Context.sessionDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "nongskuy_session",
)

/**
 * Menyimpan access token, refresh token, dan profil pengguna di perangkat.
 *
 * Data disimpan memakai DataStore Preferences sehingga tetap ada setelah
 * aplikasi ditutup, dan dibaca sebagai Flow agar UI otomatis bereaksi saat
 * status login berubah.
 */
class SessionManager(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private object Keys {
        val ACCESS_TOKEN = stringPreferencesKey("access_token")
        val REFRESH_TOKEN = stringPreferencesKey("refresh_token")
        val USER_JSON = stringPreferencesKey("user_json")
        val ACCESS_EXPIRES_AT = stringPreferencesKey("access_expires_at")
    }

    /** Status sesi yang dibaca UI. */
    sealed interface SessionState {
        data object Loading : SessionState
        data object LoggedOut : SessionState
        data class LoggedIn(val user: User) : SessionState
    }

    val sessionState: Flow<SessionState> = context.sessionDataStore.data.map { preferences ->
        val userJson = preferences[Keys.USER_JSON]
        val accessToken = preferences[Keys.ACCESS_TOKEN]
        if (userJson.isNullOrBlank() || accessToken.isNullOrBlank()) {
            SessionState.LoggedOut
        } else {
            val user = runCatching { json.decodeFromString<User>(userJson) }.getOrNull()
            if (user == null) SessionState.LoggedOut else SessionState.LoggedIn(user)
        }
    }

    val currentUser: Flow<User?> = sessionState.map { state ->
        (state as? SessionState.LoggedIn)?.user
    }

    /** Menyimpan sesi baru setelah login atau registrasi berhasil. */
    suspend fun saveSession(session: AuthSession) {
        context.sessionDataStore.edit { preferences ->
            preferences[Keys.ACCESS_TOKEN] = session.accessToken
            preferences[Keys.REFRESH_TOKEN] = session.refreshToken
            preferences[Keys.USER_JSON] = json.encodeToString(session.user)
        }
    }

    /** Memperbarui pasangan token hasil rotasi refresh token. */
    suspend fun updateTokens(accessToken: String, refreshToken: String) {
        context.sessionDataStore.edit { preferences ->
            preferences[Keys.ACCESS_TOKEN] = accessToken
            preferences[Keys.REFRESH_TOKEN] = refreshToken
        }
    }

    /** Memperbarui profil yang tersimpan setelah pengguna mengubahnya. */
    suspend fun updateUser(user: User) {
        context.sessionDataStore.edit { preferences ->
            preferences[Keys.USER_JSON] = json.encodeToString(user)
        }
    }

    /** Menghapus seluruh data sesi (logout). */
    suspend fun clear() {
        context.sessionDataStore.edit { preferences -> preferences.clear() }
    }

    /**
     * Membaca access token secara langsung (blocking).
     * Dipakai interceptor OkHttp yang berjalan di thread jaringan.
     */
    suspend fun accessToken(): String? = context.sessionDataStore.data.first()[Keys.ACCESS_TOKEN]

    suspend fun refreshToken(): String? = context.sessionDataStore.data.first()[Keys.REFRESH_TOKEN]

    suspend fun isLoggedIn(): Boolean = !accessToken().isNullOrBlank()
}
