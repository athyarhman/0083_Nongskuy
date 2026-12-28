package com.nongskuy.app.ui.screens.review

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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nongskuy.app.core.DateTimeUtils
import com.nongskuy.app.ui.components.ConfirmDialog
import com.nongskuy.app.ui.components.EmptyState
import com.nongskuy.app.ui.components.ErrorView
import com.nongskuy.app.ui.components.LoadingView
import com.nongskuy.app.ui.components.NongskuyTextField
import com.nongskuy.app.ui.components.NongskuyTopBar
import com.nongskuy.app.ui.components.RatingSelector
import com.nongskuy.app.ui.components.RatingStars
import com.nongskuy.app.ui.components.SearchField

/**
 * Halaman daftar ulasan milik pengguna, dengan aksi ubah dan hapus.
 */
@Composable
fun MyReviewsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MyReviewsViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(modifier = modifier.fillMaxSize()) {
        NongskuyTopBar(
            title = "Ulasan Saya",
            subtitle = if (state.query.isBlank()) {
                "${state.reviews.size} ulasan"
            } else {
                "${state.displayedReviews.size} dari ${state.reviews.size} ulasan"
            },
            onBack = onBack,
        )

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

        when {
            state.isLoading -> LoadingView(message = "Memuat ulasan Anda...")

            state.errorMessage != null && state.reviews.isEmpty() -> ErrorView(
                message = state.errorMessage.orEmpty(),
                onRetry = viewModel::load,
            )

            state.reviews.isEmpty() -> EmptyState(
                title = "Belum ada ulasan",
                message = "Buka detail kafe lalu berikan penilaian Anda untuk membantu pengguna lain.",
                icon = Icons.Default.Star,
                actionLabel = "Muat ulang",
                onAction = viewModel::load,
            )

            else -> Column(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    SearchField(
                        value = state.query,
                        onValueChange = viewModel::onQueryChange,
                        placeholder = "Cari nama kafe atau komentar...",
                        leadingIcon = Icons.Default.Search,
                    )
                    if (state.query.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "${state.displayedReviews.size} dari ${state.reviews.size} " +
                                "ulasan cocok",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }

                val displayedReviews = state.displayedReviews
                if (displayedReviews.isEmpty()) {
                    EmptyState(
                        title = "Ulasan tidak ditemukan",
                        message = "Tidak ada ulasan yang cocok dengan \"${state.query}\". " +
                            "Coba kata kunci lain.",
                        icon = Icons.Default.Search,
                        actionLabel = "Hapus pencarian",
                        onAction = { viewModel.onQueryChange("") },
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(displayedReviews, key = { it.id }) { review ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                ),
                            ) {
                                Row(modifier = Modifier.padding(14.dp)) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = review.cafeName ?: "Kafe",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        RatingStars(rating = review.rating.toDouble())
                                        if (!review.comment.isNullOrBlank()) {
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                text = review.comment.orEmpty(),
                                                style = MaterialTheme.typography.bodyMedium,
                                            )
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = DateTimeUtils.formatDate(review.createdAt),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Column {
                                        IconButton(onClick = { viewModel.startEdit(review) }) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = "Ubah ulasan",
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                        IconButton(onClick = { viewModel.requestDelete(review) }) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Hapus ulasan",
                                                modifier = Modifier.size(20.dp),
                                                tint = MaterialTheme.colorScheme.error,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val editingReview = state.editingReview
    if (editingReview != null) {
        AlertDialog(
            onDismissRequest = viewModel::cancelEdit,
            title = { Text("Ubah Ulasan") },
            text = {
                Column {
                    Text(
                        text = editingReview.cafeName ?: "Kafe",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(10.dp))
                    RatingSelector(rating = state.editRating, onRatingChange = viewModel::onRatingChange)
                    Spacer(Modifier.height(10.dp))
                    NongskuyTextField(
                        value = state.editComment,
                        onValueChange = viewModel::onCommentChange,
                        label = "Komentar",
                        singleLine = false,
                        minLines = 3,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::saveEdit, enabled = !state.isSaving) {
                    Text(if (state.isSaving) "Menyimpan..." else "Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::cancelEdit) { Text("Batal") }
            },
        )
    }

    if (state.reviewToDelete != null) {
        ConfirmDialog(
            title = "Hapus ulasan?",
            message = "Ulasan untuk ${state.reviewToDelete?.cafeName ?: "kafe ini"} akan dihapus permanen.",
            confirmLabel = "Hapus",
            onConfirm = viewModel::confirmDelete,
            onDismiss = viewModel::cancelDelete,
        )
    }
}
