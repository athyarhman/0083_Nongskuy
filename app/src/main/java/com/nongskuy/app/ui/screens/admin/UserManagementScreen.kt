package com.nongskuy.app.ui.screens.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nongskuy.app.data.model.User
import com.nongskuy.app.ui.components.ChipSelector
import com.nongskuy.app.ui.components.ConfirmDialog
import com.nongskuy.app.ui.components.EmptyState
import com.nongskuy.app.ui.components.LoadingView
import com.nongskuy.app.ui.components.NongskuyTopBar
import com.nongskuy.app.ui.components.SearchField
import com.nongskuy.app.ui.components.StatusBadge
import com.nongskuy.app.ui.components.UserAvatar

/**
 * Manajemen akun pengguna (khusus admin).
 * Mendukung pencarian, filter peran, ubah, dan hapus akun.
 */
@Composable
fun UserManagementScreen(
    onBack: () -> Unit,
    onCreateUser: () -> Unit,
    onEditUser: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: UserManagementViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(modifier = modifier.fillMaxSize()) {
        NongskuyTopBar(
            title = "Kelola Pengguna",
            subtitle = "${state.users.size} akun",
            onBack = onBack,
            actions = {
                IconButton(onClick = onCreateUser) {
                    Icon(Icons.Default.Add, contentDescription = "Tambah pengguna")
                }
            },
        )

        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            SearchField(
                value = state.query,
                onValueChange = viewModel::onQueryChange,
                placeholder = "Cari nama atau email...",
                leadingIcon = Icons.Default.Search,
            )
            Spacer(Modifier.height(8.dp))
            ChipSelector(
                options = listOf(User.ROLE_ADMIN, User.ROLE_USER),
                selected = state.roleFilter,
                onSelect = viewModel::onRoleChange,
                labelMapper = { role -> if (role == User.ROLE_ADMIN) "Admin" else "Pengguna" },
            )
            Spacer(Modifier.height(8.dp))
        }

        if (state.infoMessage != null || state.errorMessage != null) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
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

        if (state.isLoading) {
            LoadingView(message = "Memuat daftar pengguna...")
            return@Column
        }

        if (state.users.isEmpty()) {
            EmptyState(
                title = "Pengguna tidak ditemukan",
                message = "Coba kata kunci lain atau ubah filter peran.",
                icon = Icons.Default.Search,
                actionLabel = "Muat ulang",
                onAction = viewModel::load,
            )
            return@Column
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(state.users, key = { it.id }) { user ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        UserAvatar(url = user.avatarUrl, name = user.name, size = 42.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = user.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                Spacer(Modifier.width(6.dp))
                                StatusBadge(
                                    status = user.role,
                                    label = if (user.isAdmin) "Admin" else "Pengguna",
                                )
                            }
                            Text(
                                text = user.email,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (user.isActive == false) {
                                Text(
                                    text = "Akun dinonaktifkan",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                        IconButton(onClick = { onEditUser(user.id) }) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Ubah pengguna",
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        IconButton(onClick = { viewModel.requestDelete(user) }) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Hapus pengguna",
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }
    }

    if (state.userToDelete != null) {
        ConfirmDialog(
            title = "Hapus akun?",
            message = "Akun \"${state.userToDelete?.name}\" beserta data rencana dan ulasannya " +
                "akan dihapus permanen.",
            confirmLabel = "Hapus",
            onConfirm = viewModel::confirmDelete,
            onDismiss = viewModel::cancelDelete,
        )
    }
}
