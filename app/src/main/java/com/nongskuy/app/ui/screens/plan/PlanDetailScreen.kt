package com.nongskuy.app.ui.screens.plan

import android.content.Intent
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
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nongskuy.app.core.AppContainer
import com.nongskuy.app.core.DateTimeUtils
import com.nongskuy.app.core.toDistanceLabel
import com.nongskuy.app.data.model.HangoutPlan
import com.nongskuy.app.data.model.PlanParticipant
import com.nongskuy.app.ui.components.CafePhoto
import com.nongskuy.app.ui.components.ChipSelector
import com.nongskuy.app.ui.components.ConfirmDialog
import com.nongskuy.app.ui.components.EmptyState
import com.nongskuy.app.ui.components.genderPreferenceLabel
import com.nongskuy.app.ui.components.InfoPill
import com.nongskuy.app.ui.components.LoadingView
import com.nongskuy.app.ui.components.NongskuyTextField
import com.nongskuy.app.ui.components.NongskuyTopBar
import com.nongskuy.app.ui.components.ParticipantItem
import com.nongskuy.app.ui.components.PrimaryButton
import com.nongskuy.app.ui.components.SearchField
import com.nongskuy.app.ui.components.SectionHeader
import com.nongskuy.app.ui.components.StatusBadge
import com.nongskuy.app.ui.components.statusLabel
import com.nongskuy.app.ui.components.UserAvatar

/**
 * Detail rencana nongkrong.
 *
 * Menampilkan informasi lengkap, daftar peserta, aksi pengajuan bergabung,
 * pengelolaan peserta oleh host, dan ekspor ke file lokal.
 */
@Composable
fun PlanDetailScreen(
    planId: Long,
    onBack: () -> Unit,
    onEditPlan: (Long) -> Unit,
    onOpenCafe: (Long) -> Unit,
    onDeleted: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PlanDetailViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showDeleteDialog by remember { mutableStateOf(false) }

    LaunchedEffect(planId) { viewModel.load(planId) }
    LaunchedEffect(state.isDeleted) { if (state.isDeleted) onDeleted() }

    Column(modifier = modifier.fillMaxSize()) {
        NongskuyTopBar(
            title = "Detail Rencana",
            subtitle = state.plan?.cafeName,
            onBack = onBack,
            actions = {
                if (state.canEdit) {
                    IconButton(onClick = { onEditPlan(planId) }) {
                        Icon(Icons.Default.Edit, contentDescription = "Ubah rencana")
                    }
                    IconButton(onClick = { showDeleteDialog = true }) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Hapus rencana",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
        )

        if (state.isLoading && state.plan == null) {
            LoadingView(message = "Memuat detail rencana...")
            return@Column
        }

        val plan = state.plan
        if (plan == null) {
            LoadingView(message = state.errorMessage ?: "Rencana tidak ditemukan")
            return@Column
        }
        val displayedParticipants = state.displayedParticipants

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = plan.title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        StatusBadge(status = plan.status)
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = DateTimeUtils.formatDateTime(plan.scheduledAt),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(8.dp))
                        InfoPill(text = DateTimeUtils.relative(plan.scheduledAt))
                    }
                }
            }

            item {
                Card(
                    onClick = { onOpenCafe(plan.cafeId) },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CafePhoto(url = plan.cafePhotoUrl, modifier = Modifier.size(60.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = plan.cafeName ?: "Kafe",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = plan.cafeAddress ?: "-",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                            )
                            plan.distanceKm?.let { distance ->
                                Spacer(Modifier.height(4.dp))
                                InfoPill(text = "± ${distance.toDistanceLabel()}")
                            }
                        }
                        Icon(
                            imageVector = Icons.Default.Place,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            if (!plan.description.isNullOrBlank()) {
                item {
                    Text(
                        text = plan.description.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    UserAvatar(
                        url = plan.hostAvatarUrl,
                        name = plan.hostName ?: "?",
                        size = 38.dp,
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = plan.hostName ?: "Pembuat rencana",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Pembuat rencana • preferensi " +
                                genderPreferenceLabel(plan.genderPreference),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Kuota peserta",
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Text(
                            text = "${plan.approvedCount}/${plan.maxParticipants} " +
                                "(sisa ${plan.remainingSlots})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = {
                            if (plan.maxParticipants == 0) {
                                0f
                            } else {
                                plan.approvedCount.toFloat() / plan.maxParticipants
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.primaryContainer,
                    )
                }
            }

            item {
                PlanActions(
                    plan = plan,
                    myStatus = state.myParticipant?.status,
                    canEdit = state.canEdit,
                    isActing = state.isActing,
                    onJoin = viewModel::openJoinDialog,
                    onLeave = {
                        state.myParticipant?.let(viewModel::removeParticipant)
                    },
                    onStatusChange = viewModel::changeStatus,
                )
            }

            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    ),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Simpan detail rencana ke penyimpanan lokal",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "File teks disimpan di folder internal aplikasi (files/exports) " +
                                "dan dapat dibuka kembali dari menu File Lokal.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = viewModel::exportToLocalFile,
                                shape = RoundedCornerShape(12.dp),
                                enabled = !state.isActing,
                            ) {
                                Text("Simpan File")
                            }
                            val exported = state.exportedEntry
                            if (exported != null) {
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                AppContainer.localFileRepository.shareIntent(exported),
                                            )
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Bagikan")
                                }
                            }
                        }
                        state.exportMessage?.let { message ->
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            if (state.infoMessage != null || state.errorMessage != null) {
                item {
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
            }

            item {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                SectionHeader(title = "Peserta (${state.participants.size})")
            }

            if (state.participants.isNotEmpty()) {
                item {
                    Column {
                        SearchField(
                            value = state.participantQuery,
                            onValueChange = viewModel::onParticipantQueryChange,
                            placeholder = "Cari nama, email, atau catatan peserta...",
                            leadingIcon = Icons.Default.Search,
                        )
                        if (state.participantQuery.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "${displayedParticipants.size} dari ${state.participants.size} " +
                                    "peserta cocok",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            if (displayedParticipants.isEmpty()) {
                item {
                    if (state.participantQuery.isNotBlank() && state.participants.isNotEmpty()) {
                        EmptyState(
                            title = "Peserta tidak ditemukan",
                            message = "Tidak ada peserta yang cocok dengan " +
                                "\"${state.participantQuery}\". Coba kata kunci lain.",
                            actionLabel = null,
                        )
                    } else {
                        EmptyState(
                            title = "Belum ada peserta",
                            message = "Bagikan rencana ini agar pengguna lain dapat mengajukan bergabung.",
                            actionLabel = null,
                        )
                    }
                }
            } else {
                items(displayedParticipants, key = { participant -> participant.id }) { participant ->
                    ParticipantItem(
                        participant = participant,
                        canManage = state.canManage,
                        onApprove = { viewModel.approveParticipant(participant) },
                        onReject = { viewModel.rejectParticipant(participant) },
                        onRemove = { viewModel.removeParticipant(participant) },
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (state.showJoinDialog) {
        AlertDialog(
            onDismissRequest = viewModel::dismissJoinDialog,
            title = { Text("Ajukan bergabung") },
            text = {
                Column {
                    Text(
                        text = "Berikan catatan singkat agar pembuat rencana mengenal Anda.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(10.dp))
                    NongskuyTextField(
                        value = state.joinNote,
                        onValueChange = viewModel::onJoinNoteChange,
                        label = "Catatan (opsional)",
                        singleLine = false,
                        minLines = 2,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::joinPlan) { Text("Kirim") }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissJoinDialog) { Text("Batal") }
            },
        )
    }

    if (showDeleteDialog) {
        ConfirmDialog(
            title = "Hapus rencana?",
            message = "Rencana ini beserta seluruh data pesertanya akan dihapus permanen.",
            confirmLabel = "Hapus",
            onConfirm = {
                showDeleteDialog = false
                viewModel.deletePlan()
            },
            onDismiss = { showDeleteDialog = false },
        )
    }
}

/**
 * Deretan aksi sesuai peran pengguna:
 * host dapat mengubah status, pengguna lain dapat mengajukan / membatalkan.
 */
@Composable
private fun PlanActions(
    plan: HangoutPlan,
    myStatus: String?,
    canEdit: Boolean,
    isActing: Boolean,
    onJoin: () -> Unit,
    onLeave: () -> Unit,
    onStatusChange: (String) -> Unit,
) {
    Column {
        when {
            canEdit -> {
                Text(
                    text = "Ubah status rencana",
                    style = MaterialTheme.typography.labelLarge,
                )
                Spacer(Modifier.height(6.dp))
                ChipSelector(
                    options = HangoutPlan.statuses,
                    selected = plan.status,
                    onSelect = { selected -> selected?.let(onStatusChange) },
                    allowClear = false,
                    labelMapper = { status -> statusLabel(status) },
                )
            }

            myStatus == PlanParticipant.STATUS_PENDING -> {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    ),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Pengajuan Anda menunggu persetujuan pembuat rencana.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(6.dp))
                        TextButton(onClick = onLeave, enabled = !isActing) {
                            Text("Batalkan pengajuan")
                        }
                    }
                }
            }

            myStatus == PlanParticipant.STATUS_APPROVED -> {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Anda sudah terdaftar sebagai peserta rencana ini.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(6.dp))
                        TextButton(onClick = onLeave, enabled = !isActing) {
                            Text("Batalkan keikutsertaan")
                        }
                    }
                }
            }

            plan.isOpen && plan.remainingSlots > 0 -> {
                PrimaryButton(
                    text = "Ajukan Bergabung",
                    onClick = onJoin,
                    loading = isActing,
                    icon = Icons.Default.Add,
                )
            }

            else -> {
                Text(
                    text = "Rencana ini sudah penuh atau tidak menerima peserta baru.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}
