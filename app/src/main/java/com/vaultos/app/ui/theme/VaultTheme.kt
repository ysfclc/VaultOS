package com.vaultos.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class VaultSemanticColors(
    val success: Color,
    val warning: Color,
    val danger: Color,
    val info: Color,
    val warningContainer: Color,
    val infoContainer: Color,
    val raisedSurface: Color,
    val disabled: Color
)

private val DarkSemanticColors = VaultSemanticColors(
    success = Color(0xFF79C99A),
    warning = Color(0xFFE6B96F),
    danger = Color(0xFFF08B86),
    info = Color(0xFF8DBCE5),
    warningContainer = Color(0xFF3A2D1A),
    infoContainer = Color(0xFF20374A),
    raisedSurface = Color(0xFF19221C),
    disabled = Color(0xFF718076)
)

private val LightSemanticColors = VaultSemanticColors(
    success = Color(0xFF247448),
    warning = Color(0xFF8A5A16),
    danger = Color(0xFFB13C3C),
    info = Color(0xFF315F86),
    warningContainer = Color(0xFFF6EBD8),
    infoContainer = Color(0xFFE5EFF7),
    raisedSurface = Color(0xFFFFFFFF),
    disabled = Color(0xFF89958C)
)

private val LocalVaultSemanticColors = staticCompositionLocalOf { DarkSemanticColors }

object VaultSemantic {
    val colors: VaultSemanticColors
        @Composable get() = LocalVaultSemanticColors.current
}

@Composable
fun VaultTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val scheme = if (dark) {
        darkColorScheme(
            primary = Color(0xFFA8D8B9),
            onPrimary = Color(0xFF14251B),
            primaryContainer = Color(0xFF254334),
            onPrimaryContainer = Color(0xFFC9F3D9),
            secondary = Color(0xFFB4C7E2),
            onSecondary = Color(0xFF17232E),
            secondaryContainer = Color(0xFF21374A),
            onSecondaryContainer = Color(0xFFDCEBFF),
            background = Color(0xFF101612),
            surface = Color(0xFF101612),
            surfaceVariant = Color(0xFF202B23),
            onSurface = Color(0xFFE8F0E9),
            onSurfaceVariant = Color(0xFFAAB8AD),
            outline = Color(0xFF58675D),
            outlineVariant = Color(0xFF344137),
            error = Color(0xFFF08B86)
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF285C43),
            onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFD7EBDD),
            onPrimaryContainer = Color(0xFF17231B),
            secondary = Color(0xFF315F86),
            onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFDCEBFF),
            onSecondaryContainer = Color(0xFF172B3B),
            background = Color(0xFFF6F8F5),
            surface = Color(0xFFF6F8F5),
            surfaceVariant = Color(0xFFEEF2ED),
            onSurface = Color(0xFF17231B),
            onSurfaceVariant = Color(0xFF58675D),
            outline = Color(0xFF89958C),
            outlineVariant = Color(0xFFDCE4DC),
            error = Color(0xFFB13C3C)
        )
    }
    val semantic = if (dark) DarkSemanticColors else LightSemanticColors
    val typography = Typography(
        displayLarge = TextStyle(fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.Normal),
        headlineSmall = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
        titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
        titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
        bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
        bodyMedium = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
        bodySmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
        labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
        labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
        labelSmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp)
    )
    val shapes = Shapes(
        extraSmall = RoundedCornerShape(4.dp),
        small = RoundedCornerShape(8.dp),
        medium = RoundedCornerShape(12.dp),
        large = RoundedCornerShape(18.dp),
        extraLarge = RoundedCornerShape(24.dp)
    )
    CompositionLocalProvider(LocalVaultSemanticColors provides semantic) {
        MaterialTheme(
            colorScheme = scheme,
            typography = typography,
            shapes = shapes,
            content = content
        )
    }
}
