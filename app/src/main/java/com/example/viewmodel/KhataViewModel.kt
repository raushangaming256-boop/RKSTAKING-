package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CustomerEntity
import com.example.data.KhataRepository
import com.example.data.TransactionEntity
import com.example.data.AppUpdateManager
import com.example.data.AppUpdateInfo
import com.example.data.FastLedgerCache
import com.example.data.FastLedgerSnapshot
import com.example.data.GoogleDriveBackupFile
import com.example.data.GoogleDriveBackupManager
import com.example.data.UpdateStatus
import com.example.sms.AutoSmsDispatchReport
import com.example.sms.AutoSmsLogEntry
import com.example.sms.AutoSmsManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.ExperimentalCoroutinesApi
import android.util.LruCache
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private val ThreadLocalCurrencyFormatter = ThreadLocal.withInitial {
    DecimalFormat("#,##,##0.##").apply {
        maximumFractionDigits = 2
        minimumFractionDigits = 0
    }
}

private val SmallIntStringCache = Array(1000) { it.toString() }
private val AmountFormatCache = LruCache<Long, String>(1024)

fun fastFormatAmount(amount: Double): String {
    if (amount >= 0.0 && amount < 1000.0 && amount % 1.0 == 0.0) {
        return SmallIntStringCache[amount.toInt()]
    }
    val key = java.lang.Double.doubleToRawLongBits(amount)
    AmountFormatCache.get(key)?.let { return it }
    val formatted = ThreadLocalCurrencyFormatter.get()?.format(amount) ?: String.format(Locale.US, "%.2f", amount)
    AmountFormatCache.put(key, formatted)
    return formatted
}

private val threadLocalChatDateFormatter = ThreadLocal.withInitial {
    SimpleDateFormat("dd MMMM yyyy", Locale.getDefault())
}

private val threadLocalChatTimeFormatter = ThreadLocal.withInitial {
    SimpleDateFormat("hh:mm a", Locale.getDefault())
}

private val chatDateHeaderCache = LruCache<Long, String>(512)
private val chatTimeCache = LruCache<Long, String>(512)

fun fastGetChatDateHeader(
    timestamp: Long,
    todayDayKey: Long = ((System.currentTimeMillis() + TimeZone.getDefault().getOffset(System.currentTimeMillis())) / 86_400_000L),
    timeZone: TimeZone = TimeZone.getDefault()
): String {
    val offset = timeZone.getOffset(timestamp)
    val dayKey = (timestamp + offset) / 86_400_000L
    val diff = todayDayKey - dayKey

    if (diff == 0L) return "Today (आज)"
    if (diff == 1L) return "Yesterday (कल)"

    chatDateHeaderCache.get(dayKey)?.let { return it }
    val formatted = threadLocalChatDateFormatter.get()?.format(Date(timestamp)) ?: "Ledger Entry"
    chatDateHeaderCache.put(dayKey, formatted)
    return formatted
}

fun fastFormatChatTime(timestamp: Long): String {
    chatTimeCache.get(timestamp)?.let { return it }
    val formatted = threadLocalChatTimeFormatter.get()?.format(Date(timestamp)) ?: ""
    chatTimeCache.put(timestamp, formatted)
    return formatted
}

@Immutable
data class TransactionGroup(
    val dateHeader: String,
    val transactions: List<TransactionEntity>
)

enum class KhataFilter {
    ALL, DUE, ADVANCE
}

private val QuickAvatarColors = listOf(
    0xFF008955L,
    0xFF1E88E5L,
    0xFF8E24AAL,
    0xFFD81B60L,
    0xFFF57C00L,
    0xFF388E3CL,
    0xFF00ACC1L
)

private val PrecomputedAvatarColors = QuickAvatarColors.map { Color(it) }
private val PrecomputedAvatarBgColors = QuickAvatarColors.map { Color(it).copy(alpha = 0.18f) }
private val PrecomputedAvatarBorderColors = QuickAvatarColors.map { Color(it).copy(alpha = 0.65f) }

@Immutable
data class CustomerUiModel(
    val customer: CustomerEntity,
    val netBalance: Double, // positive = customer owes merchant (Due), negative = merchant owes customer (Advance)
    val formattedBalance: String = "",
    val initialChar: String = "",
    val avatarColorHex: Long = 0xFF008955L,
    val phoneDisplay: String = "",
    val lastTransactionTime: Long? = null,
    val avatarColor: Color = Color(avatarColorHex),
    val avatarBgColor: Color = Color(avatarColorHex).copy(alpha = 0.18f),
    val avatarBorderColor: Color = Color(avatarColorHex).copy(alpha = 0.65f)
)

@Immutable
data class KhataSummary(
    val totalDue: Double = 0.0,         // total customers owe us (receivable)
    val totalAdvance: Double = 0.0,     // total we owe customers (advance)
    val dueCustomerCount: Int = 0,
    val advanceCustomerCount: Int = 0
)

class KhataViewModel(
    private val repository: KhataRepository,
    val backupManager: com.example.data.CloudBackupManager,
    private val context: android.content.Context
) : ViewModel() {
    private val googleDriveBackupManager = GoogleDriveBackupManager(context, repository)

    private val autoBackupTrigger = MutableSharedFlow<Unit>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    private fun scheduleDebouncedBackup() {
        autoBackupTrigger.tryEmit(Unit)
    }

    init {
        // Run automatic local backup check lazily in background (zero impact on app open)
        viewModelScope.launch(Dispatchers.IO) {
            kotlinx.coroutines.delay(60_000)
            try {
                backupManager.performAutoLocalBackup()
                backupManager.scheduleDailyMidnightBackup()
            } catch (_: Exception) {
            }
        }

        // Long-debounced worker prevents full-DB JSON/ZIP thrashing on rapid entries or large datasets
        @OptIn(FlowPreview::class)
        viewModelScope.launch(Dispatchers.IO) {
            autoBackupTrigger
                .debounce(15_000L)
                .collect {
                    try {
                        backupManager.performAutoLocalBackup()
                    } catch (_: Exception) {
                    }
                }
        }

        // Pre-warm instant customer/balance snapshot cache so Frame 1 renders with zero hang
        viewModelScope.launch(Dispatchers.IO) {
            val snap = FastLedgerCache.loadSnapshot(context)
            if (snap != null && !hasRoomCustomersEmitted.value) {
                cachedLedgerSnapshot.value = snap
            }
        }
    }

    private val prefs = context.getSharedPreferences("okkhata_settings", android.content.Context.MODE_PRIVATE)

    val securityPin = MutableStateFlow(prefs.getString("security_pin", "") ?: "")
    val isLocked = MutableStateFlow(false)
    val upiId = MutableStateFlow(prefs.getString("upi_id", "pay@okkhata") ?: "pay@okkhata")
    val shopName = MutableStateFlow(prefs.getString("shop_name", "OkKhata") ?: "OkKhata")
    val showBackupHubDialogOnStart = MutableStateFlow(false)

    // Animation & UI Customization State
    val useDynamicColor = MutableStateFlow(prefs.getBoolean("use_dynamic_color", true))
    val animationStyle = MutableStateFlow(prefs.getString("animation_style", "Springy Fade") ?: "Springy Fade")
    val animationDuration = MutableStateFlow(prefs.getFloat("animation_duration", 240f))
    val isGlassActive = MutableStateFlow(prefs.getBoolean("glass_active", true))
    val isSmooth2Active = MutableStateFlow(prefs.getBoolean("smooth_2_active", true))
    val glassBlurIntensity = MutableStateFlow(prefs.getFloat("glass_blur_intensity", 20f))
    val glassTintIndex = MutableStateFlow(prefs.getInt("glass_tint_index", 0))
    val customThemeColorEnabled = MutableStateFlow(prefs.getBoolean("custom_theme_color_enabled", false))
    val customThemeColorArgb = MutableStateFlow(prefs.getInt("custom_theme_color_argb", 0xFF0EA5E9.toInt()))
    val specularIntensity = MutableStateFlow(prefs.getFloat("specular_intensity", 0.70f))
    val chromaticGlowEnabled = MutableStateFlow(prefs.getBoolean("chromatic_glow_enabled", true))
    val grainOverlayEnabled = MutableStateFlow(prefs.getBoolean("grain_overlay_enabled", false))
    val isSystemBlurSupported = MutableStateFlow(true)
    val isSystemCrossWindowBlurEnabled = MutableStateFlow(true)
    val systemBlurAutoSync = MutableStateFlow(prefs.getBoolean("system_blur_auto_sync", true))
    val zeroLagEngineActive = MutableStateFlow(prefs.getBoolean("zero_lag_engine_active", true))
    val isPcModeActive = MutableStateFlow(prefs.getBoolean("pc_mode_active", false))
    val isKitsuneTheme = MutableStateFlow(prefs.getBoolean("kitsune_theme_active", true))
    val isIosModeActive = MutableStateFlow(prefs.getBoolean("ios_mode_active", true))
    val isNothingTheme = MutableStateFlow(prefs.getBoolean("nothing_theme_active", false))
    val is2070Theme = MutableStateFlow(prefs.getBoolean("cyber_2070_theme_active", false))
    val smoothUiEnabled = MutableStateFlow(prefs.getBoolean("smooth_ui_enabled", true))
    val cpuGpuTurboMode = MutableStateFlow(prefs.getBoolean("cpu_gpu_turbo_mode", true))
    val soundboxAlertEnabled = MutableStateFlow(prefs.getBoolean("soundbox_alert_enabled", true))
    val scrollGearSoundEnabled = MutableStateFlow(prefs.getBoolean("scroll_gear_sound_enabled", true))
    val iconifyStyle = MutableStateFlow(prefs.getString("iconify_style", "WhatsApp Emerald") ?: "WhatsApp Emerald")
    val avatarShape = MutableStateFlow(prefs.getString("avatar_shape", "Circle") ?: "Circle")
    val showCustomerAvatars = MutableStateFlow(prefs.getBoolean("show_customer_avatars", true))
    val showCustomerBoxContainer = MutableStateFlow(prefs.getBoolean("show_customer_box_container", true))
    val isUnity60FpsActive = MutableStateFlow(prefs.getBoolean("unity_60fps_active", true))
    val isAndroid17Animation = MutableStateFlow(prefs.getBoolean("android17_animation_active", true))
    val isGooglePhotosAnimation = MutableStateFlow(prefs.getBoolean("google_photos_animation_active", true))
    val appResolution = MutableStateFlow(prefs.getString("app_resolution", "1080p Ultra HD (Default)") ?: "1080p Ultra HD (Default)")
    val darkModeSetting = MutableStateFlow(prefs.getString("dark_mode_setting", "Dark Mode OFF") ?: "Dark Mode OFF")
    val selectedFont = MutableStateFlow(prefs.getString("selected_font", "Google Inter (Clean Sans)") ?: "Google Inter (Clean Sans)")
    val customFontPath = MutableStateFlow(prefs.getString("custom_font_path", "") ?: "")
    val shopkeeperPhotoPath = MutableStateFlow(prefs.getString("shopkeeper_photo_path", "") ?: "")

    val kitsuneModuleCoreActive = MutableStateFlow(prefs.getBoolean("kitsune_module_core_active", true))
    val kitsuneModuleFramePacerActive = MutableStateFlow(prefs.getBoolean("kitsune_module_frame_pacer_active", true))
    val kitsuneModuleSqliteCacheActive = MutableStateFlow(prefs.getBoolean("kitsune_module_sqlite_cache_active", true))
    val chromeCompositor4xSmooth = MutableStateFlow(prefs.getBoolean("chrome_compositor_4x_smooth", true))
    val kitsuneZygiskEnabled = MutableStateFlow(prefs.getBoolean("kitsune_zygisk_enabled", true))
    val kitsuneMagiskHideEnabled = MutableStateFlow(prefs.getBoolean("kitsune_magiskhide_enabled", true))
    val kitsuneSELinuxMode = MutableStateFlow(prefs.getString("kitsune_selinux_mode", "Enforcing") ?: "Enforcing")
    val kitsuneZygoteWarmupActive = MutableStateFlow(prefs.getBoolean("kitsune_zygote_warmup_active", true))
    val mass4xEngineActive = MutableStateFlow(prefs.getBoolean("mass_4x_engine_active", true))
    val mass32xEngineActive = MutableStateFlow(prefs.getBoolean("mass_32x_engine_active", false))
    val display90HzActive = MutableStateFlow(prefs.getBoolean("display_90hz_active", true))
    val touch240HzActive = MutableStateFlow(prefs.getBoolean("touch_240hz_active", true))
    val screenCraftLiquidGlassActive = MutableStateFlow(prefs.getBoolean("screencraft_liquid_glass_active", true))
    val screenCraftBottomScrollBarActive = MutableStateFlow(prefs.getBoolean("screencraft_bottom_scrollbar_active", true))

    // Animation Control Settings
    val animationsEnabled = MutableStateFlow(prefs.getBoolean("animations_enabled", true))
    val animationSpeedScale = MutableStateFlow(prefs.getFloat("animation_speed_scale", 1.0f))
    val bookScrollAnimationEnabled = MutableStateFlow(prefs.getBoolean("book_scroll_animation_enabled", false))
    val elasticBounceEnabled = MutableStateFlow(prefs.getBoolean("elastic_bounce_enabled", false))
    val buttonSpringEnabled = MutableStateFlow(prefs.getBoolean("button_spring_enabled", true))

    // Telegram Smooth 10000x Engine (flat 0-lag customer boxes + Telegram glide fling + instant cache)
    val smooth10000xEnabled = MutableStateFlow(prefs.getBoolean("smooth_10000x_enabled", true))
    private val cachedLedgerSnapshot = MutableStateFlow<FastLedgerSnapshot?>(null)
    private val hasRoomCustomersEmitted = MutableStateFlow(false)

    // Auto SMS Global Template & Delivery State
    val autoSmsTemplate = MutableStateFlow(AutoSmsManager.getTemplate(context))
    val autoSmsOnlyDue = MutableStateFlow(AutoSmsManager.isOnlyDueEnabled(context))
    val autoSmsLastSummary = MutableStateFlow(AutoSmsManager.getLastSummary(context))
    val autoSmsLogEntries = MutableStateFlow<List<AutoSmsLogEntry>>(AutoSmsManager.getSendLog(context))
    val autoSmsRunInProgress = MutableStateFlow(false)

    // Online App Update Engine
    val appUpdateManager = AppUpdateManager(context)
    val updateStatus: StateFlow<UpdateStatus> = appUpdateManager.updateStatus
    val currentUpdateInfo: StateFlow<AppUpdateInfo?> = appUpdateManager.currentUpdateInfo

    fun setUseDynamicColor(enabled: Boolean) {
        prefs.edit().putBoolean("use_dynamic_color", enabled).apply()
        useDynamicColor.value = enabled
    }

    fun setSelectedFont(font: String, customPath: String = "") {
        prefs.edit()
            .putString("selected_font", font)
            .putString("custom_font_path", customPath)
            .apply()
        selectedFont.value = font
        customFontPath.value = customPath
    }

    fun setShopkeeperPhotoPath(path: String) {
        prefs.edit().putString("shopkeeper_photo_path", path).apply()
        shopkeeperPhotoPath.value = path
    }

    fun setAnimationStyle(style: String) {
        prefs.edit().putString("animation_style", style).apply()
        animationStyle.value = style
    }

    fun setAnimationDuration(duration: Float) {
        prefs.edit().putFloat("animation_duration", duration).apply()
        animationDuration.value = duration
    }

    fun setGlassMode(active: Boolean) {
        prefs.edit().putBoolean("glass_active", active).apply()
        isGlassActive.value = active
    }

    fun setOriginalLiquidGlass(active: Boolean) {
        prefs.edit()
            .putBoolean("glass_active", active)
            .putBoolean("screencraft_liquid_glass_active", active)
            .apply()
        isGlassActive.value = active
        screenCraftLiquidGlassActive.value = active
    }

    fun setSmooth2Active(active: Boolean) {
        isSmooth2Active.value = active
        if (active) {
            prefs.edit()
                .putBoolean("smooth_2_active", true)
                .putBoolean("glass_active", true)
                .putBoolean("smooth_ui_enabled", true)
                .putBoolean("cpu_gpu_turbo_mode", true)
                .putFloat("animation_duration", 140f)
                .putBoolean("google_photos_animation_active", true)
                .putBoolean("android17_animation_active", true)
                .putString("animation_style", "Android 17 Spring")
                .putBoolean("zero_lag_engine_active", true)
                .apply()
            isGlassActive.value = true
            smoothUiEnabled.value = true
            cpuGpuTurboMode.value = true
            animationDuration.value = 140f
            isGooglePhotosAnimation.value = true
            isAndroid17Animation.value = true
            animationStyle.value = "Android 17 Spring"
            zeroLagEngineActive.value = true
        } else {
            prefs.edit().putBoolean("smooth_2_active", false).apply()
        }
    }

    fun setGlassBlurIntensity(intensity: Float) {
        prefs.edit().putFloat("glass_blur_intensity", intensity).apply()
        glassBlurIntensity.value = intensity
    }

    fun setGlassTintIndex(index: Int) {
        prefs.edit()
            .putInt("glass_tint_index", index)
            .putBoolean("custom_theme_color_enabled", false)
            .apply()
        glassTintIndex.value = index
        customThemeColorEnabled.value = false
    }

    fun setCustomThemeColorEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("custom_theme_color_enabled", enabled).apply()
        customThemeColorEnabled.value = enabled
    }

    fun setCustomThemeColorArgb(argb: Int) {
        prefs.edit()
            .putInt("custom_theme_color_argb", argb)
            .putBoolean("custom_theme_color_enabled", true)
            .apply()
        customThemeColorArgb.value = argb
        customThemeColorEnabled.value = true
    }

    fun setSpecularIntensity(intensity: Float) {
        prefs.edit().putFloat("specular_intensity", intensity).apply()
        specularIntensity.value = intensity
    }

    fun setChromaticGlowEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("chromatic_glow_enabled", enabled).apply()
        chromaticGlowEnabled.value = enabled
    }

    fun setGrainOverlayEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("grain_overlay_enabled", enabled).apply()
        grainOverlayEnabled.value = enabled
    }

    fun updateSystemBlurStatus(supported: Boolean, enabled: Boolean) {
        isSystemBlurSupported.value = supported
        isSystemCrossWindowBlurEnabled.value = enabled
        if (systemBlurAutoSync.value && supported && enabled) {
            if (!isGlassActive.value) {
                setGlassMode(true)
            }
        }
    }

    fun setSystemBlurAutoSync(autoSync: Boolean) {
        prefs.edit().putBoolean("system_blur_auto_sync", autoSync).apply()
        systemBlurAutoSync.value = autoSync
        if (autoSync && isSystemBlurSupported.value && isSystemCrossWindowBlurEnabled.value) {
            setGlassMode(true)
        }
    }

    fun setZeroLagEngineActive(active: Boolean) {
        prefs.edit().putBoolean("zero_lag_engine_active", active).apply()
        zeroLagEngineActive.value = active
    }

    fun setPcModeActive(active: Boolean) {
        prefs.edit().putBoolean("pc_mode_active", active).apply()
        isPcModeActive.value = active
    }

    fun setIosModeActive(active: Boolean) {
        isIosModeActive.value = active
        if (active) {
            prefs.edit()
                .putBoolean("ios_mode_active", true)
                .putBoolean("kitsune_theme_active", false)
                .putBoolean("cyber_2070_theme_active", false)
                .putBoolean("nothing_theme_active", false)
                .putString("dark_mode_setting", "Dark Mode OFF")
                .putBoolean("use_dynamic_color", false)
                .putBoolean("unity_60fps_active", true)
                .putBoolean("cpu_gpu_turbo_mode", true)
                .putBoolean("zero_lag_engine_active", true)
                .putBoolean("smooth_ui_enabled", true)
                .putBoolean("glass_active", true)
                .putBoolean("smooth_2_active", true)
                .putFloat("animation_duration", 140f)
                .putBoolean("google_photos_animation_active", true)
                .putBoolean("android17_animation_active", true)
                .putString("animation_style", "Android 17 Spring")
                .apply()
            isKitsuneTheme.value = false
            is2070Theme.value = false
            isNothingTheme.value = false
            darkModeSetting.value = "Dark Mode OFF"
            useDynamicColor.value = false
            isUnity60FpsActive.value = true
            cpuGpuTurboMode.value = true
            zeroLagEngineActive.value = true
            smoothUiEnabled.value = true
            isGlassActive.value = true
            isSmooth2Active.value = true
            animationDuration.value = 140f
            isGooglePhotosAnimation.value = true
            isAndroid17Animation.value = true
            animationStyle.value = "Android 17 Spring"
        } else {
            prefs.edit().putBoolean("ios_mode_active", false).apply()
        }
    }

    fun setKitsuneTheme(active: Boolean) {
        isKitsuneTheme.value = active
        if (active) {
            prefs.edit()
                .putBoolean("kitsune_theme_active", true)
                .putBoolean("ios_mode_active", false)
                .putBoolean("cyber_2070_theme_active", false)
                .putBoolean("nothing_theme_active", false)
                .putBoolean("use_dynamic_color", false)
                .putBoolean("smooth_ui_enabled", true)
                .apply()
            isIosModeActive.value = false
            is2070Theme.value = false
            isNothingTheme.value = false
            useDynamicColor.value = false
            smoothUiEnabled.value = true
        } else {
            prefs.edit().putBoolean("kitsune_theme_active", false).apply()
        }
    }

    fun setNothingTheme(active: Boolean) {
        prefs.edit().putBoolean("nothing_theme_active", active).apply()
        isNothingTheme.value = active
        if (active) {
            prefs.edit().putBoolean("kitsune_theme_active", false).apply()
            isKitsuneTheme.value = false
        }
    }

    fun set2070Theme(active: Boolean) {
        prefs.edit().putBoolean("cyber_2070_theme_active", active).apply()
        is2070Theme.value = active
        if (active) {
            prefs.edit().putBoolean("kitsune_theme_active", false).apply()
            isKitsuneTheme.value = false
        }
    }

    fun setSmoothUiEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("smooth_ui_enabled", enabled).apply()
        smoothUiEnabled.value = enabled
    }

    fun setCpuGpuTurboMode(enabled: Boolean) {
        prefs.edit().putBoolean("cpu_gpu_turbo_mode", enabled).apply()
        cpuGpuTurboMode.value = enabled
        if (enabled) {
            setSmoothUiEnabled(true)
            setAnimationDuration(140f)
        }
    }

    fun setSoundboxAlertEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("soundbox_alert_enabled", enabled).apply()
        soundboxAlertEnabled.value = enabled
    }

    fun setScrollGearSoundEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("scroll_gear_sound_enabled", enabled).apply()
        scrollGearSoundEnabled.value = enabled
    }

    fun setIconifyStyle(style: String) {
        prefs.edit().putString("iconify_style", style).apply()
        iconifyStyle.value = style
    }

    fun setAvatarShape(shape: String) {
        prefs.edit().putString("avatar_shape", shape).apply()
        avatarShape.value = shape
    }

    fun setShowCustomerAvatars(enabled: Boolean) {
        prefs.edit().putBoolean("show_customer_avatars", enabled).apply()
        showCustomerAvatars.value = enabled
    }

    fun setShowCustomerBoxContainer(enabled: Boolean) {
        prefs.edit().putBoolean("show_customer_box_container", enabled).apply()
        showCustomerBoxContainer.value = enabled
    }

    fun setUnity60FpsActive(active: Boolean) {
        prefs.edit().putBoolean("unity_60fps_active", active).apply()
        isUnity60FpsActive.value = active
        if (active) {
            setZeroLagEngineActive(true)
            setCpuGpuTurboMode(true)
            setSmoothUiEnabled(true)
        }
    }

    fun setAndroid17Animation(enabled: Boolean) {
        prefs.edit().putBoolean("android17_animation_active", enabled).apply()
        isAndroid17Animation.value = enabled
        if (enabled) {
            setSmoothUiEnabled(true)
            setGooglePhotosAnimation(true)
            setCpuGpuTurboMode(true)
            setAnimationDuration(180f)
            setAnimationStyle("Android 17 Spring")
        }
    }

    fun setGooglePhotosAnimation(enabled: Boolean) {
        prefs.edit().putBoolean("google_photos_animation_active", enabled).apply()
        isGooglePhotosAnimation.value = enabled
    }

    fun setKitsuneModuleCoreActive(active: Boolean) {
        prefs.edit().putBoolean("kitsune_module_core_active", active).apply()
        kitsuneModuleCoreActive.value = active
    }

    fun setKitsuneModuleFramePacerActive(active: Boolean) {
        prefs.edit().putBoolean("kitsune_module_frame_pacer_active", active).apply()
        kitsuneModuleFramePacerActive.value = active
    }

    fun setKitsuneModuleSqliteCacheActive(active: Boolean) {
        prefs.edit().putBoolean("kitsune_module_sqlite_cache_active", active).apply()
        kitsuneModuleSqliteCacheActive.value = active
    }

    fun setChromeCompositor4xSmooth(enabled: Boolean) {
        prefs.edit().putBoolean("chrome_compositor_4x_smooth", enabled).apply()
        chromeCompositor4xSmooth.value = enabled
    }

    fun setKitsuneZygiskEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("kitsune_zygisk_enabled", enabled).apply()
        kitsuneZygiskEnabled.value = enabled
    }

    fun setKitsuneMagiskHideEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("kitsune_magiskhide_enabled", enabled).apply()
        kitsuneMagiskHideEnabled.value = enabled
    }

    fun setKitsuneSELinuxMode(mode: String) {
        prefs.edit().putString("kitsune_selinux_mode", mode).apply()
        kitsuneSELinuxMode.value = mode
    }

    fun setKitsuneZygoteWarmupActive(enabled: Boolean) {
        prefs.edit().putBoolean("kitsune_zygote_warmup_active", enabled).apply()
        kitsuneZygoteWarmupActive.value = enabled
    }

    fun setMass4xEngineActive(enabled: Boolean) {
        prefs.edit().putBoolean("mass_4x_engine_active", enabled).apply()
        mass4xEngineActive.value = enabled
    }

    fun setMass32xEngineActive(enabled: Boolean) {
        mass32xEngineActive.value = enabled
        if (enabled) {
            prefs.edit()
                .putBoolean("mass_32x_engine_active", true)
                .putBoolean("mass_4x_engine_active", true)
                .putBoolean("display_90hz_active", true)
                .putBoolean("touch_240hz_active", true)
                .putBoolean("unity_60fps_active", true)
                .putBoolean("zero_lag_engine_active", true)
                .putBoolean("cpu_gpu_turbo_mode", true)
                .putBoolean("smooth_ui_enabled", true)
                .apply()
            mass4xEngineActive.value = true
            display90HzActive.value = true
            touch240HzActive.value = true
            isUnity60FpsActive.value = true
            zeroLagEngineActive.value = true
            cpuGpuTurboMode.value = true
            smoothUiEnabled.value = true
        } else {
            prefs.edit().putBoolean("mass_32x_engine_active", false).apply()
        }
    }

    fun setAnimationsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("animations_enabled", enabled).apply()
        animationsEnabled.value = enabled
    }

    fun setAnimationSpeedScale(scale: Float) {
        val clamped = scale.coerceIn(0.4f, 2.0f)
        prefs.edit().putFloat("animation_speed_scale", clamped).apply()
        animationSpeedScale.value = clamped
    }

    fun setBookScrollAnimationEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("book_scroll_animation_enabled", enabled).apply()
        bookScrollAnimationEnabled.value = enabled
    }

    fun setElasticBounceEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("elastic_bounce_enabled", enabled).apply()
        elasticBounceEnabled.value = enabled
    }

    fun setButtonSpringEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("button_spring_enabled", enabled).apply()
        buttonSpringEnabled.value = enabled
    }

    fun setSmooth10000xEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("smooth_10000x_enabled", enabled).apply()
        smooth10000xEnabled.value = enabled
        if (enabled) {
            setMass32xEngineActive(true)
        }
    }

    fun setAutoSmsTemplate(template: String) {
        prefs.edit().putString(AutoSmsManager.KEY_TEMPLATE, template).apply()
        autoSmsTemplate.value = template
    }

    fun resetAutoSmsTemplate() {
        prefs.edit().putString(AutoSmsManager.KEY_TEMPLATE, AutoSmsManager.DEFAULT_TEMPLATE).apply()
        autoSmsTemplate.value = AutoSmsManager.DEFAULT_TEMPLATE
    }

    fun setAutoSmsOnlyDue(enabled: Boolean) {
        prefs.edit().putBoolean(AutoSmsManager.KEY_ONLY_DUE, enabled).apply()
        autoSmsOnlyDue.value = enabled
    }

    fun refreshAutoSmsStatus() {
        autoSmsLastSummary.value = AutoSmsManager.getLastSummary(context)
        autoSmsLogEntries.value = AutoSmsManager.getSendLog(context)
    }

    fun runDueAutoSmsNow(onComplete: (AutoSmsDispatchReport) -> Unit = {}) {
        if (autoSmsRunInProgress.value) return
        autoSmsRunInProgress.value = true
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val report = AutoSmsManager.dispatchDueReminders(context)
                autoSmsLastSummary.value = AutoSmsManager.getLastSummary(context)
                autoSmsLogEntries.value = AutoSmsManager.getSendLog(context)
                launch(Dispatchers.Main) {
                    onComplete(report)
                }
            } finally {
                autoSmsRunInProgress.value = false
            }
        }
    }

    fun setDisplay90HzActive(enabled: Boolean) {
        prefs.edit().putBoolean("display_90hz_active", enabled).apply()
        display90HzActive.value = enabled
    }

    fun setTouch240HzActive(enabled: Boolean) {
        prefs.edit().putBoolean("touch_240hz_active", enabled).apply()
        touch240HzActive.value = enabled
    }

    fun setScreenCraftLiquidGlassActive(enabled: Boolean) {
        prefs.edit().putBoolean("screencraft_liquid_glass_active", enabled).apply()
        screenCraftLiquidGlassActive.value = enabled
    }

    fun setScreenCraftBottomScrollBarActive(enabled: Boolean) {
        prefs.edit().putBoolean("screencraft_bottom_scrollbar_active", enabled).apply()
        screenCraftBottomScrollBarActive.value = enabled
    }

    fun flushKitsuneCacheAndBoost() {
        prefs.edit()
            .putBoolean("kitsune_module_core_active", true)
            .putBoolean("kitsune_module_frame_pacer_active", true)
            .putBoolean("kitsune_module_sqlite_cache_active", true)
            .putBoolean("chrome_compositor_4x_smooth", true)
            .putBoolean("kitsune_zygisk_enabled", true)
            .putBoolean("kitsune_magiskhide_enabled", true)
            .putBoolean("kitsune_zygote_warmup_active", true)
            .putBoolean("mass_4x_engine_active", true)
            .putBoolean("mass_32x_engine_active", true)
            .putBoolean("display_90hz_active", true)
            .putBoolean("touch_240hz_active", true)
            .putBoolean("screencraft_liquid_glass_active", true)
            .putBoolean("screencraft_bottom_scrollbar_active", true)
            .putBoolean("zero_lag_engine_active", true)
            .putBoolean("cpu_gpu_turbo_mode", true)
            .putBoolean("smooth_ui_enabled", true)
            .putFloat("animation_duration", 140f)
            .apply()
        kitsuneModuleCoreActive.value = true
        kitsuneModuleFramePacerActive.value = true
        kitsuneModuleSqliteCacheActive.value = true
        chromeCompositor4xSmooth.value = true
        kitsuneZygiskEnabled.value = true
        kitsuneMagiskHideEnabled.value = true
        kitsuneZygoteWarmupActive.value = true
        mass4xEngineActive.value = true
        mass32xEngineActive.value = true
        display90HzActive.value = true
        touch240HzActive.value = true
        screenCraftLiquidGlassActive.value = true
        screenCraftBottomScrollBarActive.value = true
        zeroLagEngineActive.value = true
        cpuGpuTurboMode.value = true
        smoothUiEnabled.value = true
        animationDuration.value = 140f
    }

    fun setAppResolution(resolution: String) {
        prefs.edit().putString("app_resolution", resolution).apply()
        appResolution.value = resolution
    }

    fun setDarkModeSetting(setting: String) {
        prefs.edit().putString("dark_mode_setting", setting).apply()
        darkModeSetting.value = setting
    }

    fun setShopName(name: String) {
        val clean = name.trim()
        val formatted = if (clean.isEmpty()) "OkKhata" else clean
        prefs.edit().putString("shop_name", formatted).apply()
        shopName.value = formatted
    }

    fun setSecurityPin(pin: String) {
        prefs.edit().putString("security_pin", pin).apply()
        securityPin.value = pin
        isLocked.value = false
    }

    fun removeSecurityPin() {
        prefs.edit().remove("security_pin").apply()
        securityPin.value = ""
        isLocked.value = false
    }

    fun setUpiId(newUpi: String) {
        val clean = newUpi.trim()
        val formatted = if (clean.isEmpty()) "pay@okkhata" else clean
        prefs.edit().putString("upi_id", formatted).apply()
        upiId.value = formatted
    }

    fun lockApp() {
        if (securityPin.value.isNotEmpty()) {
            isLocked.value = true
        }
    }

    fun unlockApp() {
        isLocked.value = false
    }

    val searchQuery = MutableStateFlow("")
    @OptIn(FlowPreview::class)
    private val debouncedSearchQuery = searchQuery
        .debounce { query -> if (query.isEmpty()) 0L else 24L }
        .distinctUntilChanged()
    val selectedFilter = MutableStateFlow(KhataFilter.ALL)
    val isSortedByAmount = MutableStateFlow(true) // defaults to true for high-to-low amount sorting

    // Google Cloud Sync operation states
    val isBackingUp = MutableStateFlow(false)
    val isRestoring = MutableStateFlow(false)
    val backupSuccessEvent = MutableStateFlow<String?>(null)
    val googleDriveAccountEmail = MutableStateFlow(googleDriveBackupManager.getSignedInEmail())
    val googleDriveBackups = MutableStateFlow<List<GoogleDriveBackupFile>>(emptyList())
    val isGoogleDriveBusy = MutableStateFlow(false)

    fun setGoogleDriveAccount(email: String) {
        googleDriveBackupManager.setSignedInEmail(email)
        googleDriveAccountEmail.value = email
    }

    fun clearGoogleDriveAccount() {
        googleDriveBackupManager.clearSignedInEmail()
        googleDriveAccountEmail.value = null
        googleDriveBackups.value = emptyList()
    }

    fun uploadGoogleDriveBackup(onComplete: (String) -> Unit = {}) {
        if (isGoogleDriveBusy.value) return
        viewModelScope.launch {
            isGoogleDriveBusy.value = true
            try {
                googleDriveBackupManager.uploadCurrentLedger()
                try {
                    googleDriveBackups.value = googleDriveBackupManager.listBackups()
                } catch (historyError: Exception) {
                    android.util.Log.w("GoogleDriveBackup", "Backup uploaded, but backup history could not be refreshed.", historyError)
                }
                onComplete("Ledger backup uploaded to Google Drive.")
            } catch (e: Exception) {
                onComplete("Drive backup failed: ${e.message ?: "Please try again."}")
            } finally {
                isGoogleDriveBusy.value = false
            }
        }
    }

    fun refreshGoogleDriveBackups(onComplete: (String?) -> Unit = {}) {
        if (isGoogleDriveBusy.value || googleDriveAccountEmail.value == null) return
        viewModelScope.launch {
            isGoogleDriveBusy.value = true
            try {
                googleDriveBackups.value = googleDriveBackupManager.listBackups()
                onComplete(null)
            } catch (e: Exception) {
                onComplete("Could not load Drive backups: ${e.message ?: "Please try again."}")
            } finally {
                isGoogleDriveBusy.value = false
            }
        }
    }

    fun restoreGoogleDriveBackup(fileId: String, onComplete: (String) -> Unit = {}) {
        if (isGoogleDriveBusy.value) return
        viewModelScope.launch {
            isGoogleDriveBusy.value = true
            try {
                val safetyCopy = googleDriveBackupManager.restoreBackup(fileId)
                onComplete("Restore complete. Previous ledger saved at ${safetyCopy.name}.")
            } catch (e: Exception) {
                onComplete("Drive restore failed: ${e.message ?: "Please try again."}")
            } finally {
                isGoogleDriveBusy.value = false
            }
        }
    }

    // Gemini Insights response tracking
    val aiInsightsText = MutableStateFlow<String?>(null)
    val isGeneratingInsights = MutableStateFlow(false)

    // Fetch dynamic AI insight summary using fallback/default profile
    fun loadGoogleCloudAiInsights() {
        viewModelScope.launch {
            try {
                isGeneratingInsights.value = true
                val customersList = repository.allCustomers.first()
                val transactionsList = repository.allTransactions.first()
                val activeEmail = "raushangaming256@gmail.com"
                val response = com.example.data.GeminiCloudService.getBusinessInsights(customersList, transactionsList, activeEmail)
                aiInsightsText.value = response
            } catch (e: Exception) {
                aiInsightsText.value = "Unable to load insights: ${e.message}"
            } finally {
                isGeneratingInsights.value = false
            }
        }
    }

    // Dynamic recovery text prompt generator
    fun generateAiRecoveryMessage(customerName: String, amount: Double, phone: String, onComplete: (String) -> Unit) {
        viewModelScope.launch {
            val script = com.example.data.GeminiCloudService.generatePoliteReminder(
                customerName = customerName,
                amount = amount,
                phone = phone,
                shopName = shopName.value,
                upiId = upiId.value
            )
            onComplete(script)
        }
    }

    // Local ZIP Backup & Share triggers
    fun triggerLocalZipBackupAndShare(activityContext: android.content.Context, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            isBackingUp.value = true
            val success = backupManager.exportAndShareBackupZip(activityContext)
            isBackingUp.value = false
            if (success) {
                backupSuccessEvent.value = "Aapka sara ledger data ZIP file me compressed ho gaya h aur share ke liye ready h!"
            }
            onComplete(success)
        }
    }

    fun triggerLocalZipBackupAndDownload(activityContext: android.content.Context, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            isBackingUp.value = true
            val success = backupManager.exportAndSaveBackupToDownloads(activityContext)
            isBackingUp.value = false
            if (success) {
                backupSuccessEvent.value = "Aapka sara ledger data ZIP file me compressed ho gaya h aur Downloads folder me save ho gaya h!"
            }
            onComplete(success)
        }
    }

    fun triggerLocalZipRestore(uri: android.net.Uri, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            isRestoring.value = true
            val success = backupManager.restoreFromBackupZipUri(uri)
            isRestoring.value = false
            onComplete(success)
        }
    }

    private suspend fun <T> StateFlow<T>.firstOrNull(): T? {
        return this.value
    }

    private data class LedgerAggregates(
        val balanceMap: Map<Int, Double>,
        val lastTxMap: Map<Int, Long>,
        val summary: KhataSummary
    )

    private val liveCustomersFlow = combine(
        repository.allCustomers.map { list ->
            hasRoomCustomersEmitted.value = true
            list
        },
        cachedLedgerSnapshot
    ) { live, cache ->
        if (live.isNotEmpty() || hasRoomCustomersEmitted.value) live
        else cache?.customers ?: emptyList()
    }

    private val liveAggregatesRawFlow = combine(
        repository.customerLedgerAggregates,
        cachedLedgerSnapshot,
        hasRoomCustomersEmitted
    ) { live, cache, roomReady ->
        if (roomReady) live
        else cache?.aggregates ?: live
    }

    private val ledgerAggregatesFlow = combine(
        liveCustomersFlow,
        liveAggregatesRawFlow
    ) { customers, aggregatesList ->
        val cap = customers.size.coerceAtLeast(16)
        val balanceMap = HashMap<Int, Double>(cap)
        val lastTxMap = HashMap<Int, Long>(cap)
        for (i in 0 until aggregatesList.size) {
            val row = aggregatesList[i]
            balanceMap[row.customerId] = row.netBalance
            lastTxMap[row.customerId] = row.lastTxTime
        }

        var totalDue = 0.0
        var totalAdvance = 0.0
        var dueCount = 0
        var advCount = 0

        for (i in 0 until customers.size) {
            val netBalance = balanceMap[customers[i].id] ?: 0.0
            if (netBalance > 0) {
                totalDue += netBalance
                dueCount++
            } else if (netBalance < 0) {
                totalAdvance += kotlin.math.abs(netBalance)
                advCount++
            }
        }

        LedgerAggregates(
            balanceMap = balanceMap,
            lastTxMap = lastTxMap,
            summary = KhataSummary(totalDue, totalAdvance, dueCount, advCount)
        )
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = LedgerAggregates(emptyMap(), emptyMap(), KhataSummary())
    )

    @OptIn(FlowPreview::class)
    private val debouncedLedgerCacheRefresh = combine(
        liveCustomersFlow,
        ledgerAggregatesFlow
    ) { customers, aggregates ->
        if (hasRoomCustomersEmitted.value && customers.isNotEmpty()) {
            Pair(customers, aggregates)
        } else if (hasRoomCustomersEmitted.value) {
            null
        } else {
            null
        }
    }
        .debounce(750L)
        .distinctUntilChanged()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            debouncedLedgerCacheRefresh.collect { payload ->
                if (payload == null) {
                    if (hasRoomCustomersEmitted.value) FastLedgerCache.clear(context)
                } else {
                    val (customers, aggregates) = payload
                    FastLedgerCache.saveSnapshot(
                        context,
                        customers,
                        aggregates.balanceMap,
                        aggregates.lastTxMap
                    )
                }
            }
        }
    }

    // Financial business summary for header component
    val khataSummary: StateFlow<KhataSummary> = ledgerAggregatesFlow
        .map { it.summary }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = KhataSummary()
        )

    // Master list of all customers, sorted and filtered with zero UI-thread overhead
    val customerUiModels: StateFlow<List<CustomerUiModel>> = combine(
        liveCustomersFlow,
        ledgerAggregatesFlow,
        debouncedSearchQuery,
        selectedFilter,
        isSortedByAmount
    ) { customers, aggregates, query, filter, sortByAmt ->
        val balanceMap = aggregates.balanceMap
        val lastTxMap = aggregates.lastTxMap
        val cleanQuery = query.trim()
        val hasQuery = cleanQuery.isNotEmpty()

        val resultList = ArrayList<CustomerUiModel>(customers.size)
        for (customer in customers) {
            val netBalance = balanceMap[customer.id] ?: 0.0

            val matchesFilter = when (filter) {
                KhataFilter.ALL -> true
                KhataFilter.DUE -> netBalance > 0
                KhataFilter.ADVANCE -> netBalance < 0
            }
            if (!matchesFilter) continue

            if (hasQuery) {
                val matchesQuery = customer.name.contains(cleanQuery, ignoreCase = true) ||
                        customer.phone.contains(cleanQuery, ignoreCase = true) ||
                        customer.secondaryPhone.contains(cleanQuery, ignoreCase = true) ||
                        customer.address.contains(cleanQuery, ignoreCase = true)
                if (!matchesQuery) continue
            }

            val absVal = kotlin.math.abs(netBalance)
            val formattedAmt = fastFormatAmount(absVal)
            val colorIdx = (customer.name.hashCode() and 0x7FFFFFFF) % QuickAvatarColors.size
            val avatarHex = QuickAvatarColors[colorIdx]
            val initial = if (customer.name.isNotEmpty()) customer.name[0].uppercaseChar().toString() else "?"
            val phoneDisp = if (customer.phone.isNotEmpty()) customer.phone else if (customer.address.isNotEmpty()) customer.address else "Active Ledger"

            resultList.add(
                CustomerUiModel(
                    customer = customer,
                    netBalance = netBalance,
                    formattedBalance = formattedAmt,
                    initialChar = initial,
                    avatarColorHex = avatarHex,
                    phoneDisplay = phoneDisp,
                    lastTransactionTime = lastTxMap[customer.id],
                    avatarColor = PrecomputedAvatarColors[colorIdx],
                    avatarBgColor = PrecomputedAvatarBgColors[colorIdx],
                    avatarBorderColor = PrecomputedAvatarBorderColors[colorIdx]
                )
            )
        }

        if (sortByAmt) {
            resultList.sortByDescending { kotlin.math.abs(it.netBalance) }
        } else {
            resultList.sortByDescending { it.lastTransactionTime ?: it.customer.createdAt }
        }
        resultList
    }
    .flowOn(Dispatchers.Default)
    .stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList()
    )

    // Active customer tracking
    private val _selectedCustomerId = MutableStateFlow<Int?>(null)
    val selectedCustomerId: StateFlow<Int?> = _selectedCustomerId

    fun getCachedCustomerUiModel(customerId: Int): CustomerUiModel? {
        val list = customerUiModels.value
        for (i in 0 until list.size) {
            if (list[i].customer.id == customerId) return list[i]
        }
        return null
    }

    private val _activeTransactionsLimit = MutableStateFlow(120)

    fun loadMoreTransactions() {
        _activeTransactionsLimit.value = (_activeTransactionsLimit.value + 150).coerceAtMost(5000)
    }

    fun selectCustomer(id: Int?) {
        if (_selectedCustomerId.value != id) {
            _activeTransactionsLimit.value = 120
        }
        _selectedCustomerId.value = id
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeCustomerTotalTxCount: StateFlow<Int> = _selectedCustomerId
        .flatMapLatest { id ->
            if (id == null) flowOf(0) else repository.getAllCustomerTransactionsCount(id)
        }
        .flowOn(Dispatchers.IO)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 0
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeTransactionsList: StateFlow<List<TransactionEntity>> = combine(
        _selectedCustomerId,
        _activeTransactionsLimit
    ) { id, limit -> id to limit }
        .distinctUntilChanged()
        .flatMapLatest { (id, limit) ->
            if (id == null) {
                flowOf(emptyList())
            } else {
                // Paginated query via composite index; reverse in O(N) for chat order (instant even with 50k+ rows)
                repository.getRecentTransactionsForCustomer(id, limit).map { it.asReversed() }
            }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeCustomerUiModel: StateFlow<CustomerUiModel?> = _selectedCustomerId
        .flatMapLatest { id ->
            if (id == null) {
                flowOf(null)
            } else {
                combine(
                    repository.getCustomerByIdFlow(id),
                    repository.getCustomerLedgerAggregate(id)
                ) { customer, aggregate ->
                    if (customer == null) return@combine null
                    val netBalance = aggregate?.netBalance ?: 0.0
                    val lastTxTime = aggregate?.lastTxTime
                    val absVal = kotlin.math.abs(netBalance)
                    val formattedAmt = fastFormatAmount(absVal)
                    val colorIdx = (customer.name.hashCode() and 0x7FFFFFFF) % QuickAvatarColors.size
                    val avatarHex = QuickAvatarColors[colorIdx]
                    val initial = if (customer.name.isNotEmpty()) customer.name[0].uppercaseChar().toString() else "?"
                    val phoneDisp = if (customer.phone.isNotEmpty()) customer.phone else if (customer.address.isNotEmpty()) customer.address else "Active Ledger"

                    CustomerUiModel(
                        customer = customer,
                        netBalance = netBalance,
                        formattedBalance = formattedAmt,
                        initialChar = initial,
                        avatarColorHex = avatarHex,
                        phoneDisplay = phoneDisp,
                        lastTransactionTime = lastTxTime,
                        avatarColor = PrecomputedAvatarColors[colorIdx],
                        avatarBgColor = PrecomputedAvatarBgColors[colorIdx],
                        avatarBorderColor = PrecomputedAvatarBorderColors[colorIdx]
                    )
                }
            }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    // Pre-computed, background-thread isolated transaction groups (Zero UI thread lag during chat scroll)
    val activeGroupedTransactions: StateFlow<List<TransactionGroup>> = activeTransactionsList
        .map { transactions ->
            if (transactions.isEmpty()) return@map emptyList()
            val tz = TimeZone.getDefault()
            val now = System.currentTimeMillis()
            val todayDayKey = (now + tz.getOffset(now)) / 86_400_000L
            val groupsMap = LinkedHashMap<String, MutableList<TransactionEntity>>()
            for (tx in transactions) {
                val header = fastGetChatDateHeader(tx.timestamp, todayDayKey, tz)
                groupsMap.getOrPut(header) { ArrayList() }.add(tx)
            }
            groupsMap.map { (header, txList) -> TransactionGroup(header, txList) }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Business actions
    fun addCustomer(name: String, phone: String, onComplete: (Int) -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            val cleanName = name.trim()
            val cleanPhone = phone.trim()
            if (cleanName.isNotEmpty()) {
                val newId = repository.insertCustomer(CustomerEntity(name = cleanName, phone = cleanPhone))
                launch(Dispatchers.Main) {
                    onComplete(newId.toInt())
                }
                scheduleDebouncedBackup()
            }
        }
    }

    fun updateCustomerProfile(
        id: Int,
        name: String,
        phone: String,
        address: String,
        secondaryPhone: String,
        photoUri: String?,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val customer = repository.getCustomerById(id)
            if (customer != null) {
                val updated = customer.copy(
                    name = name.trim(),
                    phone = phone.trim(),
                    address = address.trim(),
                    secondaryPhone = secondaryPhone.trim(),
                    photoUri = photoUri
                )
                repository.insertCustomer(updated)
                launch(Dispatchers.Main) {
                    onComplete(true)
                }
                scheduleDebouncedBackup()
            } else {
                launch(Dispatchers.Main) {
                    onComplete(false)
                }
            }
        }
    }

    fun updateCustomerAutoSms(
        customerId: Int,
        enabled: Boolean,
        frequency: String,
        time: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val customer = repository.getCustomerById(customerId)
            if (customer != null) {
                val updated = customer.copy(
                    autoSmsEnabled = enabled,
                    autoSmsFrequency = frequency,
                    autoSmsTime = time
                )
                repository.insertCustomer(updated)
                if (enabled) {
                    AutoSmsManager.schedulePeriodicWork(context)
                }
                launch(Dispatchers.Main) {
                    onComplete(true)
                }
                scheduleDebouncedBackup()
            } else {
                launch(Dispatchers.Main) {
                    onComplete(false)
                }
            }
        }
    }

    fun deleteCustomer(id: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteCustomer(id)
            if (_selectedCustomerId.value == id) {
                _selectedCustomerId.value = null
            }
            scheduleDebouncedBackup()
        }
    }

    val lastAddedTransactionEvent = MutableStateFlow<TransactionEntity?>(null)

    fun addTransaction(customerId: Int, amount: Double, isCredit: Boolean, remarks: String) {
        viewModelScope.launch(Dispatchers.IO) {
            if (amount > 0) {
                val tx = TransactionEntity(
                    customerId = customerId,
                    amount = amount,
                    isCredit = isCredit,
                    remarks = remarks.trim(),
                    timestamp = System.currentTimeMillis()
                )
                repository.insertTransaction(tx)

                // Trigger Soundbox alert
                lastAddedTransactionEvent.value = tx

                // Debounced background auto-backup (zero SQLite lock / disk contention)
                scheduleDebouncedBackup()
            }
        }
    }

    fun updateTransaction(
        id: Int,
        newAmount: Double,
        newIsCredit: Boolean,
        newRemarks: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val existing = repository.getTransactionById(id)
            if (existing != null && newAmount > 0) {
                val updated = existing.copy(
                    amount = newAmount,
                    isCredit = newIsCredit,
                    remarks = newRemarks.trim(),
                    isEdited = true,
                    editedAt = System.currentTimeMillis(),
                    originalAmount = existing.originalAmount ?: existing.amount
                )
                repository.insertTransaction(updated)
                launch(Dispatchers.Main) { onComplete(true) }
                scheduleDebouncedBackup()
            } else {
                launch(Dispatchers.Main) { onComplete(false) }
            }
        }
    }

    fun softDeleteTransaction(id: Int, onComplete: () -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            val existing = repository.getTransactionById(id)
            if (existing != null) {
                val updated = existing.copy(
                    isDeleted = true,
                    deletedAt = System.currentTimeMillis()
                )
                repository.insertTransaction(updated)
                launch(Dispatchers.Main) { onComplete() }
                scheduleDebouncedBackup()
            }
        }
    }

    fun restoreTransaction(id: Int, onComplete: () -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            val existing = repository.getTransactionById(id)
            if (existing != null) {
                val updated = existing.copy(
                    isDeleted = false,
                    deletedAt = null
                )
                repository.insertTransaction(updated)
                launch(Dispatchers.Main) { onComplete() }
                scheduleDebouncedBackup()
            }
        }
    }

    fun deleteTransaction(id: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteTransaction(id)
            scheduleDebouncedBackup()
        }
    }

    fun clearCustomerHistory(customerId: Int, onComplete: () -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.clearCustomerHistory(customerId)
            launch(Dispatchers.Main) {
                onComplete()
            }
        }
    }

    fun clearAllKhataAndProfileData(resetProfile: Boolean = true, onComplete: () -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteAllData()
            _selectedCustomerId.value = null
            searchQuery.value = ""
            selectedFilter.value = KhataFilter.ALL
            if (resetProfile) {
                prefs.edit()
                    .remove("shopkeeper_photo_path")
                    .remove("shop_name")
                    .remove("upi_id")
                    .remove("upiId")
                    .apply()
                shopkeeperPhotoPath.value = ""
                shopName.value = "OkKhata"
                upiId.value = "pay@okkhata"
            }
            launch(Dispatchers.Main) {
                onComplete()
            }
        }
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun updateFilter(filter: KhataFilter) {
        selectedFilter.value = filter
    }

    // Online Update Actions
    fun checkForAppUpdates(isRemote: Boolean = false) {
        viewModelScope.launch {
            if (isRemote) {
                appUpdateManager.checkForUpdatesRemote()
            } else {
                appUpdateManager.evaluateCurrentConfig()
            }
        }
    }

    fun saveUpdateConfig(
        serverJsonUrl: String,
        targetVersionName: String,
        targetVersionCode: Int,
        targetApkUrl: String,
        changelog: String,
        sizeMb: Double
    ) {
        appUpdateManager.saveCustomUpdateConfig(
            serverJsonUrl = serverJsonUrl,
            targetVersionName = targetVersionName,
            targetVersionCode = targetVersionCode,
            targetApkUrl = targetApkUrl,
            changelog = changelog,
            sizeMb = sizeMb
        )
    }

    fun startFastApkDownload(apkUrl: String = "", versionName: String = "") {
        viewModelScope.launch {
            val finalUrl = if (apkUrl.isNotBlank()) apkUrl else appUpdateManager.getTargetApkUrl()
            val finalVersion = if (versionName.isNotBlank()) versionName else appUpdateManager.getTargetVersionName()
            appUpdateManager.startFastApkDownload(finalUrl, finalVersion)
        }
    }

    val appApkBackupInfo = appUpdateManager.appApkBackupInfo
    val isBackingUpApk = appUpdateManager.isBackingUpApk

    fun createPureAppApkBackup(onResult: ((Boolean, String) -> Unit)? = null) {
        viewModelScope.launch {
            val result = appUpdateManager.createPureAppApkBackup()
            result.onSuccess { info ->
                onResult?.invoke(true, "ऐप APK बैकअप Download/OkKhata_Backup में सेव हो गया! (${String.format(java.util.Locale.US, "%.1f", info.sizeMb)} MB)")
            }.onFailure { err ->
                onResult?.invoke(false, err.localizedMessage ?: "बैकअप असफल रहा")
            }
        }
    }

    fun shareApk(context: android.content.Context, apkFile: java.io.File) {
        appUpdateManager.shareApk(context, apkFile)
    }

    fun installDownloadedApk(context: android.content.Context, apkFile: java.io.File) {
        appUpdateManager.installApk(context, apkFile)
    }

    fun openDownloadsFolder(context: android.content.Context) {
        appUpdateManager.openDownloadsFolder(context)
    }

    fun downloadViaSystemManager(context: android.content.Context, apkUrl: String, versionName: String) {
        appUpdateManager.downloadViaSystemManager(context, apkUrl, versionName)
    }

    fun resetUpdateStatus() {
        appUpdateManager.resetStatus()
    }

    fun clearOldUpdateCache(onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            appUpdateManager.clearAllOldUpdateCacheAndReset(onResult)
        }
    }

    fun deletePreviousSharedBackup(onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val result = backupManager.deletePreviousSharedBackup()
            onResult(result.first, result.second)
        }
    }
}
