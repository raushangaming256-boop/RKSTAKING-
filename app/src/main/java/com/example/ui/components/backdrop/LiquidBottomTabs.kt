package com.example.ui.components.backdrop

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val DockOuterShape = CutCornerShape(topStart = 20.dp, bottomEnd = 20.dp, topEnd = 6.dp, bottomStart = 6.dp)
private val DockPillShape = CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp, topEnd = 4.dp, bottomStart = 4.dp)
private val DockTabClipShape = CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp, topEnd = 4.dp, bottomStart = 4.dp)
private val DockBadgeRectShape = RoundedCornerShape(3.dp)

/**
 * Backdrop Catalog: LiquidBottomTabs
 * GPU-accelerated liquid bottom navigation dock with zero-subcomposition spring sliding pill.
 */
@Composable
fun LiquidBottomTabs(
    selectedTabIndex: () -> Int,
    tabsCount: Int,
    modifier: Modifier = Modifier,
    activeHighlightColor: Color = Color(0xFF007AFF),
    isGlassActive: Boolean = true,
    specularIntensity: Float = 0.70f,
    chromaticGlow: Boolean = true,
    backdropState: GlassBackdropState? = null,
    blurRadiusDp: Float = 20f,
    content: @Composable RowScope.() -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val safeCount = tabsCount.coerceAtLeast(1)
    var rowWidthPx by remember { mutableIntStateOf(0) }
    val activeIndex = selectedTabIndex().coerceIn(0, safeCount - 1)
    val singleTabWidthPx = rowWidthPx.toFloat() / safeCount.toFloat()

    val animatedPillTranslationX by animateFloatAsState(
        targetValue = singleTabWidthPx * activeIndex,
        animationSpec = spring(
            dampingRatio = 0.80f,
            stiffness = 520f
        ),
        label = "kyantLiquidSlidingPill"
    )

    val pillBgBrush = remember(activeHighlightColor, isDark) {
        Brush.verticalGradient(
            listOf(
                activeHighlightColor.copy(alpha = if (isDark) 0.28f else 0.18f),
                activeHighlightColor.copy(alpha = if (isDark) 0.16f else 0.08f)
            )
        )
    }
    val pillBorderBrush = remember(activeHighlightColor, isDark) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (isDark) 0.65f else 0.95f),
                activeHighlightColor.copy(alpha = 0.30f)
            )
        )
    }

    Box(
        modifier = modifier
            .then(
                if (isGlassActive) {
                    Modifier
                        .liquidGlass(
                            shape = DockOuterShape,
                            surfaceColor = if (isDark) Color(0xDC0E1623) else Color(0xEBFFFFFF),
                            highlightStart = Color.White.copy(alpha = if (isDark) 0.56f else 0.96f),
                            highlightEnd = activeHighlightColor.copy(alpha = if (isDark) 0.26f else 0.22f),
                            borderWidth = 1.2.dp,
                            specularIntensity = specularIntensity,
                            chromaticGlow = chromaticGlow,
                            tintColor = activeHighlightColor
                        )
                } else {
                    Modifier
                        .clip(DockOuterShape)
                        .background(if (isDark) Color(0xEB070D1A) else Color(0xF5FFFFFF))
                        .border(
                            1.dp,
                            if (isDark) Color(0x3800F0FF) else Color(0x330066FF),
                            DockOuterShape
                        )
                }
            )
            .padding(horizontal = 6.dp, vertical = 5.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { rowWidthPx = it.width }
        ) {
            // Pure GPU-layer sliding pill (no SubcomposeLayout, no layout pass per animation frame)
            if (rowWidthPx > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(1f / safeCount.toFloat())
                        .height(56.dp)
                        .graphicsLayer {
                            translationX = animatedPillTranslationX
                        }
                        .padding(horizontal = 3.dp, vertical = 2.dp)
                        .graphicsLayer {
                            this.shape = DockPillShape
                            this.clip = true
                        }
                        .background(pillBgBrush)
                        .border(
                            width = 1.dp,
                            brush = pillBorderBrush,
                            shape = DockPillShape
                        )
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
                content = content
            )
        }
    }
}

/**
 * Backdrop Catalog: LiquidBottomTab
 * Interactive tab item with GPU-only scale feedback and lightweight badge nodes.
 */
@Composable
fun RowScope.LiquidBottomTab(
    title: String,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = Color(0xFF007AFF),
    badgeCount: Int? = null,
    badgeText: String? = null,
    @Suppress("UNUSED_PARAMETER") amountText: String? = null,
    @Suppress("UNUSED_PARAMETER") amountColor: Color = activeColor
) {
    val isDark = isSystemInDarkTheme()
    val unselectedColor = if (isDark) Color(0xFF8E8E93) else Color(0xFF636366)
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = when {
            isPressed -> 0.92f
            isSelected -> 1.04f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessHigh),
        label = "tabItemScale"
    )

    val badgeBg = if (isSelected) activeColor else (if (isDark) Color(0xFF48484A) else Color(0xFF8E8E93))
    val itemTint = if (isSelected) activeColor else unselectedColor

    Box(
        modifier = modifier
            .weight(1f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(DockTabClipShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) {
                try {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                } catch (_: Exception) {}
                onClick()
            }
            .defaultMinSize(minHeight = 54.dp)
            .padding(vertical = 4.dp, horizontal = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Box(
                contentAlignment = Alignment.TopEnd,
                modifier = Modifier.padding(horizontal = 2.dp)
            ) {
                Box(
                    modifier = Modifier.size(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = itemTint,
                        modifier = Modifier.size(17.dp)
                    )
                }

                if (badgeCount != null && badgeCount > 0) {
                    Box(
                        modifier = Modifier
                            .offset(x = 6.dp, y = (-2).dp)
                            .size(13.dp)
                            .background(badgeBg, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                } else if (badgeText != null) {
                    Box(
                        modifier = Modifier
                            .offset(x = 6.dp, y = (-2).dp)
                            .background(badgeBg, DockBadgeRectShape)
                            .padding(horizontal = 2.dp, vertical = 0.5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = badgeText,
                            fontSize = 6.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }
                }
            }

            Text(
                text = title,
                fontSize = 10.sp,
                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                color = itemTint,
                letterSpacing = 0.1.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
