package com.swagtrack.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Semantic colors inspired by Samsung One UI 9 / One UI 9.5:
 * - Pure OLED black dark canvas (#000000) with #17171A Focus Block cards
 * - Crisp #F2F2F5 light canvas with #FFFFFF Focus Block cards
 * - Semi-transparent frosted glass borders & floating pill containers
 * - Respects Galaxy Dynamic Color Palette on Android 12+ while keeping One UI surface hierarchy intact
 */
@Immutable
data class OneUiExtendedColors(
    val canvasBackground: Color,
    val focusBlockSurface: Color,
    val frostedPillSurface: Color,
    val glassBorder: Color,
    val carAccent: Color,
    val carContainer: Color,
    val garageAccent: Color,
    val garageContainer: Color,
    val reservedAccent: Color,
    val reservedContainer: Color,
    val incomingAccent: Color,
    val incomingContainer: Color,
    val followUpAccent: Color,
    val followUpContainer: Color,
    val subtleText: Color
)

private val LightOneUiExtended = OneUiExtendedColors(
    canvasBackground = Color(0xFFF2F2F5),
    focusBlockSurface = Color(0xFFFFFFFF),
    frostedPillSurface = Color(0xEBFFFFFF),
    glassBorder = Color(0x1F000000),
    carAccent = Color(0xFF0381FE),
    carContainer = Color(0xFFE6F2FF),
    garageAccent = Color(0xFF009965),
    garageContainer = Color(0xFFE3F7EF),
    reservedAccent = Color(0xFFD97706),
    reservedContainer = Color(0xFFFFF3DC),
    incomingAccent = Color(0xFF5B4FE9),
    incomingContainer = Color(0xFFEDEBFD),
    followUpAccent = Color(0xFFD93025),
    followUpContainer = Color(0xFFFDE8E7),
    subtleText = Color(0xFF636368)
)

private val DarkOneUiExtended = OneUiExtendedColors(
    canvasBackground = Color(0xFF000000),       // Authentic One UI pure OLED black
    focusBlockSurface = Color(0xFF17171A),      // One UI Focus Block elevated dark surface
    frostedPillSurface = Color(0xE01F1F24),     // One UI 9.5 semi-transparent floating bar
    glassBorder = Color(0x26FFFFFF),            // Subtle frosted edge highlight
    carAccent = Color(0xFF4CA6FF),
    carContainer = Color(0xFF0D2540),
    garageAccent = Color(0xFF34D399),
    garageContainer = Color(0xFF0C2E22),
    reservedAccent = Color(0xFFFFB74D),
    reservedContainer = Color(0xFF38260A),
    incomingAccent = Color(0xFFA29BFE),
    incomingContainer = Color(0xFF211C42),
    followUpAccent = Color(0xFFFF726F),
    followUpContainer = Color(0xFF3D1414),
    subtleText = Color(0xFFA0A0A8)
)

val LocalOneUiColors = staticCompositionLocalOf { LightOneUiExtended }

private val SamsungBlueLight = Color(0xFF0381FE)
private val SamsungBlueDark = Color(0xFF3E91FF)

private val FallbackLightScheme = lightColorScheme(
    primary = SamsungBlueLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCEBFF),
    onPrimaryContainer = Color(0xFF002F65),
    secondary = Color(0xFF1428A0),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE1E6FF),
    onSecondaryContainer = Color(0xFF0A1766),
    background = Color(0xFFF2F2F5),
    onBackground = Color(0xFF111114),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111114),
    surfaceVariant = Color(0xFFECEEF3),
    onSurfaceVariant = Color(0xFF56565E),
    outline = Color(0xFFD4D6DE),
    outlineVariant = Color(0xFFE5E6EC)
)

private val FallbackDarkScheme = darkColorScheme(
    primary = SamsungBlueDark,
    onPrimary = Color(0xFF002247),
    primaryContainer = Color(0xFF0D2D59),
    onPrimaryContainer = Color(0xFFD6E8FF),
    secondary = Color(0xFF8CA6FF),
    onSecondary = Color(0xFF0A1D66),
    secondaryContainer = Color(0xFF1B2B6E),
    onSecondaryContainer = Color(0xFFDDE4FF),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF5F5F7),
    surface = Color(0xFF17171A),
    onSurface = Color(0xFFF5F5F7),
    surfaceVariant = Color(0xFF242429),
    onSurfaceVariant = Color(0xFFA8A8B2),
    outline = Color(0xFF3E3E46),
    outlineVariant = Color(0xFF2A2A31)
)

private val OneUiTypography = Typography(
    displaySmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 21.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.5.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

private val OneUiShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(26.dp),      // Signature One UI 9 Focus Block radius
    extraLarge = RoundedCornerShape(32.dp)  // Floating pill / BottomSheet radius
)

@Composable
fun OneUiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val baseScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val dyn = if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            // Keep authentic One UI OLED Black & Focus Block surfaces while honoring Galaxy Color Palette accents!
            if (darkTheme) {
                dyn.copy(
                    background = Color(0xFF000000),
                    surface = Color(0xFF17171A),
                    surfaceVariant = Color(0xFF242429)
                )
            } else {
                dyn.copy(
                    background = Color(0xFFF2F2F5),
                    surface = Color(0xFFFFFFFF),
                    surfaceVariant = Color(0xFFECEEF3)
                )
            }
        }
        darkTheme -> FallbackDarkScheme
        else -> FallbackLightScheme
    }

    val extended = if (darkTheme) DarkOneUiExtended else LightOneUiExtended

    CompositionLocalProvider(LocalOneUiColors provides extended) {
        MaterialTheme(
            colorScheme = baseScheme,
            typography = OneUiTypography,
            shapes = OneUiShapes,
            content = content
        )
    }
}
