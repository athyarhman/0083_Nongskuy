package com.nongskuy.app.ui.screens.cafe

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Place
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nongskuy.app.data.model.Cafe
import com.nongskuy.app.ui.components.CafeCard
import com.nongskuy.app.ui.components.ChipSelector
import com.nongskuy.app.ui.components.ConfirmDialog
import com.nongskuy.app.ui.components.EmptyState
import com.nongskuy.app.ui.components.ErrorView
import com.nongskuy.app.ui.components.LoadingView
import com.nongskuy.app.ui.components.NongskuyTopBar
import com.nongskuy.app.ui.components.SearchField

/**
 * Daftar kafe dengan fitur pencarian, filter harga, dan pengurutan.
 *
 * Admin mendapat tombol tambah/ubah/hapus langsung dari daftar ini.
 */
@Composable
fun CafeListScreen(
    onCafeClick: (Long) -> Unit,
    onCreateCafe: () -> Unit,
    onEditCafe: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CafeListViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val cafeToDelete by viewModel.cafeToDelete.collectAsStateWithLifecycle()

    Column(modifier = modifier.fillMaxSize()) {
        NongskuyTopBar(
            title = "Kafe di Yogyakarta",
            subtitle = "${state.cafes.size} kafe ditemukan",
            actions = {
                if (state.isAdmin) {
                    IconButton(onClick = onCreateCafe) {
                        Icon(Icons.Default.Add, contentDescription = "Tambah kafe")
                    }
                }
            },
        )

        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            SearchField(
                value = state.query,
                onValueChange = viewModel::onQueryChange,
                placeholder = "Cari nama kafe atau alamat...",
                leadingIcon = Icons.Default.Search,
            )

            Spacer(Modifier.height(8.dp))

            ChipSelector(
                options = Cafe.priceRanges,
                selected = state.priceFilter,
                onSelect = viewModel::onPriceFilterChange,
                labelMapper = { price ->
                    when (price) {
                        Cafe.PRICE_MURAH -> "Murah"
                        Cafe.PRICE_SEDANG -> "Sedang"
                        else -> "Mahal"
                    }
                },
            )

            Spacer(Modifier.height(4.dp))

            ChipSelector(
                options = CafeSort.entries.map { it.name },
                selected = state.sort.name,
                onSelect = { selected ->
                    CafeSort.entries.firstOrNull { it.name == selected }?.let(viewModel::onSortChange)
                },
                allowClear = false,
                labelMapper = { name ->
                    CafeSort.entries.firstOrNull { it.name == name }?.label ?: name
                },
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
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = state.errorMessage ?: state.infoMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    TextButton(onClick = viewModel::onMessageConsumed) { Text("Tutup") }
                }
            }
        }

        when {
            state.isLoading -> LoadingView(message = "Memuat daftar kafe...")

            state.errorMessage != null && state.cafes.isEmpty() -> ErrorView(
                message = state.errorMessage.orEmpty(),
                onRetry = viewModel::load,
            )

            state.cafes.isEmpty() -> EmptyState(
                title = "Kafe tidak ditemukan",
                message = "Coba kata kunci lain atau hapus filter harga.",
                icon = Icons.Default.Place,
                actionLabel = "Muat ulang",
                onAction = viewModel::load,
            )

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(state.cafes, key = { it.id }) { cafe ->
                    CafeCard(
                        cafe = cafe,
                        onClick = { onCafeClick(cafe.id) },
                        showAdminActions = state.isAdmin,
                        onEdit = { onEditCafe(cafe.id) },
                        onDelete = { viewModel.requestDelete(cafe) },
                    )
                }
            }
        }
    }

    if (cafeToDelete != null) {
        ConfirmDialog(
            title = "Hapus kafe?",
            message = "Kafe \"${cafeToDelete?.name}\" beserta rencana dan ulasannya akan dihapus permanen. Lanjutkan?",
            confirmLabel = "Hapus",
            onConfirm = viewModel::confirmDelete,
            onDismiss = viewModel::cancelDelete,
        )
    }
}
