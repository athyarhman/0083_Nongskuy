package com.nongskuy.app.ui.screens.profile

import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nongskuy.app.ui.components.LoadingView
import com.nongskuy.app.ui.components.NongskuyTextField
import com.nongskuy.app.ui.components.NongskuyTopBar
import com.nongskuy.app.ui.components.PrimaryButton

/**
 * Form ubah profil pengguna (nama, nomor telepon, bio).
 */
@Composable
fun ProfileEditScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProfileEditViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.isSaved) { if (state.isSaved) onSaved() }

    Column(modifier = modifier.fillMaxSize()) {
        NongskuyTopBar(
            title = "Ubah Profil",
            subtitle = "Perbarui data diri Anda",
            onBack = onBack,
        )

        if (state.isLoading) {
            LoadingView(message = "Memuat data profil...")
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
                value = state.phone,
                onValueChange = viewModel::onPhoneChange,
                label = "Nomor telepon",
                error = state.phoneError,
                keyboardType = KeyboardType.Phone,
                hint = "Opsional, contoh: 081234567890",
                enabled = !state.isSaving,
            )

            Spacer(Modifier.height(12.dp))

            NongskuyTextField(
                value = state.bio,
                onValueChange = viewModel::onBioChange,
                label = "Bio singkat",
                hint = "Ceritakan sedikit tentang Anda agar mudah diajak nongkrong",
                singleLine = false,
                minLines = 4,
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
                text = "Simpan Profil",
                onClick = viewModel::save,
                loading = state.isSaving,
                icon = Icons.Default.Check,
            )

            Spacer(Modifier.height(24.dp))
        }
    }
}
