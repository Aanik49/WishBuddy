package com.wishbuddy.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wishbuddy.R

val BrandPurple = Color(0xFF6C2BD9)
val Coral = Color(0xFFFF5C8A)
val WarmYellow = Color(0xFFFFC93C)
val Navy = Color(0xFF17124F)

/** The one page background of Home, Stickers, My Wishes and Buddy List. */
val PageGradient = Brush.verticalGradient(listOf(Color(0xFF2A1780), Color(0xFF6B35C4), Color(0xFFB98BEF), Color(0xFFF1E7FF)))

/** The dark sky at the top of Home and the gallery in the mocks. */
val HeaderSky = Brush.verticalGradient(listOf(Color(0xFF1C1266), Color(0xFF3A1E9E), Color(0xFF6A39C8)))

/** Rounded face covering Latin and Bangla. The file is variable, so each weight is set explicitly. */
@OptIn(ExperimentalTextApi::class)
val Baloo = FontFamily(
    listOf(400, 500, 600, 700, 800).map {
        Font(R.font.baloo_da_2, FontWeight(it), variationSettings = FontVariation.Settings(FontVariation.weight(it)))
    },
)

private fun Typography.inBaloo(): Typography {
    fun TextStyle.baloo() = copy(fontFamily = Baloo)
    return copy(
        displayLarge = displayLarge.baloo(), displayMedium = displayMedium.baloo(), displaySmall = displaySmall.baloo(),
        headlineLarge = headlineLarge.baloo(), headlineMedium = headlineMedium.baloo(), headlineSmall = headlineSmall.baloo(),
        titleLarge = titleLarge.baloo(), titleMedium = titleMedium.baloo(), titleSmall = titleSmall.baloo(),
        bodyLarge = bodyLarge.baloo(), bodyMedium = bodyMedium.baloo(), bodySmall = bodySmall.baloo(),
        labelLarge = labelLarge.baloo(), labelMedium = labelMedium.baloo(), labelSmall = labelSmall.baloo(),
    )
}

private val Light = lightColorScheme(
    primary = BrandPurple,
    onPrimary = Color.White,
    secondary = Coral,
    tertiary = WarmYellow,
    background = Color(0xFFF6F1FF),
    onBackground = Navy,
    surface = Color.White,
    onSurface = Navy,
    onSurfaceVariant = Color(0xFF4E4A78),
    surfaceContainerLow = Color.White,
    surfaceContainerHigh = Color.White,
    secondaryContainer = Color(0xFFE9DDFF),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFB99BFF),
    onPrimary = Color(0xFF22005D),
    secondary = Color(0xFFFF8FAE),
    tertiary = WarmYellow,
    background = Color(0xFF0E1030),
    surface = Color(0xFF1A1D45),
    surfaceContainerHigh = Color(0xFF23265A),
)

@Composable
fun WishBuddyTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (dark) Dark else Light,
        shapes = Shapes(medium = RoundedCornerShape(20.dp), large = RoundedCornerShape(28.dp)),
        typography = Typography().inBaloo(),
        content = content,
    )
}
