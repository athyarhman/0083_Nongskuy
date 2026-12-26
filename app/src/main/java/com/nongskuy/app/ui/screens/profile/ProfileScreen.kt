package com.nongskuy.app.ui.screens.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nongskuy.app.BuildConfig
import com.nongskuy.app.ui.components.ConfirmDialog
import com.nongskuy.app.ui.components.LoadingView
import com.nongskuy.app.ui.components.NongskuyTextField
import com.nongskuy.app.ui.components.NongskuyTopBar
import com.nongskuy.app.ui.components.StatusBadge
import com.nongskuy.app.ui.components.UserAvatar

/**
 * Halaman profil pengguna.
 *
 * Menampilkan identitas, peran (USER / ADMIN), serta menu ke fitur lain
 * termasuk file lokal dan dasbor admin (hanya untuk peran ADMIN).
 */
@Composable
fun ProfileScreen(
    onEditProfile: () -> Unit,
    onOpenMyReviews: () -> Unit,
    onOpenLocalFiles: () -> Unit,
    onOpenAdmin: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showPasswordDialog by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) viewModel.uploadAvatar(uri)
    }

    Column(modifier = modifier.fillMaxSize()) {
        NongskuyTopBar(title = "Profil Saya", subtitle = "Pengaturan akun Nongskuy")

        if (state.isLoading && state.user == null) {
            LoadingView(message = "Memuat profil...")
            return@Column
        }

        val user = state.user
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        UserAvatar(
                            url = user?.avatarUrl,
                            name = user?.name.orEmpty(),
                            size = 78.dp,
                        )
                        if (state.isUploading) {
                            Spacer(Modifier.width(12.dp))
                            CircularProgressIndicator(modifier = Modifier.size(22.dp))
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = user?.name ?: "-",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = user?.email ?: "-",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    StatusBadge(
                        status = user?.role ?: "USER",
                        label = if (user?.isAdmin == true) "Admin" else "Pengguna",
                    )
                    if (!user?.bio.isNullOrBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = user.bio.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        enabled = !state.isUploading,
                    ) {
                        Text("Ganti Foto Profil")
                    }
                }
            }

            if (state.infoMessage != null || state.errorMessage != null) {
                Spacer(Modifier.height(10.dp))
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (state.errorMessage != null) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = state.errorMessage ?: state.infoMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = viewModel::onMessageConsumed) { Text("Tutup") }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Card(shape = RoundedCornerShape(16.dp)) {
                Column {
                    ProfileMenuItem(
                        icon = Icons.Default.Person,
                        title = "Ubah Profil",
                        subtitle = "Nama, nomor telepon, dan bio",
                        onClick = onEditProfile,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                    ProfileMenuItem(
                        icon = Icons.Default.Star,
                        title = "Ulasan Saya",
                        subtitle = "Kelola ulasan kafe yang pernah ditulis",
                        onClick = onOpenMyReviews,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                    ProfileMenuItem(
                        icon = Icons.Default.Share,
                        title = "File Lokal",
                        subtitle = "Baca file rencana yang pernah disimpan",
                        onClick = onOpenLocalFiles,
                    )
                    if (user?.isAdmin == true) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                        ProfileMenuItem(
                            icon = Icons.Default.Home,
                            title = "Dasbor Admin",
                            subtitle = "Statistik dan manajemen pengguna",
                            onClick = onOpenAdmin,
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                    ProfileMenuItem(
                        icon = Icons.Default.Lock,
                        title = "Ubah Password",
                        subtitle = "Ganti kata sandi akun",
                        onClick = { showPasswordDialog = true },
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Card(
                onClick = { showLogoutDialog = true },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = "Keluar dari akun",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Text(
                text = "Nongskuy v${BuildConfig.VERSION_NAME} • " +
                    "Server: ${BuildConfig.API_BASE_URL}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showLogoutDialog) {
        ConfirmDialog(
            title = "Keluar akun?",
            message = "Anda perlu login kembali untuk mengakses Nongskuy.",
            confirmLabel = "Keluar",
            onConfirm = {
                showLogoutDialog = false
                viewModel.logout()
            },
            onDismiss = { showLogoutDialog = false },
        )
    }

    if (showPasswordDialog) {
        ChangePasswordDialog(
            onDismiss = { showPasswordDialog = false },
            onSubmit = { current, newPassword, onResult ->
                viewModel.changePassword(current, newPassword, onResult)
            },
        )
    }
}

@Composable
private fun ProfileMenuItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    ListItem(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        leadingContent = {
            Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        },
        headlineContent = { Text(title, style = MaterialTheme.typography.titleMedium) },
        supportingContent = {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        trailingContent = {
            Text(
                text = "›",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
    )
}

/** Dialog ubah password dengan validasi konfirmasi. */
@Composable
private fun ChangePasswordDialog(
    onDismiss: () -> Unit,
    onSubmit: (String, String, (String) -> Unit) -> Unit,
) {
    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ubah Password") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                NongskuyTextField(
                    value = currentPassword,
                    onValueChange = { currentPassword = it; message = null },
                    label = "Password saat ini",
                    isPassword = true,
                    keyboardType = KeyboardType.Password,
                )
                Spacer(Modifier.height(10.dp))
                NongskuyTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it; message = null },
                    label = "Password baru",
                    hint = "Minimal 8 karakter, huruf dan angka",
                    isPassword = true,
                    keyboardType = KeyboardType.Password,
                )
                Spacer(Modifier.height(10.dp))
                NongskuyTextField(
                    value = confirmation,
                    onValueChange = { confirmation = it; message = null },
                    label = "Ulangi password baru",
                    isPassword = true,
                    keyboardType = KeyboardType.Password,
                )
                message?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    when {
                        currentPassword.isBlank() -> message = "Password saat ini wajib diisi"
                        newPassword != confirmation -> message = "Konfirmasi password tidak sama"
                        else -> onSubmit(currentPassword, newPassword) { result ->
                            message = result
                            if (result.contains("berhasil", ignoreCase = true)) {
                                currentPassword = ""
                                newPassword = ""
                                confirmation = ""
                            }
                        }
                    }
                },
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        },
    )
}
