package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.localization.AppLanguage
import com.example.localization.AppStrings
import com.example.localization.stringsFor

private val LuxuryDarkColorScheme = darkColorScheme(
    primary = ChampagneGold,
    onPrimary = ObsidianBlack,
    primaryContainer = SoftGoldTint,
    onPrimaryContainer = BrightGold,
    secondary = TravertineBeige,
    onSecondary = ObsidianBlack,
    secondaryContainer = ElevatedOnyx,
    onSecondaryContainer = TravertineBeige,
    tertiary = BrightGold,
    onTertiary = ObsidianBlack,
    background = ObsidianBlack,
    onBackground = WarmIvory,
    surface = EspressoCharcoal,
    onSurface = WarmIvory,
    surfaceVariant = ElevatedOnyx,
    onSurfaceVariant = SandBeige,
    outline = HairlineBronze,
    outlineVariant = Color(0xFF2B2620),
    error = CrimsonAlert,
    onError = WarmIvory
)

private val LuxuryLightBeigeColorScheme = lightColorScheme(
    primary = BurnishedGold,
    onPrimary = WarmIvory,
    primaryContainer = TravertineBeige,
    onPrimaryContainer = ObsidianBlack,
    secondary = ObsidianBlack,
    onSecondary = ChampagneGold,
    secondaryContainer = Color(0xFFE5DAC6),
    onSecondaryContainer = EspressoCharcoal,
    tertiary = ChampagneGold,
    onTertiary = ObsidianBlack,
    background = WarmIvory,
    onBackground = ObsidianBlack,
    surface = Color(0xFFF6F1E7),
    onSurface = ObsidianBlack,
    surfaceVariant = TravertineBeige,
    onSurfaceVariant = Color(0xFF4F463B),
    outline = Color(0xFFD4C5AD),
    outlineVariant = Color(0xFFE7DEC9),
    error = CrimsonAlert,
    onError = WarmIvory
)

val NaimShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

val LocalAppStrings = staticCompositionLocalOf { stringsFor(AppLanguage.ENGLISH) }

@Composable
fun NaimLuxuryTheme(
    darkTheme: Boolean = true,
    language: AppLanguage = AppLanguage.ENGLISH,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) LuxuryDarkColorScheme else LuxuryLightBeigeColorScheme
    val localizedStrings = stringsFor(language)
    CompositionLocalProvider(LocalAppStrings provides localizedStrings) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NaimTypography,
            shapes = NaimShapes,
            content = content
        )
    }
}
