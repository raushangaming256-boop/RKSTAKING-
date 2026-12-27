package com.example.ui.components.backdrop

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val SegmentedOuterShape = RoundedCornerShape(16.dp)
private val SegmentedPillShape = RoundedCornerShape(12.dp)

/**
 * Backdrop Catalog: LiquidSegmentedControl
 * GPU-accelerated iOS-style segmented control with zero-subcomposition sliding indicator.
 */
@Composable
fun LiquidSegmentedControl(
    items: List<String>,
    selectedIndex: Int,
    onItemSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = Color(0xFF007AFF)
) {
    val isDark = isSystemInDarkTheme()
    val view = LocalView.current

    val outerBorderBrush = remember(isDark) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (isDark) 0.35f else 0.85f),
                Color.White.copy(alpha = if (isDark) 0.08f else 0.20f)
            )
        )
    }
    val pillBgBrush = remember(isDark) {
        if (isDark) {
            Brush.verticalGradient(listOf(Color(0xFF2C2C2E), Color(0xFF1E1E20)))
        } else {
            Brush.verticalGradient(listOf(Color.White, Color(0xFFF9F9FB)))
        }
    }
    val pillBorderBrush = remember(isDark, activeColor) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (isDark) 0.45f else 0.95f),
                activeColor.copy(alpha = 0.25f)
            )
        )
    }

    Box(
        modifier = modifier
            .height(46.dp)
            .clip(SegmentedOuterShape)
            .background(
                if (isDark) Color(0x8A1C1C1E) else Color(0xB8F2F2F7)
            )
            .border(
                width = 1.dp,
                brush = outerBorderBrush,
                shape = SegmentedOuterShape
            )
            .padding(4.dp)
    ) {
        var rowWidthPx by remember { mutableIntStateOf(0) }
        val count = items.size.coerceAtLeast(1)
        val safeIndex = selectedIndex.coerceIn(0, count - 1)
        val segmentWidthPx = rowWidthPx.toFloat() / count.toFloat()

        val animatedPillTranslationX by animateFloatAsState(
            targetValue = segmentWidthPx * safeIndex,
            animationSpec = spring(
                dampingRatio = 0.72f,
                stiffness = 380f
            ),
            label = "liquidSegmentOffset"
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { rowWidthPx = it.width }
        ) {
            if (rowWidthPx > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(1f / count.toFloat())
                        .fillMaxHeight()
                        .graphicsLayer {
                            translationX = animatedPillTranslationX
                            shape = SegmentedPillShape
                            clip = true
                        }
                        .background(pillBgBrush)
                        .border(
                            width = 1.dp,
                            brush = pillBorderBrush,
                            shape = SegmentedPillShape
                        )
                )
            }

            Row(modifier = Modifier.fillMaxSize()) {
                items.forEachIndexed { index, title ->
                    val isSelected = index == safeIndex
                    val interactionSource = remember { MutableInteractionSource() }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(SegmentedPillShape)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null
                            ) {
                                try {
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                } catch (_: Exception) {}
                                onItemSelected(index)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = title,
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) {
                                if (isDark) Color.White else Color(0xFF1C1C1E)
                            } else {
                                if (isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73)
                            }
                        )
                    }
                }
            }
        }
    }
}
