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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nongskuy.app.core.DateTimeUtils
import com.nongskuy.app.ui.components.ErrorView
import com.nongskuy.app.ui.components.LoadingView
import com.nongskuy.app.ui.components.NongskuyTopBar
import com.nongskuy.app.ui.components.RatingStars
import com.nongskuy.app.ui.components.SectionHeader
import com.nongskuy.app.ui.components.StatusBadge

/**
 * Dasbor admin: ringkasan jumlah data, sebaran status rencana, kafe terbaik,
 * serta pintasan menuju manajemen pengguna dan kafe.
 */
@Composable
fun AdminDashboardScreen(
    onOpenUserManagement: () -> Unit,
    onOpenCafeManagement: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AdminDashboardViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(modifier = modifier.fillMaxSize()) {
        NongskuyTopBar(
            title = "Dasbor Admin",
            subtitle = "Ringkasan data Nongskuy",
            actions = {
                IconButton(onClick = viewModel::load) {
                    Icon(Icons.Default.Refresh, contentDescription = "Muat ulang")
                }
            },
        )

        when {
            state.isLoading -> LoadingView(message = "Menghitung statistik...")

            state.errorMessage != null && state.stats == null -> ErrorView(
                message = state.errorMessage.orEmpty(),
                onRetry = viewModel::load,
            )

            else -> {
                val stats = state.stats
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatTile(
                                label = "Pengguna",
                                value = stats?.summary?.totalUsers ?: 0,
                                modifier = Modifier.weight(1f),
                            )
                            StatTile(
                                label = "Kafe",
                                value = stats?.summary?.totalCafes ?: 0,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatTile(
                                label = "Rencana",
                                value = stats?.summary?.totalPlans ?: 0,
                                modifier = Modifier.weight(1f),
                            )
                            StatTile(
                                label = "Ulasan",
                                value = stats?.summary?.totalReviews ?: 0,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    item {
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            ),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Permintaan bergabung menunggu persetujuan",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "${stats?.summary?.pendingRequests ?: 0}",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }

                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = onOpenUserManagement,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = null,
                                )
                                Spacer(Modifier.height(0.dp))
                                Text(" Kelola Pengguna")
                            }
                            OutlinedButton(
                                onClick = onOpenCafeManagement,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Place,
                                    contentDescription = null,
                                )
                                Text(" Kelola Kafe")
                            }
                        }
                    }

                    item {
                        SectionHeader(title = "Sebaran status rencana")
                    }
                    items(stats?.plansByStatus.orEmpty(), key = { item -> "status-${item.status}" }) { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            StatusBadge(status = item.status)
                            Text(
                                text = "${item.total} rencana",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }

                    item {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        SectionHeader(title = "Kafe rating tertinggi")
                    }
                    items(stats?.topCafes.orEmpty(), key = { cafe -> "cafe-${cafe.id}" }) { cafe ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = cafe.name,
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = "${cafe.district ?: "-"} • ${cafe.planCount} rencana",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            RatingStars(rating = cafe.ratingAvg, reviewCount = cafe.ratingCount)
                        }
                    }

                    item {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        SectionHeader(title = "Rencana terbaru")
                    }
                    items(stats?.recentPlans.orEmpty(), key = { plan -> "plan-${plan.id}" }) { plan ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = plan.title,
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = "${plan.cafeName ?: "-"} • " +
                                        DateTimeUtils.formatDateTime(plan.scheduledAt),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            StatusBadge(status = plan.status)
                        }
                    }

                    item { Spacer(Modifier.height(24.dp)) }
                }
            }
        }
    }
}

/** Kartu angka statistik. */
@Composable
private fun StatTile(
    label: String,
    value: Int,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}
