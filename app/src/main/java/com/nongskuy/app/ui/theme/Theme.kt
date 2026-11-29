package com.nongskuy.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = GreenPrimary,
    onPrimary = GreenOnPrimary,
    primaryContainer = GreenPrimaryContainer,
    onPrimaryContainer = GreenOnPrimaryContainer,
    secondary = CaramelSecondary,
    onSecondary = CaramelOnSecondary,
    secondaryContainer = CaramelSecondaryContainer,
    onSecondaryContainer = CaramelOnSecondaryContainer,
    tertiary = DuskTertiary,
    onTertiary = DuskOnTertiary,
    tertiaryContainer = DuskTertiaryContainer,
    onTertiaryContainer = DuskOnTertiaryContainer,
    background = CreamBackground,
    onBackground = InkOnSurface,
    surface = CreamSurface,
    onSurface = InkOnSurface,
    surfaceVariant = CreamSurfaceVariant,
    onSurfaceVariant = MutedOnSurfaceVariant,
    outline = OutlineSoft,
    error = StatusCancelled,
    onError = Color.White,
)

private val DarkColors = darkColorScheme(
    primary = GreenPrimaryDark,
    onPrimary = GreenOnPrimaryDark,
    primaryContainer = GreenPrimaryContainerDark,
    onPrimaryContainer = GreenOnPrimaryContainerDark,
    secondary = CaramelSecondaryDark,
    onSecondary = CaramelOnSecondaryDark,
    secondaryContainer = CaramelSecondaryContainerDark,
    onSecondaryContainer = CaramelOnSecondaryContainerDark,
    tertiary = DuskTertiaryDark,
    onTertiary = DuskOnTertiaryDark,
    tertiaryContainer = DuskTertiaryContainerDark,
    onTertiaryContainer = DuskOnTertiaryContainerDark,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
)

/**
 * Tema aplikasi Nongskuy.
 *
 * @param darkTheme mengikuti pengaturan tema perangkat secara default.
 */
@Composable
fun NongskuyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = NongskuyTypography,
        content = content,
    )
}

/** Warna badge status rencana nongkrong. */
object StatusColors {
    val open = StatusOpen
    val full = StatusFull
    val cancelled = StatusCancelled
    val completed = StatusCompleted
    val pending = StatusPending
    val approved = StatusApproved
    val rejected = StatusRejected

    /** Mengembalikan pasangan (warna teks, warna latar) untuk sebuah status. */
    fun forStatus(status: String): Pair<Color, Color> = when (status.uppercase()) {
        "OPEN" -> StatusOpen to StatusOpen.copy(alpha = 0.12f)
        "FULL" -> StatusFull to StatusFull.copy(alpha = 0.14f)
        "CANCELLED" -> StatusCancelled to StatusCancelled.copy(alpha = 0.12f)
        "COMPLETED" -> StatusCompleted to StatusCompleted.copy(alpha = 0.12f)
        "PENDING" -> StatusPending to StatusPending.copy(alpha = 0.14f)
        "APPROVED" -> StatusApproved to StatusApproved.copy(alpha = 0.12f)
        "REJECTED" -> StatusRejected to StatusRejected.copy(alpha = 0.12f)
        else -> Color(0xFF546E7A) to Color(0xFF546E7A).copy(alpha = 0.12f)
    }
}
