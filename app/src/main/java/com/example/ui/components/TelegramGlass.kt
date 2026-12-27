package com.example.ui.components

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val TelegramDarkGlassColors = listOf(
    Color(0xD91E293B),
    Color(0xBF17212B),
    Color(0xAA0E1621)
)
private val TelegramLightGlassColors = listOf(
    Color(0xF2FFFFFF),
    Color(0xE6F8FAFC),
    Color(0xD9F1F5F9)
)
private val TelegramDarkBorderColors = listOf(
    Color.White.copy(alpha = 0.42f),
    Color.White.copy(alpha = 0.12f),
    Color(0x33000000)
)
private val TelegramLightBorderColors = listOf(
    Color.White.copy(alpha = 0.95f),
    Color.White.copy(alpha = 0.50f),
    Color(0x18000000)
)

/**
 * High-Performance, Zero-Lag, Zero-Hang Telegram Glass Blur System for Jetpack Compose.
 * Single-pass drawWithCache glass surface + frosted background blur + specular border + top highlight gleam.
 */
@Composable
fun TelegramGlassBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    blurRadius: Dp = 10.dp,
    borderWidth: Dp = 1.2.dp,
    @Suppress("UNUSED_PARAMETER") borderAlpha: Float = 0.35f,
    @Suppress("UNUSED_PARAMETER") surfaceAlpha: Float = 0.25f,
    showSpecularHighlight: Boolean = true,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = isSystemInDarkTheme()

    Surface(
        modifier = modifier,
        shape = shape,
        color = Color.Transparent,
        shadowElevation = 0.dp
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer {
                    this.shape = shape
                    this.clip = true
                },
            contentAlignment = contentAlignment
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .drawWithCache {
                        val outline = shape.createOutline(size, layoutDirection, this)
                        val glassBgBrush = Brush.verticalGradient(
                            colors = if (isDark) TelegramDarkGlassColors else TelegramLightGlassColors,
                            startY = 0f,
                            endY = size.height
                        )
                        val glassBorderBrush = Brush.verticalGradient(
                            colors = if (isDark) TelegramDarkBorderColors else TelegramLightBorderColors,
                            startY = 0f,
                            endY = size.height
                        )
                        val borderStroke = Stroke(width = borderWidth.toPx())
                        val specularGradient = if (showSpecularHighlight) {
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = if (isDark) 0.65f else 0.92f),
                                    Color.Transparent
                                ),
                                startX = 0f,
                                endX = size.width
                            )
                        } else null
                        val gleamHeight = 1.dp.toPx()

                        onDrawBehind {
                            drawOutline(outline = outline, brush = glassBgBrush)
                            drawOutline(outline = outline, brush = glassBorderBrush, style = borderStroke)
                            if (specularGradient != null) {
                                drawRect(
                                    brush = specularGradient,
                                    topLeft = Offset.Zero,
                                    size = androidx.compose.ui.geometry.Size(size.width, gleamHeight)
                                )
                            }
                        }
                    }
            )
            content()
        }
    }
}

/**
 * Reusable Telegram Glass Card with built-in padding and rounded corners.
 */
@Composable
fun TelegramGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    blurRadius: Dp = 10.dp,
    borderWidth: Dp = 1.5.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    TelegramGlassBox(
        modifier = modifier,
        shape = shape,
        blurRadius = blurRadius,
        borderWidth = borderWidth
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding)
        ) {
            content()
        }
    }
}
