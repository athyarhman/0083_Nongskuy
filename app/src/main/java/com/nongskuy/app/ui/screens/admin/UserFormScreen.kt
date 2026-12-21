package com.nongskuy.app.ui.screens.admin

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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nongskuy.app.data.model.User
import com.nongskuy.app.ui.components.ChipSelector
import com.nongskuy.app.ui.components.LoadingView
import com.nongskuy.app.ui.components.NongskuyTextField
import com.nongskuy.app.ui.components.NongskuyTopBar
import com.nongskuy.app.ui.components.PrimaryButton

/**
 * Form tambah / ubah akun pengguna (khusus admin).
 * Admin dapat menentukan peran dan menonaktifkan akun.
 */
@Composable
fun UserFormScreen(
    userId: Long,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: UserFormViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(userId) { viewModel.prepare(userId) }
    LaunchedEffect(state.isSaved) { if (state.isSaved) onSaved() }

    Column(modifier = modifier.fillMaxSize()) {
        NongskuyTopBar(
            title = if (state.isEditMode) "Ubah Akun" else "Tambah Akun",
            subtitle = "Manajemen pengguna Nongskuy",
            onBack = onBack,
        )

        if (state.isLoading) {
            LoadingView(message = "Memuat data pengguna...")
            return@Column
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(16.dp),
        ) {
            NongskuyTextField(
                value = state.name,
                onValueChange = viewModel::onNameChange,
                label = "Nama lengkap",
                error = state.nameError,
                enabled = !state.isSaving,
            )

            Spacer(Modifier.height(12.dp))

            NongskuyTextField(
                value = state.email,
                onValueChange = viewModel::onEmailChange,
                label = "Email",
                error = state.emailError,
                keyboardType = KeyboardType.Email,
                enabled = !state.isSaving,
            )

            Spacer(Modifier.height(12.dp))

            NongskuyTextField(
                value = state.phone,
                onValueChange = viewModel::onPhoneChange,
                label = "Nomor telepon (opsional)",
                keyboardType = KeyboardType.Phone,
                enabled = !state.isSaving,
            )

            Spacer(Modifier.height(12.dp))

            NongskuyTextField(
                value = state.bio,
                onValueChange = viewModel::onBioChange,
                label = "Bio (opsional)",
                singleLine = false,
                minLines = 2,
                enabled = !state.isSaving,
            )

            Spacer(Modifier.height(14.dp))

            Text("Peran pengguna", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            ChipSelector(
                options = listOf(User.ROLE_USER, User.ROLE_ADMIN),
                selected = state.role,
                onSelect = { selected -> selected?.let(viewModel::onRoleChange) },
                allowClear = false,
                labelMapper = { role -> if (role == User.ROLE_ADMIN) "Admin" else "Pengguna" },
            )

            if (state.isEditMode) {
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Akun aktif",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Akun nonaktif tidak dapat login ke aplikasi.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = state.isActive,
                        onCheckedChange = viewModel::onActiveChange,
                        enabled = !state.isSaving,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            NongskuyTextField(
                value = state.password,
                onValueChange = viewModel::onPasswordChange,
                label = if (state.isEditMode) "Password baru (opsional)" else "Password",
                error = state.passwordError,
                hint = "Minimal 8 karakter, huruf dan angka",
                keyboardType = KeyboardType.Password,
                isPassword = true,
                enabled = !state.isSaving,
            )

            if (state.errorMessage != null) {
                Spacer(Modifier.height(12.dp))
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = state.errorMessage.orEmpty(),
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            PrimaryButton(
                text = if (state.isEditMode) "Simpan Perubahan" else "Tambah Akun",
                onClick = viewModel::save,
                loading = state.isSaving,
                icon = Icons.Default.Check,
            )

            Spacer(Modifier.height(24.dp))
        }
    }
}
