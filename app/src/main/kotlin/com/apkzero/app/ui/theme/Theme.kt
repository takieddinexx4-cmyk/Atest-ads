package com.apkzero.app.ui.theme

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

object ApkZeroTokens {
    // Dark Glass Palette (Section 13)
    val BackgroundDark = Color(0xFF070B14)
    val GraphiteSurface = Color(0xFF121826)
    val IceBlue = Color(0xFF7DD3FC)
    val ElectricViolet = Color(0xFF8B5CF6)
    val CyanIndicator = Color(0xFF22D3EE)
    val TextPrimaryDark = Color(0xFFF4F7FB)

    // Light Theme Equivalents
    val BackgroundLight = Color(0xFFF4F7FB)
    val SurfaceLight = Color(0xFFFFFFFF)
    val PrimaryLight = Color(0xFF0284C7)
    val SecondaryLight = Color(0xFF6D28D9)
    val TextPrimaryLight = Color(0xFF0F172A)
}

private val DarkColors = darkColorScheme(
    primary = ApkZeroTokens.IceBlue,
    secondary = ApkZeroTokens.ElectricViolet,
    tertiary = ApkZeroTokens.CyanIndicator,
    background = ApkZeroTokens.BackgroundDark,
    surface = ApkZeroTokens.GraphiteSurface,
    onBackground = ApkZeroTokens.TextPrimaryDark,
    onSurface = ApkZeroTokens.TextPrimaryDark
)

private val LightColors = lightColorScheme(
    primary = ApkZeroTokens.PrimaryLight,
    secondary = ApkZeroTokens.SecondaryLight,
    tertiary = ApkZeroTokens.CyanIndicator,
    background = ApkZeroTokens.BackgroundLight,
    surface = ApkZeroTokens.SurfaceLight,
    onBackground = ApkZeroTokens.TextPrimaryLight,
    onSurface = ApkZeroTokens.TextPrimaryLight
)

@Composable
fun ApkZeroTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}

/**
 * Tiered glass surface: never blurs scrolling list items; uses translucent fill +
 * white border gradient fallback on API 26-30 or battery saver.
 */
fun Modifier.glassCard(cornerRadiusDp: Int = 20): Modifier {
    val shape = RoundedCornerShape(cornerRadiusDp.dp)
    val borderBrush = Brush.linearGradient(
        listOf(Color.White.copy(alpha = 0.18f), Color.White.copy(alpha = 0.08f))
    )
    return this
        .clip(shape)
        .background(Color.White.copy(alpha = if (Build.VERSION.SDK_INT >= 31) 0.08f else 0.06f))
        .border(1.dp, borderBrush, shape)
}
