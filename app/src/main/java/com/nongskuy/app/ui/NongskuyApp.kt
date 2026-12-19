package com.nongskuy.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.nongskuy.app.core.AppContainer
import com.nongskuy.app.data.local.SessionManager
import com.nongskuy.app.data.model.User
import com.nongskuy.app.ui.navigation.MainNavHost
import com.nongskuy.app.ui.navigation.Routes
import com.nongskuy.app.ui.screens.auth.LoginScreen
import com.nongskuy.app.ui.screens.auth.RegisterScreen

/**
 * Akar antarmuka aplikasi.
 *
 * Tampilan ditentukan oleh status sesi:
 *  - Loading   : splash singkat saat DataStore dibaca
 *  - LoggedOut : alur login / registrasi
 *  - LoggedIn  : halaman utama sesuai peran pengguna
 *
 * Pendekatan ini membuat proses logout langsung mengembalikan pengguna ke
 * halaman login tanpa perlu navigasi manual.
 */
@Composable
fun NongskuyApp() {
    val sessionState by AppContainer.sessionManager.sessionState.collectAsStateWithLifecycle(
        initialValue = SessionManager.SessionState.Loading,
    )

    when (val state = sessionState) {
        SessionManager.SessionState.Loading -> SplashScreen()
        SessionManager.SessionState.LoggedOut -> AuthNavHost()
        is SessionManager.SessionState.LoggedIn -> MainNavHost(currentUser = state.user)
    }
}

/** Layar pembuka singkat. */
@Composable
private fun SplashScreen() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Nongskuy",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(16.dp))
            CircularProgressIndicator()
        }
    }
}

/** Navigasi untuk pengguna yang belum masuk. */
@Composable
private fun AuthNavHost() {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Routes.LOGIN,
    ) {
        composable(Routes.LOGIN) {
            LoginScreen(
                onNavigateToRegister = {
                    navController.navigate(Routes.REGISTER) { launchSingleTop = true }
                },
            )
        }
        composable(Routes.REGISTER) {
            RegisterScreen(
                onNavigateToLogin = { navController.popBackStack() },
            )
        }
    }
}
