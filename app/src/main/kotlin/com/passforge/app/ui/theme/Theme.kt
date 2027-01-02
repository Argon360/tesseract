package com.passforge.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.passforge.app.data.ThemeMode
import com.passforge.app.data.ThemePalette
import com.passforge.app.data.UiStyle
import com.passforge.core.domain.ItemCategory

// Unified Inkday design language: high-contrast obsidian ink & warm crisp paper,
// hairline structural borders, and restrained semantic accents.
val InkdayVoid = Color(0xFF09090B)
val InkdaySurfaceDark = Color(0xFF111113)
val InkdaySurfaceHighDark = Color(0xFF18181B)
val InkdaySurfaceHighestDark = Color(0xFF232327)
val InkdayPaper = Color(0xFFFAFAFA)
val InkdaySilver = Color(0xFFA1A1AA)

val InkdayLightBg = Color(0xFFF6F6F3)
val InkdayLightSurface = Color(0xFFFFFFFF)
val InkdayLightHigh = Color(0xFFEFEFEB)
val InkdayLightHighest = Color(0xFFE4E4DF)
val InkdayInk = Color(0xFF111113)
val InkdayGraphite = Color(0xFF52525B)

val DangerRed = Color(0xFFF87171)
val WarningAmber = Color(0xFFFBBF24)
val SuccessGreen = Color(0xFF34D399)

val LocalIsDarkTheme = staticCompositionLocalOf { true }
val LocalUiStyle = staticCompositionLocalOf { UiStyle.Inkday }
val LocalThemePalette = staticCompositionLocalOf { ThemePalette.Inkday }

private val InkdayDarkScheme = darkColorScheme(
    primary = InkdayPaper,
    onPrimary = InkdayVoid,
    primaryContainer = Color(0xFF27272A),
    onPrimaryContainer = InkdayPaper,
    secondary = InkdaySilver,
    onSecondary = InkdayVoid,
    secondaryContainer = Color(0xFF1E1E22),
    onSecondaryContainer = Color(0xFFE4E4E7),
    background = InkdayVoid,
    onBackground = InkdayPaper,
    surface = InkdaySurfaceDark,
    onSurface = InkdayPaper,
    surfaceVariant = InkdaySurfaceHighDark,
    onSurfaceVariant = Color(0xFF9CA3AF),
    surfaceContainerLowest = Color(0xFF050506),
    surfaceContainerLow = Color(0xFF0E0E10),
    surfaceContainer = InkdaySurfaceDark,
    surfaceContainerHigh = InkdaySurfaceHighDark,
    surfaceContainerHighest = InkdaySurfaceHighestDark,
    outline = Color(0x33FFFFFF),
    outlineVariant = Color(0x1CFFFFFF),
    error = DangerRed,
    onError = Color(0xFF1C0505)
)

private val InkdayLightScheme = lightColorScheme(
    primary = InkdayInk,
    onPrimary = InkdayPaper,
    primaryContainer = Color(0xFFE4E4DF),
    onPrimaryContainer = InkdayInk,
    secondary = InkdayGraphite,
    onSecondary = InkdayPaper,
    secondaryContainer = Color(0xFFEBEBE6),
    onSecondaryContainer = InkdayInk,
    background = InkdayLightBg,
    onBackground = InkdayInk,
    surface = InkdayLightSurface,
    onSurface = InkdayInk,
    surfaceVariant = InkdayLightHigh,
    onSurfaceVariant = InkdayGraphite,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFBFBF9),
    surfaceContainer = InkdayLightSurface,
    surfaceContainerHigh = InkdayLightHigh,
    surfaceContainerHighest = InkdayLightHighest,
    outline = Color(0x2E000000),
    outlineVariant = Color(0x18000000),
    error = Color(0xFFDC2626),
    onError = Color.White
)

fun categoryColor(category: ItemCategory): Color = when (category) {
    ItemCategory.Login -> Color(0xFFA1A1AA)
    ItemCategory.Alias -> Color(0xFF5EEAD4)
    ItemCategory.CreditCard -> Color(0xFF93C5FD)
    ItemCategory.Note -> Color(0xFFFCD34D)
    ItemCategory.Identity -> Color(0xFFF9A8D4)
    ItemCategory.WifiNetwork -> Color(0xFF67E8F9)
    ItemCategory.SshKey -> Color(0xFF6EE7B7)
    ItemCategory.Custom -> Color(0xFFC4B5FD)
}

private val InkdayTypography = Typography(
    displaySmall = TextStyle(
        fontSize = 36.sp,
        lineHeight = 42.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-1.0).sp
    ),
    headlineLarge = TextStyle(
        fontSize = 30.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.6).sp
    ),
    headlineMedium = TextStyle(
        fontSize = 26.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.4).sp
    ),
    titleLarge = TextStyle(
        fontSize = 21.sp,
        lineHeight = 27.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.25).sp
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.1).sp
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.25.sp
    )
)

@Composable
fun PassForgeTheme(
    themeMode: ThemeMode = ThemeMode.Dark,
    uiStyle: UiStyle = UiStyle.Inkday,
    themePalette: ThemePalette = ThemePalette.Inkday,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Dark -> true
        ThemeMode.Light -> false
    }

    val colorScheme = if (isDark) InkdayDarkScheme else InkdayLightScheme

    CompositionLocalProvider(
        LocalIsDarkTheme provides isDark,
        LocalUiStyle provides uiStyle,
        LocalThemePalette provides themePalette
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = InkdayTypography
        ) {
            CompositionLocalProvider(
                LocalContentColor provides colorScheme.onBackground,
                content = content
            )
        }
    }
}
