package com.nongskuy.app.ui.screens.cafe

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.nongskuy.app.data.model.Cafe
import com.nongskuy.app.ui.components.ChipSelector
import com.nongskuy.app.ui.components.LoadingView
import com.nongskuy.app.ui.components.NongskuyTextField
import com.nongskuy.app.ui.components.NongskuyTopBar
import com.nongskuy.app.ui.components.PrimaryButton

/**
 * Form tambah / ubah kafe (khusus admin).
 *
 * Semua input divalidasi sebelum dikirim ke server. Koordinat dapat diisi
 * manual atau langsung dari posisi perangkat.
 */
@Composable
fun CafeFormScreen(
    cafeId: Long,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CafeFormViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(cafeId) { viewModel.load(cafeId) }
    LaunchedEffect(state.isSaved) { if (state.isSaved) onSaved() }

    Column(modifier = modifier.fillMaxSize()) {
        NongskuyTopBar(
            title = if (state.isEditMode) "Ubah Kafe" else "Tambah Kafe",
            subtitle = "Data kafe Nongskuy",
            onBack = onBack,
        )

        if (state.isLoading) {
            LoadingView(message = "Memuat data kafe...")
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
                label = "Nama kafe",
                error = state.nameError,
                enabled = !state.isSaving,
            )

            Spacer(Modifier.height(12.dp))

            NongskuyTextField(
                value = state.address,
                onValueChange = viewModel::onAddressChange,
                label = "Alamat lengkap",
                error = state.addressError,
                singleLine = false,
                minLines = 2,
                enabled = !state.isSaving,
            )

            Spacer(Modifier.height(12.dp))

            NongskuyTextField(
                value = state.district,
                onValueChange = viewModel::onDistrictChange,
                label = "Kecamatan / kabupaten",
                hint = "Contoh: Sleman, Kota Yogyakarta, Bantul",
                enabled = !state.isSaving,
            )

            Spacer(Modifier.height(16.dp))
            Text("Rentang harga", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            ChipSelector(
                options = Cafe.priceRanges,
                selected = state.priceRange,
                onSelect = { selected -> selected?.let(viewModel::onPriceRangeChange) },
                allowClear = false,
                labelMapper = { price ->
                    when (price) {
                        Cafe.PRICE_MURAH -> "Murah"
                        Cafe.PRICE_SEDANG -> "Sedang"
                        else -> "Mahal"
                    }
                },
            )

            Spacer(Modifier.height(16.dp))
            Text("Koordinat kafe", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    NongskuyTextField(
                        value = state.latitude,
                        onValueChange = viewModel::onLatitudeChange,
                        label = "Latitude",
                        error = state.latitudeError,
                        keyboardType = KeyboardType.Decimal,
                        enabled = !state.isSaving,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    NongskuyTextField(
                        value = state.longitude,
                        onValueChange = viewModel::onLongitudeChange,
                        label = "Longitude",
                        error = state.longitudeError,
                        keyboardType = KeyboardType.Decimal,
                        enabled = !state.isSaving,
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = viewModel::useCurrentLocation,
                shape = RoundedCornerShape(12.dp),
                enabled = !state.isSaving,
            ) {
                androidx.compose.material3.Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = null,
                )
                Spacer(Modifier.width(6.dp))
                Text("Gunakan lokasi saya")
            }

            Spacer(Modifier.height(16.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    NongskuyTextField(
                        value = state.openTime,
                        onValueChange = viewModel::onOpenTimeChange,
                        label = "Jam buka",
                        error = state.openTimeError,
                        hint = "HH:mm",
                        enabled = !state.isSaving,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    NongskuyTextField(
                        value = state.closeTime,
                        onValueChange = viewModel::onCloseTimeChange,
                        label = "Jam tutup",
                        error = state.closeTimeError,
                        hint = "HH:mm",
                        enabled = !state.isSaving,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            NongskuyTextField(
                value = state.facilities,
                onValueChange = viewModel::onFacilitiesChange,
                label = "Fasilitas",
                hint = "Pisahkan dengan koma, contoh: WiFi, Parkir, AC",
                enabled = !state.isSaving,
            )

            Spacer(Modifier.height(12.dp))

            NongskuyTextField(
                value = state.photoUrl,
                onValueChange = viewModel::onPhotoUrlChange,
                label = "URL foto (opsional)",
                hint = "Contoh: https://contoh.com/kafe.jpg",
                keyboardType = KeyboardType.Uri,
                enabled = !state.isSaving,
            )

            Spacer(Modifier.height(12.dp))

            NongskuyTextField(
                value = state.description,
                onValueChange = viewModel::onDescriptionChange,
                label = "Deskripsi",
                singleLine = false,
                minLines = 3,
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
                text = if (state.isEditMode) "Simpan Perubahan" else "Tambah Kafe",
                onClick = viewModel::save,
                loading = state.isSaving,
                icon = Icons.Default.Check,
            )

            Spacer(Modifier.height(24.dp))
        }
    }
}
