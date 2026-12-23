package com.nongskuy.app.ui.screens.plan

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
import androidx.compose.material.icons.filled.Home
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nongskuy.app.data.model.HangoutPlan
import com.nongskuy.app.ui.components.ChipSelector
import com.nongskuy.app.ui.components.ConfirmDialog
import com.nongskuy.app.ui.components.EmptyState
import com.nongskuy.app.ui.components.ErrorView
import com.nongskuy.app.ui.components.LoadingView
import com.nongskuy.app.ui.components.NongskuyTopBar
import com.nongskuy.app.ui.components.PlanCard
import com.nongskuy.app.ui.components.SearchField
import com.nongskuy.app.ui.components.statusLabel

/**
 * Daftar rencana nongkrong.
 *
 * Pengguna dapat melihat semua rencana, rencana yang ia buat, atau rencana
 * yang ia ikuti, serta memfilter berdasarkan status.
 */
@Composable
fun PlanListScreen(
    onPlanClick: (Long) -> Unit,
    onCreatePlan: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PlanListViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val planToDelete by viewModel.planToDelete.collectAsStateWithLifecycle()

    Column(modifier = modifier.fillMaxSize()) {
        NongskuyTopBar(
            title = "Rencana Nongkrong",
            subtitle = "${state.plans.size} rencana ditemukan",
            actions = {
                IconButton(onClick = onCreatePlan) {
                    Icon(Icons.Default.Add, contentDescription = "Buat rencana")
                }
            },
        )

        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            SearchField(
                value = state.query,
                onValueChange = viewModel::onQueryChange,
                placeholder = "Cari rencana atau nama kafe...",
                leadingIcon = Icons.Default.Search,
            )
            Spacer(Modifier.height(8.dp))
            ChipSelector(
                options = PlanScope.entries.map { it.name },
                selected = state.scope.name,
                onSelect = { selected ->
                    PlanScope.entries.firstOrNull { it.name == selected }?.let(viewModel::onScopeChange)
                },
                allowClear = false,
                labelMapper = { name -> PlanScope.entries.firstOrNull { it.name == name }?.label ?: name },
            )
            Spacer(Modifier.height(8.dp))
            ChipSelector(
                options = HangoutPlan.statuses,
                selected = state.statusFilter,
                onSelect = viewModel::onStatusChange,
                labelMapper = { status -> statusLabel(status) },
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
            state.isLoading -> LoadingView(message = "Memuat rencana nongkrong...")

            state.errorMessage != null && state.plans.isEmpty() -> ErrorView(
                message = state.errorMessage.orEmpty(),
                onRetry = viewModel::load,
            )

            state.plans.isEmpty() -> EmptyState(
                title = "Belum ada rencana",
                message = "Buat rencana nongkrong pertama dan ajak pengguna lain bergabung.",
                icon = Icons.Default.Home,
                actionLabel = "Buat rencana",
                onAction = onCreatePlan,
            )

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(state.plans, key = { it.id }) { plan ->
                    PlanCard(plan = plan, onClick = { onPlanClick(plan.id) })
                }
            }
        }
    }

    if (planToDelete != null) {
        ConfirmDialog(
            title = "Hapus rencana?",
            message = "Rencana \"${planToDelete?.title}\" beserta data pesertanya akan dihapus permanen.",
            confirmLabel = "Hapus",
            onConfirm = viewModel::confirmDelete,
            onDismiss = viewModel::cancelDelete,
        )
    }
}
