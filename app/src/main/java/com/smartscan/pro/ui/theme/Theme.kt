package com.smartscan.pro.ui.theme

import android.app.Activity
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
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.smartscan.pro.data.AppSettings
import com.smartscan.pro.data.ThemeMode

val BrandBlue = Color(0xFF1E6BFF)
val BrandBlueDark = Color(0xFF0B4FD6)
val BrandSky = Color(0xFF3D8BFF)
val SafeGreen = Color(0xFF1DB86A)
val WarnOrange = Color(0xFFF59E0B)
val DangerRed = Color(0xFFE5484D)

private val LightColors = lightColorScheme(
    primary = BrandBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE8FF),
    onPrimaryContainer = Color(0xFF00296B),
    secondary = Color(0xFF00A3FF),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD6F0FF),
    onSecondaryContainer = Color(0xFF00344F),
    tertiary = Color(0xFF7C4DFF),
    tertiaryContainer = Color(0xFFEDE5FF),
    background = Color(0xFFEEF4FF),
    onBackground = Color(0xFF111A2E),
    surface = Color.White,
    onSurface = Color(0xFF111A2E),
    surfaceVariant = Color(0xFFE6EEFB),
    onSurfaceVariant = Color(0xFF5A6679),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFF7FAFF),
    surfaceContainerLow = Color.White,
    surfaceContainerHighest = Color(0xFFE9F0FC),
    outline = Color(0xFFC3CEDF),
    outlineVariant = Color(0xFFDDE5F2),
    error = DangerRed,
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF6EA6FF),
    onPrimary = Color(0xFF002E73),
    primaryContainer = Color(0xFF1B3F86),
    onPrimaryContainer = Color(0xFFDCE8FF),
    secondary = Color(0xFF63C7FF),
    secondaryContainer = Color(0xFF0F3A55),
    onSecondaryContainer = Color(0xFFD6F0FF),
    tertiary = Color(0xFFB69DFF),
    tertiaryContainer = Color(0xFF3B2A73),
    background = Color(0xFF0D1526),
    onBackground = Color(0xFFE5ECF8),
    surface = Color(0xFF162238),
    onSurface = Color(0xFFE5ECF8),
    surfaceVariant = Color(0xFF1F2E48),
    onSurfaceVariant = Color(0xFFA9B6CC),
    surfaceContainer = Color(0xFF162238),
    surfaceContainerHigh = Color(0xFF1B2942),
    surfaceContainerLow = Color(0xFF142033),
    surfaceContainerHighest = Color(0xFF22324F),
    outline = Color(0xFF3A4A66),
    outlineVariant = Color(0xFF2A3A55),
    error = Color(0xFFFF6B6F),
)

private val AppTypography = Typography().let { t ->
    t.copy(
        headlineSmall = t.headlineSmall.copy(fontWeight = FontWeight.Bold),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.Bold),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = t.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    )
}

val CardLabelStyle = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, lineHeight = 19.sp)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun SmartScanTheme(settings: AppSettings, content: @Composable () -> Unit) {
    val dark = when (settings.theme) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val colors = when {
        settings.dynamicColor && Build.VERSION.SDK_INT >= 31 ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> DarkColors
        else -> LightColors
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }
    MaterialTheme(colorScheme = colors, typography = AppTypography, shapes = AppShapes, content = content)
}
