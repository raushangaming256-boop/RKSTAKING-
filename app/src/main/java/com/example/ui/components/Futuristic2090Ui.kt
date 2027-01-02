package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.viewmodel.KhataSummary
import kotlin.math.abs

// Sleek angular futuristic geometry tokens
val CyberCardShape = CutCornerShape(topStart = 14.dp, bottomEnd = 14.dp, topEnd = 4.dp, bottomStart = 4.dp)
val CyberHeroShape = CutCornerShape(topStart = 18.dp, bottomEnd = 18.dp, topEnd = 6.dp, bottomStart = 6.dp)
val CyberPillShape = CutCornerShape(topStart = 11.dp, bottomEnd = 11.dp, topEnd = 3.dp, bottomStart = 3.dp)
val CyberAvatarShape = CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp, topEnd = 3.dp, bottomStart = 3.dp)
val CyberBadgeShape = CutCornerShape(topStart = 6.dp, bottomEnd = 6.dp, topEnd = 2.dp, bottomStart = 2.dp)
val CyberDockShape = CutCornerShape(topStart = 20.dp, bottomEnd = 20.dp, topEnd = 6.dp, bottomStart = 6.dp)

// Year 2090 Color Tokens
object Cyber2090Colors {
    fun canvas(isDark: Boolean) = if (isDark) Color(0xFF030712) else Color(0xFFEEF3FA)
    fun surface(isDark: Boolean) = if (isDark) Color(0xFF0A1120) else Color(0xFFFFFFFF)
    fun surfaceElevated(isDark: Boolean) = if (isDark) Color(0xFF0F1A2E) else Color(0xFFF6F9FE)
    fun primary(isDark: Boolean) = if (isDark) Color(0xFF00F0FF) else Color(0xFF0066FF)
    fun secondary(isDark: Boolean) = if (isDark) Color(0xFF7C3AED) else Color(0xFF5B21B6)
    fun due(isDark: Boolean) = if (isDark) Color(0xFF00FFAA) else Color(0xFF009966)
    fun advance(isDark: Boolean) = if (isDark) Color(0xFFFF3366) else Color(0xFFE01E5A)
    fun textPrimary(isDark: Boolean) = if (isDark) Color(0xFFF0F9FF) else Color(0xFF061124)
    fun textMuted(isDark: Boolean) = if (isDark) Color(0xFF6B85A3) else Color(0xFF4F6685)
    fun border(isDark: Boolean) = if (isDark) Color(0x2E00F0FF) else Color(0x2E0066FF)
    fun borderSubtle(isDark: Boolean) = if (isDark) Color(0x1C38BDF8) else Color(0x1F0284C7)
    fun barSurface(isDark: Boolean) = if (isDark) Color(0xEB070D1A) else Color(0xF2FFFFFF)
}

val CyberMonoAmountStyle = TextStyle(
    fontFamily = JetBrainsMonoFontFamily,
    fontFeatureSettings = "tnum"
)

/**
 * GPU-cached 2090 atmospheric HUD canvas backdrop:
 * Brushes, radial glows, and the entire precision grid Path are cached once per size/theme
 * so scrolling frames allocate zero objects and execute in minimal draw calls.
 */
fun Modifier.cyberHudBackdrop(isDark: Boolean): Modifier = this.drawWithCache {
    val w = size.width
    val h = size.height

    val baseBrush = if (isDark) {
        Brush.verticalGradient(
            0f to Color(0xFF050B18),
            0.35f to Color(0xFF030712),
            1f to Color(0xFF02040A)
        )
    } else {
        Brush.verticalGradient(
            0f to Color(0xFFE6EFFB),
            0.4f to Color(0xFFEEF3FA),
            1f to Color(0xFFEBF0F7)
        )
    }

    val cyanCenter = Offset(w * 0.88f, h * 0.06f)
    val cyanRadius = w * 0.72f
    val cyanGlow = Brush.radialGradient(
        colors = listOf(
            Cyber2090Colors.primary(isDark).copy(alpha = if (isDark) 0.14f else 0.10f),
            Color.Transparent
        ),
        center = cyanCenter,
        radius = cyanRadius
    )

    val violetCenter = Offset(w * 0.12f, h * 0.90f)
    val violetRadius = w * 0.65f
    val violetGlow = Brush.radialGradient(
        colors = listOf(
            Cyber2090Colors.secondary(isDark).copy(alpha = if (isDark) 0.10f else 0.06f),
            Color.Transparent
        ),
        center = violetCenter,
        radius = violetRadius
    )

    val stepPx = 44.dp.toPx()
    val gridColor = if (isDark) Color(0xFF00F0FF).copy(alpha = 0.032f) else Color(0xFF0066FF).copy(alpha = 0.042f)
    val gridStroke = Stroke(width = 0.6.dp.toPx())
    val gridPath = Path().apply {
        var x = stepPx
        while (x < w) {
            moveTo(x, 0f)
            lineTo(x, h)
            x += stepPx
        }
        var y = stepPx
        while (y < h) {
            moveTo(0f, y)
            lineTo(w, y)
            y += stepPx
        }
    }

    onDrawBehind {
        drawRect(brush = baseBrush)
        drawCircle(brush = cyanGlow, center = cyanCenter, radius = cyanRadius)
        drawCircle(brush = violetGlow, center = violetCenter, radius = violetRadius)
        drawPath(path = gridPath, color = gridColor, style = gridStroke)
    }
}

/**
 * Crisp GPU-cached L-shaped targeting corner brackets for Year 2090 HUD panels.
 */
fun Modifier.hudCornerBrackets(
    color: Color,
    cornerLength: Dp = 12.dp,
    strokeWidth: Dp = 1.6.dp
): Modifier = this.drawWithCache {
    val len = cornerLength.toPx()
    val sw = strokeWidth.toPx()
    val w = size.width
    val h = size.height
    val bracketPath = Path().apply {
        // Top-right L
        moveTo(w - len, 0f)
        lineTo(w, 0f)
        lineTo(w, len)
        // Bottom-left L
        moveTo(0f, h - len)
        lineTo(0f, h)
        lineTo(len, h)
    }
    val stroke = Stroke(width = sw, cap = StrokeCap.Square)

    onDrawBehind {
        drawPath(path = bracketPath, color = color, style = stroke)
    }
}

/**
 * Year 2090 Holographic Telemetry Summary Card at the top of the dashboard.
 */
@Composable
fun CyberHeroSummaryCard(
    khataSummary: KhataSummary,
    isDark: Boolean,
    animationsEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = Cyber2090Colors.primary(isDark)
    val dueColor = Cyber2090Colors.due(isDark)
    val advColor = Cyber2090Colors.advance(isDark)
    val textPrimary = Cyber2090Colors.textPrimary(isDark)
    val textMuted = Cyber2090Colors.textMuted(isDark)

    val netBal = khataSummary.totalDue - khataSummary.totalAdvance
    val isNetDue = netBal >= 0
    val netColor = if (isNetDue) dueColor else advColor
    val totalVolume = (khataSummary.totalDue + khataSummary.totalAdvance).coerceAtLeast(1.0)
    val dueRatio = (khataSummary.totalDue / totalVolume).toFloat().coerceIn(0f, 1f)

    val pulseAlpha = if (animationsEnabled) {
        val infinite = rememberInfiniteTransition(label = "hudPulse")
        val a by infinite.animateFloat(
            initialValue = 0.45f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(1400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "hudPulseAlpha"
        )
        a
    } else 1f

    val cardBrush = remember(isDark) {
        if (isDark) {
            Brush.linearGradient(
                listOf(
                    Color(0xFF0B162C),
                    Color(0xFF071021),
                    Color(0xFF0E1630)
                )
            )
        } else {
            Brush.linearGradient(
                listOf(
                    Color(0xFFFFFFFF),
                    Color(0xFFF3F8FF),
                    Color(0xFFEAF3FF)
                )
            )
        }
    }

    val borderBrush = remember(isDark) {
        Brush.linearGradient(
            listOf(
                primary.copy(alpha = if (isDark) 0.58f else 0.42f),
                Cyber2090Colors.secondary(isDark).copy(alpha = if (isDark) 0.30f else 0.20f),
                primary.copy(alpha = if (isDark) 0.48f else 0.34f)
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .clip(CyberHeroShape)
            .background(cardBrush)
            .border(1.dp, borderBrush, CyberHeroShape)
            .hudCornerBrackets(color = primary, cornerLength = 14.dp, strokeWidth = 1.8.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("cyber_2090_hero_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Top Telemetry Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .background(primary.copy(alpha = pulseAlpha), CircleShape)
                    )
                    Text(
                        text = "NET LEDGER",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                        color = primary
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .background(netColor.copy(alpha = if (isDark) 0.14f else 0.10f), CyberBadgeShape)
                        .border(0.75.dp, netColor.copy(alpha = 0.45f), CyberBadgeShape)
                        .padding(horizontal = 8.dp, vertical = 2.5.dp)
                ) {
                    Text(
                        text = if (isNetDue) "DUE • लेना है" else "ADV • देना है",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = netColor
                    )
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = "Open full summary",
                        tint = netColor,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }

            // Net Balance Hero Readout
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "₹${formatAmount(abs(netBal))}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-1.0).sp,
                        style = CyberMonoAmountStyle,
                        color = textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = "${khataSummary.dueCustomerCount + khataSummary.advanceCustomerCount} Active Accounts • Tap for analytics",
                        fontFamily = SpaceGroteskFontFamily,
                        fontSize = 11.5.sp,
                        color = textMuted
                    )
                }
            }

            // Quantum Ratio Telemetry Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CyberBadgeShape)
                    .background(if (isDark) Color(0xFF162238) else Color(0xFFDDE7F4))
                    .drawBehind {
                        val dueW = size.width * dueRatio
                        if (dueW > 0f) {
                            drawRect(color = dueColor, size = Size(dueW, size.height))
                        }
                        if (size.width - dueW > 0f && khataSummary.totalAdvance > 0.0) {
                            drawRect(
                                color = advColor,
                                topLeft = Offset(dueW, 0f),
                                size = Size(size.width - dueW, size.height)
                            )
                        }
                    }
            )

            // Dual Telemetry Pods (DUE / ADVANCE)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // DUE Pod
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .background(dueColor.copy(alpha = if (isDark) 0.10f else 0.08f), CyberPillShape)
                        .border(0.8.dp, dueColor.copy(alpha = 0.35f), CyberPillShape)
                        .padding(horizontal = 11.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ArrowDownward,
                            contentDescription = null,
                            tint = dueColor,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "लेना है • ${khataSummary.dueCustomerCount}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = dueColor
                        )
                    }
                    Text(
                        text = "₹${formatAmount(khataSummary.totalDue)}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        style = CyberMonoAmountStyle,
                        color = textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // ADVANCE Pod
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .background(advColor.copy(alpha = if (isDark) 0.10f else 0.08f), CyberPillShape)
                        .border(0.8.dp, advColor.copy(alpha = 0.35f), CyberPillShape)
                        .padding(horizontal = 11.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ArrowUpward,
                            contentDescription = null,
                            tint = advColor,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "देना है • ${khataSummary.advanceCustomerCount}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = advColor
                        )
                    }
                    Text(
                        text = "₹${formatAmount(khataSummary.totalAdvance)}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        style = CyberMonoAmountStyle,
                        color = textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Compact, equal-width chamfered 2090 action tile for single-row customer actions
 * (Auto SMS, AI, WA, Card, SMS) with >= 54.dp touch target height.
 */
@Composable
fun CyberQuickActionBox(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accentColor: Color,
    isDark: Boolean,
    isHighlighted: Boolean = false,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = accentColor.copy(
        alpha = when {
            isHighlighted -> if (isDark) 0.22f else 0.16f
            else -> if (isDark) 0.11f else 0.08f
        }
    )
    val borderColor = accentColor.copy(
        alpha = if (isHighlighted) 0.72f else if (isDark) 0.40f else 0.28f
    )
    Box(
        modifier = modifier
            .height(54.dp)
            .clip(CyberPillShape)
            .background(bgColor, CyberPillShape)
            .border(if (isHighlighted) 1.2.dp else 0.9.dp, borderColor, CyberPillShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accentColor,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.3.sp,
                color = Cyber2090Colors.textPrimary(isDark),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
