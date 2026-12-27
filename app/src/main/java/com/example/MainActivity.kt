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
        pcPowerActive = viewModel.isPcModeActive.value
        maxRefreshPreferred = pcPowerActive || viewModel.mass32xEngineActive.value
        applyHighRefreshRate(
            preferMaxRefreshRate = maxRefreshPreferred,
            isPcPowerMode = pcPowerActive
        )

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
        if (hasFocus && (
                !highRefreshRateApplied ||
                    maxRefreshPreferred != lastAppliedMaxRefresh ||
                    pcPowerActive != lastAppliedPcPower
            )
        ) {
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

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            window.setPreferMinimalPostProcessing(isPcPowerMode)
        }

        val targetMode = if (preferMaxRefreshRate) {
            val modes = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                display?.supportedModes
            } else if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                @Suppress("DEPRECATION")
                window.windowManager.defaultDisplay.supportedModes
            } else {
                null
            }
            modes?.maxByOrNull { it.refreshRate }
        } else {
            null
        }

        window.attributes = window.attributes.apply {
            preferredDisplayModeId = targetMode?.modeId ?: 0
            preferredRefreshRate = targetMode?.refreshRate ?: 0f
        }

        highRefreshRateApplied = true
        lastAppliedMaxRefresh = preferMaxRefreshRate
        lastAppliedPcPower = isPcPowerMode
    }
}

