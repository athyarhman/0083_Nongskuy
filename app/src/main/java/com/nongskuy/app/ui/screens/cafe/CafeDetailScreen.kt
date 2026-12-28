package com.nongskuy.app.ui.screens.cafe

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nongskuy.app.core.DateTimeUtils
import com.nongskuy.app.core.toDistanceLabel
import com.nongskuy.app.data.model.Review
import com.nongskuy.app.ui.components.CafePhoto
import com.nongskuy.app.ui.components.InfoPill
import com.nongskuy.app.ui.components.LoadingView
import com.nongskuy.app.ui.components.NongskuyTextField
import com.nongskuy.app.ui.components.NongskuyTopBar
import com.nongskuy.app.ui.components.PrimaryButton
import com.nongskuy.app.ui.components.RatingSelector
import com.nongskuy.app.ui.components.RatingStars
import com.nongskuy.app.ui.components.SearchField
import com.nongskuy.app.ui.components.SectionHeader
import com.nongskuy.app.ui.components.UserAvatar

/**
 * Detail kafe: informasi lengkap, fasilitas, lokasi (dibuka di Google Maps),
 * serta daftar ulasan pengguna beserta form penulisan ulasan.
 */
@Composable
fun CafeDetailScreen(
    cafeId: Long,
    onBack: () -> Unit,
    onEditCafe: (Long) -> Unit,
    onCreatePlanHere: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CafeDetailViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(cafeId) { viewModel.load(cafeId) }

    Column(modifier = modifier.fillMaxSize()) {
        NongskuyTopBar(
            title = state.cafe?.name ?: "Detail Kafe",
            subtitle = state.cafe?.district,
            onBack = onBack,
            actions = {
                if (state.isAdmin && state.cafe != null) {
                    IconButton(onClick = { onEditCafe(cafeId) }) {
                        Icon(Icons.Default.Edit, contentDescription = "Ubah kafe")
                    }
                }
            },
        )

        if (state.isLoading && state.cafe == null) {
            LoadingView(message = "Memuat detail kafe...")
            return@Column
        }

        val cafe = state.cafe
        if (cafe == null) {
            LoadingView(message = state.errorMessage ?: "Kafe tidak ditemukan")
            return@Column
        }
        val displayedReviews = state.displayedReviews

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                CafePhoto(
                    url = cafe.photoUrl,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    cornerRadius = 18.dp,
                )
            }

            item {
                Column {
                    Text(
                        text = cafe.name,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RatingStars(
                            rating = cafe.ratingAvg,
                            reviewCount = cafe.ratingCount,
                            starSize = 16.dp,
                        )
                        cafe.distanceKm?.let { distance ->
                            Spacer(Modifier.width(8.dp))
                            InfoPill(text = "± ${distance.toDistanceLabel()}")
                        }
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    InfoPill(text = cafe.priceLabel)
                    InfoPill(text = "Buka ${cafe.openingHours}")
                }
            }

            if (cafe.facilities.isNotEmpty()) {
                item {
                    FacilitiesRow(facilities = cafe.facilities)
                }
            }

            if (!cafe.description.isNullOrBlank()) {
                item {
                    Column {
                        SectionHeader(title = "Tentang kafe")
                        Text(
                            text = cafe.description.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    ),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(
                                imageVector = Icons.Default.Place,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = cafe.address,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val uri = Uri.parse(
                                        "geo:${cafe.latitude},${cafe.longitude}" +
                                            "?q=${cafe.latitude},${cafe.longitude}(${Uri.encode(cafe.name)})",
                                    )
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text("Buka di Maps")
                            }
                            OutlinedButton(
                                onClick = { onCreatePlanHere(cafe.id) },
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text("Ajak Nongkrong")
                            }
                        }
                    }
                }
            }

            item {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            }

            item {
                SectionHeader(title = "Ulasan (${state.reviews.size})")
            }

            if (!state.hasReviewed) {
                item {
                    ReviewForm(
                        rating = state.reviewRating,
                        comment = state.reviewComment,
                        error = state.reviewError,
                        isSubmitting = state.isSubmitting,
                        onRatingChange = viewModel::onRatingChange,
                        onCommentChange = viewModel::onCommentChange,
                        onSubmit = viewModel::submitReview,
                    )
                }
            }

            if (state.reviews.isNotEmpty()) {
                item {
                    Column {
                        SearchField(
                            value = state.reviewQuery,
                            onValueChange = viewModel::onReviewQueryChange,
                            placeholder = "Cari komentar atau nama pengulas...",
                            leadingIcon = Icons.Default.Search,
                        )
                        if (state.reviewQuery.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "${displayedReviews.size} dari ${state.reviews.size} " +
                                    "ulasan cocok",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            if (displayedReviews.isEmpty()) {
                item {
                    Text(
                        text = if (state.reviewQuery.isNotBlank() && state.reviews.isNotEmpty()) {
                            "Tidak ada ulasan yang cocok dengan \"${state.reviewQuery}\". " +
                                "Coba kata kunci lain."
                        } else {
                            "Belum ada ulasan. Jadilah yang pertama memberi penilaian."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                items(displayedReviews, key = { review -> review.id }) { review ->
                    ReviewCard(
                        review = review,
                        canDelete = review.userId == state.currentUserId || state.isAdmin,
                        onDelete = { viewModel.deleteReview(review.id) },
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FacilitiesRow(facilities: List<String>) {
    Column {
        SectionHeader(title = "Fasilitas")
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            facilities.forEach { facility ->
                InfoPill(text = facility)
            }
        }
    }
}

/** Form penulisan ulasan baru. */
@Composable
private fun ReviewForm(
    rating: Int,
    comment: String,
    error: String?,
    isSubmitting: Boolean,
    onRatingChange: (Int) -> Unit,
    onCommentChange: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        ),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "Tulis ulasan Anda",
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(8.dp))
            RatingSelector(rating = rating, onRatingChange = onRatingChange)
            Spacer(Modifier.height(10.dp))
            NongskuyTextField(
                value = comment,
                onValueChange = onCommentChange,
                label = "Komentar (opsional)",
                error = error,
                singleLine = false,
                minLines = 3,
                enabled = !isSubmitting,
            )
            Spacer(Modifier.height(10.dp))
            PrimaryButton(
                text = "Kirim Ulasan",
                onClick = onSubmit,
                loading = isSubmitting,
                icon = Icons.Default.Send,
            )
        }
    }
}

/** Satu kartu ulasan. */
@Composable
private fun ReviewCard(
    review: Review,
    canDelete: Boolean,
    onDelete: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                UserAvatar(
                    url = review.userAvatarUrl,
                    name = review.userName ?: "?",
                    size = 34.dp,
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = review.userName ?: "Pengguna",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = DateTimeUtils.formatDate(review.createdAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                RatingStars(rating = review.rating.toDouble(), showValue = false, starSize = 12.dp)
                if (canDelete) {
                    IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Hapus ulasan",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
            if (!review.comment.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = review.comment.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}
