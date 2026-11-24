package com.octosync.mindtracker.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.octosync.mindtracker.domain.Mood

// ---------------------------------------------------------------------------------------------
// Brand: sage green + lavender, "Midnight Wellness" in dark, warm paper in light.
// ---------------------------------------------------------------------------------------------

private val LightColors: ColorScheme = lightColorScheme(
    primary = Color(0xFF26795A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD3F0E1),
    onPrimaryContainer = Color(0xFF0A3B27),
    secondary = Color(0xFF6455C2),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE7E3FA),
    onSecondaryContainer = Color(0xFF231A5C),
    tertiary = Color(0xFFB5652B),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFCE3CF),
    onTertiaryContainer = Color(0xFF3E1D04),
    background = Color(0xFFF7F6F2),
    onBackground = Color(0xFF1B1F24),
    surface = Color(0xFFF7F6F2),
    onSurface = Color(0xFF1B1F24),
    surfaceVariant = Color(0xFFEDEBE4),
    onSurfaceVariant = Color(0xFF5C6470),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFF1EFE9),
    surfaceContainerHighest = Color(0xFFE9E6DE),
    outline = Color(0xFFC9C5BA),
    outlineVariant = Color(0xFFE6E3DA),
    error = Color(0xFFB3261E),
    onError = Color.White,
    inverseSurface = Color(0xFF2A2F36),
    inverseOnSurface = Color(0xFFF1F5F9),
    inversePrimary = Color(0xFF7DD6AA),
)

private val DarkColors: ColorScheme = darkColorScheme(
    primary = Color(0xFF5CC995),
    onPrimary = Color(0xFF03281A),
    primaryContainer = Color(0xFF1B3D2F),
    onPrimaryContainer = Color(0xFFD8F3DC),
    secondary = Color(0xFFAFA4F2),
    onSecondary = Color(0xFF231A5C),
    secondaryContainer = Color(0xFF2E2754),
    onSecondaryContainer = Color(0xFFE7E3FA),
    tertiary = Color(0xFFF0A86E),
    onTertiary = Color(0xFF3E1D04),
    tertiaryContainer = Color(0xFF4A2A12),
    onTertiaryContainer = Color(0xFFFCE3CF),
    background = Color(0xFF0B0E14),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF0B0E14),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF1C222E),
    onSurfaceVariant = Color(0xFF9AA6B8),
    surfaceContainerLowest = Color(0xFF080A0F),
    surfaceContainerLow = Color(0xFF12161F),
    surfaceContainer = Color(0xFF151A24),
    surfaceContainerHigh = Color(0xFF1C222E),
    surfaceContainerHighest = Color(0xFF242B39),
    outline = Color(0xFF3A4557),
    outlineVariant = Color(0xFF232B38),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    inverseSurface = Color(0xFFF1F5F9),
    inverseOnSurface = Color(0xFF1B1F24),
    inversePrimary = Color(0xFF26795A),
)

/** Mood colours, tuned per theme for contrast. Used by picker, charts, calendar. */
@Immutable
data class MoodPalette(
    val good: Color,
    val okay: Color,
    val tired: Color,
    val low: Color,
    val anxious: Color,
) {
    fun of(mood: Mood): Color = when (mood) {
        Mood.GOOD -> good
        Mood.OKAY -> okay
        Mood.TIRED -> tired
        Mood.LOW -> low
        Mood.ANXIOUS -> anxious
    }
}

private val LightMoods = MoodPalette(
    good = Color(0xFF2E9E6B),
    okay = Color(0xFFD1922A),
    tired = Color(0xFF7A6BD1),
    low = Color(0xFF3D82CC),
    anxious = Color(0xFFD45A50),
)

private val DarkMoods = MoodPalette(
    good = Color(0xFF5CC995),
    okay = Color(0xFFF2B84B),
    tired = Color(0xFFA295F0),
    low = Color(0xFF6AA8EE),
    anxious = Color(0xFFF07F74),
)

private val LocalMoodPalette = staticCompositionLocalOf { LightMoods }

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

object MindTheme {
    val moods: MoodPalette
        @Composable @ReadOnlyComposable get() = LocalMoodPalette.current
}

/**
 * Light/dark follows the configuration, which AppCompatDelegate sets from the user's
 * Theme setting (System / Light / Dark), so system dialogs match too.
 */
@Composable
fun MindTrackerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalMoodPalette provides if (darkTheme) DarkMoods else LightMoods) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
