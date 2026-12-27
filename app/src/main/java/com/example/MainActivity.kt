package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.launch
import com.example.data.KhataDatabase
import com.example.data.KhataRepository
import com.example.ui.components.OkKhataApp
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.KhataViewModel

class MainActivity : ComponentActivity() {

    private var highRefreshRateApplied = false
    private var lastAppliedMaxRefresh = false
    private var lastAppliedPcPower = false
    @Volatile
    private var pcPowerActive = false
    @Volatile
    private var maxRefreshPreferred = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Enable hardware acceleration and high refresh rate (90Hz / 120Hz) for zero-lag smooth scrolling
        applyHighRefreshRate()

        val database = KhataDatabase.getDatabase(applicationContext)
        val repository = KhataRepository(database.khataDao())
        val backupManager = com.example.data.CloudBackupManager(applicationContext, repository)

        val viewModel = ViewModelProvider(this, object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return KhataViewModel(repository, backupManager, applicationContext) as T
            }
        })[KhataViewModel::class.java]

        // APatch-style System Blur detection & real-time sync with Android 12+ WindowManager
        setupSystemBlurSupport(viewModel)

        setContent {
            val isIosTheme by viewModel.isIosModeActive.collectAsStateWithLifecycle()
            val isKitsuneTheme by viewModel.isKitsuneTheme.collectAsStateWithLifecycle()
            val isNothingTheme by viewModel.isNothingTheme.collectAsStateWithLifecycle()
            val is2070Theme by viewModel.is2070Theme.collectAsStateWithLifecycle()
            val customColorEnabled by viewModel.customThemeColorEnabled.collectAsStateWithLifecycle()
            val customColorArgb by viewModel.customThemeColorArgb.collectAsStateWithLifecycle()
            val useDynamicColor by viewModel.useDynamicColor.collectAsStateWithLifecycle()
            val selectedFont by viewModel.selectedFont.collectAsStateWithLifecycle()
            val customFontPath by viewModel.customFontPath.collectAsStateWithLifecycle()
            val darkModeSetting by viewModel.darkModeSetting.collectAsStateWithLifecycle()
            val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
            val isDarkTheme = when (darkModeSetting) {
                "Dark Mode ON" -> true
                "Dark Mode OFF" -> false
                else -> systemDark
            }

            val isPcModeActive by viewModel.isPcModeActive.collectAsStateWithLifecycle()
            val isMass32xActive by viewModel.mass32xEngineActive.collectAsStateWithLifecycle()
            androidx.compose.runtime.LaunchedEffect(isPcModeActive, isMass32xActive) {
                pcPowerActive = isPcModeActive
                maxRefreshPreferred = isPcModeActive || isMass32xActive
                if (maxRefreshPreferred != lastAppliedMaxRefresh || pcPowerActive != lastAppliedPcPower) {
                    highRefreshRateApplied = false
                    applyHighRefreshRate(
                        preferMaxRefreshRate = maxRefreshPreferred,
                        isPcPowerMode = pcPowerActive
                    )
                }
            }

            MyApplicationTheme(
                iosTheme = isIosTheme,
                kitsuneTheme = isKitsuneTheme,
                nothingTheme = isNothingTheme,
                cyber2070Theme = is2070Theme,
                customColorEnabled = customColorEnabled,
                customColorArgb = customColorArgb,
                selectedFont = selectedFont,
                customFontPath = customFontPath,
                darkTheme = isDarkTheme,
                dynamicColor = useDynamicColor
            ) {
                OkKhataApp(viewModel = viewModel)
            }
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        applyHighRefreshRate(
            preferMaxRefreshRate = maxRefreshPreferred,
            isPcPowerMode = pcPowerActive
        )
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && (!highRefreshRateApplied || maxRefreshPreferred != lastAppliedMaxRefresh)) {
            applyHighRefreshRate(
                preferMaxRefreshRate = maxRefreshPreferred,
                isPcPowerMode = pcPowerActive
            )
        }
    }

    private fun setupSystemBlurSupport(viewModel: KhataViewModel) {
        // Fast, zero-lag blur detection without blocking SurfaceFlinger window compositor
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            val isCrossWindowBlur = try { windowManager.isCrossWindowBlurEnabled } catch (_: Throwable) { true }
            viewModel.updateSystemBlurStatus(supported = true, enabled = isCrossWindowBlur)
        } else {
            viewModel.updateSystemBlurStatus(supported = false, enabled = true)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
    }

    private fun applyHighRefreshRate(
        preferMaxRefreshRate: Boolean = false,
        isPcPowerMode: Boolean = false
    ) {
        if (highRefreshRateApplied && preferMaxRefreshRate == lastAppliedMaxRefresh && isPcPowerMode == lastAppliedPcPower) return
        try {
            window.setFlags(
                android.view.WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                android.view.WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
            )

            // Priority UI thread scheduling (without sustained mode throttling which lowers peak CPU/GPU clocks)
            try {
                android.os.Process.setThreadPriority(
                    if (isPcPowerMode) android.os.Process.THREAD_PRIORITY_URGENT_DISPLAY
                    else android.os.Process.THREAD_PRIORITY_DISPLAY
                )
            } catch (_: Throwable) { }

            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
                try {
                    window.setSustainedPerformanceMode(false)
                } catch (_: Throwable) { }
            }

            // Ultra-low latency touch & direct hardware rendering pipeline
            window.decorView.isHovered = false
            window.decorView.setLayerType(android.view.View.LAYER_TYPE_NONE, null)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                window.colorMode = android.content.pm.ActivityInfo.COLOR_MODE_DEFAULT
            }
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = false
                window.isStatusBarContrastEnforced = false
            }

            // 🚀 90Hz / 120Hz+ Max Display Refresh Rate Engine
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                val displayObj = try { display } catch (_: Exception) { null }
                val modes = displayObj?.supportedModes
                val targetMode = if (preferMaxRefreshRate) {
                    modes?.maxWithOrNull(
                        compareBy({ it.refreshRate }, { it.physicalWidth * it.physicalHeight })
                    )
                } else {
                    modes?.filter { it.refreshRate in 88f..95f }?.firstOrNull()
                        ?: modes?.filter { it.refreshRate >= 89f }?.minByOrNull { it.refreshRate }
                        ?: modes?.maxByOrNull { it.refreshRate }
                }
                if (targetMode != null) {
                    window.attributes = window.attributes.apply {
                        preferredDisplayModeId = targetMode.modeId
                        preferredRefreshRate = targetMode.refreshRate
                    }
                }
            } else if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                @Suppress("DEPRECATION")
                val modes = window.windowManager.defaultDisplay.supportedModes
                val targetMode = if (preferMaxRefreshRate) {
                    modes?.maxWithOrNull(
                        compareBy({ it.refreshRate }, { it.physicalWidth * it.physicalHeight })
                    )
                } else {
                    modes?.filter { it.refreshRate in 88f..95f }?.firstOrNull()
                        ?: modes?.filter { it.refreshRate >= 89f }?.minByOrNull { it.refreshRate }
                        ?: modes?.maxByOrNull { it.refreshRate }
                }
                if (targetMode != null) {
                    window.attributes = window.attributes.apply {
                        preferredDisplayModeId = targetMode.modeId
                        preferredRefreshRate = targetMode.refreshRate
                    }
                } else {
                    window.attributes = window.attributes.apply {
                        preferredRefreshRate = if (preferMaxRefreshRate) 120f else 90f
                    }
                }
            }
            highRefreshRateApplied = true
            lastAppliedMaxRefresh = preferMaxRefreshRate
            lastAppliedPcPower = isPcPowerMode
        } catch (_: Exception) { }
    }
}

