package com.nongskuy.app.ui.screens.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nongskuy.app.ui.components.NongskuyTextField
import com.nongskuy.app.ui.components.PrimaryButton

/**
 * Halaman pendaftaran akun baru.
 *
 * Form memiliki validasi lengkap: nama, email, nomor telepon (opsional),
 * password (minimal 8 karakter, memuat huruf dan angka), dan konfirmasi
 * password.
 */
@Composable
fun RegisterScreen(
    onNavigateToLogin: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RegisterViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding(),
    ) {
        AuthHeader(
            title = "Buat Akun",
            subtitle = "Bergabung dengan Nongskuy dan temukan teman nongkrong",
        )

        Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 24.dp)) {
            Text(
                text = "Data diri",
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(12.dp))

            NongskuyTextField(
                value = state.name,
                onValueChange = viewModel::onNameChange,
                label = "Nama lengkap",
                error = state.nameError,
                leadingIcon = Icons.Default.Person,
                enabled = !state.isLoading,
            )

            Spacer(Modifier.height(12.dp))

            NongskuyTextField(
                value = state.email,
                onValueChange = viewModel::onEmailChange,
                label = "Email",
                error = state.emailError,
                keyboardType = KeyboardType.Email,
                leadingIcon = Icons.Default.Email,
                enabled = !state.isLoading,
            )

            Spacer(Modifier.height(12.dp))

            NongskuyTextField(
                value = state.phone,
                onValueChange = viewModel::onPhoneChange,
                label = "Nomor telepon (opsional)",
                error = state.phoneError,
                keyboardType = KeyboardType.Phone,
                leadingIcon = Icons.Default.Phone,
                enabled = !state.isLoading,
            )

            Spacer(Modifier.height(20.dp))
            Text(
                text = "Keamanan akun",
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(12.dp))

            NongskuyTextField(
                value = state.password,
                onValueChange = viewModel::onPasswordChange,
                label = "Password",
                error = state.passwordError,
                hint = "Minimal 8 karakter, kombinasi huruf dan angka",
                keyboardType = KeyboardType.Password,
                leadingIcon = Icons.Default.Lock,
                isPassword = true,
                showPassword = state.showPassword,
                enabled = !state.isLoading,
                trailingContent = {
                    TextButton(onClick = viewModel::onTogglePasswordVisibility) {
                        Text(
                            text = if (state.showPassword) "Sembunyi" else "Lihat",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                },
            )

            Spacer(Modifier.height(12.dp))

            NongskuyTextField(
                value = state.confirmPassword,
                onValueChange = viewModel::onConfirmPasswordChange,
                label = "Ulangi password",
                error = state.confirmPasswordError,
                keyboardType = KeyboardType.Password,
                leadingIcon = Icons.Default.Lock,
                isPassword = true,
                showPassword = state.showPassword,
                enabled = !state.isLoading,
            )

            if (state.errorMessage != null) {
                Spacer(Modifier.height(12.dp))
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(
                        text = state.errorMessage.orEmpty(),
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            PrimaryButton(
                text = "Daftar Sekarang",
                onClick = viewModel::submit,
                loading = state.isLoading,
            )

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Sudah punya akun?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = onNavigateToLogin, enabled = !state.isLoading) {
                    Text("Masuk")
                }
            }
        }
    }
}
