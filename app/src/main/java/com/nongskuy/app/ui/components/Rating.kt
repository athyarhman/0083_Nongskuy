package com.nongskuy.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nongskuy.app.ui.theme.StarActive

/** Menampilkan rating 1-5 dalam bentuk bintang. */
@Composable
fun RatingStars(
    rating: Double,
    modifier: Modifier = Modifier,
    starSize: Dp = 14.dp,
    showValue: Boolean = true,
    reviewCount: Int? = null,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        for (index in 1..5) {
            Icon(
                imageVector = Icons.Default.Star,
                contentDescription = null,
                modifier = Modifier.size(starSize),
                tint = if (index <= rating.toInt()) {
                    StarActive
                } else {
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                },
            )
        }
        if (showValue) {
            Spacer(Modifier.width(4.dp))
            Text(
                text = String.format(java.util.Locale.US, "%.1f", rating),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (reviewCount != null) {
                Text(
                    text = " ($reviewCount)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Pemilih rating interaktif untuk form ulasan. */
@Composable
fun RatingSelector(
    rating: Int,
    onRatingChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    starSize: Dp = 34.dp,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        for (index in 1..5) {
            Icon(
                imageVector = Icons.Default.Star,
                contentDescription = "Beri rating $index",
                modifier = Modifier
                    .size(starSize)
                    .clickable { onRatingChange(index) },
                tint = if (index <= rating) {
                    StarActive
                } else {
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                },
            )
            Spacer(Modifier.width(2.dp))
        }
    }
}

/** Warna bintang cadangan bila tema gelap dipakai. */
internal val FallbackStarColor = Color(0xFFE8A33D)
