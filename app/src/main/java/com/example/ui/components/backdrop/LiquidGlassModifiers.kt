package com.example.ui.components.backdrop

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs

private val DefaultHighlightStart = Color.White.copy(alpha = 0.55f)
private val DefaultHighlightEnd = Color.White.copy(alpha = 0.10f)
private val DefaultPillShape = RoundedCornerShape(999.dp)

private val DefaultDarkGlassColors = listOf(
    Color(0xE61E293B),
    Color(0xCC17212B),
    Color(0xB30E1621)
)

private val DefaultLightGlassColors = listOf(
    Color(0xF5FFFFFF),
    Color(0xEBF8FAFC),
    Color(0xDCF1F5F9)
)

@Stable
class WaterRippleState(private val scope: CoroutineScope) {
    val progress: Animatable<Float, AnimationVector1D> = Animatable(1f)
    var origin: Offset = Offset.Unspecified
        private set

    fun trigger(tapOrigin: Offset = Offset.Unspecified) {
        origin = tapOrigin
        scope.launch {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
            )
        }
    }
}

@Composable
fun rememberWaterRippleState(): WaterRippleState {
    val scope = rememberCoroutineScope()
    return remember(scope) { WaterRippleState(scope) }
}

/**
 * Glass Layer 1.3.0 GPU Water Ripple Refraction Effect:
 * Zero overhead when idle (progress == 1f); draws expanding dual specular rings
 * starting from the user's touch or fingerprint/lock sensor origin.
 */
fun Modifier.waterRippleEffect(
    state: WaterRippleState,
    rippleColor: Color = Color(0xFF38BDF8)
): Modifier = this.drawWithContent {
    drawContent()
    val p = state.progress.value
    if (p < 0.999f) {
        val center = if (state.origin != Offset.Unspecified) {
            state.origin
        } else {
            Offset(size.width * 0.5f, size.height * 0.45f)
        }
        val maxRadius = kotlin.math.hypot(
            maxOf(center.x, size.width - center.x),
            maxOf(center.y, size.height - center.y)
        ).coerceAtLeast(160f)

        val outerRadius = maxRadius * p
        val innerRadius = (maxRadius * (p - 0.14f)).coerceAtLeast(0f)
        val fade = (1f - p) * (1f - p)

        drawCircle(
            color = Color.White.copy(alpha = 0.24f * fade),
            radius = outerRadius,
            center = center,
            style = Stroke(width = (10f * (1f - p) + 2f) * density)
        )
        drawCircle(
            color = rippleColor.copy(alpha = 0.22f * fade),
            radius = outerRadius * 0.94f,
            center = center,
            style = Stroke(width = (18f * (1f - p) + 4f) * density)
        )
        if (innerRadius > 0f) {
            drawCircle(
                color = Color.White.copy(alpha = 0.16f * fade),
                radius = innerRadius,
                center = center,
                style = Stroke(width = (6f * (1f - p) + 1.5f) * density)
            )
        }
    }
}

@Stable
class GlassBackdropState(
    val layer: GraphicsLayer
) {
    var rootPosition by mutableStateOf(Offset.Zero)
}

@Composable
fun rememberGlassBackdropState(): GlassBackdropState {
    val layer = rememberGraphicsLayer()
    return remember(layer) { GlassBackdropState(layer) }
}

/**
 * Zero-overhead pass-through kept for API compatibility.
 * Live per-frame offscreen GraphicsLayer recording and Gaussian BlurEffect slice re-capture
 * are intentionally disabled to maintain locked 0-lag 60/90/120 FPS performance.
 */
fun Modifier.recordGlassBackdrop(
    @Suppress("UNUSED_PARAMETER") backdropState: GlassBackdropState,
    @Suppress("UNUSED_PARAMETER") enabled: Boolean = true
): Modifier = this

/**
 * Zero-overhead pass-through kept for API compatibility.
 * Floating glass bars render crisp GPU-cached translucent gradients and specular rims directly
 * with zero per-frame BlurEffect stalls.
 */
fun Modifier.liveGlassBlur(
    @Suppress("UNUSED_PARAMETER") backdropState: GlassBackdropState?,
    @Suppress("UNUSED_PARAMETER") blurRadiusDp: Float = 20f,
    @Suppress("UNUSED_PARAMETER") shape: Shape? = null,
    @Suppress("UNUSED_PARAMETER") enabled: Boolean = true
): Modifier = this

/**
 * Zero-layout-node GPU-cached luminous ambient mesh behind Original Liquid Glass UI.
 * Inactive (no-op draw) when Original Liquid Glass is OFF.
 */
fun Modifier.ambientLiquidGlassBackdrop(
    isDark: Boolean,
    isGlassActive: Boolean,
    tintColor: Color = Color(0xFF007AFF)
): Modifier {
    if (!isGlassActive) return this
    return this.drawWithCache {
        val topOrbBrush = Brush.radialGradient(
            colors = listOf(
                tintColor.copy(alpha = if (isDark) 0.28f else 0.18f),
                Color(0xFF38BDF8).copy(alpha = if (isDark) 0.12f else 0.09f),
                Color.Transparent
            ),
            center = Offset(size.width * 0.18f, size.height * 0.14f),
            radius = size.maxDimension * 0.48f
        )
        val midOrbBrush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFAF52DE).copy(alpha = if (isDark) 0.19f else 0.12f),
                Color.Transparent
            ),
            center = Offset(size.width * 0.88f, size.height * 0.44f),
            radius = size.maxDimension * 0.45f
        )
        val bottomOrbBrush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF10B981).copy(alpha = if (isDark) 0.19f else 0.13f),
                Color.Transparent
            ),
            center = Offset(size.width * 0.24f, size.height * 0.86f),
            radius = size.maxDimension * 0.46f
        )
        onDrawBehind {
            drawRect(brush = topOrbBrush)
            drawRect(brush = midOrbBrush)
            drawRect(brush = bottomOrbBrush)
        }
    }
}

/**
 * Non-composable GPU-cached Original Liquid Glass Modifier.
 * Caches Outline and exact-bounds optical gradient brushes inside DrawWithCacheScope
 * for zero allocations on scroll/animation frames and single-pass GPU rendering.
 */
fun Modifier.liquidGlassCached(
    isDark: Boolean,
    shape: Shape = RoundedCornerShape(24.dp),
    surfaceColor: Color? = null,
    highlightStart: Color = DefaultHighlightStart,
    borderWidth: Dp = 1.2.dp,
    specularIntensity: Float = 0.70f,
    chromaticGlow: Boolean = true,
    tintColor: Color? = null,
    clipContent: Boolean = true
): Modifier = this
    .then(
        if (clipContent) {
            Modifier.graphicsLayer {
                this.shape = shape
                this.clip = true
            }
        } else Modifier
    )
    .drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val strokePx = borderWidth.toPx()
        val spec = specularIntensity.coerceIn(0.25f, 1.0f)

        val bgBrush = if (surfaceColor == null) {
            val tintedTop = tintColor?.copy(alpha = if (isDark) 0.18f else 0.11f)
            Brush.verticalGradient(
                colors = if (isDark) {
                    listOf(
                        tintedTop ?: DefaultDarkGlassColors[0],
                        DefaultDarkGlassColors[1],
                        DefaultDarkGlassColors[2]
                    )
                } else {
                    listOf(
                        DefaultLightGlassColors[0],
                        tintedTop ?: DefaultLightGlassColors[1],
                        DefaultLightGlassColors[2]
                    )
                },
                startY = 0f,
                endY = size.height
            )
        } else null

        val causticSheenBrush = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = (if (isDark) 0.14f else 0.34f) * spec),
                Color.Transparent
            ),
            startY = 0f,
            endY = (size.height * 0.42f).coerceAtLeast(1f)
        )

        val rimColors = if (isDark) {
            if (chromaticGlow) {
                listOf(
                    Color.White.copy(alpha = (0.62f * spec).coerceIn(0.18f, 0.92f)),
                    highlightStart.copy(alpha = (0.38f * spec).coerceIn(0.10f, 0.65f)),
                    Color(0xFF38BDF8).copy(alpha = 0.22f * spec),
                    Color(0x44000000)
                )
            } else {
                listOf(
                    Color.White.copy(alpha = (0.55f * spec).coerceIn(0.18f, 0.90f)),
                    highlightStart.copy(alpha = 0.25f * spec),
                    Color(0x44000000)
                )
            }
        } else {
            if (chromaticGlow) {
                listOf(
                    Color.White.copy(alpha = 0.96f),
                    highlightStart.copy(alpha = (0.52f * spec).coerceIn(0.18f, 0.85f)),
                    (tintColor ?: Color(0xFF38BDF8)).copy(alpha = 0.24f * spec),
                    Color(0x22000000)
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.95f),
                    highlightStart.copy(alpha = 0.40f * spec),
                    Color(0x22000000)
                )
            }
        }

        val rimBrush = Brush.linearGradient(
            colors = rimColors,
            start = Offset.Zero,
            end = Offset(size.width, size.height)
        )
        val borderStroke = Stroke(width = strokePx)

        onDrawBehind {
            if (surfaceColor != null) {
                drawOutline(outline = outline, color = surfaceColor)
            } else if (bgBrush != null) {
                drawOutline(outline = outline, brush = bgBrush)
            }
            drawOutline(outline = outline, brush = causticSheenBrush)
            drawOutline(outline = outline, brush = rimBrush, style = borderStroke)
        }
    }

/**
 * Authentic iOS / Telegram Original Liquid Glass Modifier:
 * - High-vibrancy frosted acrylic surface gradient + upper optical caustic sheen
 * - Dual specular rim refraction border (lit from top-left) with optional chromatic prism edge
 * - Zero GPU lag, dynamic drawWithCache brushes, hardware layer clipping via graphicsLayer
 */
@Composable
fun Modifier.liquidGlass(
    shape: Shape = RoundedCornerShape(24.dp),
    surfaceColor: Color? = null,
    highlightStart: Color = DefaultHighlightStart,
    @Suppress("UNUSED_PARAMETER") highlightEnd: Color = DefaultHighlightEnd,
    borderWidth: Dp = 1.2.dp,
    @Suppress("UNUSED_PARAMETER") elevation: Dp = 0.dp,
    @Suppress("UNUSED_PARAMETER") showSpecularGleam: Boolean = true,
    specularIntensity: Float = 0.70f,
    chromaticGlow: Boolean = true,
    tintColor: Color? = null
): Modifier {
    val isDark = androidx.compose.foundation.isSystemInDarkTheme()
    return this.liquidGlassCached(
        isDark = isDark,
        shape = shape,
        surfaceColor = surfaceColor,
        highlightStart = highlightStart,
        borderWidth = borderWidth,
        specularIntensity = specularIntensity,
        chromaticGlow = chromaticGlow,
        tintColor = tintColor
    )
}

@Composable
fun LiquidGlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = Color(0xFF10B981)
) {
    val haptics = LocalHapticFeedback.current
    val isDark = androidx.compose.foundation.isSystemInDarkTheme()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMedium),
        label = "liquidGlassButtonScale"
    )

    val innerSheen = remember(accentColor) {
        Brush.horizontalGradient(
            colors = listOf(
                accentColor.copy(alpha = 0.38f),
                Color.White.copy(alpha = 0.16f),
                accentColor.copy(alpha = 0.28f)
            )
        )
    }
    val highlightStart = remember(accentColor) { accentColor.copy(alpha = 0.60f) }

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .liquidGlassCached(
                isDark = isDark,
                shape = DefaultPillShape,
                highlightStart = highlightStart,
                borderWidth = 1.2.dp
            )
            .background(innerSheen)
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 13.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
    }
}

data class LedgerEntry(
    val id: String,
    val title: String,
    val amountText: String
)

@Composable
fun SmoothLedgerList(
    items: List<LedgerEntry>,
    modifier: Modifier = Modifier,
    rowContent: @Composable (LedgerEntry) -> Unit
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(
            items = items,
            key = { it.id },
            contentType = { "ledger_row" }
        ) { entry ->
            rowContent(entry)
        }
    }
}

/**
 * Apple iOS UIScrollView-style silky deceleration fling physics (with optional Mass 32x ultra glide).
 */
@Composable
fun rememberIosFlingBehavior(
    pcSnappy: Boolean = false,
    mass32x: Boolean = false,
    telegramUltra: Boolean = false
): FlingBehavior {
    val decaySpec = remember(pcSnappy, mass32x, telegramUltra) {
        val friction = when {
            telegramUltra -> 0.34f
            pcSnappy && mass32x -> 0.40f
            pcSnappy || mass32x -> 0.44f
            else -> 0.54f
        }
        exponentialDecay<Float>(frictionMultiplier = friction)
    }
    return remember(decaySpec) {
        object : FlingBehavior {
            override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
                if (abs(initialVelocity) <= 1f) return initialVelocity
                var velocityLeft = initialVelocity
                var lastValue = 0f
                AnimationState(
                    initialValue = 0f,
                    initialVelocity = initialVelocity
                ).animateDecay(decaySpec) {
                    val delta = value - lastValue
                    val consumed = scrollBy(delta)
                    lastValue = value
                    velocityLeft = velocity
                    if (abs(delta - consumed) > 0.5f) {
                        cancelAnimation()
                    }
                }
                return velocityLeft
            }
        }
    }
}

/**
 * Zero-allocation ultra-smooth iOS Elastic Rubber-Band Overscroll:
 * Uses direct float state during active touch drags (0 coroutine spawns per frame!)
 * and springs smoothly back to rest on finger release.
 */
fun Modifier.iosElasticRubberBand(
    enabled: Boolean = true,
    mass32x: Boolean = false,
    pcSnappy: Boolean = false
): Modifier {
    if (!enabled) return this
    return composed {
        val density = LocalDensity.current
        val ultraSmooth = mass32x || pcSnappy
        val maxPullPx = remember(density, ultraSmooth) {
            with(density) { (if (ultraSmooth) 96.dp else 86.dp).toPx() }
        }
        val dragOffsetY = remember { mutableFloatStateOf(0f) }
        val springAnim = remember { Animatable(0f) }

        val connection = remember(maxPullPx, ultraSmooth, pcSnappy) {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    val current = dragOffsetY.floatValue
                    if (source == NestedScrollSource.UserInput && current != 0f) {
                        if ((current > 0f && available.y < 0f) || (current < 0f && available.y > 0f)) {
                            val next = current + available.y * 0.74f
                            val clamped = if ((current > 0f && next <= 0f) || (current < 0f && next >= 0f)) 0f else next
                            val consumedY = (clamped - current) / 0.74f
                            dragOffsetY.floatValue = clamped
                            return Offset(0f, consumedY)
                        }
                    }
                    return Offset.Zero
                }

                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource
                ): Offset {
                    if (source == NestedScrollSource.UserInput && abs(available.y) > 0.5f) {
                        val current = dragOffsetY.floatValue
                        val resistance = (if (ultraSmooth) 0.42f else 0.38f) / (1f + abs(current) / (maxPullPx * 0.75f))
                        dragOffsetY.floatValue = (current + available.y * resistance).coerceIn(-maxPullPx, maxPullPx)
                        return Offset(0f, available.y)
                    }
                    return Offset.Zero
                }

                override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                    val startValue = dragOffsetY.floatValue
                    if (abs(startValue) > 0.5f) {
                        springAnim.snapTo(startValue)
                        springAnim.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(
                                dampingRatio = if (ultraSmooth) 0.76f else 0.78f,
                                stiffness = when {
                                    pcSnappy -> 460f
                                    mass32x -> 420f
                                    else -> 440f
                                }
                            )
                        ) {
                            dragOffsetY.floatValue = value
                        }
                    } else if (startValue != 0f) {
                        dragOffsetY.floatValue = 0f
                    }
                    return Velocity.Zero
                }
            }
        }

        this
            .nestedScroll(connection)
            .graphicsLayer {
                val pull = dragOffsetY.floatValue
                translationY = pull
                if (abs(pull) > 0.5f) {
                    val stretchFraction = (abs(pull) / maxPullPx).coerceIn(0f, 1f)
                    transformOrigin = TransformOrigin(0.5f, if (pull >= 0f) 0f else 1f)
                    scaleY = 1f + stretchFraction * (if (ultraSmooth) 0.028f else 0.024f)
                } else {
                    scaleY = 1f
                }
            }
    }
}

