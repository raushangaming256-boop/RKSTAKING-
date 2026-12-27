package com.example.ui.components.backdrop

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp

private val StockSliderCornerShape = RoundedCornerShape(percent = 50)
private val SliderThumbBgBrush = Brush.verticalGradient(listOf(Color.White, Color(0xFFF2F2F7)))

/**
 * Backdrop Catalog: LiquidSlider (Glass Layer 1.3.0 Spec)
 * - Track stays crisp and visible even with white/light accents
 * - Specular rim follows exact stock pill corners and directional lighting
 * - Zero-relayout drawBehind fill & GPU-translated thumb for locked 120 FPS drag
 */
@Composable
fun LiquidSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    accentColor: Color = Color(0xFF007AFF),
    enabled: Boolean = true
) {
    val isDark = isSystemInDarkTheme()
    val view = LocalView.current
    val density = LocalDensity.current

    val normalizedValue = ((value - valueRange.start) / (valueRange.endInclusive - valueRange.start)).coerceIn(0f, 1f)
    val isWhiteOrLightAccent = accentColor.luminance() > 0.72f

    var isDragging by remember { mutableStateOf(false) }
    var lastHapticStep by remember { mutableIntStateOf(-1) }
    var totalWidthPx by remember { mutableIntStateOf(0) }

    val thumbScale by animateFloatAsState(
        targetValue = if (isDragging) 1.25f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "sliderThumbScale"
    )

    val thumbSizeDp = 22.dp
    val trackHeightDp = 10.dp
    val thumbSizePx = with(density) { thumbSizeDp.toPx() }
    val usableWidthPx = (totalWidthPx.toFloat() - thumbSizePx).coerceAtLeast(1f)

    fun updateFromPx(x: Float) {
        val fraction = (x / usableWidthPx).coerceIn(0f, 1f)
        val computedValue = if (steps > 0) {
            val stepInterval = 1f / (steps + 1)
            val stepIndex = (fraction / stepInterval + 0.5f).toInt()
            if (stepIndex != lastHapticStep) {
                lastHapticStep = stepIndex
                try {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                } catch (_: Exception) {}
            }
            (valueRange.start + stepIndex * stepInterval * (valueRange.endInclusive - valueRange.start))
                .coerceIn(valueRange.start, valueRange.endInclusive)
        } else {
            valueRange.start + fraction * (valueRange.endInclusive - valueRange.start)
        }
        onValueChange(computedValue)
    }

    val trackBgColor = remember(isDark, isWhiteOrLightAccent) {
        if (isDark) Color.White.copy(alpha = 0.20f)
        else if (isWhiteOrLightAccent) Color(0xFF475569).copy(alpha = 0.24f)
        else Color(0xFF64748B).copy(alpha = 0.18f)
    }
    val trackBorderBrush = remember(isDark, isWhiteOrLightAccent) {
        Brush.linearGradient(
            colors = if (isDark) {
                listOf(Color.White.copy(alpha = 0.52f), Color.White.copy(alpha = 0.14f))
            } else {
                listOf(
                    Color.Black.copy(alpha = if (isWhiteOrLightAccent) 0.24f else 0.14f),
                    Color.White.copy(alpha = 0.55f)
                )
            },
            start = Offset.Zero,
            end = Offset(0f, 60f)
        )
    }
    val filledBrush = remember(accentColor, isDark, isWhiteOrLightAccent) {
        if (isWhiteOrLightAccent && !isDark) {
            Brush.horizontalGradient(
                listOf(Color(0xFF475569).copy(alpha = 0.65f), Color(0xFF334155).copy(alpha = 0.80f))
            )
        } else {
            Brush.horizontalGradient(
                listOf(accentColor.copy(alpha = 0.85f), accentColor)
            )
        }
    }
    val thumbBorderBrush = remember(accentColor, isWhiteOrLightAccent, isDark) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.95f),
                if (isWhiteOrLightAccent && !isDark) Color.Black.copy(alpha = 0.22f) else accentColor.copy(alpha = 0.42f)
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp)
            .onSizeChanged { totalWidthPx = it.width }
            .pointerInput(usableWidthPx, enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    updateFromPx(offset.x - thumbSizePx / 2f)
                    try {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    } catch (_: Exception) {}
                }
            }
            .pointerInput(usableWidthPx, enabled) {
                if (!enabled) return@pointerInput
                detectDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        updateFromPx(offset.x - thumbSizePx / 2f)
                    },
                    onDragEnd = { isDragging = false },
                    onDragCancel = { isDragging = false },
                    onDrag = { change, _ ->
                        change.consume()
                        updateFromPx(change.position.x - thumbSizePx / 2f)
                    }
                )
            },
        contentAlignment = Alignment.CenterStart
    ) {
        // Track + Stock-corner specular rim + Zero-relayout GPU active fill
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(trackHeightDp)
                .clip(StockSliderCornerShape)
                .background(trackBgColor, StockSliderCornerShape)
                .drawBehind {
                    val fillWidth = (size.width * normalizedValue).coerceIn(0f, size.width)
                    if (fillWidth > 0.5f) {
                        val radius = size.height * 0.5f
                        drawRoundRect(
                            brush = filledBrush,
                            topLeft = Offset.Zero,
                            size = Size(fillWidth, size.height),
                            cornerRadius = CornerRadius(radius, radius)
                        )
                    }
                }
                .border(
                    width = 0.9.dp,
                    brush = trackBorderBrush,
                    shape = StockSliderCornerShape
                )
        )

        // GPU-translated Liquid Thumb (zero relayout & shadow-free for Helio G96)
        Box(
            modifier = Modifier
                .graphicsLayer {
                    translationX = normalizedValue * usableWidthPx
                    scaleX = thumbScale
                    scaleY = thumbScale
                }
                .size(thumbSizeDp)
                .clip(CircleShape)
                .background(SliderThumbBgBrush)
                .border(
                    width = 1.dp,
                    brush = thumbBorderBrush,
                    shape = CircleShape
                )
        )
    }
}
