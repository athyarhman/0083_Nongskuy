package com.nongskuy.app.ui.screens.home

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nongskuy.app.core.AppContainer
import com.nongskuy.app.ui.components.CafeCard
import com.nongskuy.app.ui.components.EmptyState
import com.nongskuy.app.ui.components.LoadingView
import com.nongskuy.app.ui.components.NongskuyTopBar
import com.nongskuy.app.ui.components.PlanCard
import com.nongskuy.app.ui.components.SectionHeader

/**
 * Halaman beranda.
 *
 * Menampilkan sapaan pengguna, status izin lokasi, daftar kafe terdekat
 * (hasil Location Based Service), dan rencana nongkrong mendatang yang
 * masih membuka kuota.
 */
@Composable
fun HomeScreen(
    onCafeClick: (Long) -> Unit,
    onPlanClick: (Long) -> Unit,
    onSeeAllCafes: () -> Unit,
    onSeeAllPlans: () -> Unit,
    onCreatePlan: () -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenMyReviews: () -> Unit,
    onOpenLocalFiles: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // Permintaan izin lokasi harus diluncurkan dari Composable.
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { permissions ->
        if (permissions.values.any { it }) {
            viewModel.onLocationPermissionGranted()
        }
    }

    val requestLocationPermission: () -> Unit = {
        locationPermissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ),
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        val firstName = state.currentUser?.name?.substringBefore(" ") ?: "Pengguna"
        NongskuyTopBar(
            title = "Halo, $firstName",
            subtitle = "Mau nongkrong ke mana hari ini?",
            actions = {
                IconButton(onClick = { viewModel.load(isRefresh = true) }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Muat ulang beranda")
                }
            },
        )

        if (state.isLoading) {
            LoadingView(message = "Mencari kafe terdekat...")
            return@Column
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                HeroCard(
                    isAdmin = state.currentUser?.isAdmin == true,
                    onCreatePlan = onCreatePlan,
                    onOpenAdmin = onOpenAdmin,
                    onOpenMyReviews = onOpenMyReviews,
                    onOpenLocalFiles = onOpenLocalFiles,
                )
            }

            item {
                LocationStatusCard(
                    locationText = state.location?.let {
                        String.format(
                            java.util.Locale.US,
                            "%.4f, %.4f",
                            it.latitude,
                            it.longitude,
                        )
                    },
                    message = state.locationMessage,
                    hasPermission = AppContainer.hasLocationPermission(),
                    onRequestPermission = requestLocationPermission,
                    onRetry = { viewModel.load(isRefresh = true) },
                )
            }

            if (state.errorMessage != null) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                        ),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Gagal memuat sebagian data",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = state.errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            TextButton(onClick = { viewModel.load(isRefresh = true) }) {
                                Text("Coba lagi")
                            }
                        }
                    }
                }
            }

            item {
                SectionHeader(
                    title = if (state.location != null) "Kafe terdekat" else "Kafe rating tertinggi",
                    actionLabel = "Lihat semua",
                    onActionClick = onSeeAllCafes,
                )
            }

            if (state.nearbyCafes.isEmpty()) {
                item {
                    EmptyState(
                        title = "Belum ada data kafe",
                        message = "Pastikan server Nongskuy sudah berjalan, lalu tarik ulang beranda.",
                        icon = Icons.Default.Place,
                        actionLabel = "Muat ulang",
                        onAction = { viewModel.load(isRefresh = true) },
                    )
                }
            } else {
                items(state.nearbyCafes, key = { cafe -> "cafe-${cafe.id}" }) { cafe ->
                    CafeCard(cafe = cafe, onClick = { onCafeClick(cafe.id) })
                }
            }

            item {
                SectionHeader(
                    title = "Rencana nongkrong mendatang",
                    actionLabel = "Lihat semua",
                    onActionClick = onSeeAllPlans,
                )
            }

            if (state.upcomingPlans.isEmpty()) {
                item {
                    EmptyState(
                        title = "Belum ada rencana nongkrong",
                        message = "Jadilah yang pertama mengajak nongkrong dengan membuat rencana baru.",
                        icon = Icons.Default.Home,
                        actionLabel = "Buat rencana",
                        onAction = onCreatePlan,
                    )
                }
            } else {
                items(state.upcomingPlans, key = { plan -> "plan-${plan.id}" }) { plan ->
                    PlanCard(plan = plan, onClick = { onPlanClick(plan.id) })
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

/** Kartu ajakan utama beserta pintasan fitur. */
@Composable
private fun HeroCard(
    isAdmin: Boolean,
    onCreatePlan: () -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenMyReviews: () -> Unit,
    onOpenLocalFiles: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.tertiary,
                        ),
                    ),
                )
                .padding(18.dp),
        ) {
            Text(
                text = "Tidak punya teman nongkrong?",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onPrimary,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Temukan kafe terdekat di Yogyakarta dan ajak pengguna lain nongkrong bersama.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f),
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onCreatePlan,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    border = BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.65f),
                    ),
                ) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Buat Rencana",
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                }
                TextButton(onClick = onOpenMyReviews) {
                    Text(
                        text = "Ulasan Saya",
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onOpenLocalFiles) {
                    Text(
                        text = "File Lokal",
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                }
                if (isAdmin) {
                    TextButton(onClick = onOpenAdmin) {
                        Text(
                            text = "Dasbor Admin",
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

/** Menampilkan status izin lokasi dan tombol untuk mengaktifkannya. */
@Composable
private fun LocationStatusCard(
    locationText: String?,
    message: String?,
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    onRetry: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Default.LocationOn,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (locationText != null) "Lokasi aktif" else "Lokasi belum aktif",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = locationText ?: message
                        ?: "Aktifkan lokasi untuk mengurutkan kafe terdekat.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (locationText == null) {
                TextButton(
                    onClick = if (hasPermission) onRetry else onRequestPermission,
                ) {
                    Text(if (hasPermission) "Coba lagi" else "Aktifkan")
                }
            }
        }
    }
}
