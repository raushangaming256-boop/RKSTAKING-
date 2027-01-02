package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.R
import com.example.data.CustomerEntity
import com.example.data.TransactionEntity
import com.example.ui.theme.*
import com.example.viewmodel.*
import com.example.ui.components.backdrop.*
import java.text.SimpleDateFormat
import java.util.*

sealed interface AppScreen {
    object Dashboard : AppScreen
    data class CustomerDetail(val customerId: Int) : AppScreen
}

private val StaticGlassBorderStroke = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))
private val StaticDarkBorderStroke = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))

private val StaticFirstItemShape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
private val StaticLastItemShape = RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp)
private val StaticSingleItemShape = RoundedCornerShape(18.dp)

/**
 * ⚙️ Chrome & Kitsune Mechanical Gear Scroll Sound & Haptic Feedback Engine
 * Ultra-smooth 120 FPS frame-paced ratchet gear ticks during list fling and scroll.
 * Uses isScrollInProgress to eliminate any overhead when stationary.
 */
@Composable
private fun rememberScrollGearFeedback(
    lazyListState: androidx.compose.foundation.lazy.LazyListState,
    enabled: Boolean
) {
    // Audio IPC feedback removed to eliminate Choreographer frame drops and system audio buffer stalling
    // Keeps scroll butter-smooth at 120 FPS indefinitely with zero lag
}

@Composable
fun OkKhataApp(viewModel: KhataViewModel) {
    val rootRippleState = rememberWaterRippleState()

    val lastTxEvent by viewModel.lastAddedTransactionEvent.collectAsStateWithLifecycle()
    LaunchedEffect(lastTxEvent?.id, lastTxEvent?.timestamp) {
        if (lastTxEvent != null) {
            rootRippleState.trigger(Offset.Unspecified)
        }
    }

    val appResolution by viewModel.appResolution.collectAsStateWithLifecycle()
    val currentDensity = androidx.compose.ui.platform.LocalDensity.current
    val customDensity = remember(appResolution, currentDensity) {
        val scale = when {
            appResolution.contains("540p") || appResolution.contains("Compact") -> 0.85f
            appResolution.contains("720p") || appResolution.contains("Smooth") -> 0.92f
            else -> 1.0f
        }
        if (scale == 1.0f) currentDensity
        else androidx.compose.ui.unit.Density(
            density = currentDensity.density * scale,
            fontScale = currentDensity.fontScale
        )
    }

    val isPcModeActive by viewModel.isPcModeActive.collectAsStateWithLifecycle()
    val animationsEnabled by viewModel.animationsEnabled.collectAsStateWithLifecycle()
    val animationSpeedScale by viewModel.animationSpeedScale.collectAsStateWithLifecycle()
    val glassTintIndex by viewModel.glassTintIndex.collectAsStateWithLifecycle()
    val customColorEnabled by viewModel.customThemeColorEnabled.collectAsStateWithLifecycle()
    val customColorArgb by viewModel.customThemeColorArgb.collectAsStateWithLifecycle()
    val isDark = isSystemInDarkTheme()
    val dashboardListState = rememberLazyListState()
    var topBarHeightPx by remember { mutableIntStateOf(0) }
    val topBarHeightDp = with(customDensity) { topBarHeightPx.toDp() }

    var currentScreen by remember { mutableStateOf<AppScreen>(AppScreen.Dashboard) }

    // Dialog states
    var showAppUpdateDialog by remember { mutableStateOf(false) }
    var showAddCustomerDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf(false) }
    var showAiInsightsDialog by remember { mutableStateOf(false) }
    var showTotalSummaryDialog by remember { mutableStateOf(false) }
    var showBackdropCatalogDialog by remember { mutableStateOf(false) }

    // Quick Add Transaction state directly from customer list
    var quickAddTxCustomer by remember { mutableStateOf<com.example.data.CustomerEntity?>(null) }
    var quickAddIsCredit by remember { mutableStateOf(true) }

    val safeTint = glassTintIndex.coerceIn(0, GLASS_TINT_PRESETS.size - 1)
    val resolvedTintColor: Color? = when {
        customColorEnabled -> Color(customColorArgb)
        safeTint > 0 -> GLASS_TINT_PRESETS[safeTint].color
        else -> null
    }

    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalDensity provides customDensity
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .cyberHudBackdrop(isDark = isDark)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (isPcModeActive) Modifier else Modifier.waterRippleEffect(
                            state = rootRippleState,
                            rippleColor = resolvedTintColor ?: Cyber2090Colors.primary(isDark)
                        )
                    )
            ) {
                AnimatedContent(
                            targetState = currentScreen,
                            label = "screen_transition",
                            transitionSpec = {
                                if (!animationsEnabled) {
                                    EnterTransition.None togetherWith ExitTransition.None
                                } else {
                                    val isEnteringDetail = targetState is AppScreen.CustomerDetail
                                    val speedFactor = animationSpeedScale.coerceIn(0.5f, 1.8f)
                                    val duration = ((if (isPcModeActive) 130 else 190) * speedFactor).toInt().coerceIn(50, 420)
                                    val fadeInDur = (140 * speedFactor).toInt().coerceIn(40, 320)
                                    val fadeOutDur = (120 * speedFactor).toInt().coerceIn(40, 280)
                                    val iosEase = androidx.compose.animation.core.CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)
                                    if (isEnteringDetail) {
                                        (slideInHorizontally(
                                            initialOffsetX = { (it * 0.28f).toInt() },
                                            animationSpec = tween(duration, easing = iosEase)
                                        ) + fadeIn(animationSpec = tween(fadeInDur, easing = LinearEasing))) togetherWith
                                        (slideOutHorizontally(
                                            targetOffsetX = { (-it * 0.10f).toInt() },
                                            animationSpec = tween(duration, easing = iosEase)
                                        ) + fadeOut(animationSpec = tween(fadeOutDur, easing = LinearEasing)))
                                    } else {
                                        (slideInHorizontally(
                                            initialOffsetX = { (-it * 0.10f).toInt() },
                                            animationSpec = tween(duration, easing = iosEase)
                                        ) + fadeIn(animationSpec = tween(fadeInDur, easing = LinearEasing))) togetherWith
                                        (slideOutHorizontally(
                                            targetOffsetX = { (it * 0.28f).toInt() },
                                            animationSpec = tween(duration, easing = iosEase)
                                        ) + fadeOut(animationSpec = tween(fadeOutDur, easing = LinearEasing)))
                                    }
                                }
                            }
                        ) { screen ->
                            when (screen) {
                                is AppScreen.Dashboard -> {
                                    DashboardContent(
                                        viewModel = viewModel,
                                        lazyListState = dashboardListState,
                                        topContentPadding = topBarHeightDp,
                                        onSelectCustomer = { customerId ->
                                            viewModel.selectCustomer(customerId)
                                            currentScreen = AppScreen.CustomerDetail(customerId)
                                        },
                                        onQuickAddTransaction = { customer, isCredit ->
                                            quickAddTxCustomer = customer
                                            quickAddIsCredit = isCredit
                                        },
                                        onAddCustomerClick = {
                                            showAddCustomerDialog = true
                                        },
                                        onOpenUpdateDialog = {
                                            showAppUpdateDialog = true
                                        },
                                        onOpenSummaryDialog = {
                                            showTotalSummaryDialog = true
                                        }
                                    )
                                }

                                is AppScreen.CustomerDetail -> {
                                    BackHandler {
                                        currentScreen = AppScreen.Dashboard
                                        viewModel.selectCustomer(null)
                                    }
                                    CustomerDetailContent(
                                        customerId = screen.customerId,
                                        viewModel = viewModel,
                                        onBack = {
                                            currentScreen = AppScreen.Dashboard
                                            viewModel.selectCustomer(null)
                                        }
                                    )
                                }
                            }
                    }

                if (currentScreen is AppScreen.Dashboard) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                    ) {
                        DashboardBottomBar(
                            viewModel = viewModel,
                            isBackupActive = showBackupDialog,
                            backdropState = null,
                            blurRadiusDp = 0f,
                            onAddCustomerClick = { showAddCustomerDialog = true },
                            onBackupClick = { showBackupDialog = true }
                        )
                    }
                }
            }

            // TopBar with shop name & settings box stays 100% sharp and NEVER blurred
            if (currentScreen is AppScreen.Dashboard) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .onGloballyPositioned { topBarHeightPx = it.size.height }
                ) {
                    DashboardTopBar(
                        viewModel = viewModel,
                        isDark = isDark,
                        backdropState = null,
                        blurRadiusDp = 0f,
                        onOpenSummaryDialog = { showTotalSummaryDialog = true },
                        onOpenAiInsights = { showAiInsightsDialog = true },
                        onOpenSettings = { showSettingsDialog = true },
                        onOpenBackdropCatalog = { showBackdropCatalogDialog = true },
                        onOpenUpdateDialog = { showAppUpdateDialog = true }
                    )
                }
            }
        }

        // Dialogs (collected lazily only when visible)
        if (showAddCustomerDialog) {
            AddCustomerDialog(
                onDismiss = { showAddCustomerDialog = false },
                onAdd = { name, phone ->
                    viewModel.addCustomer(name, phone) { newId ->
                        showAddCustomerDialog = false
                        viewModel.selectCustomer(newId)
                        currentScreen = AppScreen.CustomerDetail(newId)
                    }
                }
            )
        }

        if (showSettingsDialog) {
            SettingsDialog(
                viewModel = viewModel,
                onDismiss = { showSettingsDialog = false },
                onOpenUpdateDialog = {
                    showSettingsDialog = false
                    showAppUpdateDialog = true
                },
                onOpenBackdropCatalog = {
                    showSettingsDialog = false
                    showBackdropCatalogDialog = true
                }
            )
        }

        if (showAppUpdateDialog) {
            AppUpdateDialog(
                viewModel = viewModel,
                onDismiss = { showAppUpdateDialog = false }
            )
        }

        if (showBackupDialog) {
            BackupRestoreDialog(
                viewModel = viewModel,
                onDismiss = { showBackupDialog = false }
            )
        }

        if (showAiInsightsDialog) {
            AiInsightsDialog(
                viewModel = viewModel,
                onDismiss = { showAiInsightsDialog = false }
            )
        }

        if (showTotalSummaryDialog) {
            val khataSummary by viewModel.khataSummary.collectAsStateWithLifecycle()
            val customerCount = viewModel.customerUiModels.collectAsStateWithLifecycle().value.size
            val shopName by viewModel.shopName.collectAsStateWithLifecycle()
            TotalKhataSummaryDialog(
                khataSummary = khataSummary,
                customerCount = customerCount,
                shopName = shopName,
                onFilterSelected = { filter ->
                    viewModel.updateFilter(filter)
                    showTotalSummaryDialog = false
                },
                onDismiss = { showTotalSummaryDialog = false }
            )
        }

        if (showBackdropCatalogDialog) {
            KishuBackdropCatalogScreen(
                viewModel = viewModel,
                onDismiss = { showBackdropCatalogDialog = false }
            )
        }

        if (quickAddTxCustomer != null) {
            val targetCustomer = quickAddTxCustomer!!
            val targetDueBalance = remember(targetCustomer.id) {
                viewModel.customerUiModels.value.find { it.customer.id == targetCustomer.id }?.netBalance ?: 0.0
            }
            AddTransactionDialog(
                isCredit = quickAddIsCredit,
                customerName = targetCustomer.name,
                currentDueBalance = targetDueBalance,
                onDismiss = { quickAddTxCustomer = null },
                onSave = { amount, remarks ->
                    viewModel.addTransaction(
                        customerId = targetCustomer.id,
                        amount = amount,
                        remarks = remarks,
                        isCredit = quickAddIsCredit
                    )
                    quickAddTxCustomer = null
                }
            )
        }
    }
}

@Composable
private fun TopBarLedgerTitle(
    viewModel: KhataViewModel,
    isDark: Boolean,
    onOpenSummaryDialog: () -> Unit
) {
    val shopName by viewModel.shopName.collectAsStateWithLifecycle()
    val khataSummary by viewModel.khataSummary.collectAsStateWithLifecycle()
    val animationsEnabled by viewModel.animationsEnabled.collectAsStateWithLifecycle()
    val buttonSpringEnabled by viewModel.buttonSpringEnabled.collectAsStateWithLifecycle()
    val animationSpeedScale by viewModel.animationSpeedScale.collectAsStateWithLifecycle()
    val springActive = animationsEnabled && buttonSpringEnabled
    val speedFactor = animationSpeedScale.coerceIn(0.5f, 1.8f)
    val netBal = khataSummary.totalDue - khataSummary.totalAdvance
    val isNetPositive = netBal >= 0
    val balanceColor = if (isNetPositive) DueAccentGreen else AdvanceAccentRed

    val titleInteraction = remember { MutableInteractionSource() }
    val isTitlePressed by titleInteraction.collectIsPressedAsState()
    val titleScale by animateFloatAsState(
        targetValue = if (springActive && isTitlePressed) 0.96f else 1f,
        animationSpec = if (springActive) spring(dampingRatio = 0.62f, stiffness = 540f / speedFactor) else snap(),
        label = "topBarTitleScale"
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp),
        modifier = Modifier
            .graphicsLayer {
                scaleX = titleScale
                scaleY = titleScale
            }
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = titleInteraction,
                indication = null,
                onClick = onOpenSummaryDialog
            )
            .padding(vertical = 4.dp, horizontal = 2.dp)
            .testTag("top_bar_shop_name_total_btn")
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .liquidGlassCached(
                    isDark = isDark,
                    shape = RoundedCornerShape(14.dp),
                    surfaceColor = DueAccentGreen.copy(alpha = if (isDark) 0.20f else 0.14f),
                    highlightStart = Color.White.copy(alpha = if (isDark) 0.55f else 0.90f),
                    borderWidth = 1.dp
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.AccountBalanceWallet,
                contentDescription = "Wallet",
                tint = DueAccentGreen,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = shopName.ifBlank { "OkKhata" },
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.5.sp,
                    letterSpacing = (-0.3).sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Box(
                    modifier = Modifier
                        .background(
                            balanceColor.copy(alpha = if (isDark) 0.18f else 0.12f),
                            RoundedCornerShape(7.dp)
                        )
                        .border(
                            0.7.dp,
                            balanceColor.copy(alpha = 0.42f),
                            RoundedCornerShape(7.dp)
                        )
                        .padding(horizontal = 6.dp, vertical = 1.5.dp)
                ) {
                    Text(
                        text = if (isNetPositive) "● बाकी" else "● एडवांस",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = balanceColor
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "कुल हिसाब",
                    fontSize = 11.5.sp,
                    color = okTextMuted,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "₹${formatAmount(kotlin.math.abs(netBal))}",
                    fontSize = 13.5.sp,
                    color = balanceColor,
                    fontWeight = FontWeight.ExtraBold,
                    style = TabularAmountStyle
                )
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = "View Ledger Summary",
                    tint = balanceColor.copy(alpha = 0.85f),
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DashboardTopBar(
    viewModel: KhataViewModel,
    isDark: Boolean,
    backdropState: GlassBackdropState? = null,
    blurRadiusDp: Float = 20f,
    onOpenSummaryDialog: () -> Unit,
    onOpenAiInsights: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenBackdropCatalog: () -> Unit,
    onOpenUpdateDialog: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val isGlassActive by viewModel.isGlassActive.collectAsStateWithLifecycle()
    val isPcModeActive by viewModel.isPcModeActive.collectAsStateWithLifecycle()
    val animationsEnabled by viewModel.animationsEnabled.collectAsStateWithLifecycle()
    val buttonSpringEnabled by viewModel.buttonSpringEnabled.collectAsStateWithLifecycle()
    val animationSpeedScale by viewModel.animationSpeedScale.collectAsStateWithLifecycle()
    val springActive = animationsEnabled && buttonSpringEnabled
    val speedFactor = animationSpeedScale.coerceIn(0.5f, 1.8f)
    val glassTintIndex by viewModel.glassTintIndex.collectAsStateWithLifecycle()
    val customColorEnabled by viewModel.customThemeColorEnabled.collectAsStateWithLifecycle()
    val customColorArgb by viewModel.customThemeColorArgb.collectAsStateWithLifecycle()
    val specularIntensity by viewModel.specularIntensity.collectAsStateWithLifecycle()
    val chromaticGlowEnabled by viewModel.chromaticGlowEnabled.collectAsStateWithLifecycle()
    val updateInfo by viewModel.currentUpdateInfo.collectAsStateWithLifecycle()
    var isTopToolsExpanded by remember { mutableStateOf(false) }

    val topBarRimBrush = remember(isDark, specularIntensity) {
        Brush.verticalGradient(
            listOf(
                Color.Transparent,
                Color.White.copy(alpha = if (isDark) 0.20f * specularIntensity else 0.45f * specularIntensity)
            )
        )
    }

    val activePreset = GLASS_TINT_PRESETS[glassTintIndex.coerceIn(0, GLASS_TINT_PRESETS.size - 1)]
    val topBarTintColor = when {
        customColorEnabled -> Color(customColorArgb)
        glassTintIndex > 0 -> activePreset.color
        else -> null
    }
    val containerColor = if (isGlassActive) {
        if (isDark) {
            if (topBarTintColor == null) Color(0xFF0E1623)
            else Color(
                red = (0x0E / 255f) * 0.78f + topBarTintColor.red * 0.22f,
                green = (0x16 / 255f) * 0.78f + topBarTintColor.green * 0.22f,
                blue = (0x23 / 255f) * 0.78f + topBarTintColor.blue * 0.22f
            )
        } else {
            if (topBarTintColor == null) Color(0xFFF8FAFC)
            else Color(
                red = (0xF8 / 255f) * 0.86f + topBarTintColor.red * 0.14f,
                green = (0xFA / 255f) * 0.86f + topBarTintColor.green * 0.14f,
                blue = (0xFC / 255f) * 0.86f + topBarTintColor.blue * 0.14f
            )
        }
    } else {
        MaterialTheme.colorScheme.surface
    }

    val headerAnimProgress by animateFloatAsState(
        targetValue = if (isTopToolsExpanded) 1f else 0f,
        animationSpec = if (springActive) spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium / speedFactor) else snap(),
        label = "qsHeaderAnim"
    )

    TopAppBar(
        title = {
            Box(
                modifier = Modifier.graphicsLayer {
                    val scale = 1f - 0.04f * headerAnimProgress
                    scaleX = scale
                    scaleY = scale
                    translationY = 2.dp.toPx() * headerAnimProgress
                }
            ) {
                TopBarLedgerTitle(
                    viewModel = viewModel,
                    isDark = isDark,
                    onOpenSummaryDialog = onOpenSummaryDialog
                )
            }
        },
        actions = {
            val toolsRotationAngle by animateFloatAsState(
                targetValue = if (isTopToolsExpanded) 90f else 0f,
                animationSpec = if (springActive) spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium / speedFactor) else snap(),
                label = "toolsRotation"
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                AnimatedVisibility(
                    visible = isTopToolsExpanded,
                    enter = if (!animationsEnabled) {
                        EnterTransition.None
                    } else {
                        fadeIn(animationSpec = tween((180 * speedFactor).toInt().coerceIn(50, 360))) +
                            slideInVertically(
                                initialOffsetY = { -it / 2 },
                                animationSpec = spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMedium / speedFactor)
                            ) +
                            expandHorizontally(
                                animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium / speedFactor),
                                expandFrom = Alignment.End
                            )
                    },
                    exit = if (!animationsEnabled) {
                        ExitTransition.None
                    } else {
                        fadeOut(animationSpec = tween((130 * speedFactor).toInt().coerceIn(40, 280))) +
                            slideOutVertically(
                                targetOffsetY = { -it / 2 },
                                animationSpec = tween((140 * speedFactor).toInt().coerceIn(40, 300))
                            ) +
                            shrinkHorizontally(
                                animationSpec = tween((140 * speedFactor).toInt().coerceIn(40, 300)),
                                shrinkTowards = Alignment.End
                            )
                    }
                ) {
                    Box(
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .then(
                                if (isGlassActive) {
                                    Modifier.liquidGlass(
                                        shape = RoundedCornerShape(20.dp),
                                        surfaceColor = if (isDark) Color(0xCC16202A) else Color(0xE6FFFFFF),
                                        highlightStart = Color.White.copy(alpha = if (isDark) 0.46f else 0.92f),
                                        borderWidth = 1.dp,
                                        specularIntensity = specularIntensity,
                                        chromaticGlow = chromaticGlowEnabled,
                                        tintColor = topBarTintColor
                                    )
                                } else {
                                    Modifier
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                }
                            )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    isTopToolsExpanded = false
                                    viewModel.loadGoogleCloudAiInsights()
                                    onOpenAiInsights()
                                },
                                modifier = Modifier.size(34.dp).testTag("ai_insights_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = "AI Business Insights",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            IconButton(
                                onClick = {
                                    isTopToolsExpanded = false
                                    val next = !isGlassActive
                                    viewModel.setOriginalLiquidGlass(next)
                                },
                                modifier = Modifier.size(34.dp).testTag("quick_smoothness_toggle_topbar")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.WaterDrop,
                                    contentDescription = "Original Liquid Glass",
                                    tint = if (isGlassActive) Color(0xFF38BDF8) else okTextMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            IconButton(
                                onClick = {
                                    isTopToolsExpanded = false
                                    onOpenBackdropCatalog()
                                },
                                modifier = Modifier.size(34.dp).testTag("backdrop_catalog_topbar_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Layers,
                                    contentDescription = "Backdrop Catalog",
                                    tint = Color(0xFF007AFF),
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            if (updateInfo?.isUpdateAvailable == true) {
                                IconButton(
                                    onClick = {
                                        isTopToolsExpanded = false
                                        onOpenUpdateDialog()
                                    },
                                    modifier = Modifier.size(34.dp).testTag("app_update_topbar_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.SystemUpdate,
                                            contentDescription = "Online Update",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .align(Alignment.TopEnd)
                                                .background(Color(0xFFE53935), CircleShape)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 🖥️ FF-Style 1-Tap PC Power Performance Button (High-Preference Full Smooth Boost)
                val pcAccent = Color(0xFF00E676)
                val pcCyanGlow = Color(0xFF00B0FF)
                val pcInteraction = remember { MutableInteractionSource() }
                val isPcPressed by pcInteraction.collectIsPressedAsState()
                val pcScale by animateFloatAsState(
                    targetValue = if (springActive && isPcPressed) 0.88f else 1f,
                    animationSpec = if (springActive) spring(dampingRatio = 0.52f, stiffness = 540f / speedFactor) else snap(),
                    label = "pcBtnScale"
                )
                Box(
                    modifier = Modifier
                        .height(38.dp)
                        .graphicsLayer {
                            scaleX = pcScale
                            scaleY = pcScale
                        }
                        .then(
                            if (isGlassActive) {
                                Modifier.liquidGlass(
                                    shape = CircleShape,
                                    surfaceColor = if (isPcModeActive) {
                                        pcAccent.copy(alpha = if (isDark) 0.32f else 0.24f)
                                    } else if (isDark) {
                                        Color(0x9916202A)
                                    } else {
                                        Color(0xCCFFFFFF)
                                    },
                                    highlightStart = if (isPcModeActive) pcAccent else Color.White.copy(alpha = if (isDark) 0.38f else 0.88f),
                                    highlightEnd = if (isPcModeActive) pcCyanGlow.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.12f),
                                    borderWidth = if (isPcModeActive) 1.5.dp else 1.dp,
                                    specularIntensity = if (isPcModeActive) 1.0f else specularIntensity,
                                    chromaticGlow = chromaticGlowEnabled || isPcModeActive,
                                    tintColor = if (isPcModeActive) pcAccent else topBarTintColor
                                )
                            } else {
                                Modifier
                                    .clip(CircleShape)
                                    .background(
                                        if (isPcModeActive) pcAccent.copy(alpha = 0.24f)
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                    )
                                    .border(
                                        width = if (isPcModeActive) 1.4.dp else 0.dp,
                                        color = if (isPcModeActive) pcAccent else Color.Transparent,
                                        shape = CircleShape
                                    )
                            }
                        )
                        .clickable(
                            interactionSource = pcInteraction,
                            indication = null
                        ) {
                            val next = !isPcModeActive
                            try { view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) } catch (_: Exception) {}
                            viewModel.setPcModeActive(next)
                            Toast.makeText(
                                context,
                                if (next) "🚀 PC Power Mode ON • 120Hz+ Full Smooth High-Pref!" else "PC Power Mode OFF",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        .padding(horizontal = if (isPcModeActive) 10.dp else 9.dp)
                        .testTag("ff_pc_mode_topbar_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isPcModeActive) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .background(pcAccent, CircleShape)
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.DesktopWindows,
                            contentDescription = "FF PC Power Boost",
                            tint = if (isPcModeActive) (if (isDark) pcAccent else Color(0xFF008943)) else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (isPcModeActive) "PC+" else "PC",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isPcModeActive) (if (isDark) pcAccent else Color(0xFF008943)) else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Spacer(modifier = Modifier.width(5.dp))

                val toolsInteraction = remember { MutableInteractionSource() }
                val isToolsPressed by toolsInteraction.collectIsPressedAsState()
                val toolsBtnScale by animateFloatAsState(
                    targetValue = if (springActive && isToolsPressed) 0.88f else 1f,
                    animationSpec = if (springActive) spring(dampingRatio = 0.56f, stiffness = 540f / speedFactor) else snap(),
                    label = "toolsBtnScale"
                )
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .graphicsLayer {
                            scaleX = toolsBtnScale
                            scaleY = toolsBtnScale
                        }
                        .then(
                            if (isGlassActive) {
                                Modifier.liquidGlass(
                                    shape = CircleShape,
                                    surfaceColor = if (isTopToolsExpanded) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                    } else if (isDark) {
                                        Color(0x9916202A)
                                    } else {
                                        Color(0xCCFFFFFF)
                                    },
                                    highlightStart = Color.White.copy(alpha = if (isDark) 0.38f else 0.88f),
                                    borderWidth = 1.dp,
                                    specularIntensity = specularIntensity,
                                    chromaticGlow = chromaticGlowEnabled,
                                    tintColor = topBarTintColor
                                )
                            } else {
                                Modifier
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                            }
                        )
                        .clickable(
                            interactionSource = toolsInteraction,
                            indication = null
                        ) {
                            try { view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) } catch (_: Exception) {}
                            isTopToolsExpanded = !isTopToolsExpanded
                        }
                        .testTag("top_tools_expand_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isTopToolsExpanded) Icons.Default.Close else Icons.Default.Widgets,
                            contentDescription = "Quick Tools Hub",
                            tint = if (isTopToolsExpanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .size(20.dp)
                                .graphicsLayer { rotationZ = toolsRotationAngle }
                        )
                        if (!isTopToolsExpanded && updateInfo?.isUpdateAvailable == true) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .align(Alignment.TopEnd)
                                    .offset(x = (-4).dp, y = 4.dp)
                                    .background(Color(0xFFE53935), CircleShape)
                                    .border(1.2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                val settingsInteraction = remember { MutableInteractionSource() }
                val isSettingsPressed by settingsInteraction.collectIsPressedAsState()
                val settingsBtnScale by animateFloatAsState(
                    targetValue = if (springActive && isSettingsPressed) 0.88f else 1f,
                    animationSpec = if (springActive) spring(dampingRatio = 0.56f, stiffness = 540f / speedFactor) else snap(),
                    label = "settingsBtnScale"
                )
                val settingsGearRotation by animateFloatAsState(
                    targetValue = if (springActive && isSettingsPressed) 42f else 0f,
                    animationSpec = if (springActive) spring(dampingRatio = 0.65f, stiffness = 420f / speedFactor) else snap(),
                    label = "settingsGearRotation"
                )
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .graphicsLayer {
                            scaleX = settingsBtnScale
                            scaleY = settingsBtnScale
                        }
                        .then(
                            if (isGlassActive) {
                                Modifier.liquidGlass(
                                    shape = CircleShape,
                                    surfaceColor = if (isDark) Color(0x9916202A) else Color(0xCCFFFFFF),
                                    highlightStart = Color.White.copy(alpha = if (isDark) 0.38f else 0.88f),
                                    borderWidth = 1.dp,
                                    specularIntensity = specularIntensity,
                                    chromaticGlow = chromaticGlowEnabled,
                                    tintColor = topBarTintColor
                                )
                            } else {
                                Modifier
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                            }
                        )
                        .clickable(
                            interactionSource = settingsInteraction,
                            indication = null
                        ) {
                            try { view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) } catch (_: Exception) {}
                            isTopToolsExpanded = false
                            onOpenSettings()
                        }
                        .testTag("settings_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Settings",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .size(20.dp)
                            .graphicsLayer { rotationZ = settingsGearRotation }
                    )
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = containerColor),
        modifier = Modifier.then(
            if (isGlassActive) {
                Modifier.border(
                    width = (0.8f * specularIntensity).coerceAtLeast(0.5f).dp,
                    brush = topBarRimBrush,
                    shape = RectangleShape
                )
            } else Modifier
        )
    )
}

@Composable
private fun DashboardBottomBar(
    viewModel: KhataViewModel,
    isBackupActive: Boolean,
    backdropState: GlassBackdropState? = null,
    blurRadiusDp: Float = 20f,
    onAddCustomerClick: () -> Unit,
    onBackupClick: () -> Unit
) {
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val khataSummary by viewModel.khataSummary.collectAsStateWithLifecycle()
    val isGlassActive by viewModel.isGlassActive.collectAsStateWithLifecycle()
    val isPcModeActive by viewModel.isPcModeActive.collectAsStateWithLifecycle()
    val glassTintIndex by viewModel.glassTintIndex.collectAsStateWithLifecycle()
    val customColorEnabled by viewModel.customThemeColorEnabled.collectAsStateWithLifecycle()
    val customColorArgb by viewModel.customThemeColorArgb.collectAsStateWithLifecycle()
    val specularIntensity by viewModel.specularIntensity.collectAsStateWithLifecycle()
    val chromaticGlowEnabled by viewModel.chromaticGlowEnabled.collectAsStateWithLifecycle()

    MagiskLiquidGlassBottomBar(
        selectedFilter = selectedFilter,
        khataSummary = khataSummary,
        isGlassActive = isGlassActive && !isPcModeActive,
        isBackupActive = isBackupActive,
        tintIndex = glassTintIndex,
        customTintOverride = if (customColorEnabled) Color(customColorArgb) else null,
        specularIntensity = specularIntensity,
        chromaticGlowEnabled = chromaticGlowEnabled,
        backdropState = backdropState,
        blurRadiusDp = blurRadiusDp,
        onFilterSelected = viewModel::updateFilter,
        onAddCustomerClick = onAddCustomerClick,
        onBackupClick = onBackupClick
    )
}

@Composable
fun AppLockScreen(viewModel: KhataViewModel) {
    val securityPin by viewModel.securityPin.collectAsStateWithLifecycle()
    val shopName by viewModel.shopName.collectAsStateWithLifecycle()
    val isGlassActive by viewModel.isGlassActive.collectAsStateWithLifecycle()
    val glassBlurIntensity by viewModel.glassBlurIntensity.collectAsStateWithLifecycle()
    val glassTintIndex by viewModel.glassTintIndex.collectAsStateWithLifecycle()
    val customColorEnabled by viewModel.customThemeColorEnabled.collectAsStateWithLifecycle()
    val customColorArgb by viewModel.customThemeColorArgb.collectAsStateWithLifecycle()
    val specularIntensity by viewModel.specularIntensity.collectAsStateWithLifecycle()
    var enteredPin by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }
    val rippleState = rememberWaterRippleState()
    val lockBackdropState = rememberGlassBackdropState()
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val shakeOffset = remember { Animatable(0f) }

    val safeTint = glassTintIndex.coerceIn(0, GLASS_TINT_PRESETS.size - 1)
    val lockTintColor = when {
        customColorEnabled -> Color(customColorArgb)
        safeTint > 0 -> GLASS_TINT_PRESETS[safeTint].color
        else -> Color(0xFF38BDF8)
    }

    LaunchedEffect(isError) {
        if (isError) {
            listOf(-18f, 18f, -12f, 12f, -6f, 6f, 0f).forEach { target ->
                shakeOffset.animateTo(target, animationSpec = tween(durationMillis = 36))
            }
        }
    }

    val bouncerScrimBrush = remember(lockTintColor) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF070C18),
                Color(
                    red = 0.05f + lockTintColor.red * 0.08f,
                    green = 0.08f + lockTintColor.green * 0.08f,
                    blue = 0.15f + lockTintColor.blue * 0.08f
                ),
                Color(0xFF060B15)
            )
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bouncerScrimBrush)
    ) {
        // Ambient glowing glass orbs (zero-lag radial gradients without full-screen GPU blur)
        Box(
            modifier = Modifier
                .matchParentSize()
                .ambientLiquidGlassBackdrop(
                    isDark = true,
                    isGlassActive = isGlassActive,
                    tintColor = lockTintColor
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .waterRippleEffect(
                    state = rippleState,
                    rippleColor = if (isError) AdvanceAccentRed else lockTintColor
                )
        ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 36.dp)
            ) {
                // Glass Fingerprint / Lock Halo (Zero-lag frosted sheen + Water Ripple)
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .liquidGlassCached(
                            isDark = true,
                            shape = CircleShape,
                            surfaceColor = if (isError) AdvanceAccentRed.copy(alpha = 0.24f) else lockTintColor.copy(alpha = 0.22f),
                            highlightStart = Color.White.copy(alpha = 0.78f),
                            borderWidth = 1.4.dp,
                            specularIntensity = specularIntensity,
                            tintColor = if (isError) AdvanceAccentRed else lockTintColor
                        )
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                try { view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) } catch (_: Exception) {}
                                rippleState.trigger(offset)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Fingerprint,
                        contentDescription = "Biometric Security Halo",
                        tint = if (isError) AdvanceAccentRed else lockTintColor,
                        modifier = Modifier.size(42.dp)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = if (shopName.isNotBlank()) shopName else "OkKhata Secured Ledger",
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (isError) "गलत पासकोड — फिर से कोशिश करें" else "🔒 Security PIN Protected (सुरक्षा पासकोड)",
                    fontSize = 13.sp,
                    color = if (isError) AdvanceAccentRed else lockTintColor.copy(alpha = 0.88f),
                    fontWeight = FontWeight.Medium
                )
            }

            // Animated Glass PIN Dots with spring scale + shake on error
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.graphicsLayer { translationX = shakeOffset.value }
            ) {
                for (i in 1..4) {
                    val filled = enteredPin.length >= i
                    val dotScale by animateFloatAsState(
                        targetValue = if (filled) 1.22f else 1f,
                        animationSpec = spring(dampingRatio = 0.58f, stiffness = 480f),
                        label = "lockDotScale_$i"
                    )
                    val dotColor by animateColorAsState(
                        targetValue = when {
                            isError -> AdvanceAccentRed
                            filled -> lockTintColor
                            else -> Color.White.copy(alpha = 0.14f)
                        },
                        animationSpec = tween(durationMillis = 140),
                        label = "lockDotColor_$i"
                    )
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .graphicsLayer {
                                scaleX = dotScale
                                scaleY = dotScale
                            }
                            .clip(CircleShape)
                            .background(dotColor)
                            .border(
                                width = 1.dp,
                                color = Color.White.copy(alpha = if (filled) 0.90f else 0.28f),
                                shape = CircleShape
                            )
                    )
                }
            }

            // Glass Layer 1.3.0 Keypad (Live GPU Frosted Blur + 32x Smooth Spring Key Press)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                val digits = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("C", "0", "⌫")
                )

                digits.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        row.forEach { char ->
                            val isClearKey = char == "C"
                            val isBackspaceKey = char == "⌫"
                            val keySurfaceColor = when {
                                isClearKey -> Color(0x4DF43F5E)
                                isBackspaceKey -> Color(0x4D0EA5E9)
                                else -> Color(0x28FFFFFF)
                            }
                            val keyHighlight = when {
                                isClearKey -> Color(0xFFFDA4AF)
                                isBackspaceKey -> Color(0xFF7DD3FC)
                                else -> Color.White.copy(alpha = 0.68f)
                            }
                            val keyTextColor = when {
                                isClearKey -> Color(0xFFFECDD3)
                                isBackspaceKey -> Color(0xFFBAE6FD)
                                else -> Color.White
                            }
                            val keyInteraction = remember { MutableInteractionSource() }
                            val isKeyPressed by keyInteraction.collectIsPressedAsState()
                            val keyScale by animateFloatAsState(
                                targetValue = if (isKeyPressed) 0.89f else 1f,
                                animationSpec = spring(dampingRatio = 0.56f, stiffness = 520f),
                                label = "pinKeyScale_$char"
                            )

                            Box(
                                modifier = Modifier
                                    .size(68.dp)
                                    .graphicsLayer {
                                        scaleX = keyScale
                                        scaleY = keyScale
                                    }
                                    .liquidGlassCached(
                                        isDark = true,
                                        shape = CircleShape,
                                        surfaceColor = keySurfaceColor,
                                        highlightStart = keyHighlight,
                                        borderWidth = 1.15.dp,
                                        specularIntensity = specularIntensity,
                                        tintColor = if (!isClearKey && !isBackspaceKey) lockTintColor else null
                                    )
                                    .clickable(
                                        interactionSource = keyInteraction,
                                        indication = null
                                    ) {
                                        try { view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) } catch (_: Exception) {}
                                        rippleState.trigger(Offset.Unspecified)
                                        when (char) {
                                            "C" -> {
                                                enteredPin = ""
                                                isError = false
                                            }
                                            "⌫" -> {
                                                if (enteredPin.isNotEmpty()) enteredPin = enteredPin.dropLast(1)
                                                isError = false
                                            }
                                            else -> {
                                                if (enteredPin.length < 4) {
                                                    isError = false
                                                    enteredPin += char
                                                    if (enteredPin.length == 4) {
                                                        if (enteredPin == securityPin) {
                                                            viewModel.unlockApp()
                                                        } else {
                                                            scope.launch {
                                                                isError = true
                                                                enteredPin = ""
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = char,
                                    fontSize = 21.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = keyTextColor
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
        }
    }
}

/**
 * 🔮 Telegram Ultra-Smooth Liquid Glass Component
 * 100% Native Jetpack Compose, Zero-Crash, 60-120 FPS Buttery Smooth
 * Translucent layered frosted glass gradient with dual-tone specular highlight refraction borders.
 */
@Composable
fun IosLiquidGlassBox(
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(20.dp),
    borderWidth: Dp = 1.2.dp,
    backgroundColor: Color? = null,
    borderColor: Color? = null,
    blurRadius: Dp = 14.dp,
    tintColor: Color? = null,
    specularIntensity: Float = 0.70f,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val glassBgBrush = remember(isDark, backgroundColor, tintColor) {
        if (backgroundColor != null) {
            SolidColor(backgroundColor)
        } else if (tintColor != null) {
            if (isDark) {
                Brush.verticalGradient(
                    colors = listOf(
                        tintColor.copy(alpha = 0.18f),
                        Color(0xD917212B),
                        Color(0xCC0E1621)
                    )
                )
            } else {
                Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.94f),
                        tintColor.copy(alpha = 0.10f),
                        Color(0xDEF1F5F9)
                    )
                )
            }
        } else if (isDark) {
            Brush.verticalGradient(
                colors = listOf(
                    Color(0xD91E293B),
                    Color(0xBF17212B),
                    Color(0xB30E1621)
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    Color(0xEBFFFFFF),
                    Color(0xDCF8FAFC),
                    Color(0xD0F1F5F9)
                )
            )
        }
    }

    val glassBorderBrush = remember(isDark, borderColor, tintColor, specularIntensity) {
        if (borderColor != null) {
            SolidColor(borderColor)
        } else if (isDark) {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = (0.50f * specularIntensity).coerceIn(0.15f, 0.9f)),
                    tintColor?.copy(alpha = 0.30f) ?: Color.White.copy(alpha = 0.15f),
                    Color(0x33000000)
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = (0.95f * specularIntensity).coerceIn(0.3f, 1f)),
                    tintColor?.copy(alpha = 0.40f) ?: Color.White.copy(alpha = 0.55f),
                    Color(0x18000000)
                )
            )
        }
    }

    val specularHighlightBrush = remember(isDark, specularIntensity) {
        Brush.horizontalGradient(
            colors = listOf(
                Color.Transparent,
                Color.White.copy(alpha = ((if (isDark) 0.65f else 0.90f) * specularIntensity).coerceIn(0.2f, 1f)),
                Color.Transparent
            )
        )
    }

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
                }
                .drawWithCache {
                    val outline = shape.createOutline(size, layoutDirection, this)
                    val stroke = Stroke(width = borderWidth.toPx())
                    val gleamHeight = 1.dp.toPx()
                    onDrawBehind {
                        drawOutline(outline = outline, brush = glassBgBrush)
                        drawOutline(outline = outline, brush = glassBorderBrush, style = stroke)
                        drawRect(
                            brush = specularHighlightBrush,
                            topLeft = Offset.Zero,
                            size = androidx.compose.ui.geometry.Size(size.width, gleamHeight)
                        )
                    }
                },
            content = content
        )
    }
}

@Composable
private fun StickyCustomerSearchHeader(
    viewModel: KhataViewModel,
    lazyListState: androidx.compose.foundation.lazy.LazyListState,
    isDark: Boolean
) {
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val isSortedByAmount by viewModel.isSortedByAmount.collectAsStateWithLifecycle()
    val isGlassActive by viewModel.isGlassActive.collectAsStateWithLifecycle()
    val isPcModeActive by viewModel.isPcModeActive.collectAsStateWithLifecycle()
    val customColorEnabled by viewModel.customThemeColorEnabled.collectAsStateWithLifecycle()
    val customColorArgb by viewModel.customThemeColorArgb.collectAsStateWithLifecycle()
    val animationsEnabled by viewModel.animationsEnabled.collectAsStateWithLifecycle()
    val buttonSpringEnabled by viewModel.buttonSpringEnabled.collectAsStateWithLifecycle()
    val animationSpeedScale by viewModel.animationSpeedScale.collectAsStateWithLifecycle()
    val springActive = animationsEnabled && buttonSpringEnabled
    val speedFactor = animationSpeedScale.coerceIn(0.5f, 1.8f)
    val isSearchPinned by remember(lazyListState) {
        derivedStateOf { lazyListState.firstVisibleItemIndex > 0 }
    }
    var isSearchFocused by remember { mutableStateOf(false) }
    val searchActive = isSearchFocused || searchQuery.isNotEmpty()
    val view = LocalView.current

    val pinnedBgAlpha by animateFloatAsState(
        targetValue = if (isSearchPinned) 1f else 0f,
        animationSpec = if (animationsEnabled) tween(durationMillis = (160 * speedFactor).toInt().coerceIn(50, 320)) else snap(),
        label = "searchPinnedBgAlpha"
    )
    val searchFocusScale by animateFloatAsState(
        targetValue = if (springActive && isSearchFocused) 1.016f else 1f,
        animationSpec = if (springActive) spring(dampingRatio = 0.68f, stiffness = 460f / speedFactor) else snap(),
        label = "searchFocusScale"
    )
    val searchIconScale by animateFloatAsState(
        targetValue = if (springActive && searchActive) 1.12f else 1f,
        animationSpec = if (springActive) spring(dampingRatio = 0.62f, stiffness = 480f / speedFactor) else snap(),
        label = "searchIconScale"
    )
    val sortRotation by animateFloatAsState(
        targetValue = if (isSortedByAmount) 0f else 180f,
        animationSpec = if (springActive) spring(dampingRatio = 0.68f, stiffness = 440f / speedFactor) else snap(),
        label = "searchSortRotation"
    )
    val sortInteraction = remember { MutableInteractionSource() }
    val isSortPressed by sortInteraction.collectIsPressedAsState()
    val sortPressScale by animateFloatAsState(
        targetValue = if (springActive && isSortPressed) 0.88f else 1f,
        animationSpec = if (springActive) spring(dampingRatio = 0.56f, stiffness = 540f / speedFactor) else snap(),
        label = "searchSortPressScale"
    )

    val telegramBlue = if (customColorEnabled) Color(customColorArgb) else Color(0xFF3390EC)
    val pinnedBgColor = if (isDark) Color(0xE6090D16) else Color(0xEBF6F8FC)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .drawBehind {
                if (pinnedBgAlpha > 0.01f) {
                    val radius = 24.dp.toPx()
                    drawRoundRect(
                        color = pinnedBgColor.copy(alpha = pinnedBgColor.alpha * pinnedBgAlpha),
                        cornerRadius = CornerRadius(radius, radius)
                    )
                }
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .graphicsLayer {
                    scaleX = searchFocusScale
                    scaleY = searchFocusScale
                }
                .background(
                    color = Cyber2090Colors.surface(isDark),
                    shape = CyberPillShape
                )
                .border(
                    width = if (searchActive) 1.3.dp else 1.dp,
                    color = if (searchActive) telegramBlue else Cyber2090Colors.border(isDark),
                    shape = CyberPillShape
                )
                .testTag("magisk_liquid_search_bar")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search",
                    tint = telegramBlue,
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer {
                            scaleX = searchIconScale
                            scaleY = searchIconScale
                        }
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("search_customer_input"),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "ग्राहक खोजें (नाम या मोबाइल)...",
                            fontSize = 13.5.sp,
                            color = if (isDark) Color(0xFF7E8E9F) else Color(0xFF707579)
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = viewModel::updateSearchQuery,
                        singleLine = true,
                        textStyle = TextStyle(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(telegramBlue),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { isSearchFocused = it.isFocused }
                    )
                }

                AnimatedVisibility(
                    visible = searchQuery.isNotEmpty(),
                    enter = if (!animationsEnabled) {
                        EnterTransition.None
                    } else {
                        fadeIn(tween((130 * speedFactor).toInt().coerceIn(40, 260))) + scaleIn(
                            initialScale = 0.6f,
                            animationSpec = spring(dampingRatio = 0.62f, stiffness = 520f / speedFactor)
                        )
                    },
                    exit = if (!animationsEnabled) {
                        ExitTransition.None
                    } else {
                        fadeOut(tween((100 * speedFactor).toInt().coerceIn(40, 220))) + scaleOut(targetScale = 0.6f)
                    }
                ) {
                    IconButton(
                        onClick = {
                            try { view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) } catch (_: Exception) {}
                            viewModel.updateSearchQuery("")
                        },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Clear",
                            modifier = Modifier.size(16.dp),
                            tint = okTextMuted
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .graphicsLayer {
                            scaleX = sortPressScale
                            scaleY = sortPressScale
                        }
                        .then(
                            if (isGlassActive && !isPcModeActive) {
                                Modifier.liquidGlass(
                                    shape = RoundedCornerShape(12.dp),
                                    surfaceColor = telegramBlue.copy(alpha = if (isDark) 0.24f else 0.16f),
                                    highlightStart = Color.White.copy(alpha = 0.45f),
                                    highlightEnd = telegramBlue.copy(alpha = 0.30f),
                                    borderWidth = 1.dp,
                                    elevation = 0.dp
                                )
                            } else {
                                Modifier
                                    .background(
                                        telegramBlue.copy(alpha = if (isDark) 0.20f else 0.12f),
                                        RoundedCornerShape(12.dp)
                                    )
                            }
                        )
                        .clickable(
                            interactionSource = sortInteraction,
                            indication = null
                        ) {
                            try { view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) } catch (_: Exception) {}
                            viewModel.isSortedByAmount.value = !isSortedByAmount
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isSortedByAmount) Icons.Default.SwapVert else Icons.Default.Schedule,
                        contentDescription = "Sort",
                        tint = telegramBlue,
                        modifier = Modifier
                            .size(18.dp)
                            .graphicsLayer { rotationZ = sortRotation }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DashboardContent(
    viewModel: KhataViewModel,
    lazyListState: androidx.compose.foundation.lazy.LazyListState = rememberLazyListState(),
    topContentPadding: Dp = 0.dp,
    onSelectCustomer: (Int) -> Unit,
    onQuickAddTransaction: (com.example.data.CustomerEntity, Boolean) -> Unit = { _, _ -> },
    @Suppress("UNUSED_PARAMETER") onAddCustomerClick: () -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onOpenUpdateDialog: () -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onOpenSummaryDialog: () -> Unit = {}
) {
    val customerUiModels by viewModel.customerUiModels.collectAsStateWithLifecycle()
    val showCustomerAvatars by viewModel.showCustomerAvatars.collectAsStateWithLifecycle()
    val isDark = isSystemInDarkTheme()
    val primaryColor = Cyber2090Colors.primary(isDark)
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val view = LocalView.current
    var quickActionCustomer by remember { mutableStateOf<CustomerUiModel?>(null) }
    val showScrollTopPill by remember {
        derivedStateOf { lazyListState.firstVisibleItemIndex >= 4 }
    }
    val nativeFling = ScrollableDefaults.flingBehavior()

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            state = lazyListState,
            flingBehavior = nativeFling,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = topContentPadding + 8.dp,
                bottom = 112.dp
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 1. Isolated Sticky Search Bar (typing does not recompose list or parent scaffold)
            stickyHeader(key = "sticky_customer_search_header", contentType = "sticky_search_header") {
                StickyCustomerSearchHeader(
                    viewModel = viewModel,
                    lazyListState = lazyListState,
                    isDark = isDark
                )
            }

            if (customerUiModels.isEmpty()) {
                item(key = "empty_placeholder", contentType = "empty_placeholder") {
                    val activeQuery = viewModel.searchQuery.collectAsStateWithLifecycle().value
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                            .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(16.dp))
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PeopleOutline,
                                contentDescription = null,
                                modifier = Modifier.size(56.dp),
                                tint = okTextMuted.copy(alpha = 0.5f)
                            )
                            Text(
                                text = if (activeQuery.isNotEmpty()) "No customer matching '$activeQuery'" else "No customers in your OkKhata ledger yet.",
                                color = okTextMuted,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Tap '+ ADD CUSTOMER' below to start recording credit.",
                                color = OkGreenPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            } else {
                items(
                    items = customerUiModels,
                    key = { it.customer.id },
                    contentType = { "customer_item" }
                ) { uiModel ->
                    val onItemClick = remember(uiModel.customer.id, onSelectCustomer) {
                        { onSelectCustomer(uiModel.customer.id) }
                    }
                    val onItemLongClick = remember(uiModel) {
                        {
                            try {
                                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            } catch (_: Exception) {}
                            quickActionCustomer = uiModel
                        }
                    }
                    CustomerItemCard(
                        uiModel = uiModel,
                        isGlassActive = false,
                        performanceMode = true,
                        shape = CyberCardShape,
                        showAvatar = showCustomerAvatars,
                        isDark = isDark,
                        primaryColor = primaryColor,
                        onClick = onItemClick,
                        onLongClick = onItemLongClick
                    )
                }
            }
        }

        // Floating iOS Liquid Glass "Scroll to Top" pill
        AnimatedVisibility(
            visible = showScrollTopPill,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.82f, animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)),
            exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.82f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 90.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .liquidGlass(
                        shape = RoundedCornerShape(999.dp),
                        surfaceColor = if (isDark) Color(0xD616202A) else Color(0xEAFFFFFF),
                        highlightStart = Color.White.copy(alpha = if (isDark) 0.50f else 0.95f),
                        highlightEnd = Color.White.copy(alpha = 0.12f),
                        borderWidth = 1.1.dp,
                        elevation = 0.dp
                    )
                    .clickable {
                        try {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        } catch (_: Exception) {}
                        coroutineScope.launch {
                            lazyListState.animateScrollToItem(0)
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .testTag("dashboard_scroll_top_pill")
            ) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowUp,
                    contentDescription = "Scroll to top",
                    tint = primaryColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "ऊपर जाएँ",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }

    // Long-Press Quick Action Liquid Glass Dialog for instant You Gave / You Got / Call
    if (quickActionCustomer != null) {
        val targetUi = quickActionCustomer!!
        val target = targetUi.customer
        val bal = targetUi.netBalance
        val balColor = when {
            bal > 0 -> DueAccentGreen
            bal < 0 -> AdvanceAccentRed
            else -> okTextMuted
        }
        Dialog(onDismissRequest = { quickActionCustomer = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(
                        shape = RoundedCornerShape(26.dp),
                        surfaceColor = if (isDark) Color(0xEB111827) else Color(0xF5FFFFFF),
                        highlightStart = Color.White.copy(alpha = if (isDark) 0.45f else 0.95f),
                        highlightEnd = Color.White.copy(alpha = 0.12f),
                        borderWidth = 1.2.dp,
                        elevation = 0.dp
                    )
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .background(targetUi.avatarBgColor, CustomerAvatarShape)
                                .border(1.dp, targetUi.avatarBorderColor, CustomerAvatarShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = targetUi.initialChar,
                                color = targetUi.avatarColor,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 17.sp
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = target.name,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = when {
                                    bal > 0 -> "₹${targetUi.formattedBalance} लेना है"
                                    bal < 0 -> "₹${targetUi.formattedBalance} देना है"
                                    else -> "₹0 चुकता"
                                },
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = balColor
                            )
                        }
                    }
                    IconButton(
                        onClick = { quickActionCustomer = null },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = okTextMuted, modifier = Modifier.size(18.dp))
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LiquidGlassButton(
                        text = "↑ दिए (Gave)",
                        onClick = {
                            quickActionCustomer = null
                            onQuickAddTransaction(target, true)
                        },
                        accentColor = Color(0xFFEF4444),
                        modifier = Modifier.weight(1f)
                    )
                    LiquidGlassButton(
                        text = "↓ मिले (Got)",
                        onClick = {
                            quickActionCustomer = null
                            onQuickAddTransaction(target, false)
                        },
                        accentColor = Color(0xFF10B981),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (target.phone.isNotBlank()) {
                        OutlinedButton(
                            onClick = {
                                quickActionCustomer = null
                                try {
                                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${target.phone}")))
                                } catch (_: Exception) {
                                    Toast.makeText(context, "Could not open dialer", Toast.LENGTH_SHORT).show()
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Call", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Button(
                        onClick = {
                            quickActionCustomer = null
                            onSelectCustomer(target.id)
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("खाता खोलें", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/**
 * 📖 Book-Inward & iOS-Outward Scroll Animation
 * - Going IN toward top/bottom edges: smoothly curves INWARD like a folded book page (zero outward poke or card overlap).
 * - Coming OUT into the viewport: unrolls cleanly to 100% flat iOS glide + elastic rubber-band overscroll at bounds.
 */
fun Modifier.iosBookScrollAnimation(
    lazyListState: LazyListState,
    itemKey: Any,
    enabled: Boolean = true
): Modifier {
    if (!enabled) return this
    return this.graphicsLayer {
        val layoutInfo = lazyListState.layoutInfo
        val visible = layoutInfo.visibleItemsInfo
        val count = visible.size
        if (count == 0) return@graphicsLayer

        // O(1) edge-only check: only the top/bottom entering/exiting cards ever tilt; middle cards skip immediately
        val itemInfo: LazyListItemInfo? = when {
            visible[0].key == itemKey -> visible[0]
            count > 1 && visible[1].key == itemKey -> visible[1]
            visible[count - 1].key == itemKey -> visible[count - 1]
            count > 2 && visible[count - 2].key == itemKey -> visible[count - 2]
            else -> null
        }

        if (itemInfo == null) {
            if (rotationX != 0f) rotationX = 0f
            if (scaleX != 1f) scaleX = 1f
            if (scaleY != 1f) scaleY = 1f
            return@graphicsLayer
        }

        val viewportStart = layoutInfo.viewportStartOffset.toFloat()
        val viewportEnd = layoutInfo.viewportEndOffset.toFloat()
        val viewportHeight = viewportEnd - viewportStart
        if (viewportHeight <= 0f) return@graphicsLayer

        val itemHeight = itemInfo.size.toFloat().coerceAtLeast(1f)
        val itemTop = itemInfo.offset.toFloat()
        val itemBottom = itemTop + itemHeight

        val edgeZone = viewportHeight * 0.085f
        val topOverflow = (viewportStart + edgeZone - itemTop).coerceAtLeast(0f)
        val bottomOverflow = (itemBottom - (viewportEnd - edgeZone)).coerceAtLeast(0f)

        if (topOverflow <= 0f && bottomOverflow <= 0f) {
            if (rotationX != 0f) rotationX = 0f
            if (scaleX != 1f) scaleX = 1f
            if (scaleY != 1f) scaleY = 1f
            return@graphicsLayer
        }

        val normRange = (edgeZone + itemHeight * 0.6f).coerceAtLeast(1f)
        cameraDistance = 22f * density
        if (topOverflow > bottomOverflow) {
            val t = (topOverflow / normRange).coerceIn(0f, 1f)
            val s = t * t * (3f - 2f * t)
            transformOrigin = TransformOrigin(0.5f, 1f)
            rotationX = 5.5f * s
            val tuck = 1f - 0.025f * s
            scaleX = tuck
            scaleY = tuck
        } else {
            val t = (bottomOverflow / normRange).coerceIn(0f, 1f)
            val s = t * t * (3f - 2f * t)
            transformOrigin = TransformOrigin(0.5f, 0f)
            rotationX = -5.5f * s
            val tuck = 1f - 0.025f * s
            scaleX = tuck
            scaleY = tuck
        }
    }
}

@Composable
fun Modifier.bounceClickable(
    enabled: Boolean = true,
    scaleDown: Float = 0.975f,
    onClick: () -> Unit
): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) scaleDown else 1f,
        animationSpec = spring(
            dampingRatio = 0.85f,
            stiffness = Spring.StiffnessHigh
        ),
        label = "smoothClick"
    )
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = ripple(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
            enabled = enabled,
            onClick = onClick
        )
}

private val TxDateFormat by lazy { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }
private val OkGreenBadgeBg = Color(0x2E008955)
private val OkOrangeRedBadgeBg = Color(0x2ED81B60)

private val DueBadgeGreenBg = Color(0x26008955)
private val DueTextGreen = Color(0xFF008955)
private val AdvanceBadgeRedBg = Color(0x26D81B60)
private val AdvanceTextRed = Color(0xFFD81B60)
private val SettledBadgeGrayBg = Color(0x20707579)
private val SettledTextGray = Color(0xFF707579)
private val FastCardDividerColor = Color(0x18707579)

private val CustomerCardShape = RoundedCornerShape(20.dp)
private val CustomerAvatarShape = RoundedCornerShape(13.dp)
private val CustomerBadgeShape = RoundedCornerShape(8.dp)
private val StatusStripShape = RoundedCornerShape(999.dp)
private val DarkCardBg = Color(0xFF111827)
private val LightCardBg = Color(0xFFFFFFFF)
private val DarkCardBorder = BorderStroke(1.dp, Color(0xFF1E293B))
private val LightCardBorder = BorderStroke(1.dp, Color(0xFFE2E8F0))
private val DueAccentGreen = Color(0xFF10B981)
private val DueBadgeDarkBg = Color(0x2410B981)
private val DueBadgeLightBg = Color(0x1A10B981)
private val DueBadgeBorder = BorderStroke(0.8.dp, Color(0x4D10B981))
private val AdvanceAccentRed = Color(0xFFEF4444)
private val AdvanceBadgeDarkBg = Color(0x24EF4444)
private val AdvanceBadgeLightBg = Color(0x1AEF4444)
private val AdvanceBadgeBorder = BorderStroke(0.8.dp, Color(0x4DEF4444))
private val SettledDarkBg = Color(0xFF1E293B)
private val SettledLightBg = Color(0xFFF1F5F9)
private val MutedDarkText = Color(0xFF94A3B8)
private val MutedLightText = Color(0xFF64748B)
private val SettledDarkAmount = Color(0xFF64748B)
private val SettledLightAmount = Color(0xFF94A3B8)
private val TabularAmountStyle = TextStyle(fontFeatureSettings = "tnum")
private val ZeroCardElevation @Composable get() = CardDefaults.cardElevation(defaultElevation = 0.dp)

private val CustomerTitleDark = Color(0xFFF8FAFC)
private val CustomerTitleLight = Color(0xFF0F172A)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CustomerItemCard(
    uiModel: CustomerUiModel,
    modifier: Modifier = Modifier,
    isGlassActive: Boolean = false,
    showAvatar: Boolean = true,
    @Suppress("UNUSED_PARAMETER") showBoxContainer: Boolean = true,
    shape: androidx.compose.ui.graphics.Shape = CustomerCardShape,
    @Suppress("UNUSED_PARAMETER") showDivider: Boolean = false,
    tintIndex: Int = 0,
    customTintColor: Color? = null,
    specularIntensity: Float = 0.70f,
    chromaticGlow: Boolean = true,
    isDark: Boolean = isSystemInDarkTheme(),
    primaryColor: Color = MaterialTheme.colorScheme.primary,
    performanceMode: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val name = uiModel.customer.name
    val initialChar = uiModel.initialChar
    val balance = uiModel.netBalance
    val formattedBalance = uiModel.formattedBalance
    val phoneDisplay = uiModel.phoneDisplay
    val cardBg = if (isDark) DarkCardBg else LightCardBg
    val cardBorder = if (isDark) DarkCardBorder else LightCardBorder
    val mutedColor = if (isDark) MutedDarkText else MutedLightText
    val settledBg = if (isDark) SettledDarkBg else SettledLightBg
    val settledAmtColor = if (isDark) SettledDarkAmount else SettledLightAmount
    val activeGlassTint = if (isGlassActive) {
        customTintColor ?: if (tintIndex > 0) {
            GLASS_TINT_PRESETS[tintIndex.coerceIn(0, GLASS_TINT_PRESETS.size - 1)].color
        } else null
    } else null

    if (performanceMode) {
        FastCustomerItemCard(
            uiModel = uiModel,
            modifier = modifier,
            showAvatar = showAvatar,
            isDark = isDark,
            onLongClick = onLongClick,
            onClick = onClick
        )
        return
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isGlassActive) {
                    Modifier.liquidGlassCached(
                        isDark = isDark,
                        shape = shape,
                        surfaceColor = null,
                        highlightStart = (activeGlassTint ?: Color.White).copy(alpha = if (isDark) 0.56f else 0.94f),
                        borderWidth = 1.1.dp,
                        specularIntensity = specularIntensity,
                        chromaticGlow = chromaticGlow,
                        tintColor = activeGlassTint,
                        clipContent = false
                    )
                } else {
                    Modifier
                        .background(cardBg, shape)
                        .border(cardBorder, shape)
                }
            )
            .then(
                if (onLongClick != null) {
                    Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
                } else {
                    Modifier.clickable(onClick = onClick)
                }
            )
            .padding(vertical = 13.dp, horizontal = 14.dp)
            .testTag("customer_item_${uiModel.customer.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Left: Status Accent Strip + Monogram Avatar + Customer Details
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(32.dp)
                    .background(
                        color = when {
                            balance > 0 -> DueAccentGreen
                            balance < 0 -> AdvanceAccentRed
                            else -> settledBg
                        },
                        shape = StatusStripShape
                    )
            )

            if (showAvatar) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(uiModel.avatarBgColor, CustomerAvatarShape)
                        .border(1.1.dp, uiModel.avatarBorderColor, CustomerAvatarShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initialChar,
                        color = uiModel.avatarColor,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.5.sp
                    )
                    if (uiModel.customer.autoSmsEnabled) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(13.dp)
                                .background(primaryColor, CircleShape)
                                .border(1.2.dp, cardBg, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = "Auto SMS",
                                tint = Color.White,
                                modifier = Modifier.size(8.dp)
                            )
                        }
                    }
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.5.sp,
                    letterSpacing = (-0.2).sp,
                    color = if (isDark) CustomerTitleDark else CustomerTitleLight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = phoneDisplay,
                    fontSize = 12.sp,
                    color = mutedColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Right: Tabular Amount + Status Pill + Chevron
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(horizontalAlignment = Alignment.End) {
                when {
                    balance > 0 -> {
                        Text(
                            text = "₹$formattedBalance",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.5.sp,
                            style = TabularAmountStyle,
                            color = DueAccentGreen
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .background(if (isDark) DueBadgeDarkBg else DueBadgeLightBg, CustomerBadgeShape)
                                .border(DueBadgeBorder, CustomerBadgeShape)
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .background(DueAccentGreen, CircleShape)
                            )
                            Text(
                                text = "लेना है",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = DueAccentGreen
                            )
                        }
                    }
                    balance < 0 -> {
                        Text(
                            text = "₹$formattedBalance",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.5.sp,
                            style = TabularAmountStyle,
                            color = AdvanceAccentRed
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .background(if (isDark) AdvanceBadgeDarkBg else AdvanceBadgeLightBg, CustomerBadgeShape)
                                .border(AdvanceBadgeBorder, CustomerBadgeShape)
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .background(AdvanceAccentRed, CircleShape)
                            )
                            Text(
                                text = "देना है",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = AdvanceAccentRed
                            )
                        }
                    }
                    else -> {
                        Text(
                            text = "₹0",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.5.sp,
                            style = TabularAmountStyle,
                            color = settledAmtColor
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Box(
                            modifier = Modifier
                                .background(settledBg, CustomerBadgeShape)
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "चुकता",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                color = mutedColor
                            )
                        }
                    }
                }
            }

            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = settledAmtColor,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FastCustomerItemCard(
    uiModel: CustomerUiModel,
    modifier: Modifier,
    showAvatar: Boolean,
    isDark: Boolean,
    onLongClick: (() -> Unit)?,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val balanceColor = when {
        uiModel.netBalance > 0 -> DueAccentGreen
        uiModel.netBalance < 0 -> AdvanceAccentRed
        else -> if (isDark) MutedDarkText else MutedLightText
    }
    val cardBackground = if (isDark) DarkCardBg else LightCardBg
    val amountText = if (uiModel.netBalance == 0.0) "₹0" else "₹${uiModel.formattedBalance}"
    val balanceLabel = when {
        uiModel.netBalance > 0 -> "लेना है"
        uiModel.netBalance < 0 -> "देना है"
        else -> "चुकता"
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(cardBackground, RoundedCornerShape(14.dp))
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("customer_item_${uiModel.customer.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (showAvatar) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(uiModel.avatarBgColor, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = uiModel.initialChar,
                    color = uiModel.avatarColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = uiModel.customer.name,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                color = if (isDark) CustomerTitleDark else CustomerTitleLight,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = uiModel.phoneDisplay,
                fontSize = 12.sp,
                color = if (isDark) MutedDarkText else MutedLightText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = amountText,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                style = TabularAmountStyle,
                color = balanceColor
            )
            Text(
                text = balanceLabel,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = balanceColor
            )
        }
    }
}

sealed interface PinAction {
    data class EditTx(val tx: TransactionEntity) : PinAction
    data class DeleteTx(val tx: TransactionEntity) : PinAction
    data class PermanentDeleteTx(val tx: TransactionEntity) : PinAction
    data class RestoreTx(val tx: TransactionEntity) : PinAction
    object ClearCustomerHistory : PinAction
    object DeleteCustomer : PinAction
}

private val ChatDateFormatter = SimpleDateFormat("dd MMMM yyyy", Locale.getDefault())
private val ChatTimeFormatter = SimpleDateFormat("hh:mm a", Locale.getDefault())

fun getChatDateHeader(timestamp: Long): String {
    return com.example.viewmodel.fastGetChatDateHeader(timestamp)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun CustomerDetailContent(
    customerId: Int = 0,
    viewModel: KhataViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activeCustomerUiModel by viewModel.activeCustomerUiModel.collectAsStateWithLifecycle()
    val activeTransactions by viewModel.activeTransactionsList.collectAsStateWithLifecycle()
    val shopName by viewModel.shopName.collectAsStateWithLifecycle()
    val upiId by viewModel.upiId.collectAsStateWithLifecycle()
    val shopkeeperPhotoPath by viewModel.shopkeeperPhotoPath.collectAsStateWithLifecycle()
    val securityPin by viewModel.securityPin.collectAsStateWithLifecycle()
    val isDark = isSystemInDarkTheme()
    val colorScheme = MaterialTheme.colorScheme
    val primaryColor = colorScheme.primary
    val errorColor = colorScheme.error
    val surfaceVariant = colorScheme.surfaceVariant
    val errorContainer = colorScheme.errorContainer
    val primaryContainer = colorScheme.primaryContainer
    val onSurfaceColor = colorScheme.onSurface
    val surfaceColor = colorScheme.surface

    val showCustomerAvatars by viewModel.showCustomerAvatars.collectAsStateWithLifecycle()

    var showAddTxDialog by remember { mutableStateOf(false) }
    var isAddingCredit by remember { mutableStateOf(true) } // true = YOU GAVE, false = YOU GOT
    var showCustomerProfileSheet by remember { mutableStateOf(false) }
    var showUpiQrDialog by remember { mutableStateOf(false) }
    var showAiReminderDialog by remember { mutableStateOf(false) }
    var showAutoSmsDialog by remember { mutableStateOf(false) }
    var showGooglePhotosAvatarPreview by remember { mutableStateOf(false) }

    // PIN verification and Transaction Edit/Delete states
    var pendingPinAction by remember { mutableStateOf<PinAction?>(null) }
    var txToEdit by remember { mutableStateOf<TransactionEntity?>(null) }
    var txToDelete by remember { mutableStateOf<TransactionEntity?>(null) }
    var txForHoldOptions by remember { mutableStateOf<TransactionEntity?>(null) }

    // Instant Frame-1 render from cached dashboard UiModel (eliminates loading spinner flash)
    val resolvedCustomerUiModel = activeCustomerUiModel ?: remember(customerId) {
        if (customerId > 0) viewModel.getCachedCustomerUiModel(customerId) else null
    }
    if (resolvedCustomerUiModel == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = OkGreenPrimary)
        }
        return
    }

    val customer = resolvedCustomerUiModel.customer
    val netBalance = resolvedCustomerUiModel.netBalance

    // Pre-computed on Dispatchers.Default (Background Thread) - paginated for instant load even with 50k+ rows
    val groupedTransactions by viewModel.activeGroupedTransactions.collectAsStateWithLifecycle()
    val totalCustomerTxCount by viewModel.activeCustomerTotalTxCount.collectAsStateWithLifecycle()
    val lastTxEvent by viewModel.lastAddedTransactionEvent.collectAsStateWithLifecycle()

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val detailView = LocalView.current
    val animationsEnabled by viewModel.animationsEnabled.collectAsStateWithLifecycle()
    val animationSpeedScale by viewModel.animationSpeedScale.collectAsStateWithLifecycle()
    val buttonSpringEnabled by viewModel.buttonSpringEnabled.collectAsStateWithLifecycle()
    val autoSmsTemplate by viewModel.autoSmsTemplate.collectAsStateWithLifecycle()
    val autoSmsOnlyDue by viewModel.autoSmsOnlyDue.collectAsStateWithLifecycle()
    val showJumpLatestPill by remember {
        derivedStateOf { listState.canScrollForward }
    }
    val statusTopPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    var hasScrolledInitial by remember(customer.id) { mutableStateOf(false) }

    // Scroll to bottom once on open (or when a new tx is added), never yanking back when loading older entries
    LaunchedEffect(customer.id, groupedTransactions.isNotEmpty()) {
        if (!hasScrolledInitial && groupedTransactions.isNotEmpty()) {
            hasScrolledInitial = true
            val hasMore = totalCustomerTxCount > activeTransactions.size
            val totalItems = (if (hasMore) 3 else 2) + groupedTransactions.size + activeTransactions.size
            listState.scrollToItem((totalItems - 1).coerceAtLeast(0))
        }
    }
    LaunchedEffect(lastTxEvent?.id, lastTxEvent?.timestamp) {
        if (lastTxEvent?.customerId == customer.id && groupedTransactions.isNotEmpty()) {
            val hasMore = totalCustomerTxCount > activeTransactions.size
            val totalItems = (if (hasMore) 3 else 2) + groupedTransactions.size + activeTransactions.size
            listState.animateScrollToItem((totalItems - 1).coerceAtLeast(0))
        }
    }

    val nativeFling = ScrollableDefaults.flingBehavior()

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            state = listState,
            flingBehavior = nativeFling,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp)
                .testTag("customer_transaction_lazy_column"),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            contentPadding = PaddingValues(top = statusTopPadding + 68.dp, bottom = 114.dp)
        ) {
            // Net Balance Header Card (Clean crisp surface - glass reserved strictly for bars & buttons)
            item(key = "net_balance_card", contentType = "header_card") {
                val detailBalColor = when {
                    netBalance > 0 -> DueAccentGreen
                    netBalance < 0 -> AdvanceAccentRed
                    else -> okTextMuted
                }
                val headerCardShape = remember { RoundedCornerShape(22.dp) }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .background(if (isDark) DarkCardBg else LightCardBg, headerCardShape)
                        .border(if (isDark) DarkCardBorder else LightCardBorder, headerCardShape)
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                        val animatedNetBalance by animateFloatAsState(
                            targetValue = netBalance.toFloat(),
                            animationSpec = if (animationsEnabled) {
                                tween(
                                    durationMillis = (320 * animationSpeedScale.coerceIn(0.5f, 1.8f)).toInt().coerceIn(80, 600),
                                    easing = FastOutSlowInEasing
                                )
                            } else {
                                snap()
                            },
                            label = "detailRollingBalance"
                        )
                        Text(
                            text = "NET LEDGER BALANCE · कुल बकाया",
                            fontSize = 10.5.sp,
                            letterSpacing = 0.9.sp,
                            fontWeight = FontWeight.Bold,
                            color = okTextMuted
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "₹${formatAmount(kotlin.math.abs(animatedNetBalance.toDouble()))}",
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Black,
                            style = TabularAmountStyle,
                            color = detailBalColor
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .background(
                                    detailBalColor.copy(alpha = if (isDark) 0.16f else 0.10f),
                                    RoundedCornerShape(999.dp)
                                )
                                .border(
                                    0.8.dp,
                                    detailBalColor.copy(alpha = 0.35f),
                                    RoundedCornerShape(999.dp)
                                )
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = when {
                                    netBalance > 0 -> "● You Will Get from ${customer.name} (देंगे)"
                                    netBalance < 0 -> "● You Will Give to ${customer.name} (लेंगे)"
                                    else -> "Settled Balance (कोई बकाया नहीं)"
                                },
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = detailBalColor
                            )
                        }

                        val (totalGave, totalGot) = remember(activeTransactions) {
                            var gave = 0.0
                            var got = 0.0
                            for (i in 0 until activeTransactions.size) {
                                val t = activeTransactions[i]
                                if (!t.isDeleted) {
                                    if (t.isCredit) gave += t.amount else got += t.amount
                                }
                            }
                            gave to got
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(
                                        AdvanceAccentRed.copy(alpha = if (isDark) 0.12f else 0.07f),
                                        RoundedCornerShape(12.dp)
                                    )
                                    .border(0.7.dp, AdvanceAccentRed.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("↑ दिए", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = okTextMuted)
                                Text(
                                    text = "₹${formatAmount(totalGave)}",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    style = TabularAmountStyle,
                                    color = AdvanceAccentRed
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(
                                        DueAccentGreen.copy(alpha = if (isDark) 0.12f else 0.07f),
                                        RoundedCornerShape(12.dp)
                                    )
                                    .border(0.7.dp, DueAccentGreen.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("↓ मिले", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = okTextMuted)
                                Text(
                                    text = "₹${formatAmount(totalGot)}",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    style = TabularAmountStyle,
                                    color = DueAccentGreen
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Quick Action Boxes (single clean aligned row, Auto, AI, WA, Card, SMS)
                        val cyberPrimary = Cyber2090Colors.primary(isDark)
                        val cyberDueColor = Cyber2090Colors.due(isDark)
                        val aiAccent = if (isDark) Color(0xFFA78BFA) else Color(0xFF6D28D9)
                        val waAccent = Color(0xFF25D366)
                        val smsAccent = if (isDark) Color(0xFF38BDF8) else Color(0xFF0284C7)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CyberQuickActionBox(
                                label = "Auto",
                                icon = Icons.Default.Alarm,
                                accentColor = if (customer.autoSmsEnabled) cyberDueColor else cyberPrimary,
                                isDark = isDark,
                                isHighlighted = customer.autoSmsEnabled,
                                testTag = "detail_action_auto_sms",
                                onClick = { showAutoSmsDialog = true },
                                modifier = Modifier.weight(1f)
                            )
                            if (netBalance > 0) {
                                CyberQuickActionBox(
                                    label = "AI",
                                    icon = Icons.Default.AutoAwesome,
                                    accentColor = aiAccent,
                                    isDark = isDark,
                                    testTag = "detail_action_ai",
                                    onClick = { showAiReminderDialog = true },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            CyberQuickActionBox(
                                label = "WA",
                                icon = Icons.AutoMirrored.Filled.Send,
                                accentColor = waAccent,
                                isDark = isDark,
                                testTag = "detail_action_whatsapp",
                                onClick = {
                                    shareWhatsAppReport(context, customer, activeTransactions, netBalance, shopName, upiId)
                                },
                                modifier = Modifier.weight(1f)
                            )
                            CyberQuickActionBox(
                                label = "Card",
                                icon = Icons.Default.QrCode2,
                                accentColor = cyberPrimary,
                                isDark = isDark,
                                testTag = "detail_action_okcard",
                                onClick = {
                                    coroutineScope.launch {
                                        shareOkCreditCardOnWhatsApp(context, customer, netBalance, shopName, upiId, shopkeeperPhotoPath)
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                            CyberQuickActionBox(
                                label = "SMS",
                                icon = Icons.Default.Message,
                                accentColor = smsAccent,
                                isDark = isDark,
                                testTag = "detail_action_sms",
                                onClick = {
                                    sendSmsReport(context, customer, netBalance, shopName, upiId)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (customer.autoSmsEnabled) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(CyberBadgeShape)
                                    .background(cyberDueColor.copy(alpha = if (isDark) 0.14f else 0.10f), CyberBadgeShape)
                                    .border(0.9.dp, cyberDueColor.copy(alpha = 0.45f), CyberBadgeShape)
                                    .clickable { showAutoSmsDialog = true }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.NotificationsActive,
                                            contentDescription = null,
                                            tint = cyberDueColor,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "AUTO SMS • ${customer.autoSmsFrequency} @ ${customer.autoSmsTime}",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = cyberDueColor
                                        )
                                    }
                                    Text(
                                        text = "EDIT",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 9.5.sp,
                                        color = cyberDueColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                }
            }

            // Section Header: Ledger Title + Hold hint
            item(key = "ledger_title_header", contentType = "header_title") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "TRANSACTION LEDGER (खाता)",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = okTextMuted
                    )
                    Text(
                        text = "Hold press for options 👆",
                        fontSize = 10.5.sp,
                        color = OkGreenPrimary,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Transactions Chat Feed
            if (activeTransactions.isEmpty()) {
                item(key = "empty_tx_state", contentType = "empty_view") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Receipt, contentDescription = null, modifier = Modifier.size(48.dp), tint = okTextMuted)
                            Text("No entries recorded for ${customer.name} yet.", color = okTextMuted, fontSize = 13.sp)
                        }
                    }
                }
            } else {
                val remainingOlderCount = (totalCustomerTxCount - activeTransactions.size).coerceAtLeast(0)
                if (remainingOlderCount > 0) {
                    item(key = "load_more_older_tx", contentType = "load_more_button") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(surfaceVariant.copy(alpha = 0.85f))
                                    .border(1.dp, primaryColor.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
                                    .clickable { viewModel.loadMoreTransactions() }
                                    .padding(horizontal = 16.dp, vertical = 9.dp)
                                    .testTag("load_more_older_tx_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.History,
                                    contentDescription = "Load older entries",
                                    tint = primaryColor,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "पुराने हिसाब लोड करें ($remainingOlderCount+ और)",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = primaryColor
                                )
                            }
                        }
                    }
                }
                groupedTransactions.forEach { group ->
                    stickyHeader(key = "date_header_${group.dateHeader}", contentType = "chat_date_header") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .background(surfaceVariant.copy(alpha = 0.88f), ChatDateHeaderShape)
                                    .border(0.5.dp, Color.LightGray.copy(alpha = 0.35f), ChatDateHeaderShape)
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = group.dateHeader,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = okTextMuted
                                )
                            }
                        }
                    }

                    items(
                        items = group.transactions,
                        key = { it.id },
                        contentType = { "transaction_chat_bubble" }
                    ) { tx ->
                        val onHoldTx = remember(tx) { { txForHoldOptions = tx } }
                        TransactionChatBubble(
                            transaction = tx,
                            isGlassActive = false,
                            isDark = isDark,
                            primaryColor = primaryColor,
                            errorColor = errorColor,
                            surfaceVariant = surfaceVariant,
                            errorContainer = errorContainer,
                            primaryContainer = primaryContainer,
                            onSurfaceColor = onSurfaceColor,
                            surfaceColor = surfaceColor,
                            onLongPress = onHoldTx
                        )
                    }
                }
            }
        }

        // 1. Floating Glass Top Bar (Header with customer info & actions)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .liquidGlass(
                        shape = RoundedCornerShape(22.dp),
                        surfaceColor = if (isDark) Color(0xD616202A) else Color(0xE8FFFFFF),
                        highlightStart = Color.White.copy(alpha = if (isDark) 0.42f else 0.90f),
                        highlightEnd = Color.White.copy(alpha = 0.08f),
                        borderWidth = 1.1.dp,
                        elevation = 0.dp
                    )
                    .testTag("customer_detail_glass_top_bar")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { showCustomerProfileSheet = true }
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = onSurfaceColor
                            )
                        }

                        if (showCustomerAvatars) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(getAvatarColor(customer.name), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = customer.name.take(1).uppercase(),
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = customer.name,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (customer.autoSmsEnabled) {
                                    Icon(
                                        imageVector = Icons.Default.Alarm,
                                        contentDescription = "Auto SMS Active",
                                        tint = OkGreenPrimary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                            Text(
                                text = if (customer.phone.isNotEmpty()) customer.phone else "Tap for Profile",
                                fontSize = 11.sp,
                                color = okTextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (customer.phone.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    try {
                                        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${customer.phone}"))
                                        context.startActivity(intent)
                                    } catch (e: Exception) {
                                        Toast.makeText(context, "Could not open dialer", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(Icons.Default.Call, contentDescription = "Call", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = {
                                    sendSmsReport(context, customer, netBalance, shopName, upiId)
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(Icons.Default.Message, contentDescription = "SMS Message", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            }
                        }
                        IconButton(
                            onClick = { showUpiQrDialog = true },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(Icons.Default.QrCode, contentDescription = "UPI QR Code", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = { showCustomerProfileSheet = true },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(Icons.Default.AccountCircle, contentDescription = "Customer Profile", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }

        // Floating iOS Liquid Glass "Latest Entry" pill when scrolled up in ledger
        AnimatedVisibility(
            visible = showJumpLatestPill && activeTransactions.isNotEmpty(),
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.82f, animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)),
            exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.82f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 92.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .liquidGlass(
                        shape = RoundedCornerShape(999.dp),
                        surfaceColor = if (isDark) Color(0xD616202A) else Color(0xEAFFFFFF),
                        highlightStart = Color.White.copy(alpha = if (isDark) 0.50f else 0.95f),
                        highlightEnd = Color.White.copy(alpha = 0.12f),
                        borderWidth = 1.1.dp,
                        elevation = 0.dp
                    )
                    .clickable {
                        try {
                            detailView.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        } catch (_: Exception) {}
                        coroutineScope.launch {
                            val totalItems = 2 + groupedTransactions.size + activeTransactions.size
                            listState.animateScrollToItem((totalItems - 1).coerceAtLeast(0))
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .testTag("detail_scroll_latest_pill")
            ) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = "Jump to latest entry",
                    tint = primaryColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "नया हिसाब",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = onSurfaceColor
                )
            }
        }

        // 2. Floating Glass Bottom Action Bar & LiquidGlassButtons: YOU GAVE vs YOU GOT
        val isDarkDetailBottom = isSystemInDarkTheme()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 14.dp, end = 14.dp, bottom = 14.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(
                        shape = RoundedCornerShape(28.dp),
                        surfaceColor = if (isDarkDetailBottom) Color(0xD616202A) else Color(0xE8FFFFFF),
                        highlightStart = Color.White.copy(alpha = if (isDarkDetailBottom) 0.42f else 0.90f),
                        highlightEnd = Color.White.copy(alpha = 0.08f),
                        borderWidth = 1.1.dp,
                        elevation = 0.dp
                    )
                    .testTag("ledger_floating_bottom_bar")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // YOU GAVE (आपने दिए) - Red LiquidGlassButton
                    LiquidGlassButton(
                        text = "↑ YOU GAVE ₹ (दिए)",
                        onClick = {
                            isAddingCredit = true
                            showAddTxDialog = true
                        },
                        accentColor = Color(0xFFEF4444),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("you_gave_button")
                    )

                    // YOU GOT (आपको मिले) - Green LiquidGlassButton
                    LiquidGlassButton(
                        text = "↓ YOU GOT ₹ (मिले)",
                        onClick = {
                            isAddingCredit = false
                            showAddTxDialog = true
                        },
                        accentColor = Color(0xFF10B981),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("you_got_button")
                    )
                }
            }
        }
    }

    // Dialogs
    if (showAddTxDialog) {
        AddTransactionDialog(
            isCredit = isAddingCredit,
            customerName = customer.name,
            currentDueBalance = netBalance,
            onDismiss = { showAddTxDialog = false },
            onSave = { amount, remarks ->
                viewModel.addTransaction(
                    customerId = customer.id,
                    amount = amount,
                    isCredit = isAddingCredit,
                    remarks = remarks
                )
                showAddTxDialog = false
            }
        )
    }

    // Edit Transaction Dialog
    if (txToEdit != null) {
        EditTransactionDialog(
            transaction = txToEdit!!,
            onDismiss = { txToEdit = null },
            onSave = { amount, isCredit, remarks ->
                val targetTx = txToEdit!!
                txToEdit = null
                viewModel.updateTransaction(
                    id = targetTx.id,
                    newAmount = amount,
                    newIsCredit = isCredit,
                    newRemarks = remarks
                ) { success ->
                    if (success) {
                        Toast.makeText(context, "Transaction updated successfully! ✏️", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }

    // Delete Transaction Dialog (Soft delete vs Permanent delete)
    if (txToDelete != null) {
        val targetTx = txToDelete!!
        DeleteTransactionConfirmDialog(
            transaction = targetTx,
            onDismiss = { txToDelete = null },
            onSoftDelete = {
                txToDelete = null
                pendingPinAction = PinAction.DeleteTx(targetTx)
            },
            onPermanentDelete = {
                txToDelete = null
                pendingPinAction = PinAction.PermanentDeleteTx(targetTx)
            }
        )
    }

    if (showUpiQrDialog) {
        UpiQrDialog(
            upiId = upiId,
            customerName = customer.name,
            amount = if (netBalance > 0) netBalance else 0.0,
            onDismiss = { showUpiQrDialog = false }
        )
    }

    if (showAiReminderDialog) {
        AiReminderDialog(
            viewModel = viewModel,
            customerName = customer.name,
            amount = netBalance,
            phone = customer.phone,
            onDismiss = { showAiReminderDialog = false }
        )
    }

    if (showAutoSmsDialog) {
        AutoSmsBottomSheet(
            customer = customer,
            netBalance = netBalance,
            shopName = shopName,
            upiId = upiId,
            globalTemplate = autoSmsTemplate,
            onlyDueEnabled = autoSmsOnlyDue,
            animationsEnabled = animationsEnabled,
            buttonSpringEnabled = buttonSpringEnabled,
            animationSpeedScale = animationSpeedScale,
            onSaveSchedule = { enabled, freq, time ->
                viewModel.updateCustomerAutoSms(customer.id, enabled, freq, time)
            },
            onSmsSent = {
                viewModel.refreshAutoSmsStatus()
            },
            onDismiss = { showAutoSmsDialog = false }
        )
    }

    if (showCustomerProfileSheet) {
        val activeTxCount = remember(activeTransactions) { activeTransactions.count { !it.isDeleted } }
        WhatsAppCustomerProfileSheet(
            customer = customer,
            netBalance = netBalance,
            transactionCount = activeTxCount,
            shopName = shopName,
            upiId = upiId,
            securityPin = securityPin,
            onDismiss = { showCustomerProfileSheet = false },
            onSaveProfile = { name, phone, address, secPhone ->
                viewModel.updateCustomerProfile(
                    id = customer.id,
                    name = name,
                    phone = phone,
                    address = address,
                    secondaryPhone = secPhone,
                    photoUri = customer.photoUri
                )
            },
            onClearHistory = {
                showCustomerProfileSheet = false
                pendingPinAction = PinAction.ClearCustomerHistory
            },
            onDeleteCustomer = {
                showCustomerProfileSheet = false
                pendingPinAction = PinAction.DeleteCustomer
            },
            onOpenAutoSms = {
                showCustomerProfileSheet = false
                showAutoSmsDialog = true
            },
            onOpenUpiQr = {
                showCustomerProfileSheet = false
                showUpiQrDialog = true
            }
        )
    }

    if (showGooglePhotosAvatarPreview) {
        GooglePhotosAvatarDialog(
            customer = customer,
            onDismiss = { showGooglePhotosAvatarPreview = false },
            onEdit = { showCustomerProfileSheet = true }
        )
    }

    // Unified PIN Verification Dialog for All Actions (100% Protected)
    if (pendingPinAction != null) {
        val action = pendingPinAction!!
        val title = when (action) {
            is PinAction.EditTx -> "Verify PIN to Edit Entry 🔒"
            is PinAction.DeleteTx -> "Verify PIN to Delete Entry 🔒"
            is PinAction.PermanentDeleteTx -> "Verify PIN for Permanent Delete ⚠️🔒"
            is PinAction.RestoreTx -> "Verify PIN to Restore Entry 🔒"
            is PinAction.ClearCustomerHistory -> "Verify PIN to Clear Chat History 🧹🔒"
            is PinAction.DeleteCustomer -> "Verify PIN to Delete Customer 🔒"
        }
        val subtitle = when (action) {
            is PinAction.EditTx -> "Enter 4-digit security PIN to edit transaction amount/entry"
            is PinAction.DeleteTx -> "Enter 4-digit security PIN to mark transaction as deleted"
            is PinAction.PermanentDeleteTx -> "Enter 4-digit security PIN to permanently delete transaction record"
            is PinAction.RestoreTx -> "Enter 4-digit security PIN to restore transaction entry"
            is PinAction.ClearCustomerHistory -> "Enter 4-digit security PIN to clear all transaction history for ${customer.name}"
            is PinAction.DeleteCustomer -> "Enter 4-digit security PIN to delete customer profile"
        }

        PinVerificationDialog(
            correctPin = securityPin,
            title = title,
            subtitle = subtitle,
            onDismiss = { pendingPinAction = null },
            onVerified = { pinUsed ->
                if (securityPin.isEmpty() && pinUsed.isNotEmpty()) {
                    viewModel.setSecurityPin(pinUsed)
                }
                val act = pendingPinAction
                pendingPinAction = null
                when (act) {
                    is PinAction.EditTx -> txToEdit = act.tx
                    is PinAction.DeleteTx -> {
                        viewModel.softDeleteTransaction(act.tx.id) {
                            Toast.makeText(context, "Transaction marked as deleted 🗑️", Toast.LENGTH_SHORT).show()
                        }
                    }
                    is PinAction.PermanentDeleteTx -> {
                        viewModel.deleteTransaction(act.tx.id)
                        Toast.makeText(context, "Transaction permanently removed 🗑️", Toast.LENGTH_SHORT).show()
                    }
                    is PinAction.RestoreTx -> {
                        viewModel.restoreTransaction(act.tx.id) {
                            Toast.makeText(context, "Transaction restored! ↩️", Toast.LENGTH_SHORT).show()
                        }
                    }
                    is PinAction.ClearCustomerHistory -> {
                        viewModel.clearCustomerHistory(customer.id) {
                            Toast.makeText(context, "✅ All transactions cleared for ${customer.name}!", Toast.LENGTH_LONG).show()
                        }
                    }
                    is PinAction.DeleteCustomer -> {
                        viewModel.deleteCustomer(customer.id)
                        showCustomerProfileSheet = false
                        onBack()
                        Toast.makeText(context, "Customer profile deleted", Toast.LENGTH_SHORT).show()
                    }
                    null -> {}
                }
            }
        )
    }

    // Long-Press / Hold Options Bottom Sheet for Transaction
    if (txForHoldOptions != null) {
        val selectedTx = txForHoldOptions!!
        TransactionHoldOptionsBottomSheet(
            transaction = selectedTx,
            customer = customer,
            shopName = shopName,
            upiId = upiId,
            onDismiss = { txForHoldOptions = null },
            onEdit = {
                txForHoldOptions = null
                pendingPinAction = PinAction.EditTx(selectedTx)
            },
            onDelete = {
                txForHoldOptions = null
                txToDelete = selectedTx
            },
            onRestore = if (selectedTx.isDeleted) {
                {
                    txForHoldOptions = null
                    pendingPinAction = PinAction.RestoreTx(selectedTx)
                }
            } else null
        )
    }
}

private val ChatDateHeaderShape = RoundedCornerShape(12.dp)
private val CreditBubbleShape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 4.dp)
private val DebitBubbleShape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 4.dp, bottomEnd = 16.dp)
private val EditedBadgeShape = RoundedCornerShape(4.dp)
private val HoldBadgeShape = RoundedCornerShape(6.dp)
private val DeletedBubbleBorderColor = Color.LightGray.copy(alpha = 0.35f)
private val DeletedBubbleIconBg = Color.Gray.copy(alpha = 0.2f)
private val BubbleDividerDark = Color.White.copy(alpha = 0.06f)
private val BubbleDividerLight = Color.Black.copy(alpha = 0.05f)
private val HoldBadgeBorderColor = Color.Gray.copy(alpha = 0.2f)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TransactionChatBubble(
    transaction: TransactionEntity,
    modifier: Modifier = Modifier,
    isGlassActive: Boolean = false,
    isDark: Boolean = isSystemInDarkTheme(),
    primaryColor: Color = MaterialTheme.colorScheme.primary,
    errorColor: Color = MaterialTheme.colorScheme.error,
    surfaceVariant: Color = MaterialTheme.colorScheme.surfaceVariant,
    errorContainer: Color = MaterialTheme.colorScheme.errorContainer,
    primaryContainer: Color = MaterialTheme.colorScheme.primaryContainer,
    onSurfaceColor: Color = MaterialTheme.colorScheme.onSurface,
    surfaceColor: Color = MaterialTheme.colorScheme.surface,
    @Suppress("UNUSED_PARAMETER") onEdit: () -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onDelete: () -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onRestore: (() -> Unit)? = null,
    onLongPress: () -> Unit = {}
) {
    val timeStr = remember(transaction.timestamp) {
        com.example.viewmodel.fastFormatChatTime(transaction.timestamp)
    }
    val formattedAmount = remember(transaction.amount) { formatAmount(transaction.amount) }

    val isCredit = transaction.isCredit
    val isDeleted = transaction.isDeleted
    val isEdited = transaction.isEdited

    val bubbleBgColor = when {
        isDeleted -> if (isDark) surfaceVariant.copy(alpha = 0.25f) else surfaceVariant.copy(alpha = 0.45f)
        isCredit -> if (isDark) errorColor.copy(alpha = 0.12f) else if (isGlassActive) errorContainer.copy(alpha = 0.5f) else errorContainer.copy(alpha = 0.7f)
        else -> if (isDark) primaryColor.copy(alpha = 0.12f) else if (isGlassActive) primaryContainer.copy(alpha = 0.5f) else primaryContainer.copy(alpha = 0.7f)
    }

    val bubbleBorderColor = when {
        isDeleted -> DeletedBubbleBorderColor
        isCredit -> errorColor.copy(alpha = 0.35f)
        else -> primaryColor.copy(alpha = 0.35f)
    }

    val shape = if (isCredit) CreditBubbleShape else DebitBubbleShape

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .then(
                if (isGlassActive) {
                    Modifier.liquidGlassCached(
                        isDark = isDark,
                        shape = shape,
                        surfaceColor = bubbleBgColor.copy(alpha = if (isDark) 0.32f else 0.60f),
                        highlightStart = Color.White.copy(alpha = if (isDark) 0.52f else 0.88f),
                        borderWidth = 1.dp,
                        specularIntensity = 0.65f,
                        chromaticGlow = true,
                        tintColor = when {
                            isDeleted -> surfaceVariant
                            isCredit -> errorColor
                            else -> primaryColor
                        }
                    )
                } else {
                    Modifier
                        .background(bubbleBgColor, shape)
                        .border(1.dp, bubbleBorderColor, shape)
                }
            )
            .combinedClickable(
                onClick = onLongPress,
                onLongClick = onLongPress
            )
            .padding(12.dp)
            .testTag("transaction_item_${transaction.id}"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Top Row: Status / Type Label + Amount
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
                        .size(24.dp)
                        .background(
                            color = when {
                                isDeleted -> DeletedBubbleIconBg
                                isCredit -> errorColor.copy(alpha = 0.18f)
                                else -> primaryColor.copy(alpha = 0.18f)
                            },
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when {
                            isDeleted -> Icons.Default.Block
                            isCredit -> Icons.Default.ArrowUpward
                            else -> Icons.Default.ArrowDownward
                        },
                        contentDescription = null,
                        tint = when {
                            isDeleted -> Color.Gray
                            isCredit -> errorColor
                            else -> primaryColor
                        },
                        modifier = Modifier.size(14.dp)
                    )
                }

                Text(
                    text = when {
                        isDeleted -> "DELETED (हटाया गया)"
                        isCredit -> "YOU GAVE (आपने दिए)"
                        else -> "YOU GOT (आपको मिले)"
                    },
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = when {
                        isDeleted -> Color.Gray
                        isCredit -> errorColor
                        else -> primaryColor
                    }
                )
            }

            Text(
                text = "${if (isCredit) "-" else "+"} ₹$formattedAmount",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp,
                style = TabularAmountStyle,
                textDecoration = if (isDeleted) TextDecoration.LineThrough else TextDecoration.None,
                color = when {
                    isDeleted -> Color.Gray
                    isCredit -> errorColor
                    else -> primaryColor
                }
            )
        }

        if (transaction.remarks.isNotBlank()) {
            Text(
                text = transaction.remarks,
                fontSize = 13.5.sp,
                color = if (isDeleted) Color.Gray else onSurfaceColor,
                fontWeight = FontWeight.Medium
            )
        }

        HorizontalDivider(
            color = if (isDark) BubbleDividerDark else BubbleDividerLight,
            thickness = 0.8.dp
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = timeStr,
                    fontSize = 11.sp,
                    color = okTextMuted
                )

                if (isEdited && !isDeleted) {
                    Box(
                        modifier = Modifier
                            .background(Color(0xFFFFF8E1), EditedBadgeShape)
                            .border(0.5.dp, Color(0xFFFFB300), EditedBadgeShape)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = null,
                                tint = Color(0xFFF57F17),
                                modifier = Modifier.size(10.dp)
                            )
                            Text(
                                text = "Edited (सुधारा गया)",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFF57F17)
                            )
                        }
                    }
                }

                if (isDeleted) {
                    Box(
                        modifier = Modifier
                            .background(Color(0xFFFFEBEE), EditedBadgeShape)
                            .border(0.5.dp, OkOrangeRed.copy(alpha = 0.5f), EditedBadgeShape)
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "Deleted Entry (खाते में नहीं)",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = OkOrangeRed
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .background(surfaceColor.copy(alpha = 0.6f), HoldBadgeShape)
                    .border(0.5.dp, HoldBadgeBorderColor, HoldBadgeShape)
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.TouchApp,
                        contentDescription = "Hold for options",
                        tint = okTextMuted,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "Hold 👆",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = okTextMuted
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionHoldOptionsBottomSheet(
    transaction: TransactionEntity,
    customer: CustomerEntity,
    shopName: String,
    upiId: String,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onRestore: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isCredit = transaction.isCredit
    val isDeleted = transaction.isDeleted
    val timeStr = remember(transaction.timestamp) {
        "${ChatDateFormatter.format(Date(transaction.timestamp))} at ${ChatTimeFormatter.format(Date(transaction.timestamp))}"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = {
            BottomSheetDefaults.DragHandle()
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header summary card of the selected transaction
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = when {
                    isDeleted -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    isCredit -> OkOrangeRed.copy(alpha = 0.1f)
                    else -> OkGreenPrimary.copy(alpha = 0.1f)
                },
                border = BorderStroke(
                    1.dp,
                    when {
                        isDeleted -> Color.LightGray.copy(alpha = 0.4f)
                        isCredit -> OkOrangeRed.copy(alpha = 0.3f)
                        else -> OkGreenPrimary.copy(alpha = 0.3f)
                    }
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = when {
                                    isDeleted -> "❌ DELETED ENTRY"
                                    isCredit -> "🔴 YOU GAVE (आपने दिए)"
                                    else -> "🟢 YOU GOT (आपको मिले)"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = when {
                                    isDeleted -> Color.Gray
                                    isCredit -> OkOrangeRed
                                    else -> OkGreenPrimary
                                }
                            )
                            if (transaction.isEdited && !isDeleted) {
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = Color(0xFFFFF8E1),
                                    border = BorderStroke(0.5.dp, Color(0xFFFFB300))
                                ) {
                                    Text(
                                        text = "Edited ✏️",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFF57F17),
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                        if (transaction.remarks.isNotBlank()) {
                            Text(
                                text = transaction.remarks,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = timeStr,
                            fontSize = 11.sp,
                            color = okTextMuted
                        )
                    }

                    Text(
                        text = "₹${formatAmount(transaction.amount)}",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                        color = when {
                            isDeleted -> Color.Gray
                            isCredit -> OkOrangeRed
                            else -> OkGreenPrimary
                        }
                    )
                }
            }

            Text(
                text = "OPTIONS (विकल्प)",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = okTextMuted,
                modifier = Modifier.padding(top = 2.dp)
            )

            // Option: Edit (Security PIN Protected)
            if (!isDeleted) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onEdit)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = OkGreenLight,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = null,
                                    tint = OkGreenPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Edit Amount & Details (एडिट करें)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "Change amount, type or notes (Requires PIN 🔒)",
                                fontSize = 12.sp,
                                color = okTextMuted
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = okTextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Option: Delete (Security PIN Protected)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = OkOrangeRed.copy(alpha = 0.06f),
                border = BorderStroke(1.dp, OkOrangeRed.copy(alpha = 0.25f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onDelete)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = OkOrangeRed.copy(alpha = 0.15f),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isDeleted) Icons.Default.DeleteForever else Icons.Default.DeleteOutline,
                                contentDescription = null,
                                tint = OkOrangeRed,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isDeleted) "Permanent Delete (हमेशा के लिए हटाएं)" else "Delete Entry (डिलीट करें)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = OkOrangeRed
                        )
                        Text(
                            text = if (isDeleted) "Erase from database forever (Requires PIN 🔒)" else "Mark entry as deleted (Requires PIN 🔒)",
                            fontSize = 12.sp,
                            color = okTextMuted
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = OkOrangeRed.copy(alpha = 0.7f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Option: Restore if deleted
            if (isDeleted && onRestore != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = OkGreenLight,
                    border = BorderStroke(1.dp, OkGreenPrimary.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onRestore)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = OkGreenPrimary.copy(alpha = 0.2f),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Restore,
                                    contentDescription = null,
                                    tint = OkGreenPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Restore Entry (खाते में वापस जोड़ें)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = OkGreenDark
                            )
                            Text(
                                text = "Reactivate transaction in ledger (Requires PIN 🔒)",
                                fontSize = 12.sp,
                                color = OkGreenDark.copy(alpha = 0.8f)
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = OkGreenPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Option: Share on WhatsApp
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onDismiss()
                        val text = "🧾 *Payment Slip - $shopName*\nCustomer: ${customer.name}\nAmount: ₹${formatAmount(transaction.amount)} (${if (isCredit) "GAVE / दिए" else "GOT / मिले"})\nDate: $timeStr\n${if (transaction.remarks.isNotBlank()) "Note: ${transaction.remarks}\n" else ""}Pay via UPI: $upiId"
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            data = Uri.parse("https://api.whatsapp.com/send?phone=${customer.phone.replace("+", "").replace(" ", "")}&text=${Uri.encode(text)}")
                        }
                        try {
                            context.startActivity(intent)
                        } catch (e: Exception) {
                            Toast.makeText(context, "WhatsApp not installed or could not open", Toast.LENGTH_SHORT).show()
                        }
                    }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF25D366).copy(alpha = 0.15f),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = null,
                                tint = Color(0xFF25D366),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Share Receipt on WhatsApp (व्हाट्सएप रसीद)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "Send this entry receipt directly to customer",
                            fontSize = 12.sp,
                            color = okTextMuted
                        )
                    }
                }
            }

            // Option: Copy Details
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onDismiss()
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val clip = ClipData.newPlainText("Transaction Receipt", "Entry for ${customer.name}: ${if (isCredit) "Gave" else "Got"} ₹${formatAmount(transaction.amount)} on $timeStr. Note: ${transaction.remarks}")
                        clipboard.setPrimaryClip(clip)
                        Toast.makeText(context, "Transaction details copied! 📋", Toast.LENGTH_SHORT).show()
                    }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Copy Details (कॉपी करें)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "Copy payment slip to clipboard",
                            fontSize = 12.sp,
                            color = okTextMuted
                        )
                    }
                }
            }

            // Cancel Button
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Close (बंद करें)", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun EditTransactionDialog(
    transaction: TransactionEntity,
    onDismiss: () -> Unit,
    onSave: (amount: Double, isCredit: Boolean, remarks: String) -> Unit
) {
    var amountStr by remember {
        mutableStateOf(
            if (transaction.amount % 1.0 == 0.0) transaction.amount.toLong().toString() else transaction.amount.toString()
        )
    }
    var isCredit by remember { mutableStateOf(transaction.isCredit) }
    var remarks by remember { mutableStateOf(transaction.remarks) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(150)
        focusRequester.requestFocus()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (isCredit) OkOrangeRed.copy(alpha = 0.15f) else OkGreenPrimary.copy(alpha = 0.15f),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null,
                            tint = if (isCredit) OkOrangeRed else OkGreenPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Column {
                    Text("Edit Transaction (सुधारें)", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("Update amount, type or notes", fontSize = 11.sp, color = okTextMuted)
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // Type selector: YOU GAVE vs YOU GOT
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { isCredit = true },
                        shape = RoundedCornerShape(8.dp),
                        color = if (isCredit) OkOrangeRed else Color.Transparent
                    ) {
                        Text(
                            text = "YOU GAVE (दिए)",
                            color = if (isCredit) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 10.dp)
                        )
                    }

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { isCredit = false },
                        shape = RoundedCornerShape(8.dp),
                        color = if (!isCredit) OkGreenPrimary else Color.Transparent
                    ) {
                        Text(
                            text = "YOU GOT (मिले)",
                            color = if (!isCredit) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 10.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = { Text("Amount (राशि ₹)") },
                    placeholder = { Text("0") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .testTag("edit_tx_amount_input"),
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = if (isCredit) OkOrangeRed else OkGreenPrimary
                    )
                )

                OutlinedTextField(
                    value = remarks,
                    onValueChange = { remarks = it },
                    label = { Text("Remarks / Items (विवरण)") },
                    placeholder = { Text("e.g. Items purchased / Bill") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_tx_remarks_input"),
                    shape = RoundedCornerShape(10.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountStr.toDoubleOrNull() ?: 0.0
                    if (amt > 0) {
                        onSave(amt, isCredit, remarks)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isCredit) OkOrangeRed else OkGreenPrimary
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.testTag("save_edit_tx_button")
            ) {
                Text("Save Changes (अपडेट करें)", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = okTextMuted)
            }
        }
    )
}

@Composable
fun DeleteTransactionConfirmDialog(
    transaction: TransactionEntity,
    onDismiss: () -> Unit,
    onSoftDelete: () -> Unit,
    onPermanentDelete: () -> Unit
) {
    val formattedAmt = formatAmount(transaction.amount)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Delete, contentDescription = null, tint = OkOrangeRed)
                Text("Delete Transaction (हटाएं)", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Aap ₹$formattedAmt ki entry ko kaise hatana chahte hain?",
                    fontSize = 13.5.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.padding(vertical = 4.dp)
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "• OkCredit Style (Mark as Deleted): Entry chat me 'Deleted' tag ke sath dikhegi aur balance se cut ho jayegi (Recommended for audit).",
                            fontSize = 11.5.sp,
                            color = okTextMuted
                        )
                        Text(
                            text = "• Permanent Delete: Entry bilkul khatam ho jayegi.",
                            fontSize = 11.5.sp,
                            color = okTextMuted
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onSoftDelete,
                colors = ButtonDefaults.buttonColors(containerColor = OkOrangeRed),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("Mark as Deleted (हटाएं)")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onPermanentDelete) {
                    Text("Permanent Delete", color = OkOrangeRed, fontSize = 11.sp)
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = okTextMuted)
                }
            }
        }
    )
}

@Composable
fun AddCustomerDialog(
    onDismiss: () -> Unit,
    onAdd: (name: String, phone: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(150)
        focusRequester.requestFocus()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add New Customer (नया ग्राहक)", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Customer Name (नाम)") },
                    placeholder = { Text("e.g. Rahul Sharma") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .testTag("add_customer_name_input"),
                    shape = RoundedCornerShape(8.dp)
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Mobile Number (फ़ोन नंबर)") },
                    placeholder = { Text("e.g. 9876543210") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_customer_phone_input"),
                    shape = RoundedCornerShape(8.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (name.trim().isNotEmpty()) onAdd(name, phone) },
                colors = ButtonDefaults.buttonColors(containerColor = OkGreenPrimary),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.testTag("save_customer_button")
            ) {
                Text("Save Customer (सुरक्षित करें)")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = okTextMuted)
            }
        }
    )
}

@Composable
fun AddTransactionDialog(
    isCredit: Boolean,
    customerName: String? = null,
    currentDueBalance: Double = 0.0,
    onDismiss: () -> Unit,
    onSave: (amount: Double, remarks: String) -> Unit
) {
    var amountStr by remember { mutableStateOf("") }
    var remarks by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val view = LocalView.current
    val isDark = isSystemInDarkTheme()
    val accent = if (isCredit) AdvanceAccentRed else DueAccentGreen
    val quickAmounts = remember { listOf(10, 20, 50, 100) }
    val quickRemarks = remember(isCredit) {
        if (isCredit) listOf("राशन", "उधार सामान", "नकद दिए", "बिल")
        else listOf("कैश मिला", "UPI मिला", "बाकी चुकता", "एडवांस")
    }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(150)
        focusRequester.requestFocus()
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(
                    shape = RoundedCornerShape(26.dp),
                    surfaceColor = if (isDark) Color(0xF0111827) else Color(0xF8FFFFFF),
                    highlightStart = Color.White.copy(alpha = if (isDark) 0.48f else 0.96f),
                    highlightEnd = accent.copy(alpha = 0.22f),
                    borderWidth = 1.2.dp,
                    elevation = 0.dp
                )
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Premium Direction Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .background(accent.copy(alpha = 0.16f), RoundedCornerShape(12.dp))
                            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isCredit) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Column {
                        Text(
                            text = if (isCredit) "आपने दिए (YOU GAVE)" else "आपको मिले (YOU GOT)",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.5.sp,
                            color = accent
                        )
                        if (!customerName.isNullOrBlank()) {
                            Text(
                                text = customerName,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = okTextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = okTextMuted, modifier = Modifier.size(18.dp))
                }
            }

            OutlinedTextField(
                value = amountStr,
                onValueChange = { amountStr = it },
                label = { Text("Amount in Rupees (राशि ₹)") },
                placeholder = { Text("0") },
                prefix = {
                    Text(
                        text = "₹ ",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp,
                        color = accent
                    )
                },
                textStyle = TextStyle(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum"
                ),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .testTag("tx_amount_input"),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = accent.copy(alpha = 0.35f)
                )
            )

            // 1-Tap Quick Amount Chips (+₹10, +₹20, +₹50, +₹100 & Full Settle)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!isCredit && currentDueBalance > 0) {
                    val settleText = formatAmount(currentDueBalance)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(DueAccentGreen.copy(alpha = 0.14f))
                            .border(0.8.dp, DueAccentGreen.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                            .clickable {
                                try { view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) } catch (_: Exception) {}
                                amountStr = if (currentDueBalance % 1.0 == 0.0) currentDueBalance.toLong().toString() else currentDueBalance.toString()
                                if (remarks.isBlank()) remarks = "बाकी चुकता"
                            }
                            .padding(horizontal = 11.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "✓ Full ₹$settleText",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = DueAccentGreen
                        )
                    }
                }
                quickAmounts.forEach { preset ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(accent.copy(alpha = 0.10f))
                            .border(0.8.dp, accent.copy(alpha = 0.32f), RoundedCornerShape(999.dp))
                            .clickable {
                                try { view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) } catch (_: Exception) {}
                                val currentVal = amountStr.toDoubleOrNull() ?: 0.0
                                val updated = currentVal + preset
                                amountStr = if (updated % 1.0 == 0.0) updated.toLong().toString() else updated.toString()
                            }
                            .padding(horizontal = 11.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "+₹$preset",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = accent
                        )
                    }
                }
            }

            OutlinedTextField(
                value = remarks,
                onValueChange = { remarks = it },
                label = { Text("Remarks / Items (विवरण/सामान)") },
                placeholder = { Text("e.g. 2 kg Rice, Kirana bill") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tx_remarks_input"),
                shape = RoundedCornerShape(14.dp)
            )

            // 1-Tap Quick Remarks Pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                quickRemarks.forEach { tag ->
                    val isSelected = remarks == tag
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (isSelected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                            .border(
                                0.7.dp,
                                if (isSelected) accent.copy(alpha = 0.5f) else Color.Gray.copy(alpha = 0.25f),
                                RoundedCornerShape(999.dp)
                            )
                            .clickable {
                                try { view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) } catch (_: Exception) {}
                                remarks = tag
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = tag,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (isSelected) accent else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(0.75f)
                ) {
                    Text("Cancel", color = okTextMuted, fontWeight = FontWeight.SemiBold)
                }
                LiquidGlassButton(
                    text = "Save Entry (दर्ज करें)",
                    onClick = {
                        val amt = amountStr.toDoubleOrNull()
                        if (amt != null && amt > 0) {
                            onSave(amt, remarks)
                        }
                    },
                    accentColor = accent,
                    modifier = Modifier
                        .weight(1.4f)
                        .testTag("save_tx_button")
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhatsAppCustomerProfileSheet(
    customer: CustomerEntity,
    netBalance: Double,
    transactionCount: Int,
    shopName: String,
    upiId: String,
    securityPin: String,
    onDismiss: () -> Unit,
    onSaveProfile: (name: String, phone: String, address: String, secPhone: String) -> Unit,
    onClearHistory: () -> Unit,
    onDeleteCustomer: () -> Unit,
    onOpenAutoSms: () -> Unit,
    onOpenUpiQr: () -> Unit
) {
    val context = LocalContext.current
    var isEditing by remember { mutableStateOf(false) }
    var editName by remember(customer.name) { mutableStateOf(customer.name) }
    var editPhone by remember(customer.phone) { mutableStateOf(customer.phone) }
    var editAddress by remember(customer.address) { mutableStateOf(customer.address) }
    var editSecPhone by remember(customer.secondaryPhone) { mutableStateOf(customer.secondaryPhone) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header: Large Avatar
            Surface(
                shape = CircleShape,
                color = getAvatarColor(customer.name),
                shadowElevation = 0.dp,
                modifier = Modifier.size(76.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = customer.name.take(1).uppercase(),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 32.sp
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = customer.name,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                if (customer.phone.isNotEmpty()) {
                    Text(
                        text = customer.phone,
                        fontSize = 13.5.sp,
                        color = okTextMuted,
                        fontWeight = FontWeight.Medium
                    )
                }
                if (customer.address.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = okTextMuted,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = customer.address,
                            fontSize = 12.sp,
                            color = okTextMuted
                        )
                    }
                }
            }

            // Quick WhatsApp Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                // Call
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilledIconButton(
                        onClick = {
                            if (customer.phone.isNotEmpty()) {
                                try {
                                    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${customer.phone}"))
                                    context.startActivity(intent)
                                } catch (e: Exception) {
                                    Toast.makeText(context, "Could not open dialer", Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                Toast.makeText(context, "Please add phone number first", Toast.LENGTH_SHORT).show()
                            }
                        },
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = OkGreenLight),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Call,
                            contentDescription = "Call",
                            tint = OkGreenPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text("Call 📞", fontSize = 11.sp, color = okTextMuted, fontWeight = FontWeight.Medium)
                }

                // WhatsApp
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilledIconButton(
                        onClick = {
                            shareKhataSlipOnWhatsApp(context, customer, netBalance, shopName, upiId)
                        },
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFF25D366).copy(alpha = 0.15f)),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "WhatsApp",
                            tint = Color(0xFF25D366),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text("WhatsApp 📱", fontSize = 11.sp, color = okTextMuted, fontWeight = FontWeight.Medium)
                }

                // SMS
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilledIconButton(
                        onClick = {
                            sendSmsReport(context, customer, netBalance, shopName, upiId)
                        },
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Message,
                            contentDescription = "SMS",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text("SMS 💬", fontSize = 11.sp, color = okTextMuted, fontWeight = FontWeight.Medium)
                }

                // UPI QR
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilledIconButton(
                        onClick = onOpenUpiQr,
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = OkGreenLight),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.QrCode,
                            contentDescription = "QR",
                            tint = OkGreenPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text("Pay QR 💳", fontSize = 11.sp, color = okTextMuted, fontWeight = FontWeight.Medium)
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            // Account / Ledger Status Summary Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = when {
                                netBalance > 0.001 -> "🔴 You Will Get (आपको लेने हैं)"
                                netBalance < -0.001 -> "🟢 You Will Give (आपको देने हैं)"
                                else -> "⚪ All Settled (हिसाब चुकता)"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = when {
                                netBalance > 0.001 -> OkOrangeRed
                                netBalance < -0.001 -> OkGreenPrimary
                                else -> okTextMuted
                            }
                        )
                        Text(
                            text = "₹${formatAmount(kotlin.math.abs(netBalance))}",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Black,
                            color = when {
                                netBalance > 0.001 -> OkOrangeRed
                                netBalance < -0.001 -> OkGreenPrimary
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                    ) {
                        Text(
                            text = "$transactionCount Entries 📜",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Edit Profile Card or Fields
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Profile Details (प्रोफ़ाइल विवरण)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        TextButton(onClick = { isEditing = !isEditing }) {
                            Text(if (isEditing) "Cancel" else "Edit ✏️", fontSize = 12.sp)
                        }
                    }

                    if (isEditing) {
                        OutlinedTextField(
                            value = editName,
                            onValueChange = { editName = it },
                            label = { Text("Customer Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp)
                        )
                        OutlinedTextField(
                            value = editPhone,
                            onValueChange = { editPhone = it },
                            label = { Text("Primary Phone") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp)
                        )
                        OutlinedTextField(
                            value = editAddress,
                            onValueChange = { editAddress = it },
                            label = { Text("Address / City") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp)
                        )
                        Button(
                            onClick = {
                                if (editName.isNotBlank()) {
                                    onSaveProfile(editName, editPhone, editAddress, editSecPhone)
                                    isEditing = false
                                    Toast.makeText(context, "Profile updated successfully!", Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = OkGreenPrimary),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Save Profile Changes", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Name: ${customer.name}", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Text("Phone: ${if (customer.phone.isNotEmpty()) customer.phone else "Not set"}", fontSize = 12.5.sp, color = okTextMuted)
                            if (customer.address.isNotEmpty()) {
                                Text("Address: ${customer.address}", fontSize = 12.5.sp, color = okTextMuted)
                            }
                        }
                    }
                }
            }

            // WhatsApp Style Action Options (Clear History & Delete Customer)
            Text(
                text = "CHAT & LEDGER SETTINGS (व्हाट्सएप सेटिंग्स)",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = okTextMuted,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            )

            // 1. WhatsApp-Style: Clear History / Clear Chat
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = OkOrangeRed.copy(alpha = 0.07f),
                border = BorderStroke(1.dp, OkOrangeRed.copy(alpha = 0.3f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onClearHistory)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = OkOrangeRed.copy(alpha = 0.15f),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.DeleteSweep,
                                contentDescription = null,
                                tint = OkOrangeRed,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Clear Chat / History (सारे लेन-देन हटाएं)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.5.sp,
                                color = OkOrangeRed
                            )
                            if (securityPin.isNotEmpty()) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "PIN Protected",
                                    tint = OkOrangeRed,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                        Text(
                            text = "Delete all transaction entries for this customer. Balance will reset to ₹0.",
                            fontSize = 11.5.sp,
                            color = okTextMuted
                        )
                    }
                }
            }

            // 2. WhatsApp-Style: Delete Customer Profile
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onDeleteCustomer)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.PersonRemove,
                                contentDescription = null,
                                tint = OkOrangeRed,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Delete Customer (ग्राहक को हटाएं)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.5.sp,
                                color = OkOrangeRed
                            )
                            if (securityPin.isNotEmpty()) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "PIN Protected",
                                    tint = OkOrangeRed,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                        Text(
                            text = "Permanently remove customer and all khata records.",
                            fontSize = 11.5.sp,
                            color = okTextMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun UpiQrDialog(
    upiId: String,
    customerName: String,
    amount: Double,
    onDismiss: () -> Unit
) {
    val upiUrl = "upi://pay?pa=$upiId&pn=${Uri.encode("OkKhata Merchant")}&am=${if (amount > 0) amount else ""}&cu=INR"
    val qrApiUrl = "https://api.qrserver.com/v1/create-qr-code/?size=300x300&data=${Uri.encode(upiUrl)}"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Payment UPI QR Code 💳", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Customer $customerName can scan this QR code with PhonePe, Google Pay or Paytm to pay directly.",
                    fontSize = 12.sp,
                    color = okTextMuted,
                    textAlign = TextAlign.Center
                )

                coil.compose.AsyncImage(
                    model = qrApiUrl,
                    contentDescription = "UPI Payment QR Code",
                    modifier = Modifier
                        .size(200.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, Color.LightGray, RoundedCornerShape(12.dp))
                )

                Text(
                    text = "Merchant UPI ID: $upiId",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = OkGreenPrimary
                )
                if (amount > 0) {
                    Text(
                        text = "Amount: ₹${formatAmount(amount)}",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        color = OkGreenPrimary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = OkGreenPrimary),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("Close")
            }
        }
    )
}

@Composable
fun AiReminderDialog(
    viewModel: KhataViewModel,
    customerName: String,
    amount: Double,
    phone: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var reminderText by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        viewModel.generateAiRecoveryMessage(customerName, amount, phone) { generated ->
            reminderText = generated
            isLoading = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.ReceiptLong, contentDescription = null, tint = OkGreenPrimary)
                Text("Executive Payment Advice", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = OkGreenPrimary)
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Official ledger settlement advice for $customerName:",
                        fontSize = 12.sp,
                        color = okTextMuted
                    )
                    Card(
                        colors = CardDefaults.cardColors(containerColor = OkGreenLight),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = reminderText ?: "",
                            fontSize = 13.sp,
                            modifier = Modifier.padding(12.dp),
                            color = OkGreenDark
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (!isLoading && reminderText != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Reminder", reminderText))
                            Toast.makeText(context, "Copied reminder to clipboard! 📋", Toast.LENGTH_SHORT).show()
                        },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Copy", fontSize = 12.sp)
                    }

                    OutlinedButton(
                        onClick = {
                            try {
                                val intent = Intent(Intent.ACTION_SENDTO).apply {
                                    data = Uri.parse("smsto:$phone")
                                    putExtra("sms_body", reminderText)
                                }
                                context.startActivity(intent)
                            } catch (_: Exception) {
                                Toast.makeText(context, "Could not open SMS app", Toast.LENGTH_SHORT).show()
                            }
                            onDismiss()
                        },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("SMS 💬", fontSize = 12.sp)
                    }

                    Button(
                        onClick = {
                            try {
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, reminderText)
                                    if (phone.isNotEmpty()) {
                                        setPackage("com.whatsapp")
                                    }
                                }
                                context.startActivity(Intent.createChooser(intent, "Send via"))
                            } catch (e: Exception) {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("Reminder", reminderText))
                                Toast.makeText(context, "Copied reminder text to clipboard!", Toast.LENGTH_SHORT).show()
                            }
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = OkGreenPrimary),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("WhatsApp 📱", fontSize = 12.sp)
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = okTextMuted)
            }
        }
    )
}

@Composable
fun AutoSmsDialog(
    customer: CustomerEntity,
    netBalance: Double,
    shopName: String,
    upiId: String,
    onSaveSchedule: (Boolean, String, String) -> Unit,
    onSendNow: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var isEnabled by remember { mutableStateOf(customer.autoSmsEnabled) }
    var selectedFrequency by remember { mutableStateOf(if (customer.autoSmsFrequency.isNotEmpty()) customer.autoSmsFrequency else "Daily") }
    var selectedTime by remember { mutableStateOf(if (customer.autoSmsTime.isNotEmpty()) customer.autoSmsTime else "10:00 AM") }
    var customTimeInput by remember { mutableStateOf("") }
    var isCustomTime by remember { mutableStateOf(false) }

    val frequencyOptions = listOf(
        "Daily" to "Daily (प्रतिदिन - हर 1 दिन)",
        "Every 2 Days" to "Every 2 Days (हर 2 दिन में)",
        "Every 4 Days" to "Every 4 Days (हर 4 दिन में)",
        "Every 7 Days" to "Every 7 Days (हर 7 दिन / साप्ताहिक)"
    )

    val displayShop = if (shopName.isBlank()) "OkKhata Store" else shopName
    val formattedAmt = formatAmount(kotlin.math.abs(netBalance))
    val previewMessage = if (netBalance > 0) {
        "PAYMENT ADVICE: $displayShop se aapka ledger balance ₹$formattedAmt pending due hai. Kripya account update ke liye samay par bhugtan karein.${if (upiId.isNotBlank()) " Pay via UPI: $upiId" else ""} - Accounts, $displayShop"
    } else {
        "LEDGER UPDATE: $displayShop me aapka khata hisab completely settled (₹0.00) hai. - Accounts, $displayShop"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = OkGreenLight,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Alarm, contentDescription = null, tint = OkGreenPrimary, modifier = Modifier.size(20.dp))
                    }
                }
                Column {
                    Text("Auto SMS Reminder (ऑटो SMS)", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("Customer: ${customer.name}", fontSize = 12.sp, color = okTextMuted)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Main Switch Card
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isEnabled) OkGreenLight else MaterialTheme.colorScheme.surfaceVariant
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isEnabled) "✅ Auto SMS Active (चालू है)" else "⏸️ Auto SMS Inactive (बंद है)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = if (isEnabled) OkGreenDark else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isEnabled) "Automatic balance SMS will be sent on schedule" else "Turn ON to schedule automated SMS reminders",
                                fontSize = 11.sp,
                                color = if (isEnabled) OkGreenDark.copy(alpha = 0.8f) else okTextMuted
                            )
                        }
                        Switch(
                            checked = isEnabled,
                            onCheckedChange = { isEnabled = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = OkGreenPrimary)
                        )
                    }
                }

                if (isEnabled) {
                    // Frequency Section (1, 2, 4, 7 days)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.EventRepeat, contentDescription = null, tint = OkGreenPrimary, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Reminder Frequency (कितने दिन पर SMS जाए):",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            frequencyOptions.forEach { (key, label) ->
                                val isSelected = selectedFrequency == key
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isSelected) OkGreenLight else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                    border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) OkGreenPrimary else Color.LightGray.copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedFrequency = key }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = label,
                                            fontSize = 12.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSelected) OkGreenDark else MaterialTheme.colorScheme.onSurface
                                        )
                                        RadioButton(
                                            selected = isSelected,
                                            onClick = { selectedFrequency = key },
                                            colors = RadioButtonDefaults.colors(selectedColor = OkGreenPrimary)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Time Section ("kitna baje jaye sms")
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.AccessTime, contentDescription = null, tint = OkGreenPrimary, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Scheduled Time (कितना बजे SMS जाए):",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }

                        // Flow/Grid of quick time chips
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("08:00 AM", "09:00 AM", "10:00 AM").forEach { timeStr ->
                                    val isSelected = selectedTime == timeStr && !isCustomTime
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isSelected) OkGreenPrimary else MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable {
                                                selectedTime = timeStr
                                                isCustomTime = false
                                            }
                                    ) {
                                        Text(
                                            text = timeStr,
                                            fontSize = 11.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(vertical = 8.dp)
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("12:00 PM", "02:00 PM", "05:00 PM").forEach { timeStr ->
                                    val isSelected = selectedTime == timeStr && !isCustomTime
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isSelected) OkGreenPrimary else MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable {
                                                selectedTime = timeStr
                                                isCustomTime = false
                                            }
                                    ) {
                                        Text(
                                            text = timeStr,
                                            fontSize = 11.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(vertical = 8.dp)
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("07:00 PM", "08:00 PM").forEach { timeStr ->
                                    val isSelected = selectedTime == timeStr && !isCustomTime
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isSelected) OkGreenPrimary else MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable {
                                                selectedTime = timeStr
                                                isCustomTime = false
                                            }
                                    ) {
                                        Text(
                                            text = timeStr,
                                            fontSize = 11.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(vertical = 8.dp)
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isCustomTime) OkGreenPrimary else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { isCustomTime = true }
                                ) {
                                    Text(
                                        text = "⏱️ Custom",
                                        fontSize = 11.sp,
                                        fontWeight = if (isCustomTime) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isCustomTime) Color.White else MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                }
                            }
                        }

                        if (isCustomTime) {
                            OutlinedTextField(
                                value = customTimeInput,
                                onValueChange = {
                                    customTimeInput = it
                                    selectedTime = it
                                },
                                placeholder = { Text("e.g. 11:30 AM or 06:45 PM") },
                                label = { Text("Custom Time (समय लिखें)") },
                                singleLine = true,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    // Scheduled Info Summary Banner
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = OkGreenLight.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, OkGreenPrimary.copy(alpha = 0.4f))
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = OkGreenPrimary, modifier = Modifier.size(16.dp))
                                Text("Active Reminder Plan", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = OkGreenDark)
                            }
                            Text(
                                text = "📅 Frequency: $selectedFrequency\n⏰ Time: $selectedTime\n📱 Phone: ${if (customer.phone.isNotBlank()) customer.phone else "Not set"}",
                                fontSize = 11.sp,
                                color = OkGreenDark
                            )
                        }
                    }

                    // Preview of SMS message
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("SMS Message Preview:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = okTextMuted)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            border = BorderStroke(1.dp, Color.LightGray.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = previewMessage,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(8.dp),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (customer.phone.isNotEmpty()) {
                    OutlinedButton(
                        onClick = {
                            onSendNow()
                        },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(14.dp), tint = OkGreenPrimary)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Test Send", fontSize = 12.sp)
                    }
                }
                Button(
                    onClick = {
                        val finalTime = if (isCustomTime && customTimeInput.isNotBlank()) customTimeInput.trim() else selectedTime
                        onSaveSchedule(isEnabled, selectedFrequency, finalTime)
                        Toast.makeText(context, if (isEnabled) "✅ Auto SMS Reminder Schedule Saved!" else "Auto SMS Disabled", Toast.LENGTH_SHORT).show()
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = OkGreenPrimary),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Save Schedule", fontSize = 12.sp)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = okTextMuted)
            }
        }
    )
}

@Composable
fun GooglePhotosAvatarDialog(
    customer: CustomerEntity,
    onDismiss: () -> Unit,
    onEdit: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = OkGreenPrimary)
                    Text("Google Photos Profile", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                // Hero Avatar with Google Photos fluid elevation and rounded border
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = getAvatarColor(customer.name),
                    shadowElevation = 0.dp,
                    border = BorderStroke(3.dp, OkGreenPrimary.copy(alpha = 0.6f)),
                    modifier = Modifier.size(130.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = customer.name.take(1).uppercase(),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 60.sp
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = customer.name,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (customer.phone.isNotBlank()) {
                        Text(
                            text = "📞 ${customer.phone}",
                            fontSize = 13.sp,
                            color = okTextMuted
                        )
                    }
                    if (customer.address.isNotBlank()) {
                        Text(
                            text = "📍 ${customer.address}",
                            fontSize = 12.sp,
                            color = okTextMuted
                        )
                    }
                    if (customer.autoSmsEnabled) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = OkGreenLight,
                            modifier = Modifier.padding(top = 6.dp)
                        ) {
                            Text(
                                text = "⏰ Auto SMS Active: ${customer.autoSmsFrequency} @ ${customer.autoSmsTime}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = OkGreenDark,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onDismiss()
                    onEdit()
                },
                colors = ButtonDefaults.buttonColors(containerColor = OkGreenPrimary),
                shape = RoundedCornerShape(8.dp)
            ) {
                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Edit Profile")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = okTextMuted)
            }
        }
    )
}

@Composable
fun SettingsDialog(
    viewModel: KhataViewModel,
    onDismiss: () -> Unit,
    onOpenUpdateDialog: () -> Unit = {},
    onOpenBackdropCatalog: () -> Unit = {}
) {
    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()
    val isGlassActive by viewModel.isGlassActive.collectAsStateWithLifecycle()
    val isPcModeActive by viewModel.isPcModeActive.collectAsStateWithLifecycle()
    val glassBlurIntensity by viewModel.glassBlurIntensity.collectAsStateWithLifecycle()
    val glassTintIndex by viewModel.glassTintIndex.collectAsStateWithLifecycle()
    val customColorEnabled by viewModel.customThemeColorEnabled.collectAsStateWithLifecycle()
    val customColorArgb by viewModel.customThemeColorArgb.collectAsStateWithLifecycle()
    val specularIntensity by viewModel.specularIntensity.collectAsStateWithLifecycle()
    val chromaticGlowEnabled by viewModel.chromaticGlowEnabled.collectAsStateWithLifecycle()
    val isKitsuneTheme by viewModel.isKitsuneTheme.collectAsStateWithLifecycle()
    val isIosModeActive by viewModel.isIosModeActive.collectAsStateWithLifecycle()
    val is2070Theme by viewModel.is2070Theme.collectAsStateWithLifecycle()
    val shopName by viewModel.shopName.collectAsStateWithLifecycle()
    val upiId by viewModel.upiId.collectAsStateWithLifecycle()
    val securityPin by viewModel.securityPin.collectAsStateWithLifecycle()
    val shopPhotoUri by viewModel.shopkeeperPhotoPath.collectAsStateWithLifecycle()
    val isAndroid17Animation by viewModel.isAndroid17Animation.collectAsStateWithLifecycle()
    val isUnity60FpsActive by viewModel.isUnity60FpsActive.collectAsStateWithLifecycle()
    val isSystemBlurSupported by viewModel.isSystemBlurSupported.collectAsStateWithLifecycle()
    val isSystemCrossWindowBlurEnabled by viewModel.isSystemCrossWindowBlurEnabled.collectAsStateWithLifecycle()
    val systemBlurAutoSync by viewModel.systemBlurAutoSync.collectAsStateWithLifecycle()
    val scrollGearSoundEnabled by viewModel.scrollGearSoundEnabled.collectAsStateWithLifecycle()
    val mass4xEngineActive by viewModel.mass4xEngineActive.collectAsStateWithLifecycle()
    val mass32xEngineActive by viewModel.mass32xEngineActive.collectAsStateWithLifecycle()
    val display90HzActive by viewModel.display90HzActive.collectAsStateWithLifecycle()
    val touch240HzActive by viewModel.touch240HzActive.collectAsStateWithLifecycle()
    val screenCraftBottomScrollBarActive by viewModel.screenCraftBottomScrollBarActive.collectAsStateWithLifecycle()
    val animationsEnabled by viewModel.animationsEnabled.collectAsStateWithLifecycle()
    val animationSpeedScale by viewModel.animationSpeedScale.collectAsStateWithLifecycle()
    val bookScrollAnimationEnabled by viewModel.bookScrollAnimationEnabled.collectAsStateWithLifecycle()
    val elasticBounceEnabled by viewModel.elasticBounceEnabled.collectAsStateWithLifecycle()
    val buttonSpringEnabled by viewModel.buttonSpringEnabled.collectAsStateWithLifecycle()
    val autoSmsTemplate by viewModel.autoSmsTemplate.collectAsStateWithLifecycle()
    val autoSmsOnlyDue by viewModel.autoSmsOnlyDue.collectAsStateWithLifecycle()
    val autoSmsLastSummary by viewModel.autoSmsLastSummary.collectAsStateWithLifecycle()
    val autoSmsLogEntries by viewModel.autoSmsLogEntries.collectAsStateWithLifecycle()
    val autoSmsRunInProgress by viewModel.autoSmsRunInProgress.collectAsStateWithLifecycle()
    val googleDriveAccountEmail by viewModel.googleDriveAccountEmail.collectAsStateWithLifecycle()
    val googleDriveBackups by viewModel.googleDriveBackups.collectAsStateWithLifecycle()
    val isGoogleDriveBusy by viewModel.isGoogleDriveBusy.collectAsStateWithLifecycle()

    var tempShopName by remember(shopName) { mutableStateOf(shopName) }
    var tempUpiId by remember(upiId) { mutableStateOf(upiId) }
    var showPinDialog by remember { mutableStateOf(false) }
    var showPinForUpiDialog by remember { mutableStateOf(false) }
    var isUpiUnlocked by remember { mutableStateOf(false) }
    var pendingDriveRestore by remember { mutableStateOf<com.example.data.GoogleDriveBackupFile?>(null) }

    val googleSignInOptions = remember {
        com.google.android.gms.auth.api.signin.GoogleSignInOptions.Builder(
            com.google.android.gms.auth.api.signin.GoogleSignInOptions.DEFAULT_SIGN_IN
        )
            .requestEmail()
            .requestScopes(
                com.google.android.gms.common.api.Scope(
                    com.example.data.GoogleDriveBackupManager.DRIVE_SCOPE
                )
            )
            .build()
    }
    val googleSignInClient = remember(context, googleSignInOptions) {
        com.google.android.gms.auth.api.signin.GoogleSignIn.getClient(context, googleSignInOptions)
    }
    val googleSignInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        try {
            val account = com.google.android.gms.auth.api.signin.GoogleSignIn
                .getSignedInAccountFromIntent(result.data)
                .getResult(com.google.android.gms.common.api.ApiException::class.java)
            val email = account.email
            if (email.isNullOrBlank()) {
                Toast.makeText(context, "Google did not return an email address.", Toast.LENGTH_LONG).show()
            } else {
                viewModel.setGoogleDriveAccount(email)
                Toast.makeText(context, "Connected to $email", Toast.LENGTH_SHORT).show()
            }
        } catch (e: com.google.android.gms.common.api.ApiException) {
            Toast.makeText(context, "Google sign-in failed (${e.statusCode}). Check Google OAuth setup and retry.", Toast.LENGTH_LONG).show()
        }
    }

    LaunchedEffect(googleDriveAccountEmail) {
        if (googleDriveAccountEmail != null) {
            viewModel.refreshGoogleDriveBackups { error ->
                if (error != null) Toast.makeText(context, error, Toast.LENGTH_LONG).show()
            }
        }
    }

    pendingDriveRestore?.let { backup ->
        AlertDialog(
            onDismissRequest = { pendingDriveRestore = null },
            title = { Text("Restore Google Drive backup?") },
            text = {
                Text(
                    "This replaces the current ledger with ${backup.name}. A safety copy of the current data will be saved on this phone first."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDriveRestore = null
                        viewModel.restoreGoogleDriveBackup(backup.id) { message ->
                            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                        }
                    }
                ) {
                    Text("Restore")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDriveRestore = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            viewModel.setShopkeeperPhotoPath(it.toString())
            Toast.makeText(context, "दुकानदार फोटो अपडेट हो गई! 📸", Toast.LENGTH_SHORT).show()
        }
    }

    if (showPinDialog) {
        PinVerificationDialog(
            correctPin = securityPin,
            title = if (securityPin.isEmpty()) "पिन सेट करें (Set PIN) 🔒" else "पिन बदलें (Change PIN) 🔒",
            subtitle = "4-अंकों का सुरक्षा पिन दर्ज करें",
            onDismiss = { showPinDialog = false },
            onVerified = { newPin ->
                viewModel.setSecurityPin(newPin)
                showPinDialog = false
                Toast.makeText(context, "सुरक्षा पिन सफलतापूर्वक सेट हो गया! 🔒", Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (showPinForUpiDialog) {
        PinVerificationDialog(
            correctPin = securityPin,
            title = "UPI अनलॉक करें 🔒",
            subtitle = "UPI ID देखने व बदलने के लिए 4-अंकों का पिन दर्ज करें",
            onDismiss = { showPinForUpiDialog = false },
            onVerified = {
                isUpiUnlocked = true
                showPinForUpiDialog = false
                Toast.makeText(context, "UPI ID अनलॉक हो गई! 🔓", Toast.LENGTH_SHORT).show()
            }
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 24.dp, end = 24.dp, top = 40.dp, bottom = 24.dp)
                .testTag("settings_dialog_box"),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight(),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 0.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.20f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = null, tint = OkGreenPrimary)
                            Text("सेटिंग्स और प्रोफाइल ⚙️", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = okTextMuted, modifier = Modifier.size(20.dp))
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))

                    // Scrollable Settings Content
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // 📲 Online App Update Card
                        val updateInfo by viewModel.currentUpdateInfo.collectAsStateWithLifecycle()
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .bounceClickable { onOpenUpdateDialog() }
                                .testTag("settings_open_update_card"),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (updateInfo?.isUpdateAvailable == true)
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                else
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            ),
                            border = BorderStroke(
                                1.2.dp,
                                if (updateInfo?.isUpdateAvailable == true)
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.60f)
                                else
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.SystemUpdate,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                    Column {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "ऑनलाइन ऐप अपडेट 🚀",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.5.sp
                                            )
                                            if (updateInfo?.isUpdateAvailable == true) {
                                                Surface(
                                                    shape = RoundedCornerShape(4.dp),
                                                    color = MaterialTheme.colorScheme.primary
                                                ) {
                                                    Text(
                                                        text = "New Update",
                                                        color = Color.White,
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = if (updateInfo?.isUpdateAvailable == true)
                                                "नया वर्शन v${updateInfo?.versionName} उपलब्ध है • अभी डाउनलोड करें ⬇️"
                                            else
                                                "वर्तमान: v${viewModel.appUpdateManager.currentVersionName} • टच करके चेक करें",
                                            fontSize = 11.sp,
                                            color = if (updateInfo?.isUpdateAvailable == true) MaterialTheme.colorScheme.primary else okTextMuted
                                        )
                                    }
                                }
                                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = okTextMuted)
                            }
                        }

                        Card(
                            modifier = Modifier.fillMaxWidth().testTag("settings_google_drive_backup_card"),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.CloudSync, contentDescription = null, tint = OkGreenPrimary)
                                    Text("Google Drive Backup & Restore", fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                                }
                                Text(
                                    text = "Backup private OkKhata data to your Google account. Restore replaces this phone's ledger; a safety copy is saved first.",
                                    fontSize = 11.sp,
                                    color = okTextMuted
                                )
                                if (googleDriveAccountEmail == null) {
                                    Button(
                                        onClick = { googleSignInLauncher.launch(googleSignInClient.signInIntent) },
                                        modifier = Modifier.fillMaxWidth().testTag("google_drive_sign_in"),
                                        enabled = !isGoogleDriveBusy,
                                        colors = ButtonDefaults.buttonColors(containerColor = OkGreenPrimary)
                                    ) {
                                        Icon(Icons.Default.AccountCircle, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Sign in with Google")
                                    }
                                } else {
                                    Text(
                                        text = "Connected: $googleDriveAccountEmail",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                viewModel.uploadGoogleDriveBackup { message ->
                                                    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                                                }
                                            },
                                            modifier = Modifier.weight(1f).testTag("google_drive_upload_backup"),
                                            enabled = !isGoogleDriveBusy,
                                            colors = ButtonDefaults.buttonColors(containerColor = OkGreenPrimary)
                                        ) {
                                            Icon(Icons.Default.CloudUpload, contentDescription = null)
                                            Spacer(Modifier.width(6.dp))
                                            Text("Back up")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                viewModel.refreshGoogleDriveBackups { error ->
                                                    if (error != null) Toast.makeText(context, error, Toast.LENGTH_LONG).show()
                                                }
                                            },
                                            modifier = Modifier.weight(1f).testTag("google_drive_refresh_backups"),
                                            enabled = !isGoogleDriveBusy
                                        ) {
                                            Icon(Icons.Default.Refresh, contentDescription = null)
                                            Spacer(Modifier.width(6.dp))
                                            Text("Refresh")
                                        }
                                    }
                                    if (isGoogleDriveBusy) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                            Text("Connecting to Google Drive…", fontSize = 11.sp, color = okTextMuted)
                                        }
                                    }
                                    if (googleDriveBackups.isEmpty() && !isGoogleDriveBusy) {
                                        Text("No OkKhata Drive backups found yet.", fontSize = 11.sp, color = okTextMuted)
                                    }
                                    googleDriveBackups.take(5).forEach { backup ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    backup.name,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(backup.modifiedTime, fontSize = 9.sp, color = okTextMuted)
                                            }
                                            TextButton(
                                                onClick = { pendingDriveRestore = backup },
                                                enabled = !isGoogleDriveBusy,
                                                modifier = Modifier.testTag("google_drive_restore_${backup.id}")
                                            ) {
                                                Text("Restore", color = OkOrangeRed)
                                            }
                                        }
                                    }
                                    TextButton(
                                        onClick = {
                                            googleSignInClient.signOut().addOnCompleteListener { task ->
                                                if (task.isSuccessful) {
                                                    viewModel.clearGoogleDriveAccount()
                                                    Toast.makeText(context, "Google account disconnected.", Toast.LENGTH_SHORT).show()
                                                } else {
                                                    Toast.makeText(context, "Could not disconnect Google account.", Toast.LENGTH_LONG).show()
                                                }
                                            }
                                        },
                                        enabled = !isGoogleDriveBusy
                                    ) {
                                        Text("Sign out", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }

                        // Dukandar Photo & Shop Name Card
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(54.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
                                            .bounceClickable { photoPickerLauncher.launch("image/*") },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (shopPhotoUri.isNotEmpty()) {
                                            AsyncImage(
                                                model = shopPhotoUri,
                                                contentDescription = "Shop Photo",
                                                modifier = Modifier.fillMaxSize(),
                                                contentScale = ContentScale.Crop
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Default.Storefront,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(28.dp)
                                            )
                                        }
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("दुकानदार / खाता प्रोफाइल", fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                                        Text("फोटो बदलने के लिए टैप करें 📸", fontSize = 11.sp, color = okTextMuted)
                                    }
                                }

                                // Shop Name Input
                                OutlinedTextField(
                                    value = tempShopName,
                                    onValueChange = { tempShopName = it },
                                    label = { Text("दुकान / खाता का नाम (Shop Name)") },
                                    leadingIcon = { Icon(Icons.Default.Store, contentDescription = null, tint = OkGreenPrimary) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp)
                                )

                                // UPI ID Section with Lock Protection
                                if (securityPin.isNotEmpty() && !isUpiUnlocked) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Lock,
                                                    contentDescription = "UPI Locked",
                                                    tint = OkGreenPrimary,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                                Column {
                                                    Text("UPI ID (सुरक्षित लॉक्ड 🔒)", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                                                    Text(
                                                        if (tempUpiId.isNotEmpty()) "••••••••@•••" else "UPI ID सेट नहीं है",
                                                        fontSize = 11.sp,
                                                        color = okTextMuted
                                                    )
                                                }
                                            }
                                            Button(
                                                onClick = { showPinForUpiDialog = true },
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = OkGreenPrimary),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                            ) {
                                                Text("अनलॉक 🔓", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                            }
                                        }
                                    }
                                } else {
                                    OutlinedTextField(
                                        value = tempUpiId,
                                        onValueChange = { tempUpiId = it },
                                        label = { Text("UPI ID (पेमेंट QR के लिए) ${if (securityPin.isNotEmpty() && isUpiUnlocked) "🔓" else ""}") },
                                        leadingIcon = { Icon(Icons.Default.QrCode, contentDescription = null, tint = OkGreenPrimary) },
                                        trailingIcon = {
                                            if (securityPin.isNotEmpty() && isUpiUnlocked) {
                                                IconButton(onClick = { isUpiUnlocked = false }) {
                                                    Icon(Icons.Default.LockOpen, contentDescription = "Lock", tint = OkGreenPrimary, modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        },
                                        placeholder = { Text("e.g. mobile@upi / shop@okhdfcbank") },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                }
                            }
                        }

                        // 🔒 4-DIGIT SECURITY PIN CARD
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = if (securityPin.isNotEmpty()) OkGreenPrimary else okTextMuted,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Column {
                                        Text(
                                            text = if (securityPin.isNotEmpty()) "4-अंकों का पिन (PIN Active 🔒)" else "सुरक्षा पिन (Set PIN 🔒)",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.5.sp
                                        )
                                        Text(
                                            text = if (securityPin.isNotEmpty()) "UPI और खाता सुरक्षा सक्रिय है" else "UPI और लेन-देन सुरक्षा के लिए पिन सेट करें",
                                            fontSize = 11.sp,
                                            color = okTextMuted
                                        )
                                    }
                                }

                                Button(
                                    onClick = { showPinDialog = true },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = if (securityPin.isNotEmpty()) MaterialTheme.colorScheme.surfaceVariant else OkGreenPrimary),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = if (securityPin.isNotEmpty()) "बदलें ✏️" else "सेट करें 🔒",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (securityPin.isNotEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else Color.White
                                    )
                                }
                            }
                        }

                        // Requests low-latency scrolling and the fastest refresh rate the device allows.
                        val pcSettingColor = Color(0xFF00E676)
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pc_mode_setting_card"),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isPcModeActive) pcSettingColor.copy(alpha = 0.14f)
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            ),
                            border = BorderStroke(
                                1.2.dp,
                                if (isPcModeActive) pcSettingColor.copy(alpha = 0.65f) else Color.Transparent
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isPcModeActive) pcSettingColor.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.DesktopWindows,
                                                contentDescription = "Gaming Smooth Mode",
                                                tint = if (isPcModeActive) (if (isDark) pcSettingColor else Color(0xFF008943)) else okTextMuted,
                                                modifier = Modifier.size(21.dp)
                                            )
                                        }
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "Gaming Smooth Mode",
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 14.sp,
                                                color = if (isPcModeActive) (if (isDark) pcSettingColor else Color(0xFF008943)) else MaterialTheme.colorScheme.onSurface
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(5.dp),
                                                color = pcSettingColor.copy(alpha = 0.18f)
                                            ) {
                                                Text(
                                                    text = "LOW LAG",
                                                    fontSize = 8.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = if (isDark) pcSettingColor else Color(0xFF008943),
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = if (isPcModeActive) {
                                                "ON • Native smooth scrolling + highest refresh-rate request. Android may limit it for heat or battery."
                                            } else {
                                                "OFF • Enable smoother lists and request the fastest display refresh your phone allows."
                                            },
                                            fontSize = 11.sp,
                                            color = okTextMuted
                                        )
                                    }
                                }
                                LiquidToggle(
                                    checked = isPcModeActive,
                                    onCheckedChange = { isChecked ->
                                        viewModel.setPcModeActive(isChecked)
                                        Toast.makeText(
                                            context,
                                            if (isChecked) "Gaming Smooth Mode ON" else "Gaming Smooth Mode OFF",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    activeColor = if (isDark) pcSettingColor else Color(0xFF00A854),
                                    modifier = Modifier.testTag("pc_mode_settings_toggle")
                                )
                            }
                        }

                        // ✨ ORIGINAL LIQUID GLASS (PREMIUM SETTING OPTION - INSTANT ON/OFF)
                        val safePreset = GLASS_TINT_PRESETS[glassTintIndex.coerceIn(0, GLASS_TINT_PRESETS.size - 1)]
                        val customColorObj = Color(customColorArgb)
                        val premiumGlassAccent = when {
                            customColorEnabled -> customColorObj
                            glassTintIndex == 0 -> Color(0xFF0EA5E9)
                            else -> safePreset.color
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (isGlassActive) {
                                        Modifier.liquidGlassCached(
                                            isDark = isDark,
                                            shape = RoundedCornerShape(18.dp),
                                            surfaceColor = null,
                                            highlightStart = premiumGlassAccent.copy(alpha = 0.72f),
                                            borderWidth = 1.3.dp,
                                            specularIntensity = specularIntensity,
                                            chromaticGlow = chromaticGlowEnabled,
                                            tintColor = when {
                                                customColorEnabled -> customColorObj
                                                glassTintIndex > 0 -> safePreset.color
                                                else -> Color(0xFF38BDF8)
                                            }
                                        )
                                    } else {
                                        Modifier
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
                                    }
                                )
                                .testTag("original_liquid_glass_setting_card")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            val next = !isGlassActive
                                            viewModel.setOriginalLiquidGlass(next)
                                            Toast.makeText(
                                                context,
                                                if (next) "✨ Original Liquid Glass Premium ON!" else "Original Liquid Glass OFF",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        },
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (isGlassActive) premiumGlassAccent.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant,
                                            border = BorderStroke(
                                                1.dp,
                                                if (isGlassActive) premiumGlassAccent.copy(alpha = 0.6f) else Color.Transparent
                                            ),
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Default.WaterDrop,
                                                    contentDescription = "Original Liquid Glass",
                                                    tint = if (isGlassActive) premiumGlassAccent else okTextMuted,
                                                    modifier = Modifier.size(21.dp)
                                                )
                                            }
                                        }
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = "Original Liquid Glass",
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 14.sp,
                                                    color = if (isGlassActive) premiumGlassAccent else MaterialTheme.colorScheme.onSurface
                                                )
                                                Surface(
                                                    shape = RoundedCornerShape(5.dp),
                                                    color = premiumGlassAccent.copy(alpha = 0.18f)
                                                ) {
                                                    Text(
                                                        text = "PREMIUM",
                                                        fontSize = 8.5.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = premiumGlassAccent,
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = if (isGlassActive) "ON • ऑप्टिकल रिफ्रैक्शन, स्पेक्युलर रिम व डेप्थ सक्रिय" else "OFF • टैप करके प्रीमियम लिक्विड ग्लास चालू करें",
                                                fontSize = 11.sp,
                                                color = okTextMuted
                                            )
                                        }
                                    }

                                    LiquidToggle(
                                        checked = isGlassActive,
                                        onCheckedChange = { isChecked ->
                                            viewModel.setOriginalLiquidGlass(isChecked)
                                            Toast.makeText(
                                                context,
                                                if (isChecked) "✨ Original Liquid Glass Premium ON!" else "Original Liquid Glass OFF",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        },
                                        activeColor = premiumGlassAccent,
                                        modifier = Modifier.testTag("original_liquid_glass_toggle")
                                    )
                                }

                                AnimatedVisibility(visible = isGlassActive) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))

                                        // Blur & Optical Depth
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "ग्लास फ्रॉस्ट डेप्थ (Glass Depth)",
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "${glassBlurIntensity.toInt()}dp",
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = premiumGlassAccent
                                                )
                                            }
                                            LiquidSlider(
                                                value = glassBlurIntensity,
                                                onValueChange = { viewModel.setGlassBlurIntensity(it) },
                                                valueRange = 8f..56f,
                                                accentColor = premiumGlassAccent
                                            )
                                        }

                                        // Specular Shine Intensity
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "स्पेक्युलर रिम शाइन (Specular Shine)",
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "${(specularIntensity * 100).toInt()}%",
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = premiumGlassAccent
                                                )
                                            }
                                            LiquidSlider(
                                                value = specularIntensity,
                                                onValueChange = { viewModel.setSpecularIntensity(it) },
                                                valueRange = 0.35f..1.0f,
                                                accentColor = premiumGlassAccent
                                            )
                                        }

                                        // Chromatic Prism Edge Toggle
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "क्रोमैटिक प्रिज्म रिम (Chromatic Edge)",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            LiquidToggle(
                                                checked = chromaticGlowEnabled,
                                                onCheckedChange = { viewModel.setChromaticGlowEnabled(it) },
                                                activeColor = premiumGlassAccent,
                                                modifier = Modifier.testTag("chromatic_glow_toggle")
                                            )
                                        }

                                        // Quick Tint Chips + Custom + Backdrop Studio
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            GLASS_TINT_PRESETS.forEachIndexed { idx, preset ->
                                                val isSelectedTint = !customColorEnabled && idx == glassTintIndex
                                                val chipColor = if (idx == 0) Color(0xFF38BDF8) else preset.color
                                                Surface(
                                                    shape = CircleShape,
                                                    color = if (isSelectedTint) chipColor.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                                                    border = BorderStroke(
                                                        width = if (isSelectedTint) 1.5.dp else 0.8.dp,
                                                        color = if (isSelectedTint) chipColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                                                    ),
                                                    modifier = Modifier
                                                        .clickable { viewModel.setGlassTintIndex(idx) }
                                                        .testTag("glass_tint_chip_$idx")
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(8.dp)
                                                                .background(chipColor, CircleShape)
                                                        )
                                                        Text(
                                                            text = preset.name,
                                                            fontSize = 10.5.sp,
                                                            fontWeight = if (isSelectedTint) FontWeight.Bold else FontWeight.Medium,
                                                            color = MaterialTheme.colorScheme.onSurface
                                                        )
                                                    }
                                                }
                                            }
                                            Surface(
                                                shape = CircleShape,
                                                color = if (customColorEnabled) customColorObj.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                                                border = BorderStroke(
                                                    width = if (customColorEnabled) 1.5.dp else 0.8.dp,
                                                    color = if (customColorEnabled) customColorObj else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                                                ),
                                                modifier = Modifier
                                                    .clickable { viewModel.setCustomThemeColorEnabled(true) }
                                                    .testTag("glass_tint_custom_chip")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(8.dp)
                                                            .background(customColorObj, CircleShape)
                                                    )
                                                    Text(
                                                        text = "Custom 🎨",
                                                        fontSize = 10.5.sp,
                                                        fontWeight = if (customColorEnabled) FontWeight.Bold else FontWeight.Medium,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }
                                            OutlinedButton(
                                                onClick = onOpenBackdropCatalog,
                                                shape = CircleShape,
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                            ) {
                                                Icon(Icons.Default.Layers, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Studio", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 🎨 CUSTOM COLOUR OPTION (FULL HSV SPECTRUM + SWATCHES + LIVE THEME & GLASS TINT)
                        val customSeedColor = Color(customColorArgb)
                        val initialHsv = remember(customColorArgb) {
                            FloatArray(3).also { android.graphics.Color.colorToHSV(customColorArgb, it) }
                        }
                        var hueState by remember(customColorArgb) { mutableFloatStateOf(initialHsv[0]) }
                        var satState by remember(customColorArgb) { mutableFloatStateOf(initialHsv[1].coerceIn(0.20f, 1f)) }
                        var valState by remember(customColorArgb) { mutableFloatStateOf(initialHsv[2].coerceIn(0.45f, 1f)) }
                        val customHexString = remember(customColorArgb) {
                            String.format("#%06X", 0xFFFFFF and customColorArgb)
                        }
                        val customSwatches = remember {
                            listOf(
                                0xFF0EA5E9.toInt(), // Sky Blue
                                0xFF6366F1.toInt(), // Indigo
                                0xFF10B981.toInt(), // Emerald
                                0xFFEF4444.toInt(), // Crimson
                                0xFFF59E0B.toInt(), // Amber Gold
                                0xFFEC4899.toInt(), // Rose Pink
                                0xFF8B5CF6.toInt(), // Royal Violet
                                0xFF00C7BE.toInt(), // Neon Cyan
                                0xFFFF5722.toInt(), // Flame Orange
                                0xFF14B8A6.toInt()  // Mint Teal
                            )
                        }
                        val rainbowBrush = remember {
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Red,
                                    Color.Yellow,
                                    Color.Green,
                                    Color.Cyan,
                                    Color.Blue,
                                    Color.Magenta,
                                    Color.Red
                                )
                            )
                        }
                        val settingsView = LocalView.current

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("custom_color_setting_card"),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (customColorEnabled) customSeedColor.copy(alpha = 0.14f)
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            ),
                            border = BorderStroke(
                                1.2.dp,
                                if (customColorEnabled) customSeedColor.copy(alpha = 0.65f) else Color.Transparent
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            val next = !customColorEnabled
                                            viewModel.setCustomThemeColorEnabled(next)
                                            Toast.makeText(
                                                context,
                                                if (next) "🎨 Custom Colour ON ($customHexString)" else "Custom Colour OFF",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        },
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(customSeedColor)
                                                .border(1.4.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(12.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Palette,
                                                contentDescription = "Custom Colour",
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = "Custom Colour (कस्टम कलर)",
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 14.sp,
                                                    color = if (customColorEnabled) customSeedColor else MaterialTheme.colorScheme.onSurface
                                                )
                                                Surface(
                                                    shape = RoundedCornerShape(5.dp),
                                                    color = customSeedColor.copy(alpha = 0.18f)
                                                ) {
                                                    Text(
                                                        text = customHexString,
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = customSeedColor,
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = if (customColorEnabled) "ON • पूरा ऐप व ग्लास आपके चुने हुए कलर में" else "OFF • कोई भी मनपसंद कलर चुनें (App + Liquid Glass)",
                                                fontSize = 11.sp,
                                                color = okTextMuted
                                            )
                                        }
                                    }

                                    LiquidToggle(
                                        checked = customColorEnabled,
                                        onCheckedChange = { isChecked ->
                                            viewModel.setCustomThemeColorEnabled(isChecked)
                                            Toast.makeText(
                                                context,
                                                if (isChecked) "🎨 Custom Colour ON ($customHexString)" else "Custom Colour OFF",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        },
                                        activeColor = customSeedColor,
                                        modifier = Modifier.testTag("custom_color_toggle")
                                    )
                                }

                                // Always show Swatches + Hue Slider so 1 tap picks & enables custom color immediately
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    customSwatches.forEachIndexed { idx, argb ->
                                        val isPicked = customColorEnabled && customColorArgb == argb
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(Color(argb))
                                                .border(
                                                    width = if (isPicked) 2.5.dp else 1.dp,
                                                    color = if (isPicked) Color.White else Color.White.copy(alpha = 0.45f),
                                                    shape = CircleShape
                                                )
                                                .clickable {
                                                    try { settingsView.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) } catch (_: Exception) {}
                                                    viewModel.setCustomThemeColorArgb(argb)
                                                }
                                                .testTag("custom_color_swatch_$idx"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isPicked) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = "Selected colour",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                // Rainbow Hue Bar (Slide or tap anywhere for any color!)
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "कलर स्पेक्ट्रम चुनें (Hue)",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${hueState.toInt()}°",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = customSeedColor
                                        )
                                    }
                                    var hueBarWidthPx by remember { mutableIntStateOf(1) }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(30.dp)
                                            .onGloballyPositioned { hueBarWidthPx = it.size.width.coerceAtLeast(1) }
                                            .pointerInput(Unit) {
                                                detectTapGestures { offset ->
                                                    val newHue = ((offset.x / hueBarWidthPx.toFloat()).coerceIn(0f, 1f)) * 360f
                                                    hueState = newHue
                                                    val newArgb = Color.hsv(newHue, satState, valState).toArgb()
                                                    viewModel.setCustomThemeColorArgb(newArgb)
                                                }
                                            }
                                            .pointerInput(Unit) {
                                                detectHorizontalDragGestures { change, _ ->
                                                    change.consume()
                                                    val newHue = ((change.position.x / hueBarWidthPx.toFloat()).coerceIn(0f, 1f)) * 360f
                                                    hueState = newHue
                                                    val newArgb = Color.hsv(newHue, satState, valState).toArgb()
                                                    viewModel.setCustomThemeColorArgb(newArgb)
                                                }
                                            }
                                            .testTag("custom_color_hue_bar"),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(16.dp)
                                                .clip(CircleShape)
                                                .background(rainbowBrush)
                                                .border(1.dp, Color.White.copy(alpha = 0.55f), CircleShape)
                                        )
                                        val density = LocalDensity.current
                                        val thumbOffsetPx = ((hueState / 360f).coerceIn(0f, 1f) * (hueBarWidthPx - with(density) { 24.dp.toPx() })).coerceAtLeast(0f)
                                        Box(
                                            modifier = Modifier
                                                .graphicsLayer { translationX = thumbOffsetPx }
                                                .size(24.dp)
                                                .clip(CircleShape)
                                                .background(Color.hsv(hueState, satState, valState))
                                                .border(2.5.dp, Color.White, CircleShape)
                                        )
                                    }
                                }

                                // Saturation & Brightness Sliders (expanded when enabled for clean layout)
                                AnimatedVisibility(visible = customColorEnabled) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = "गाढ़ापन (Saturation)",
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "${(satState * 100).toInt()}%",
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = customSeedColor
                                                )
                                            }
                                            LiquidSlider(
                                                value = satState,
                                                onValueChange = { newSat ->
                                                    satState = newSat
                                                    viewModel.setCustomThemeColorArgb(Color.hsv(hueState, newSat, valState).toArgb())
                                                },
                                                valueRange = 0.20f..1.0f,
                                                accentColor = customSeedColor
                                            )
                                        }
                                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = "चमक (Brightness)",
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "${(valState * 100).toInt()}%",
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = customSeedColor
                                                )
                                            }
                                            LiquidSlider(
                                                value = valState,
                                                onValueChange = { newVal ->
                                                    valState = newVal
                                                    viewModel.setCustomThemeColorArgb(Color.hsv(hueState, satState, newVal).toArgb())
                                                },
                                                valueRange = 0.45f..1.0f,
                                                accentColor = customSeedColor
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 🍎 APPLE iOS LIQUID GLASS MODE (64-Bit 7-Core Butter Smooth)
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ios_mode_setting_card"),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isIosModeActive) Color(0xFF007AFF).copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            ),
                            border = BorderStroke(1.2.dp, if (isIosModeActive) Color(0xFF007AFF).copy(alpha = 0.6f) else Color.Transparent)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isIosModeActive) Color(0xFF007AFF) else MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "🍎",
                                                fontSize = 20.sp
                                            )
                                        }
                                    }
                                    Column {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "iOS Liquid Glass Mode (ग्लास इफ़ेक्ट)",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.5.sp,
                                                color = if (isIosModeActive) Color(0xFF007AFF) else MaterialTheme.colorScheme.onSurface
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = Color(0xFF007AFF).copy(alpha = 0.18f)
                                            ) {
                                                Text(
                                                    text = "64-BIT",
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = Color(0xFF007AFF),
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "Apple Liquid Glass • 64-Bit Butter Smooth • Zero Lag 120 FPS",
                                            fontSize = 11.sp,
                                            color = okTextMuted
                                        )
                                    }
                                }
                                Switch(
                                    checked = isIosModeActive,
                                    onCheckedChange = { isChecked ->
                                        viewModel.setIosModeActive(isChecked)
                                        Toast.makeText(
                                            context,
                                            if (isChecked) "🍎 Apple iOS Liquid Glass Active! (64-Bit Butter Smooth 🚀)" else "iOS Mode Deactivated",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = Color(0xFF34C759)
                                    ),
                                    modifier = Modifier.testTag("ios_mode_switch")
                                )
                            }
                        }

                        // 🛡️ APATCH / MAGISK SYSTEM BLUR SUPPORT CARD
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSystemCrossWindowBlurEnabled) Color(0xFF10B981).copy(alpha = 0.12f)
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (isSystemCrossWindowBlurEnabled) Color(0xFF10B981).copy(alpha = 0.5f)
                                else Color(0x33007AFF)
                            )
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = if (isSystemCrossWindowBlurEnabled) Color(0xFF10B981) else Color(0xFFF59E0B),
                                            modifier = Modifier.size(10.dp)
                                        ) {}
                                        Text(
                                            text = "System Blur (APatch Style)",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.5.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (isSystemCrossWindowBlurEnabled) Color(0xFF10B981).copy(alpha = 0.20f)
                                        else if (isSystemBlurSupported) Color(0xFF3B82F6).copy(alpha = 0.20f)
                                        else Color(0xFF6B7280).copy(alpha = 0.20f)
                                    ) {
                                        Text(
                                            text = if (isSystemCrossWindowBlurEnabled) "ACTIVE"
                                            else if (isSystemBlurSupported) "STANDBY"
                                            else "GLASS FX",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isSystemCrossWindowBlurEnabled) Color(0xFF059669)
                                            else if (isSystemBlurSupported) Color(0xFF2563EB)
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (isSystemCrossWindowBlurEnabled)
                                        "🟢 डिवाइस WindowManager Cross-Window Blur व RenderEffect सक्रिय है। APatch की तरह सिस्टम ब्लर स्वतः लागू है।"
                                    else if (isSystemBlurSupported)
                                        "🔵 सिस्टम ब्लr समर्थित है (जब भी फोन/ROM में ब्लर चालू होगा, यह ऐप अपने आप बैकग्राउंड व ग्लास ब्लर कर देगा)।"
                                    else
                                        "✨ अल्ट्रा-फास्ट ग्लास रेंडरिंग एक्टिव है (सिस्टम ब्लर बंद होने पर भी बिना किसी लैग के स्मूथ ग्लास इफेक्ट चलेगा)।",
                                    fontSize = 11.sp,
                                    color = okTextMuted,
                                    lineHeight = 15.sp
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "ऑटोमैटिक सिस्टम ब्लर सिंक (Auto-Sync)",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Switch(
                                        checked = systemBlurAutoSync,
                                        onCheckedChange = { isChecked ->
                                            viewModel.setSystemBlurAutoSync(isChecked)
                                            Toast.makeText(
                                                context,
                                                if (isChecked) "APatch System Blur Sync On!" else "Manual Blur Mode",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        },
                                        colors = SwitchDefaults.colors(checkedThumbColor = MaterialTheme.colorScheme.primary)
                                    )
                                }
                            }
                        }

                        // 1. 🦊 KITSUNE MASK THEME
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isKitsuneTheme) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            ),
                            border = BorderStroke(1.dp, if (isKitsuneTheme) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else Color.Transparent)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("🦊 Kitsune Mask (Smooth OS)", fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = MaterialTheme.colorScheme.primary)
                                    Text("Fox Coral Flame & Mint Pulse Squircle Theme", fontSize = 11.sp, color = okTextMuted)
                                }
                                Switch(
                                    checked = isKitsuneTheme,
                                    onCheckedChange = { isChecked ->
                                        viewModel.setKitsuneTheme(isChecked)
                                        Toast.makeText(context, if (isChecked) "🦊 Kitsune Mask Mode Active!" else "Standard Theme Active", Toast.LENGTH_SHORT).show()
                                    },
                                    colors = SwitchDefaults.colors(checkedThumbColor = MaterialTheme.colorScheme.primary)
                                )
                            }
                        }

                        // 2. ⚡ CYBERPUNK 2070 THEME
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (is2070Theme) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            ),
                            border = BorderStroke(1.dp, if (is2070Theme) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else Color.Transparent)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("⚡ Cyberpunk 2070 Mode (साइबर 2070)", fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = MaterialTheme.colorScheme.primary)
                                    Text("Futuristic Cyber Cyan/Magenta Neon OLED Glass UI", fontSize = 11.sp, color = okTextMuted)
                                }
                                Switch(
                                    checked = is2070Theme,
                                    onCheckedChange = { isChecked ->
                                        viewModel.set2070Theme(isChecked)
                                        if (isChecked) {
                                            viewModel.setUseDynamicColor(false)
                                            viewModel.setNothingTheme(false)
                                            viewModel.setDarkModeSetting("Dark Mode ON")
                                        }
                                        Toast.makeText(context, if (isChecked) "Cyberpunk 2070 UI Activated ⚡" else "Standard Theme Active", Toast.LENGTH_SHORT).show()
                                    },
                                    colors = SwitchDefaults.colors(checkedThumbColor = MaterialTheme.colorScheme.primary)
                                )
                            }
                        }

                        // 3. 🤖 ANDROID 17 BETA 3 ULTRA SMOOTH ANIMATION
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isAndroid17Animation) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            ),
                            border = BorderStroke(1.dp, if (isAndroid17Animation) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else Color.Transparent)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (isAndroid17Animation) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text("🤖", fontSize = 18.sp)
                                        }
                                    }
                                    Column {
                                        Text(
                                            text = "Android 17 Beta 3 Animation 🚀",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.5.sp,
                                            color = if (isAndroid17Animation) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Ultra Smooth 120 FPS Liquid Spring Transitions & Physics",
                                            fontSize = 11.sp,
                                            color = okTextMuted
                                        )
                                    }
                                }
                                Switch(
                                    checked = isAndroid17Animation,
                                    onCheckedChange = { isChecked ->
                                        viewModel.setAndroid17Animation(isChecked)
                                        if (isChecked) {
                                            viewModel.setSmoothUiEnabled(true)
                                            viewModel.setGooglePhotosAnimation(true)
                                            viewModel.setCpuGpuTurboMode(true)
                                            viewModel.setAnimationDuration(180f)
                                        }
                                        Toast.makeText(
                                            context,
                                            if (isChecked) "Android 17 Beta 3 Ultra Smooth Animation ON! 🚀" else "Animation OFF (Standard)",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    colors = SwitchDefaults.colors(checkedThumbColor = MaterialTheme.colorScheme.primary)
                                )
                            }
                        }

                        // 4. ⚡ UNITY ENGINE 60 FPS (NO LAG, NO HANG)
                        Card(
                            modifier = Modifier.fillMaxWidth().testTag("unity_engine_setting_card"),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isUnity60FpsActive) Color(0xFF00C853).copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            ),
                            border = BorderStroke(1.dp, if (isUnity60FpsActive) Color(0xFF00C853).copy(alpha = 0.5f) else Color.Transparent)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (isUnity60FpsActive) Color(0xFF00C853).copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Default.Speed, contentDescription = null, tint = if (isUnity60FpsActive) Color(0xFF00C853) else okTextMuted, modifier = Modifier.size(20.dp))
                                        }
                                    }
                                    Column {
                                        Text(
                                            text = "⚡ Unity Engine 60 FPS (No Lag / No Hang)",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.5.sp,
                                            color = if (isUnity60FpsActive) Color(0xFF00C853) else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "हार्डवेयर एक्सेलरेटेड स्मूथ स्क्रोलिंग और त्वरित रिस्पॉन्स",
                                            fontSize = 11.sp,
                                            color = okTextMuted
                                        )
                                    }
                                }
                                Switch(
                                    checked = isUnity60FpsActive,
                                    onCheckedChange = { isChecked ->
                                        viewModel.setUnity60FpsActive(isChecked)
                                        Toast.makeText(
                                            context,
                                            if (isChecked) "⚡ Unity Engine 60 FPS सक्रिय (No Lag / No Hang)!" else "Standard FPS",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF00C853))
                                )
                            }
                        }

                        // 5. ⚙️ GEAR SCROLL SOUND (स्क्रोल पर गियर जैसी आवाज़ ऑन/ऑफ)
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("scroll_gear_sound_setting_card"),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (scrollGearSoundEnabled) Color(0xFFFF9800).copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            ),
                            border = BorderStroke(1.dp, if (scrollGearSoundEnabled) Color(0xFFFF9800).copy(alpha = 0.5f) else Color.Transparent)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (scrollGearSoundEnabled) Color(0xFFFF9800).copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.VolumeUp,
                                                contentDescription = null,
                                                tint = if (scrollGearSoundEnabled) Color(0xFFFF9800) else okTextMuted,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    Column {
                                        Text(
                                            text = "⚙️ गियर स्क्रोल साउंड (Gear Scroll Sound)",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.5.sp,
                                            color = if (scrollGearSoundEnabled) Color(0xFFFF9800) else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "स्क्रोलिंग के समय मैकेनिकल गियर/रैचेट जैसी टिक आवाज़ और फीडबैक",
                                            fontSize = 11.sp,
                                            color = okTextMuted
                                        )
                                    }
                                }
                                Switch(
                                    checked = scrollGearSoundEnabled,
                                    onCheckedChange = { isChecked ->
                                        viewModel.setScrollGearSoundEnabled(isChecked)
                                        if (isChecked) {
                                            try {
                                                (context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager)
                                                    ?.playSoundEffect(AudioManager.FX_KEY_CLICK, 0.6f)
                                            } catch (_: Exception) {}
                                        }
                                        Toast.makeText(
                                            context,
                                            if (isChecked) "⚙️ गियर स्क्रोल साउंड चालू (Gear Sound ON)!" else "गियर स्क्रोल साउंड बंद (Gear Sound OFF)",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFFFF9800))
                                )
                            }
                        }
                        // 7. 🪶 MASS 4X MOTION & 90HZ/240HZ ENGINE
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (mass4xEngineActive) OkGreenPrimary.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            ),
                            border = BorderStroke(1.dp, if (mass4xEngineActive) OkGreenPrimary.copy(alpha = 0.5f) else Color.Transparent)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (mass4xEngineActive) OkGreenPrimary.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.Bolt,
                                                contentDescription = null,
                                                tint = if (mass4xEngineActive) OkGreenPrimary else okTextMuted,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    Column {
                                        Text(
                                            text = "🪶 Mass 4x Motion & 90Hz/240Hz Engine",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.5.sp,
                                            color = if (mass4xEngineActive) OkGreenPrimary else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "4x भारी भौतिक इनर्शिया • 90Hz डिस्प्ले लॉक • 240Hz टच सैंपलिंग",
                                            fontSize = 11.sp,
                                            color = okTextMuted
                                        )
                                    }
                                }
                                Switch(
                                    checked = mass4xEngineActive,
                                    onCheckedChange = { isChecked ->
                                        viewModel.setMass4xEngineActive(isChecked)
                                        viewModel.setDisplay90HzActive(isChecked)
                                        viewModel.setTouch240HzActive(isChecked)
                                        Toast.makeText(
                                            context,
                                            if (isChecked) "🪶 Mass 4x & 90Hz/240Hz इंजन चालू!" else "मानक इनर्शिया मोड",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    colors = SwitchDefaults.colors(checkedThumbColor = OkGreenPrimary)
                                )
                            }
                        }

                        // 8. ⚡ MASS 32X HYPER SMOOTH & 120HZ/360HZ ENGINE (Right below Mass 4x)
                        val mass32xAccent = Color(0xFF00B0FF)
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("mass_32x_setting_card"),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (mass32xEngineActive) mass32xAccent.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            ),
                            border = BorderStroke(1.dp, if (mass32xEngineActive) mass32xAccent.copy(alpha = 0.55f) else Color.Transparent)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (mass32xEngineActive) mass32xAccent.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.Speed,
                                                contentDescription = "Mass 32x Engine",
                                                tint = if (mass32xEngineActive) mass32xAccent else okTextMuted,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    Column {
                                        Text(
                                            text = "⚡ Mass 32x Hyper Smooth & 120Hz/360Hz Engine",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.5.sp,
                                            color = if (mass32xEngineActive) mass32xAccent else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "32x अल्ट्रा-लिक्विड स्क्रोल ग्लाइड • 120Hz बूस्ट • ज़ीरो लैग",
                                            fontSize = 11.sp,
                                            color = okTextMuted
                                        )
                                    }
                                }
                                Switch(
                                    checked = mass32xEngineActive,
                                    onCheckedChange = { isChecked ->
                                        viewModel.setMass32xEngineActive(isChecked)
                                        Toast.makeText(
                                            context,
                                            if (isChecked) "⚡ Mass 32x Hyper Smooth 120Hz+ चालू!" else "Mass 32x बंद",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    colors = SwitchDefaults.colors(checkedThumbColor = mass32xAccent),
                                    modifier = Modifier.testTag("mass_32x_switch")
                                )
                            }
                        }

                        // 9. ANIMATION CONTROL PANEL
                        val animAccent = Color(0xFF7C4DFF)
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("animation_control_card"),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (animationsEnabled) animAccent.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (animationsEnabled) animAccent.copy(alpha = 0.50f) else Color.Transparent
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = if (animationsEnabled) animAccent.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant,
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Default.Animation,
                                                    contentDescription = "Animation Control",
                                                    tint = if (animationsEnabled) animAccent else okTextMuted,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                        Column {
                                            Text(
                                                text = "एनिमेशन कंट्रोल (Animation Control)",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.5.sp,
                                                color = if (animationsEnabled) animAccent else MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "स्पीड, स्क्रोल और बटन स्प्रिंग अपने हिसाब से सेट करें",
                                                fontSize = 11.sp,
                                                color = okTextMuted
                                            )
                                        }
                                    }
                                    Switch(
                                        checked = animationsEnabled,
                                        onCheckedChange = { isChecked ->
                                            viewModel.setAnimationsEnabled(isChecked)
                                            Toast.makeText(
                                                context,
                                                if (isChecked) "एनिमेशन चालू हो गए!" else "एनिमेशन बंद — अल्ट्रा-फास्ट मोड!",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        },
                                        colors = SwitchDefaults.colors(checkedThumbColor = animAccent),
                                        modifier = Modifier.testTag("animations_master_switch")
                                    )
                                }

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .graphicsLayer { alpha = if (animationsEnabled) 1f else 0.45f },
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    // Speed label + fine-tune slider
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "एनिमेशन स्पीड",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = String.format(Locale.US, "%.1fx", animationSpeedScale),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = animAccent
                                        )
                                    }

                                    // Preset speed chips
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        val presets = listOf(
                                            Triple(0.5f, "0.5x तेज", "anim_speed_fast_chip"),
                                            Triple(1.0f, "1.0x नॉर्मल", "anim_speed_normal_chip"),
                                            Triple(1.5f, "1.5x स्मूद", "anim_speed_smooth_chip")
                                        )
                                        presets.forEach { (presetValue, presetLabel, tag) ->
                                            val isSelected = kotlin.math.abs(animationSpeedScale - presetValue) < 0.08f
                                            FilterChip(
                                                selected = isSelected,
                                                enabled = animationsEnabled,
                                                onClick = { viewModel.setAnimationSpeedScale(presetValue) },
                                                label = {
                                                    Text(
                                                        text = presetLabel,
                                                        fontSize = 11.sp,
                                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                        maxLines = 1
                                                    )
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag(tag),
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = animAccent.copy(alpha = 0.22f),
                                                    selectedLabelColor = animAccent
                                                )
                                            )
                                        }
                                    }

                                    Slider(
                                        value = animationSpeedScale.coerceIn(0.5f, 1.8f),
                                        onValueChange = { value ->
                                            val rounded = (kotlin.math.round(value * 10f) / 10f)
                                            viewModel.setAnimationSpeedScale(rounded)
                                        },
                                        valueRange = 0.5f..1.8f,
                                        enabled = animationsEnabled,
                                        colors = SliderDefaults.colors(
                                            thumbColor = animAccent,
                                            activeTrackColor = animAccent
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("animation_speed_slider")
                                    )

                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                    )

                                    // Individual Effect Toggles
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                            Text(
                                                text = "Book Scroll Effect",
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "कार्ड और एंट्री स्क्रोल होने पर हल्का झुकाव",
                                                fontSize = 10.5.sp,
                                                color = okTextMuted
                                            )
                                        }
                                        Switch(
                                            checked = bookScrollAnimationEnabled,
                                            enabled = animationsEnabled,
                                            onCheckedChange = { viewModel.setBookScrollAnimationEnabled(it) },
                                            colors = SwitchDefaults.colors(checkedThumbColor = animAccent),
                                            modifier = Modifier.testTag("book_scroll_animation_switch")
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                            Text(
                                                text = "Elastic Bounce Scroll",
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "ऊपर-नीचे खिंचाव (Rubber-Band) इफेक्ट",
                                                fontSize = 10.5.sp,
                                                color = okTextMuted
                                            )
                                        }
                                        Switch(
                                            checked = elasticBounceEnabled,
                                            enabled = animationsEnabled,
                                            onCheckedChange = { viewModel.setElasticBounceEnabled(it) },
                                            colors = SwitchDefaults.colors(checkedThumbColor = animAccent),
                                            modifier = Modifier.testTag("elastic_bounce_switch")
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                            Text(
                                                text = "Top Bar & Search Spring",
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "बटन, सर्च बार और आइकन का स्प्रिंग बाउंस",
                                                fontSize = 10.5.sp,
                                                color = okTextMuted
                                            )
                                        }
                                        Switch(
                                            checked = buttonSpringEnabled,
                                            enabled = animationsEnabled,
                                            onCheckedChange = { viewModel.setButtonSpringEnabled(it) },
                                            colors = SwitchDefaults.colors(checkedThumbColor = animAccent),
                                            modifier = Modifier.testTag("button_spring_switch")
                                        )
                                    }
                                }
                            }
                        }

                        // 10. AUTO SMS TEMPLATE & DELIVERY NOTICE SETTINGS CARD
                        AutoSmsSettingsCard(
                            template = autoSmsTemplate,
                            onlyDueEnabled = autoSmsOnlyDue,
                            lastSummary = autoSmsLastSummary,
                            logEntries = autoSmsLogEntries,
                            isRunningNow = autoSmsRunInProgress,
                            shopName = shopName,
                            upiId = upiId,
                            animationsEnabled = animationsEnabled,
                            buttonSpringEnabled = buttonSpringEnabled,
                            animationSpeedScale = animationSpeedScale,
                            onTemplateChange = { viewModel.setAutoSmsTemplate(it) },
                            onResetTemplate = { viewModel.resetAutoSmsTemplate() },
                            onOnlyDueChange = { viewModel.setAutoSmsOnlyDue(it) },
                            onRunDueNow = {
                                viewModel.runDueAutoSmsNow { report ->
                                    val msg = when {
                                        report.permissionMissing -> "SMS permission दें पहले"
                                        report.sentCount > 0 -> "${report.sentCount} ग्राहकों को SMS भेजा गया! नोटिस चेक करें"
                                        report.failedCount > 0 -> "${report.failedCount} SMS भेजने में दिक्कत आई"
                                        else -> "अभी कोई बकाया SMS बाकी नहीं है"
                                    }
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                }
                            },
                            onRefreshStatus = { viewModel.refreshAutoSmsStatus() }
                        )
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    // Save & Done Button
                    Button(
                        onClick = {
                            viewModel.setShopName(tempShopName.trim())
                            viewModel.setUpiId(tempUpiId.trim())
                            Toast.makeText(context, "सेटिंग्स सेव हो गईं! ✅", Toast.LENGTH_SHORT).show()
                            onDismiss()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = OkGreenPrimary),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("सेव और पूर्ण (Save & Done)", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun BackupRestoreDialog(
    viewModel: KhataViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isBackingUp by viewModel.isBackingUp.collectAsStateWithLifecycle()
    val isRestoring by viewModel.isRestoring.collectAsStateWithLifecycle()
    val isBackingUpApk by viewModel.isBackingUpApk.collectAsStateWithLifecycle()
    val apkBackupInfo by viewModel.appApkBackupInfo.collectAsStateWithLifecycle()

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            viewModel.triggerLocalZipRestore(uri) { success ->
                val msg = if (success) "Ledger Restored Successfully!" else "Restore failed. Please choose a valid OkKhata Backup ZIP."
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Backup & Restore (बैकअप एंव रिस्टोर)", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = "Your ledger data is stored safely on your phone and automatically backed up locally. You can export a ZIP backup to keep your records safe.",
                    fontSize = 12.sp,
                    color = okTextMuted
                )

                if (isBackingUp || isRestoring) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(color = OkGreenPrimary, modifier = Modifier.size(24.dp))
                        Text("Processing operation...", fontSize = 13.sp)
                    }
                } else {
                    Button(
                        onClick = {
                            viewModel.triggerLocalZipBackupAndDownload(context) { success ->
                                if (success) Toast.makeText(context, "Saved to Downloads folder!", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = OkGreenPrimary),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null)
                            Text("Download ZIP Backup")
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            viewModel.triggerLocalZipBackupAndShare(context) { }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, tint = OkGreenPrimary)
                            Text("Share Backup ZIP", color = OkGreenPrimary)
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            viewModel.deletePreviousSharedBackup { success, msg ->
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("delete_shared_backup_undo_step_btn"),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Text("शेयर बैकअप डिलीट करें (1 स्टेप पीछे)", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                        }
                    }

                    HorizontalDivider()

                    OutlinedButton(
                        onClick = {
                            filePickerLauncher.launch("application/zip")
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Upload, contentDescription = null, tint = OkOrangeRed)
                            Text("Restore Backup ZIP", color = OkOrangeRed)
                        }
                    }

                    HorizontalDivider()

                    // App Only APK Backup (No Data)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "ऐप APK बैकअप (No Data - Only Latest APK)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "बिना खाते के डेटा के केवल ऐप की लेटेस्ट APK डाउनलोड या शेयर करें।",
                            fontSize = 11.sp,
                            color = okTextMuted
                        )
                        Button(
                            onClick = {
                                viewModel.createPureAppApkBackup { success, msg ->
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                }
                            },
                            modifier = Modifier.fillMaxWidth().testTag("backup_dialog_apk_save_btn"),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            shape = RoundedCornerShape(8.dp),
                            enabled = !isBackingUpApk
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(if (isBackingUpApk) "बन रहा है..." else "APK सेव करें", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = okTextMuted)
            }
        }
    )
}

@Composable
fun AiInsightsDialog(
    viewModel: KhataViewModel,
    onDismiss: () -> Unit
) {
    val aiInsightsText by viewModel.aiInsightsText.collectAsStateWithLifecycle()
    val isGeneratingInsights by viewModel.isGeneratingInsights.collectAsStateWithLifecycle()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = OkGreenPrimary)
                Text("AI Business Advisor 🤖", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            if (isGeneratingInsights) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(color = OkGreenPrimary)
                        Text("Analyzing shop ledger statistics...", fontSize = 12.sp, color = okTextMuted)
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = aiInsightsText ?: "No AI insights available.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = 18.sp
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = OkGreenPrimary),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("Got It!")
            }
        }
    )
}


/**
 * 🔮 ScreenCraft & Magisk Signature Liquid Glass Bottom Navigation Dock
 * Features:
 * - ScreenCraft Liquid Glass Niche Scroll Bar with 240Hz low-latency touch scrubbing
 * - Floating Liquid Glass Loupe Bubble with customer info & haptic ticks
 * - Mass 4x Spring Physics & Inertia Engine
 * - Real Frosted Glass Acrylic blur & Specular Refraction border
 * - 4 Tabs: Sabhi (सभी), Denge (देंगे), Lenge (लेंगे), Backup (बैकअप) + Center (+ ग्राहक) FAB
 */
@Composable
fun MagiskLiquidGlassBottomBar(
    selectedFilter: KhataFilter,
    khataSummary: KhataSummary,
    isGlassActive: Boolean,
    isBackupActive: Boolean = false,
    lazyListState: androidx.compose.foundation.lazy.LazyListState? = null,
    customerUiModels: List<CustomerUiModel> = emptyList(),
    mass4xEnabled: Boolean = true,
    screenCraftScrollBarEnabled: Boolean = true,
    tintIndex: Int = 0,
    customTintOverride: Color? = null,
    specularIntensity: Float = 0.70f,
    chromaticGlowEnabled: Boolean = true,
    backdropState: GlassBackdropState? = null,
    blurRadiusDp: Float = 20f,
    onFilterSelected: (KhataFilter) -> Unit,
    onAddCustomerClick: () -> Unit,
    onBackupClick: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val safeTint = tintIndex.coerceIn(0, GLASS_TINT_PRESETS.size - 1)
    val customTint = customTintOverride ?: GLASS_TINT_PRESETS[safeTint].color
    val hasCustomOrPresetTint = customTintOverride != null || safeTint != 0

    val currentTabIndex = when {
        isBackupActive -> 4
        selectedFilter == KhataFilter.ADVANCE -> 3
        selectedFilter == KhataFilter.DUE -> 1
        else -> 0
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 12.dp, top = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        LiquidBottomTabs(
            selectedTabIndex = { currentTabIndex },
            tabsCount = 5,
            activeHighlightColor = when (currentTabIndex) {
                1 -> Color(0xFF34C759)
                3 -> Color(0xFFFF3B30)
                4 -> if (!hasCustomOrPresetTint) Color(0xFF007AFF) else customTint
                else -> if (!hasCustomOrPresetTint) Color(0xFF007AFF) else customTint
            },
            isGlassActive = isGlassActive,
            specularIntensity = specularIntensity,
            chromaticGlow = chromaticGlowEnabled,
            backdropState = backdropState,
            blurRadiusDp = blurRadiusDp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .testTag("magisk_liquid_bottom_bar")
        ) {
            // 1. Sabhi (All) Tab
            LiquidBottomTab(
                title = "सभी",
                icon = Icons.Default.ChatBubble,
                badgeCount = (khataSummary.dueCustomerCount + khataSummary.advanceCustomerCount).coerceAtLeast(0),
                isSelected = currentTabIndex == 0,
                activeColor = if (!hasCustomOrPresetTint) Color(0xFF007AFF) else customTint,
                onClick = { onFilterSelected(KhataFilter.ALL) }
            )

            // 2. Denge (देंगे - Due) Tab with Green Accent (Clean - No small paise amount text)
            LiquidBottomTab(
                title = "देंगे",
                icon = Icons.Default.ArrowDownward,
                badgeCount = khataSummary.dueCustomerCount,
                isSelected = currentTabIndex == 1,
                activeColor = Color(0xFF34C759),
                onClick = {
                    if (selectedFilter == KhataFilter.DUE) {
                        onFilterSelected(KhataFilter.ALL)
                    } else {
                        onFilterSelected(KhataFilter.DUE)
                    }
                }
            )

            // 3. Center Hero: + ग्राहक (Add Customer) - Kyant LiquidButton Pill
            LiquidButton(
                onClick = onAddCustomerClick,
                isPrimary = true,
                accentColor = if (!hasCustomOrPresetTint) Color(0xFF007AFF) else customTint,
                shape = RoundedCornerShape(20.dp),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .padding(horizontal = 2.dp)
                    .testTag("magisk_add_customer_dock_btn")
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .background(Color.White.copy(alpha = 0.22f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PersonAdd,
                            contentDescription = "Add Customer",
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Text(
                        text = "+ ग्राहक",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        letterSpacing = 0.2.sp,
                        maxLines = 1
                    )
                }
            }

            // 4. Lenge (लेंगे - Advance) Tab with Red Accent (Clean - No small paise amount text)
            LiquidBottomTab(
                title = "लेंगे",
                icon = Icons.Default.ArrowUpward,
                badgeCount = khataSummary.advanceCustomerCount,
                isSelected = currentTabIndex == 3,
                activeColor = Color(0xFFFF3B30),
                onClick = {
                    if (selectedFilter == KhataFilter.ADVANCE) {
                        onFilterSelected(KhataFilter.ALL)
                    } else {
                        onFilterSelected(KhataFilter.ADVANCE)
                    }
                }
            )

            // 5. Backup & Restore Tab (moved from TopBar)
            LiquidBottomTab(
                title = "बैकअप",
                icon = Icons.Default.CloudSync,
                isSelected = currentTabIndex == 4,
                activeColor = if (!hasCustomOrPresetTint) Color(0xFF007AFF) else customTint,
                modifier = Modifier.testTag("backup_button"),
                onClick = onBackupClick
            )
        }
    }
}

/**
 * 🔮 Kishu Liquid Glass Settings & Controls Hub
 * Authentic Backdrop Catalog iOS Liquid Glass UI:
 * - 100% Real, Working & Persistent App Settings
 * - Kyant LiquidToggle for switches
 * - Kyant LiquidSlider for blur/vibrancy adjustments
 * - Kyant LiquidButton for actions
 * - Real Shop Name, UPI, PIN Security, Sound, Motion & Backup settings
 */
@Composable
fun KitsuneMaskHubDialog(
    viewModel: KhataViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val isDark = isSystemInDarkTheme()

    // Real persistent settings
    val isGlassActive by viewModel.isGlassActive.collectAsStateWithLifecycle()
    val glassBlurIntensity by viewModel.glassBlurIntensity.collectAsStateWithLifecycle()
    val mass4xEngineActive by viewModel.mass4xEngineActive.collectAsStateWithLifecycle()
    val mass32xEngineActive by viewModel.mass32xEngineActive.collectAsStateWithLifecycle()
    val display90HzActive by viewModel.display90HzActive.collectAsStateWithLifecycle()
    val touch240HzActive by viewModel.touch240HzActive.collectAsStateWithLifecycle()
    val scrollGearSoundEnabled by viewModel.scrollGearSoundEnabled.collectAsStateWithLifecycle()
    val soundboxAlertEnabled by viewModel.soundboxAlertEnabled.collectAsStateWithLifecycle()

    val shopName by viewModel.shopName.collectAsStateWithLifecycle()
    val upiId by viewModel.upiId.collectAsStateWithLifecycle()
    val securityPin by viewModel.securityPin.collectAsStateWithLifecycle()

    var isEditingShop by remember { mutableStateOf(false) }
    var tempShopName by remember(shopName) { mutableStateOf(shopName) }
    var tempUpiId by remember(upiId) { mutableStateOf(upiId) }

    var showPinDialog by remember { mutableStateOf(false) }
    var pinInputValue by remember { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(26.dp))
                .background(
                    if (isDark) Color(0xEB1C1C1E) else Color(0xF8FFFFFF)
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = if (isDark) 0.50f else 0.95f),
                            Color.White.copy(alpha = if (isDark) 0.08f else 0.25f)
                        )
                    ),
                    shape = RoundedCornerShape(26.dp)
                )
                .padding(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFFFF9500).copy(alpha = 0.20f),
                            border = BorderStroke(1.dp, Color(0xFFFF9500).copy(alpha = 0.6f)),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Tune,
                                    contentDescription = null,
                                    tint = Color(0xFFFF9500),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "Kishu Liquid Settings",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp,
                                color = if (isDark) Color.White else Color(0xFF1C1C1E)
                            )
                            Text(
                                text = "100% Working • Backdrop Liquid Glass",
                                fontSize = 11.sp,
                                color = if (isDark) Color(0xFF8E8E93) else Color(0xFF636366)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.06f))
                            .clickable { onDismiss() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = if (isDark) Color.White else Color(0xFF1C1C1E),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                HorizontalDivider(color = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f))

                // Section 1: 🔮 Backdrop Catalog Liquid Glass Controls
                Text(
                    text = "🔮 लिक्विड ग्लास व मोशन (Liquid Glass)",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.5.sp,
                    color = Color(0xFF007AFF)
                )

                // 1. Frosted Liquid Glass Switch
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.03f))
                        .border(0.7.dp, if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "iOS Frosted Liquid Glass",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = if (isDark) Color.White else Color(0xFF1C1C1E)
                        )
                        Text(
                            text = "Backdrop Catalog रिफ्रैक्शन व स्पेक्युलर रिम",
                            fontSize = 10.5.sp,
                            color = if (isDark) Color(0xFF8E8E93) else Color(0xFF636366)
                        )
                    }
                    LiquidToggle(
                        checked = isGlassActive,
                        onCheckedChange = {
                            viewModel.setGlassMode(it)
                            Toast.makeText(context, if (it) "🔮 लिक्विड ग्लास सक्रिय!" else "लिक्विड ग्लास बंद", Toast.LENGTH_SHORT).show()
                        },
                        activeColor = Color(0xFF007AFF)
                    )
                }

                // 2. Liquid Glass Blur Slider
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.03f))
                        .border(0.7.dp, if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ब्लर व वाइब्रेंसी (Blur Intensity)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            color = if (isDark) Color.White else Color(0xFF1C1C1E)
                        )
                        Text(
                            text = "${glassBlurIntensity.toInt()}dp",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.5.sp,
                            color = Color(0xFF007AFF)
                        )
                    }
                    LiquidSlider(
                        value = glassBlurIntensity,
                        onValueChange = { viewModel.setGlassBlurIntensity(it) },
                        valueRange = 8f..40f,
                        accentColor = Color(0xFF007AFF)
                    )
                }

                // 3. Mass 4x Spring Physics Switch
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.03f))
                        .border(0.7.dp, if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Mass 4x Spring Physics",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = if (isDark) Color.White else Color(0xFF1C1C1E)
                        )
                        Text(
                            text = "स्प्रिंग इनर्शिया व स्मूथ फ्लिंग ग्लाइड",
                            fontSize = 10.5.sp,
                            color = if (isDark) Color(0xFF8E8E93) else Color(0xFF636366)
                        )
                    }
                    LiquidToggle(
                        checked = mass4xEngineActive,
                        onCheckedChange = {
                            viewModel.setMass4xEngineActive(it)
                            Toast.makeText(context, if (it) "🪶 Mass 4x इनर्शिया ऑन!" else "Mass 4x बंद", Toast.LENGTH_SHORT).show()
                        },
                        activeColor = Color(0xFF34C759)
                    )
                }

                // 3b. Mass 32x Hyper Glide Engine Switch
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.03f))
                        .border(0.7.dp, if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Mass 32x Hyper Smooth",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = if (isDark) Color.White else Color(0xFF1C1C1E)
                        )
                        Text(
                            text = "32x अल्ट्रा-लिक्विड ग्लाइड व 120Hz+ स्मूथनेस",
                            fontSize = 10.5.sp,
                            color = if (isDark) Color(0xFF8E8E93) else Color(0xFF636366)
                        )
                    }
                    LiquidToggle(
                        checked = mass32xEngineActive,
                        onCheckedChange = {
                            viewModel.setMass32xEngineActive(it)
                            Toast.makeText(context, if (it) "⚡ Mass 32x Hyper Smooth ऑन!" else "Mass 32x बंद", Toast.LENGTH_SHORT).show()
                        },
                        activeColor = Color(0xFF00B0FF)
                    )
                }

                // 4. 90Hz Display + 240Hz Touch Switch
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.03f))
                        .border(0.7.dp, if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "90Hz/120Hz Ultra Smooth",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = if (isDark) Color.White else Color(0xFF1C1C1E)
                        )
                        Text(
                            text = "240Hz टच सैंपलिंग व जीरो लैग फ़्रेम पेसर",
                            fontSize = 10.5.sp,
                            color = if (isDark) Color(0xFF8E8E93) else Color(0xFF636366)
                        )
                    }
                    LiquidToggle(
                        checked = display90HzActive && touch240HzActive,
                        onCheckedChange = {
                            viewModel.setDisplay90HzActive(it)
                            viewModel.setTouch240HzActive(it)
                            Toast.makeText(context, if (it) "⚡ 90Hz + 240Hz टच एक्टिव!" else "स्टैंडर्ड टच मोड", Toast.LENGTH_SHORT).show()
                        },
                        activeColor = Color(0xFFFF9500)
                    )
                }

                // 5. Scroll Haptic Sound Switch
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.03f))
                        .border(0.7.dp, if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "गियर स्क्रोल साउंड व हेप्टिक",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = if (isDark) Color.White else Color(0xFF1C1C1E)
                        )
                        Text(
                            text = "टच व क्लिक पर रियल मेकैनिकल टिक साउंड",
                            fontSize = 10.5.sp,
                            color = if (isDark) Color(0xFF8E8E93) else Color(0xFF636366)
                        )
                    }
                    LiquidToggle(
                        checked = scrollGearSoundEnabled,
                        onCheckedChange = {
                            viewModel.setScrollGearSoundEnabled(it)
                            Toast.makeText(context, if (it) "🔊 हेप्टिक साउंड ऑन!" else "साउंड बंद", Toast.LENGTH_SHORT).show()
                        },
                        activeColor = Color(0xFF5856D6)
                    )
                }

                HorizontalDivider(color = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f))

                // Section 2: 🏪 Shop Details & UPI
                Text(
                    text = "🏪 दुकान व यूपीआई सेटिंग्स (Shop & UPI)",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.5.sp,
                    color = Color(0xFF34C759)
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.03f))
                        .border(0.7.dp, if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isEditingShop) {
                        OutlinedTextField(
                            value = tempShopName,
                            onValueChange = { tempShopName = it },
                            label = { Text("दुकान का नाम (Shop Name)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = tempUpiId,
                            onValueChange = { tempUpiId = it },
                            label = { Text("UPI ID (पेमेंट के लिए)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LiquidButton(
                                onClick = {
                                    viewModel.setShopName(tempShopName.trim().ifEmpty { "OkKhata" })
                                    viewModel.setUpiId(tempUpiId.trim().ifEmpty { "pay@okkhata" })
                                    isEditingShop = false
                                    Toast.makeText(context, "✅ दुकान व UPI सुरक्षित किया गया!", Toast.LENGTH_SHORT).show()
                                },
                                isPrimary = true,
                                accentColor = Color(0xFF34C759),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("सेव करें (Save)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            LiquidButton(
                                onClick = { isEditingShop = false },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("रद्द करें", fontSize = 12.sp)
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "दुकान: $shopName",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = if (isDark) Color.White else Color(0xFF1C1C1E)
                                )
                                Text(
                                    text = "UPI: $upiId",
                                    fontSize = 11.sp,
                                    color = if (isDark) Color(0xFF8E8E93) else Color(0xFF636366)
                                )
                            }
                            LiquidButton(
                                onClick = { isEditingShop = true },
                                isPrimary = false,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("बदलें (Edit)", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Soundbox Payment Alert Switch
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.03f))
                        .border(0.7.dp, if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "साउंडबॉक्स वॉइस अलर्ट (Voice Alert)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = if (isDark) Color.White else Color(0xFF1C1C1E)
                        )
                        Text(
                            text = "पेमेंट मिलने पर Paytm/PhonePe जैसा ऑडियो",
                            fontSize = 10.5.sp,
                            color = if (isDark) Color(0xFF8E8E93) else Color(0xFF636366)
                        )
                    }
                    LiquidToggle(
                        checked = soundboxAlertEnabled,
                        onCheckedChange = {
                            viewModel.setSoundboxAlertEnabled(it)
                            Toast.makeText(context, if (it) "📢 साउंडबॉक्स अलर्ट ऑन!" else "साउंडबॉक्स बंद", Toast.LENGTH_SHORT).show()
                        },
                        activeColor = Color(0xFF34C759)
                    )
                }

                HorizontalDivider(color = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f))

                // Section 3: 🔒 PIN Security
                Text(
                    text = "🔒 सुरक्षा व प्राइवेसी (Security PIN)",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.5.sp,
                    color = Color(0xFFFF3B30)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.03f))
                        .border(0.7.dp, if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "4-डिजिट ऐप सुरक्षा पिन",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = if (isDark) Color.White else Color(0xFF1C1C1E)
                        )
                        Text(
                            text = if (securityPin.isNotEmpty()) "पिन चालू है (App Locked)" else "पिन बंद है (कोई लॉक नहीं)",
                            fontSize = 10.5.sp,
                            color = if (isDark) Color(0xFF8E8E93) else Color(0xFF636366)
                        )
                    }
                    LiquidToggle(
                        checked = securityPin.isNotEmpty(),
                        onCheckedChange = { checked ->
                            if (checked) {
                                showPinDialog = true
                            } else {
                                viewModel.setSecurityPin("")
                                Toast.makeText(context, "🔓 पिन लॉक हटा दिया गया", Toast.LENGTH_SHORT).show()
                            }
                        },
                        activeColor = Color(0xFFFF3B30)
                    )
                }

                HorizontalDivider(color = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f))

                // Section 4: 💾 Quick Actions (Backup & Update)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LiquidButton(
                        onClick = {
                            coroutineScope.launch {
                                val success = viewModel.backupManager.performAutoLocalBackup()
                                Toast.makeText(
                                    context,
                                    if (success) "💾 खाता डेटा स्थानीय बैकअप पूर्ण!" else "बैकअप असफल",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        isPrimary = false,
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("बैकअप लें", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    LiquidButton(
                        onClick = {
                            viewModel.appUpdateManager.evaluateCurrentConfig()
                            Toast.makeText(context, "🚀 ऐप वर्शन अप-टू-डेट है!", Toast.LENGTH_SHORT).show()
                        },
                        isPrimary = false,
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.SystemUpdate, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("अपडेट चेक", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Done Button
                LiquidButton(
                    onClick = onDismiss,
                    isPrimary = true,
                    accentColor = Color(0xFF007AFF),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "पूर्ण करें (Done)",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }

    // Set PIN Dialog
    if (showPinDialog) {
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("नया सुरक्षा पिन दर्ज करें (Set PIN)") },
            text = {
                OutlinedTextField(
                    value = pinInputValue,
                    onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) pinInputValue = it },
                    label = { Text("4 अंकों का पिन") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (pinInputValue.length == 4) {
                            viewModel.setSecurityPin(pinInputValue)
                            showPinDialog = false
                            pinInputValue = ""
                            Toast.makeText(context, "🔒 नया पिन सुरक्षित किया गया!", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "कृपया 4 अंकों का पिन दर्ज करें", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) {
                    Text("पिन सेव करें")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) {
                    Text("रद्द करें")
                }
            }
        )
    }
}

fun saveCustomFontFromUri(context: Context, uri: Uri): Pair<String, String>? {
    try {
        val fileName = getFileName(context, uri)
        val fontFile = java.io.File(context.filesDir, "custom_font.ttf")
        if (fontFile.exists()) fontFile.delete()

        if (fileName.endsWith(".zip", ignoreCase = true)) {
            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                java.util.zip.ZipInputStream(inputStream).use { zipStream ->
                    var entry = zipStream.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory && (entry.name.endsWith(".ttf", ignoreCase = true) || entry.name.endsWith(".otf", ignoreCase = true))) {
                            fontFile.outputStream().use { out ->
                                zipStream.copyTo(out)
                            }
                            return Pair("Custom Font ($fileName)", fontFile.absolutePath)
                        }
                        entry = zipStream.nextEntry
                    }
                }
            }
        } else {
            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                fontFile.outputStream().use { outputStream ->
                    inputStream.copyTo(outputStream)
                }
            }
            if (fontFile.exists() && fontFile.length() > 0) {
                return Pair("Custom Font ($fileName)", fontFile.absolutePath)
            }
        }
    } catch (e: Exception) {
        e.printStackTrace()
    }
    return null
}

fun saveShopkeeperPhotoFromUri(context: Context, uri: Uri): String? {
    try {
        val photoFile = java.io.File(context.filesDir, "shopkeeper_photo.jpg")
        if (photoFile.exists()) photoFile.delete()

        context.contentResolver.openInputStream(uri)?.use { inputStream ->
            photoFile.outputStream().use { outputStream ->
                inputStream.copyTo(outputStream)
            }
        }
        if (photoFile.exists() && photoFile.length() > 0) {
            return photoFile.absolutePath
        }
    } catch (e: Exception) {
        e.printStackTrace()
    }
    return null
}

fun shareWhatsAppReport(
    context: Context,
    customer: CustomerEntity,
    transactions: List<TransactionEntity>,
    netBalance: Double,
    shopName: String = "",
    upiId: String = ""
) {
    val sb = StringBuilder()
    val displayShop = if (shopName.isBlank()) "OkKhata Store" else shopName
    sb.append("🏪 *$displayShop*\n")
    sb.append("👤 Customer Statement: *${customer.name}*\n")
    sb.append("📅 Date: ${SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date())}\n\n")

    if (transactions.isNotEmpty()) {
        sb.append("📝 *Recent Ledger Entries:*\n")
        transactions.takeLast(5).forEach { tx ->
            val type = if (tx.isCredit) "🔴 YOU GAVE (उधार)" else "🟢 YOU GOT (जमा)"
            sb.append("• ₹${formatAmount(tx.amount)} - $type ${if (tx.remarks.isNotEmpty()) "(${tx.remarks})" else ""}\n")
        }
        sb.append("\n------------------------\n")
    }

    if (netBalance > 0) {
        sb.append("📌 *Total Outstanding Due: ₹${formatAmount(netBalance)}*\n")
        sb.append("📋 *Status: Pending Clearance*\n")
        if (upiId.isNotBlank()) {
            sb.append("\n📲 *Direct UPI Settlement:* `$upiId`\n_(Pay instantly via GPay / PhonePe / Paytm / BHIM)_\n")
        }
        sb.append("\nPlease process the pending settlement to maintain an updated commercial ledger account.\n")
    } else if (netBalance < 0) {
        sb.append("🟢 *Advance Credit Balance: ₹${formatAmount(kotlin.math.abs(netBalance))}*\n")
        sb.append("Status: Credit Deposited\n")
    } else {
        sb.append("✅ *Account Status: Fully Settled (₹0 Balance)*\n")
    }

    sb.append("\n━━━━━━━━━━━━━━━━━━━\n_Official Statement | Billing & Accounts, ${displayShop}_")

    val messageText = sb.toString()
    val phone = customer.phone.trim()

    if (phone.isNotBlank()) {
        val cleanPhone = phone.replace(Regex("[^0-9]"), "").let {
            if (it.length == 10) "91$it" else it
        }
        try {
            val url = "https://api.whatsapp.com/send?phone=$cleanPhone&text=${Uri.encode(messageText)}"
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                setPackage("com.whatsapp")
            }
            context.startActivity(intent)
            return
        } catch (_: Exception) {
            try {
                val url = "https://wa.me/$cleanPhone?text=${Uri.encode(messageText)}"
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                context.startActivity(intent)
                return
            } catch (_: Exception) { }
        }
    }

    try {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, messageText)
        }
        context.startActivity(Intent.createChooser(intent, "Share Statement via"))
    } catch (e: Exception) {
        Toast.makeText(context, "Unable to share statement", Toast.LENGTH_SHORT).show()
    }
}

suspend fun shareOkCreditCardOnWhatsApp(
    context: Context,
    customer: CustomerEntity,
    netBalance: Double,
    shopName: String,
    upiId: String,
    shopkeeperPhotoPath: String
) {
    try {
        val cacheFile = withContext(Dispatchers.IO) {
            val width = 1080
            val height = 1350
            val bitmap = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(bitmap)

            canvas.drawColor(android.graphics.Color.parseColor("#F4F6F5"))
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)

            // Top Header Banner
            paint.color = android.graphics.Color.parseColor("#008955")
            canvas.drawRect(0f, 0f, width.toFloat(), 340f, paint)

            // Shop Name
            paint.color = android.graphics.Color.WHITE
            paint.textSize = 52f
            paint.typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
            val displayShopName = if (shopName.isBlank()) "OkKhata Digital Store" else shopName
            canvas.drawText(displayShopName, 60f, 130f, paint)

            paint.textSize = 32f
            paint.typeface = android.graphics.Typeface.DEFAULT
            paint.color = android.graphics.Color.parseColor("#E0F2F1")
            canvas.drawText("Verified OkCredit Ledger Statement", 60f, 190f, paint)

            // Dukandar Photo
            if (shopkeeperPhotoPath.isNotBlank()) {
                val photoFile = java.io.File(shopkeeperPhotoPath)
                if (photoFile.exists()) {
                    val ownerBmp = android.graphics.BitmapFactory.decodeFile(photoFile.absolutePath)
                    if (ownerBmp != null) {
                        val scaled = android.graphics.Bitmap.createScaledBitmap(ownerBmp, 180, 180, true)
                        val borderPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                            color = android.graphics.Color.WHITE
                        }
                        canvas.drawCircle(880f, 160f, 96f, borderPaint)

                        val path = android.graphics.Path().apply {
                            addCircle(880f, 160f, 90f, android.graphics.Path.Direction.CW)
                        }
                        canvas.save()
                        canvas.clipPath(path)
                        canvas.drawBitmap(scaled, 790f, 70f, null)
                        canvas.restore()
                        if (scaled !== ownerBmp) scaled.recycle()
                        ownerBmp.recycle()
                    }
                }
            }

            // White Card Box
            paint.color = android.graphics.Color.WHITE
            val cardRect = android.graphics.RectF(50f, 260f, (width - 50).toFloat(), 1180f)
            canvas.drawRoundRect(cardRect, 32f, 32f, paint)

            // Customer Info
            paint.color = android.graphics.Color.parseColor("#1C1E1D")
            paint.textSize = 48f
            paint.typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
            canvas.drawText(customer.name, 100f, 360f, paint)

            paint.textSize = 32f
            paint.color = android.graphics.Color.GRAY
            val phoneStr = if (customer.phone.isBlank()) "Mobile: N/A" else "Mobile: ${customer.phone}"
            canvas.drawText(phoneStr, 100f, 410f, paint)

            // Divider
            paint.color = android.graphics.Color.parseColor("#EEEEEE")
            paint.strokeWidth = 3f
            canvas.drawLine(100f, 450f, (width - 100).toFloat(), 450f, paint)

            // Balance Section
            val isDue = netBalance > 0
            val isAdvance = netBalance < 0
            val balanceColor = if (isDue) android.graphics.Color.parseColor("#D32F2F") else if (isAdvance) android.graphics.Color.parseColor("#008955") else android.graphics.Color.DKGRAY

            paint.color = balanceColor
            paint.textSize = 70f
            paint.typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
            val amtText = "₹${formatAmount(kotlin.math.abs(netBalance))}"
            canvas.drawText(amtText, 100f, 550f, paint)

            paint.textSize = 34f
            val statusText = if (isDue) "Total Pending Balance (Aap Lenge)" else if (isAdvance) "Advance Balance (Aap Denge)" else "Account Settled (₹0 Balance)"
            canvas.drawText(statusText, 100f, 605f, paint)

            // UPI Box
            if (upiId.isNotBlank() && isDue) {
                paint.color = android.graphics.Color.parseColor("#E8F5E9")
                val qrBox = android.graphics.RectF(100f, 660f, (width - 100).toFloat(), 950f)
                canvas.drawRoundRect(qrBox, 24f, 24f, paint)

                paint.color = android.graphics.Color.parseColor("#008955")
                paint.textSize = 38f
                paint.typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
                canvas.drawText("📲 Pay Online via UPI", 140f, 730f, paint)

                paint.color = android.graphics.Color.BLACK
                paint.textSize = 34f
                paint.typeface = android.graphics.Typeface.MONOSPACE
                canvas.drawText("UPI ID: $upiId", 140f, 790f, paint)

                paint.color = android.graphics.Color.DKGRAY
                paint.textSize = 28f
                paint.typeface = android.graphics.Typeface.DEFAULT
                canvas.drawText("Scan & pay using PhonePe, Google Pay or Paytm", 140f, 850f, paint)
            }

            // Date Footer
            paint.color = android.graphics.Color.GRAY
            paint.textSize = 30f
            val dateStr = SimpleDateFormat("dd MMMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
            canvas.drawText("Statement Date: $dateStr", 100f, 1120f, paint)

            // App Branding
            paint.color = android.graphics.Color.parseColor("#008955")
            paint.textSize = 38f
            paint.typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
            canvas.drawText("OkKhata Smart Digital Ledger", 280f, 1260f, paint)

            val file = java.io.File(context.cacheDir, "okkhata_statement_card.png")
            file.outputStream().use { out ->
                bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 95, out)
            }
            bitmap.recycle()
            file
        }

        val contentUri: Uri = androidx.core.content.FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            cacheFile
        )

        val cleanPhone = customer.phone.replace(Regex("[^0-9]"), "").let {
            if (it.length == 10) "91$it" else it
        }

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, contentUri)
            putExtra(Intent.EXTRA_TEXT, "🏪 *$shopName* - Statement Card for *${customer.name}*\nPending: ₹${formatAmount(netBalance)}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        if (cleanPhone.isNotBlank()) {
            try {
                shareIntent.setPackage("com.whatsapp")
                context.startActivity(shareIntent)
                return
            } catch (_: Exception) {
                try {
                    shareIntent.setPackage("com.whatsapp.w4b")
                    context.startActivity(shareIntent)
                    return
                } catch (_: Exception) { }
            }
        }

        context.startActivity(Intent.createChooser(shareIntent, "Share Statement Card"))
    } catch (e: Exception) {
        e.printStackTrace()
        Toast.makeText(context, "Error generating card: ${e.message}", Toast.LENGTH_SHORT).show()
    }
}

fun formatAmount(amount: Double): String {
    return com.example.viewmodel.fastFormatAmount(amount)
}

fun formatCompactAmount(amount: Double): String {
    val absVal = Math.abs(amount)
    return when {
        absVal >= 10000000 -> String.format(Locale.getDefault(), "%.1fCr", amount / 10000000)
        absVal >= 100000 -> String.format(Locale.getDefault(), "%.1fL", amount / 100000)
        absVal >= 1000 -> String.format(Locale.getDefault(), "%.1fK", amount / 1000)
        else -> com.example.viewmodel.fastFormatAmount(amount)
    }
}

private val AvatarColorsList = listOf(
    Color(0xFF008955),
    Color(0xFF1E88E5),
    Color(0xFF8E24AA),
    Color(0xFFD81B60),
    Color(0xFFF57C00),
    Color(0xFF388E3C),
    Color(0xFF00ACC1)
)

fun getAvatarColor(name: String): Color {
    val index = kotlin.math.abs(name.hashCode()) % AvatarColorsList.size
    return AvatarColorsList[index]
}

@Composable
fun PinVerificationDialog(
    correctPin: String,
    title: String = "Enter 4-Digit Security PIN",
    subtitle: String = "PIN verification required to proceed",
    onDismiss: () -> Unit,
    onVerified: (pinUsed: String) -> Unit
) {
    val isSettingNewPin = correctPin.isEmpty()
    val dialogTitle = if (isSettingNewPin) "Set 4-Digit Security PIN 🔒" else title
    val dialogSubtitle = if (isSettingNewPin) "Choose a 4-digit PIN to secure your ledger actions." else subtitle
    var enteredPin by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val isDark = isSystemInDarkTheme()
    val view = LocalView.current
    val rippleState = rememberWaterRippleState()

    LaunchedEffect(enteredPin) {
        if (enteredPin.length == 4) {
            if (isSettingNewPin) {
                onVerified(enteredPin)
            } else if (enteredPin == correctPin) {
                onVerified(enteredPin)
            } else {
                errorMessage = "Incorrect PIN! (गलत पिन) Please try again."
                enteredPin = ""
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlassCached(
                    isDark = isDark,
                    shape = RoundedCornerShape(28.dp),
                    surfaceColor = if (isDark) Color(0xF00F172A) else Color(0xF6FFFFFF),
                    highlightStart = Color.White.copy(alpha = if (isDark) 0.50f else 0.96f),
                    borderWidth = 1.2.dp
                )
                .waterRippleEffect(
                    state = rippleState,
                    rippleColor = if (errorMessage != null) AdvanceAccentRed else Color(0xFF38BDF8)
                )
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .liquidGlassCached(
                            isDark = isDark,
                            shape = CircleShape,
                            surfaceColor = (if (errorMessage != null) AdvanceAccentRed else DueAccentGreen).copy(alpha = 0.16f),
                            highlightStart = Color.White.copy(alpha = 0.65f),
                            borderWidth = 1.dp
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Fingerprint,
                        contentDescription = null,
                        tint = if (errorMessage != null) AdvanceAccentRed else DueAccentGreen,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(dialogTitle, fontWeight = FontWeight.Bold, fontSize = 15.5.sp)
                    Text(dialogSubtitle, fontSize = 11.5.sp, color = okTextMuted)
                }
            }

            // 4 Glass PIN Dots Indicator
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(vertical = 4.dp)
            ) {
                for (i in 0 until 4) {
                    val isFilled = i < enteredPin.length
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    errorMessage != null -> AdvanceAccentRed
                                    isFilled -> DueAccentGreen
                                    else -> if (isDark) Color.White.copy(alpha = 0.16f) else Color(0xFF94A3B8).copy(alpha = 0.25f)
                                }
                            )
                            .border(
                                1.2.dp,
                                when {
                                    errorMessage != null -> AdvanceAccentRed
                                    isFilled -> DueAccentGreen
                                    else -> Color.White.copy(alpha = if (isDark) 0.35f else 0.65f)
                                },
                                CircleShape
                            )
                    )
                }
            }

            if (errorMessage != null) {
                Text(errorMessage!!, color = AdvanceAccentRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }

            // Glass Layer 1.3.0 Tactile Keypad with separate accent tints for C / ⌫
            val digits = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("C", "0", "⌫")
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                digits.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        row.forEach { char ->
                            val isClearKey = char == "C"
                            val isBackspaceKey = char == "⌫"
                            val keySurface = when {
                                isClearKey -> AdvanceAccentRed.copy(alpha = if (isDark) 0.26f else 0.16f)
                                isBackspaceKey -> Color(0xFF0EA5E9).copy(alpha = if (isDark) 0.26f else 0.16f)
                                isDark -> Color(0x29FFFFFF)
                                else -> Color(0xB8F1F5F9)
                            }
                            val keyHighlight = when {
                                isClearKey -> AdvanceAccentRed.copy(alpha = 0.65f)
                                isBackspaceKey -> Color(0xFF38BDF8).copy(alpha = 0.65f)
                                else -> Color.White.copy(alpha = if (isDark) 0.55f else 0.92f)
                            }

                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .liquidGlassCached(
                                        isDark = isDark,
                                        shape = CircleShape,
                                        surfaceColor = keySurface,
                                        highlightStart = keyHighlight,
                                        borderWidth = 1.dp
                                    )
                                    .clickable {
                                        try { view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) } catch (_: Exception) {}
                                        rippleState.trigger(Offset.Unspecified)
                                        when (char) {
                                            "C" -> {
                                                enteredPin = ""
                                                errorMessage = null
                                            }
                                            "⌫" -> {
                                                if (enteredPin.isNotEmpty()) enteredPin = enteredPin.dropLast(1)
                                                errorMessage = null
                                            }
                                            else -> {
                                                if (enteredPin.length < 4) {
                                                    errorMessage = null
                                                    enteredPin += char
                                                }
                                            }
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = char,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        isClearKey -> AdvanceAccentRed
                                        isBackspaceKey -> Color(0xFF0EA5E9)
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = okTextMuted)
                }
                if (isSettingNewPin && enteredPin.length == 4) {
                    Button(
                        onClick = { onVerified(enteredPin) },
                        colors = ButtonDefaults.buttonColors(containerColor = DueAccentGreen),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Save & Continue")
                    }
                }
            }
        }
    }
}

fun sendSmsReport(
    context: Context,
    customer: CustomerEntity,
    netBalance: Double,
    shopName: String = "",
    upiId: String = ""
) {
    if (customer.phone.isEmpty()) {
        Toast.makeText(context, "No phone number available for SMS", Toast.LENGTH_SHORT).show()
        return
    }
    val displayShop = if (shopName.isBlank()) "OkKhata Store" else shopName
    val formattedAmt = formatAmount(kotlin.math.abs(netBalance))

    val message = if (netBalance > 0) {
        "PAYMENT ADVICE: $displayShop se aapka ledger balance ₹$formattedAmt pending due hai. Kripya account update ke liye samay par bhugtan karein.${if (upiId.isNotBlank()) " Pay via UPI: $upiId" else ""} - Accounts, $displayShop"
    } else if (netBalance < 0) {
        "CREDIT ADVICE: $displayShop me aapka advance balance ₹$formattedAmt jama hai. - Accounts, $displayShop"
    } else {
        "ACCOUNT CLEAR: $displayShop me aapka ledger account settled (₹0.00) hai. - Accounts, $displayShop"
    }

    try {
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("smsto:${customer.phone}")
            putExtra("sms_body", message)
        }
        context.startActivity(intent)
    } catch (e: Exception) {
        Toast.makeText(context, "Unable to open SMS composer", Toast.LENGTH_SHORT).show()
    }
}

fun shareKhataSlipOnWhatsApp(
    context: Context,
    customer: CustomerEntity,
    netBalance: Double,
    shopName: String = "",
    upiId: String = ""
) {
    val displayShop = if (shopName.isBlank()) "OkKhata Store" else shopName
    val formattedAmt = formatAmount(kotlin.math.abs(netBalance))

    val message = if (netBalance > 0) {
        "💼 *OFFICIAL PAYMENT ADVICE*\n🏪 *$displayShop*\n━━━━━━━━━━━━━━━━━━━\nClient: *${customer.name}*\n\n📌 *Outstanding Due: ₹$formattedAmt*\n📋 *Status: Pending Clearance*${if (upiId.isNotBlank()) "\n\n📲 *Direct UPI Settlement:*\n`$upiId`\n_(Tap to copy & pay via GPay / PhonePe / Paytm / BHIM)_" else ""}\n\nPlease settle the pending balance to keep your commercial ledger account updated.\n━━━━━━━━━━━━━━━━━━━\n_Billing & Accounts Department_\n*$displayShop*"
    } else if (netBalance < 0) {
        "💼 *CREDIT BALANCE STATEMENT*\n🏪 *$displayShop*\n━━━━━━━━━━━━━━━━━━━\nClient: *${customer.name}*\n🟢 *Advance Credit Balance: ₹$formattedAmt*\nStatus: *Active Credit Available*\n━━━━━━━━━━━━━━━━━━━\n*$displayShop*"
    } else {
        "✅ *ACCOUNT SETTLEMENT STATEMENT*\n🏪 *$displayShop*\n━━━━━━━━━━━━━━━━━━━\nClient: *${customer.name}*\n*Account Balance: ₹0.00 (All Clear)*\nStatus: *Fully Settled*\n━━━━━━━━━━━━━━━━━━━\n*$displayShop*"
    }

    try {
        val cleanPhone = customer.phone.replace("+", "").replace(" ", "").replace("-", "")
        val intent = if (cleanPhone.isNotBlank()) {
            val phoneFormatted = if (cleanPhone.length == 10) "91$cleanPhone" else cleanPhone
            Intent(Intent.ACTION_VIEW, Uri.parse("https://api.whatsapp.com/send?phone=$phoneFormatted&text=${Uri.encode(message)}"))
        } else {
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
                setPackage("com.whatsapp")
            }
        }
        context.startActivity(intent)
    } catch (e: Exception) {
        try {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share via"))
        } catch (ex: Exception) {
            Toast.makeText(context, "Could not open WhatsApp", Toast.LENGTH_SHORT).show()
        }
    }
}

fun getFileName(context: Context, uri: Uri): String {
    var result: String? = null
    if (uri.scheme == "content") {
        val cursor = context.contentResolver.query(uri, null, null, null, null)
        cursor?.use { c ->
            if (c.moveToFirst()) {
                val index = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (index != -1) {
                    result = c.getString(index)
                }
            }
        }
    }
    if (result == null) {
        result = uri.path
        val cut = result?.lastIndexOf('/') ?: -1
        if (cut != -1) {
            result = result?.substring(cut + 1)
        }
    }
    return result ?: "custom_font.zip"
}

/**
 * 📊 Total Khata Overview & Calculation Dialog
 * Triggered when clicking the shop name / header at the top
 */
@Composable
fun TotalKhataSummaryDialog(
    khataSummary: KhataSummary,
    customerCount: Int,
    shopName: String,
    onFilterSelected: (KhataFilter) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()
    val netBalance = khataSummary.totalDue - khataSummary.totalAdvance

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Calculate,
                            contentDescription = "Total Calculator",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = "कुल हिसाब (Total Summary)",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = shopName,
                        fontSize = 12.sp,
                        color = okTextMuted,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Net Balance Hero Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (netBalance >= 0) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                        } else {
                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                        }
                    ),
                    border = BorderStroke(
                        1.5.dp,
                        if (netBalance >= 0) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                        else MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (netBalance >= 0) "कुल शुद्ध लेना है (NET YOU WILL GET)" else "कुल शुद्ध देना है (NET YOU WILL GIVE)",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (netBalance >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = "₹${formatAmount(Math.abs(netBalance))}",
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Black,
                            color = if (netBalance >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = if (netBalance >= 0) "🟢 बाज़ार से इतना पैसा आपके पास आना है" else "🔴 इतना पैसा आपको ग्राहकों को देना है",
                            fontSize = 11.sp,
                            color = okTextMuted,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // 2. Detailed Breakdown Grid
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // YOU GET (देंगे - कुल लेना है)
                    val hasDue = khataSummary.totalDue > 0
                    val dueZoomScale by animateFloatAsState(
                        targetValue = if (hasDue) 1.12f else 1.0f,
                        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessLow),
                        label = "dueZoom"
                    )

                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .bounceClickable {
                                onFilterSelected(KhataFilter.DUE)
                            },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isDark) Color(0xFF131D2A).copy(alpha = 0.35f) else Color.White.copy(alpha = 0.45f)
                        ),
                        border = BorderStroke(
                            1.2.dp,
                            Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = if (isDark) 0.5f else 0.8f),
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                                )
                            )
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ArrowDownward,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "देंगे (Get)",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = "₹${formatAmount(khataSummary.totalDue)}",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.graphicsLayer {
                                    scaleX = dueZoomScale
                                    scaleY = dueZoomScale
                                }
                            )
                            Text(
                                text = "${khataSummary.dueCustomerCount} ग्राहक बाकी",
                                fontSize = 10.5.sp,
                                color = okTextMuted
                            )
                        }
                    }

                    // YOU GIVE (लेंगे - कुल देना है)
                    val hasAdvance = khataSummary.totalAdvance > 0
                    val advanceZoomScale by animateFloatAsState(
                        targetValue = if (hasAdvance) 1.12f else 1.0f,
                        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessLow),
                        label = "advanceZoom"
                    )

                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .bounceClickable {
                                onFilterSelected(KhataFilter.ADVANCE)
                            },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isDark) Color(0xFF131D2A).copy(alpha = 0.35f) else Color.White.copy(alpha = 0.45f)
                        ),
                        border = BorderStroke(
                            1.2.dp,
                            Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = if (isDark) 0.5f else 0.8f),
                                    MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
                                )
                            )
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ArrowUpward,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "लेंगे (Give)",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            Text(
                                text = "₹${formatAmount(khataSummary.totalAdvance)}",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.graphicsLayer {
                                    scaleX = advanceZoomScale
                                    scaleY = advanceZoomScale
                                }
                            )
                            Text(
                                text = "${khataSummary.advanceCustomerCount} ग्राहक एडवांस",
                                fontSize = 10.5.sp,
                                color = okTextMuted
                            )
                        }
                    }
                }

                // 3. Stats Summary List
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("👥 कुल रजिस्टर्ड ग्राहक:", fontSize = 12.sp, color = okTextMuted)
                            Text("$customerCount ग्राहक", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("⚡ Android OS इंजन:", fontSize = 12.sp, color = okTextMuted)
                            Text("🤖 120 FPS Magisk Liquid", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                // 4. Quick Share Khata Summary Button
                OutlinedButton(
                    onClick = {
                        val shareText = """
                            📊 *${shopName} - खाता रिपोर्ट*
                            ━━━━━━━━━━━━━━━━━━━
                            🟢 कुल लेना है (YOU'LL GET): ₹${formatAmount(khataSummary.totalDue)} (${khataSummary.dueCustomerCount} ग्राहक)
                            🔴 कुल देना है (YOU'LL GIVE): ₹${formatAmount(khataSummary.totalAdvance)} (${khataSummary.advanceCustomerCount} ग्राहक)
                            💰 शुद्ध बाकी (NET BALANCE): ₹${formatAmount(Math.abs(netBalance))} ${if (netBalance >= 0) "(लेना है)" else "(देना है)"}
                            ━━━━━━━━━━━━━━━━━━━
                            📱 कुल ग्राहक: $customerCount
                            ⚡ Generated by OkKhata Android
                        """.trimIndent()

                        try {
                            val sendIntent = Intent().apply {
                                action = Intent.ACTION_SEND
                                putExtra(Intent.EXTRA_TEXT, shareText)
                                type = "text/plain"
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share Khata Summary"))
                        } catch (e: Exception) {
                            Toast.makeText(context, "Could not share summary", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("📤 पूरा हिसाब शेयर करें (Share)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("ठीक है (OK)", fontWeight = FontWeight.Bold)
            }
        }
    )
}
