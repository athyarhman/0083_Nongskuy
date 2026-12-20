package com.nongskuy.app.ui.screens.plan

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nongskuy.app.core.DateTimeUtils
import com.nongskuy.app.data.model.HangoutPlan
import com.nongskuy.app.ui.components.ChipSelector
import com.nongskuy.app.ui.components.LoadingView
import com.nongskuy.app.ui.components.NongskuyTextField
import com.nongskuy.app.ui.components.NongskuyTopBar
import com.nongskuy.app.ui.components.PrimaryButton
import com.nongskuy.app.ui.components.SearchField

/**
 * Form membuat / mengubah rencana nongkrong.
 *
 * Admin maupun pengguna biasa dapat membuat rencana. Kafe dipilih melalui
 * dialog pencarian agar tidak perlu mengetik id kafe.
 */
@Composable
fun PlanFormScreen(
    planId: Long,
    preselectedCafeId: Long?,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PlanFormViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(planId, preselectedCafeId) {
        viewModel.prepare(planId, preselectedCafeId)
    }
    LaunchedEffect(state.isSaved) { if (state.isSaved) onSaved() }

    Column(modifier = modifier.fillMaxSize()) {
        NongskuyTopBar(
            title = if (state.isEditMode) "Ubah Rencana" else "Buat Rencana",
            subtitle = "Ajak pengguna lain nongkrong bersama",
            onBack = onBack,
        )

        if (state.isLoading) {
            LoadingView(message = "Memuat rencana...")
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
                value = state.title,
                onValueChange = viewModel::onTitleChange,
                label = "Judul rencana",
                error = state.titleError,
                hint = "Contoh: Nongkrong santai sambil diskusi project",
                enabled = !state.isSaving,
            )

            Spacer(Modifier.height(14.dp))

            Text("Kafe tujuan", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            Card(
                onClick = viewModel::openCafePicker,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                ),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Default.Place,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = state.cafeName.ifBlank { "Pilih kafe" },
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "Ubah",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            state.cafeError?.let { error ->
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            Spacer(Modifier.height(14.dp))

            Text("Jadwal nongkrong", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { viewModel.setQuickDate(0) }) { Text("Hari ini") }
                TextButton(onClick = { viewModel.setQuickDate(1) }) { Text("Besok") }
                TextButton(onClick = { viewModel.setQuickDate(2) }) { Text("Lusa") }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(modifier = Modifier.weight(1.3f)) {
                    NongskuyTextField(
                        value = state.dateInput,
                        onValueChange = viewModel::onDateChange,
                        label = "Tanggal",
                        hint = "yyyy-MM-dd",
                        error = state.dateError,
                        enabled = !state.isSaving,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    NongskuyTextField(
                        value = state.timeInput,
                        onValueChange = viewModel::onTimeChange,
                        label = "Jam",
                        hint = "HH:mm",
                        enabled = !state.isSaving,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            NongskuyTextField(
                value = state.maxParticipants,
                onValueChange = viewModel::onMaxParticipantsChange,
                label = "Jumlah maksimal peserta",
                error = state.participantsError,
                hint = "Antara 2 sampai 20 orang",
                keyboardType = KeyboardType.Number,
                enabled = !state.isSaving,
            )

            Spacer(Modifier.height(14.dp))

            Text("Preferensi peserta", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            ChipSelector(
                options = HangoutPlan.genderPreferences,
                selected = state.genderPreference,
                onSelect = { selected -> selected?.let(viewModel::onGenderPreferenceChange) },
                allowClear = false,
                labelMapper = { value ->
                    when (value) {
                        HangoutPlan.GENDER_PRIA -> "Pria"
                        HangoutPlan.GENDER_WANITA -> "Wanita"
                        else -> "Semua"
                    }
                },
            )

            Spacer(Modifier.height(14.dp))

            NongskuyTextField(
                value = state.description,
                onValueChange = viewModel::onDescriptionChange,
                label = "Deskripsi / ajakan",
                singleLine = false,
                minLines = 4,
                hint = "Ceritakan rencana dan suasana nongkrong yang diinginkan",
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
                text = if (state.isEditMode) "Simpan Perubahan" else "Buat Rencana",
                onClick = viewModel::save,
                loading = state.isSaving,
                icon = Icons.Default.Check,
            )

            Spacer(Modifier.height(24.dp))
        }
    }

    if (state.showCafePicker) {
        CafePickerDialog(
            cafes = viewModel.filteredCafes(),
            search = state.cafeSearch,
            isLoading = state.isLoadingCafes,
            selectedCafeId = state.cafeId,
            onSearchChange = viewModel::onCafeSearchChange,
            onSelect = viewModel::selectCafe,
            onDismiss = viewModel::dismissCafePicker,
        )
    }
}

/** Dialog pemilihan kafe dengan pencarian di dalamnya. */
@Composable
private fun CafePickerDialog(
    cafes: List<com.nongskuy.app.data.model.Cafe>,
    search: String,
    isLoading: Boolean,
    selectedCafeId: Long,
    onSearchChange: (String) -> Unit,
    onSelect: (com.nongskuy.app.data.model.Cafe) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Pilih kafe",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(10.dp))
                SearchField(
                    value = search,
                    onValueChange = onSearchChange,
                    placeholder = "Cari kafe...",
                    leadingIcon = Icons.Default.Search,
                )
                Spacer(Modifier.height(10.dp))

                if (isLoading) {
                    Text(
                        text = "Memuat daftar kafe...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (cafes.isEmpty()) {
                    Text(
                        text = "Kafe tidak ditemukan",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 380.dp)) {
                        items(cafes, key = { it.id }) { cafe ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelect(cafe) }
                                    .padding(vertical = 10.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = cafe.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (cafe.id == selectedCafeId) {
                                        Text(
                                            text = "Dipilih",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                                Text(
                                    text = cafe.address,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                                HorizontalDivider(
                                    modifier = Modifier.padding(top = 8.dp),
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f),
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                    Text("Tutup")
                }
            }
        }
    }
}
