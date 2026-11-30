package com.apkzero.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.apkzero.app.ui.theme.ApkZeroTokens

/**
 * Original APK ZERO vector emblem: a precise zero ring with a clean purification cut.
 */
@Composable
fun ApkZeroLogo(modifier: Modifier = Modifier, size: Dp = 64.dp) {
    Canvas(modifier = modifier.size(size)) {
        val strokeWidth = this.size.minDimension * 0.14f
        val inset = strokeWidth / 2f
        val arcSize = Size(this.size.width - strokeWidth, this.size.height - strokeWidth)
        val gradient = Brush.linearGradient(
            colors = listOf(ApkZeroTokens.IceBlue, ApkZeroTokens.CyanIndicator, ApkZeroTokens.ElectricViolet)
        )
        // Main ring with a deliberate 36-degree purification cut
        drawArc(
            brush = gradient,
            startAngle = -54f,
            sweepAngle = 324f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )
    }
}
