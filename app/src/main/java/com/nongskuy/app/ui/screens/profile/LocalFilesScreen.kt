package com.nongskuy.app.ui.screens.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nongskuy.app.core.DateTimeUtils
import com.nongskuy.app.data.local.LocalFileRepository
import com.nongskuy.app.ui.components.ConfirmDialog
import com.nongskuy.app.ui.components.EmptyState
import com.nongskuy.app.ui.components.LoadingView
import com.nongskuy.app.ui.components.NongskuyTopBar

/**
 * Halaman penyimpanan file lokal.
 *
 * Menampilkan daftar file teks yang pernah diekspor dari detail rencana,
 * lengkap dengan aksi baca, bagikan, salin, dan hapus.
 */
@Composable
fun LocalFilesScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: FilesViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Menyimpan file yang sedang menunggu tujuan penyalinan.
    var pendingCopyEntry by remember {
        mutableStateOf<LocalFileRepository.LocalFileEntry?>(null)
    }

    // Dialog sistem untuk memilih lokasi salinan file.
    val copyLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        val entry = pendingCopyEntry
        if (uri != null && entry != null) {
            viewModel.copyTo(entry, uri)
        }
        pendingCopyEntry = null
    }

    Column(modifier = modifier.fillMaxSize()) {
        NongskuyTopBar(
            title = "File Lokal",
            subtitle = "Tersimpan di penyimpanan internal aplikasi",
            onBack = onBack,
        )

        if (state.isLoading) {
            LoadingView(message = "Membaca penyimpanan lokal...")
            return@Column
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

        if (state.files.isEmpty()) {
            EmptyState(
                title = "Belum ada file tersimpan",
                message = "Buka detail sebuah rencana nongkrong lalu pilih \"Simpan File\" untuk " +
                    "menyimpan ringkasannya di perangkat.",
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
            items(state.files, key = { it.path }) { entry ->
                Card(
                    onClick = { viewModel.openFile(entry) },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = "${entry.sizeLabel} • ${DateTimeUtils.formatDate(
                                    java.time.Instant.ofEpochMilli(entry.lastModified).toString(),
                                )}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = {
                                pendingCopyEntry = entry
                                copyLauncher.launch(entry.name)
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Simpan salinan",
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        IconButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(viewModel.shareIntent(entry))
                                }
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Bagikan file",
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        IconButton(onClick = { viewModel.requestDelete(entry) }) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Hapus file",
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }
    }

    val viewingEntry = state.viewingEntry
    if (viewingEntry != null) {
        AlertDialog(
            onDismissRequest = viewModel::closeFile,
            title = {
                Text(
                    text = viewingEntry.name,
                    style = MaterialTheme.typography.titleMedium,
                )
            },
            text = {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .height(420.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(10.dp),
                    ) {
                        Text(
                            text = state.viewingContent.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::closeFile) { Text("Tutup") }
            },
        )
    }

    if (state.entryToDelete != null) {
        ConfirmDialog(
            title = "Hapus file?",
            message = "File \"${state.entryToDelete?.name}\" akan dihapus dari penyimpanan aplikasi.",
            confirmLabel = "Hapus",
            onConfirm = viewModel::confirmDelete,
            onDismiss = viewModel::cancelDelete,
        )
    }
}
