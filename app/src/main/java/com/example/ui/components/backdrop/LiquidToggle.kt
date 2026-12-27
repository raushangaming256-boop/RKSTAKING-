package com.example.ui.components.backdrop

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp

private val ToggleTrackShape = RoundedCornerShape(percent = 50)
private val ToggleThumbBrush = Brush.verticalGradient(listOf(Color.White, Color(0xFFF2F2F7)))
private val ToggleThumbBorderBrush = Brush.verticalGradient(
    listOf(Color.White.copy(alpha = 0.95f), Color.Black.copy(alpha = 0.18f))
)

/**
 * Backdrop Catalog: LiquidToggle (Glass Layer 1.3.0 Spec)
 * - Track & rim stay clearly visible even with white/high-luminance accents
 * - GPU-only thumb translationX (zero relayout per spring frame)
 * - Specular rim reflection & tactile haptic feedback
 */
@Composable
fun LiquidToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    activeColor: Color = Color(0xFF34C759) // iOS System Green
) {
    val isDark = isSystemInDarkTheme()
    val view = LocalView.current
    val density = LocalDensity.current

    val trackWidth = 50.dp
    val trackHeight = 28.dp
    val thumbSize = 24.dp
    val padding = 2.dp
    val maxOffsetPx = with(density) { (trackWidth - thumbSize - (padding * 2)).toPx() }
    val isWhiteOrLightAccent = activeColor.luminance() > 0.72f

    val thumbProgress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "liquidToggleThumb"
    )

    val trackBgBrush = remember(checked, isDark, activeColor, isWhiteOrLightAccent) {
        if (checked) {
            if (isWhiteOrLightAccent) {
                Brush.horizontalGradient(
                    listOf(
                        if (isDark) Color.White.copy(alpha = 0.42f) else Color(0xFF64748B).copy(alpha = 0.42f),
                        if (isDark) Color.White.copy(alpha = 0.30f) else Color(0xFF475569).copy(alpha = 0.52f)
                    )
                )
            } else {
                Brush.horizontalGradient(
                    listOf(
                        activeColor,
                        Color(
                            red = (activeColor.red * 0.85f).coerceIn(0f, 1f),
                            green = (activeColor.green * 1.05f).coerceIn(0f, 1f),
                            blue = (activeColor.blue * 0.95f).coerceIn(0f, 1f),
                            alpha = 1f
                        )
                    )
                )
            }
        } else {
            Brush.verticalGradient(
                if (isDark) listOf(
                    Color.White.copy(alpha = 0.22f),
                    Color.White.copy(alpha = 0.12f)
                ) else listOf(
                    Color(0xFF64748B).copy(alpha = 0.24f),
                    Color(0xFF475569).copy(alpha = 0.16f)
                )
            )
        }
    }

    val trackBorderBrush = remember(checked, isDark, isWhiteOrLightAccent) {
        Brush.verticalGradient(
            listOf(
                if (isDark) Color.White.copy(alpha = if (checked) 0.72f else 0.45f)
                else if (isWhiteOrLightAccent || !checked) Color.Black.copy(alpha = 0.22f)
                else Color.White.copy(alpha = 0.65f),
                if (isDark) Color.White.copy(alpha = 0.20f)
                else Color.Black.copy(alpha = 0.16f)
            )
        )
    }

    Box(
        modifier = modifier
            .width(trackWidth)
            .height(trackHeight)
            .clip(ToggleTrackShape)
            .background(trackBgBrush)
            .border(width = 0.9.dp, brush = trackBorderBrush, shape = ToggleTrackShape)
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                try {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                } catch (_: Exception) {}
                onCheckedChange(!checked)
            }
            .padding(padding),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer {
                    translationX = maxOffsetPx * thumbProgress
                }
                .size(thumbSize)
                .clip(CircleShape)
                .background(ToggleThumbBrush)
                .border(
                    width = 0.8.dp,
                    brush = ToggleThumbBorderBrush,
                    shape = CircleShape
                )
        )
    }
}
