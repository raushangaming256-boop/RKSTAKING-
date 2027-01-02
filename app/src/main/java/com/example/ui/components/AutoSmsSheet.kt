package com.example.ui.components

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CustomerEntity
import com.example.sms.AutoSmsLogEntry
import com.example.sms.AutoSmsManager
import com.example.sms.SmsSendResult
import com.example.ui.theme.OkGreenDark
import com.example.ui.theme.OkGreenLight
import com.example.ui.theme.OkGreenPrimary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutoSmsBottomSheet(
    customer: CustomerEntity,
    netBalance: Double,
    shopName: String,
    upiId: String,
    globalTemplate: String,
    onlyDueEnabled: Boolean,
    animationsEnabled: Boolean,
    buttonSpringEnabled: Boolean,
    animationSpeedScale: Float,
    onSaveSchedule: (Boolean, String, String) -> Unit,
    onSmsSent: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val springActive = animationsEnabled && buttonSpringEnabled

    var isEnabled by remember { mutableStateOf(customer.autoSmsEnabled) }
    var selectedFrequency by remember {
        mutableStateOf(if (customer.autoSmsFrequency.isNotBlank()) customer.autoSmsFrequency else "Daily")
    }
    val quickTimes = remember {
        listOf("08:00 AM", "09:00 AM", "10:00 AM", "12:00 PM", "02:00 PM", "05:00 PM", "07:00 PM", "08:00 PM")
    }
    val initialTime = if (customer.autoSmsTime.isNotBlank()) customer.autoSmsTime else "10:00 AM"
    var selectedTime by remember { mutableStateOf(initialTime) }
    var isCustomTime by remember { mutableStateOf(initialTime !in quickTimes) }
    var customTimeInput by remember { mutableStateOf(if (initialTime !in quickTimes) initialTime else "") }

    var hasSmsPermission by remember { mutableStateOf(AutoSmsManager.hasSendSmsPermission(context)) }
    var pendingAction by remember { mutableStateOf<String?>(null) }

    val previewMessage = remember(globalTemplate, customer.name, netBalance, shopName, upiId) {
        AutoSmsManager.renderTemplate(
            template = globalTemplate,
            customerName = customer.name,
            netBalance = netBalance,
            shopName = shopName,
            upiId = upiId
        )
    }

    fun executeDirectTestSend() {
        when (val result = AutoSmsManager.sendDirectSms(context, customer.phone, previewMessage)) {
            is SmsSendResult.Sent -> {
                AutoSmsManager.recordSingleSendAndNotify(
                    context = context,
                    customerName = customer.name,
                    phone = customer.phone,
                    amount = netBalance,
                    status = "Sent"
                )
                onSmsSent()
                Toast.makeText(
                    context,
                    "${customer.name} ko ${AutoSmsManager.formatInr(netBalance)} ka SMS bhej diya gaya! ✅",
                    Toast.LENGTH_SHORT
                ).show()
            }
            is SmsSendResult.PermissionMissing -> {
                Toast.makeText(context, "Permission nahi mili — SMS app khol raha hu", Toast.LENGTH_SHORT).show()
                AutoSmsManager.openSmsComposerFallback(context, customer.phone, previewMessage)
            }
            is SmsSendResult.InvalidPhone -> {
                Toast.makeText(context, "Valid mobile number nahi hai", Toast.LENGTH_SHORT).show()
            }
            is SmsSendResult.Failed -> {
                AutoSmsManager.recordSingleSendAndNotify(
                    context = context,
                    customerName = customer.name,
                    phone = customer.phone,
                    amount = netBalance,
                    status = "Failed"
                )
                onSmsSent()
                Toast.makeText(context, "Direct send fail: ${result.reason}", Toast.LENGTH_SHORT).show()
                AutoSmsManager.openSmsComposerFallback(context, customer.phone, previewMessage)
            }
        }
    }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasSmsPermission = granted
        val action = pendingAction
        pendingAction = null
        if (granted) {
            Toast.makeText(context, "Direct Auto SMS permission mil gayi! ✅", Toast.LENGTH_SHORT).show()
            if (action == "test_send") {
                executeDirectTestSend()
            }
        } else {
            Toast.makeText(context, "SMS permission denied — Test Send SMS app me khulega", Toast.LENGTH_SHORT).show()
            if (action == "test_send") {
                AutoSmsManager.openSmsComposerFallback(context, customer.phone, previewMessage)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = if (isDark) Color(0xFF121826) else Color(0xFFF6F7FB),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .width(40.dp)
                    .height(4.5.dp)
                    .background(
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                        shape = CircleShape
                    )
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Sheet header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = OkGreenPrimary.copy(alpha = 0.16f),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Alarm,
                                contentDescription = "Auto SMS",
                                tint = OkGreenPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "Auto SMS Reminder",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${customer.name} • ${if (customer.phone.isNotBlank()) customer.phone else "No phone"}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("auto_sms_sheet_close_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Permission status strip
            IosGroupedSection(
                containerColor = if (hasSmsPermission) {
                    OkGreenPrimary.copy(alpha = if (isDark) 0.16f else 0.10f)
                } else {
                    Color(0xFFFF9800).copy(alpha = if (isDark) 0.18f else 0.12f)
                },
                borderColor = if (hasSmsPermission) {
                    OkGreenPrimary.copy(alpha = 0.40f)
                } else {
                    Color(0xFFFF9800).copy(alpha = 0.45f)
                }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (hasSmsPermission) Icons.Default.CheckCircle else Icons.Default.Warning,
                            contentDescription = null,
                            tint = if (hasSmsPermission) OkGreenPrimary else Color(0xFFF57C00),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (hasSmsPermission) {
                                "Direct SIM auto-send ready hai"
                            } else {
                                "Auto send ke liye SMS permission chahiye"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (!hasSmsPermission) {
                        TextButton(
                            onClick = {
                                pendingAction = null
                                smsPermissionLauncher.launch(Manifest.permission.SEND_SMS)
                            },
                            modifier = Modifier.testTag("auto_sms_sheet_allow_btn")
                        ) {
                            Text("Allow", fontWeight = FontWeight.Bold, color = Color(0xFFF57C00))
                        }
                    }
                }
            }

            // Master Toggle in iOS grouped row
            IosGroupedSection {
                IosGroupedRow(
                    title = if (isEnabled) "Auto SMS Active" else "Auto SMS Band hai",
                    subtitle = if (onlyDueEnabled) {
                        "Sirf pending balance (> ₹0) hone par schedule par jayega"
                    } else {
                        "Schedule par SMS apne aap SIM se bhejega"
                    },
                    icon = Icons.Default.Sms,
                    iconTint = if (isEnabled) OkGreenPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationsEnabled = springActive,
                    animationSpeedScale = animationSpeedScale,
                    onClick = { isEnabled = !isEnabled },
                    trailing = {
                        Switch(
                            checked = isEnabled,
                            onCheckedChange = { isEnabled = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = OkGreenPrimary),
                            modifier = Modifier.testTag("auto_sms_enable_switch")
                        )
                    }
                )
            }

            AnimatedVisibility(
                visible = isEnabled,
                enter = if (animationsEnabled) fadeIn() + expandVertically() else EnterTransition.None,
                exit = if (animationsEnabled) fadeOut() + shrinkVertically() else ExitTransition.None
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Frequency inset-grouped list
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        IosSectionHeader("Reminder Frequency")
                        IosGroupedSection {
                            AutoSmsManager.FREQUENCY_OPTIONS.forEachIndexed { idx, (key, label) ->
                                val isSelected = selectedFrequency.equals(key, ignoreCase = true)
                                val interactionSource = remember { MutableInteractionSource() }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .iosTactilePress(
                                            interactionSource = interactionSource,
                                            enabled = springActive,
                                            speedScale = animationSpeedScale,
                                            pressedScale = 0.985f
                                        )
                                        .clickable(
                                            interactionSource = interactionSource,
                                            indication = null
                                        ) { selectedFrequency = key }
                                        .padding(horizontal = 14.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 13.5.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) OkGreenPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                    RadioButton(
                                        selected = isSelected,
                                        onClick = { selectedFrequency = key },
                                        colors = RadioButtonDefaults.colors(selectedColor = OkGreenPrimary)
                                    )
                                }
                                if (idx < AutoSmsManager.FREQUENCY_OPTIONS.lastIndex) {
                                    IosHairlineDivider()
                                }
                            }
                        }
                    }

                    // Scheduled Time pills
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        IosSectionHeader("Scheduled Time")
                        IosGroupedSection {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val rows = listOf(
                                    listOf("08:00 AM", "09:00 AM", "10:00 AM"),
                                    listOf("12:00 PM", "02:00 PM", "05:00 PM"),
                                    listOf("07:00 PM", "08:00 PM", "Custom")
                                )
                                rows.forEach { timeRow ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        timeRow.forEach { slot ->
                                            val isSlotCustom = slot == "Custom"
                                            val isSelected = if (isSlotCustom) {
                                                isCustomTime
                                            } else {
                                                !isCustomTime && selectedTime == slot
                                            }
                                            val interactionSource = remember { MutableInteractionSource() }
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = if (isSelected) {
                                                    OkGreenPrimary
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .minimumInteractiveComponentSize()
                                                    .heightIn(min = 44.dp)
                                                    .iosTactilePress(
                                                        interactionSource = interactionSource,
                                                        enabled = springActive,
                                                        speedScale = animationSpeedScale,
                                                        pressedScale = 0.94f
                                                    )
                                                    .clickable(
                                                        interactionSource = interactionSource,
                                                        indication = null
                                                    ) {
                                                        if (isSlotCustom) {
                                                            isCustomTime = true
                                                        } else {
                                                            isCustomTime = false
                                                            selectedTime = slot
                                                        }
                                                    }
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = slot,
                                                        fontSize = 11.5.sp,
                                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                        color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                                        textAlign = TextAlign.Center
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                AnimatedVisibility(visible = isCustomTime) {
                                    OutlinedTextField(
                                        value = customTimeInput,
                                        onValueChange = {
                                            customTimeInput = it
                                            selectedTime = it
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.AccessTime,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        label = { Text("Custom Time (e.g. 11:30 AM)") },
                                        placeholder = { Text("11:30 AM or 18:45") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("auto_sms_custom_time_input")
                                    )
                                }
                            }
                        }
                    }

                    // Live message preview
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        IosSectionHeader("Live SMS Preview (Global Template)")
                        IosGroupedSection(
                            containerColor = OkGreenLight.copy(alpha = if (isDark) 0.14f else 0.45f),
                            borderColor = OkGreenPrimary.copy(alpha = 0.28f)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = previewMessage,
                                    fontSize = 12.5.sp,
                                    lineHeight = 17.sp,
                                    color = if (isDark) MaterialTheme.colorScheme.onSurface else OkGreenDark
                                )
                                Text(
                                    text = "${previewMessage.length} chars • Template Settings se edit kar sakte ho",
                                    fontSize = 10.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            // Primary action buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (customer.phone.isNotBlank()) {
                    val testInteraction = remember { MutableInteractionSource() }
                    OutlinedButton(
                        onClick = {
                            if (hasSmsPermission) {
                                executeDirectTestSend()
                            } else {
                                pendingAction = "test_send"
                                smsPermissionLauncher.launch(Manifest.permission.SEND_SMS)
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        interactionSource = testInteraction,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .iosTactilePress(
                                interactionSource = testInteraction,
                                enabled = springActive,
                                speedScale = animationSpeedScale
                            )
                            .testTag("auto_sms_test_send_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Send,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = OkGreenPrimary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Test Send", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }

                val saveInteraction = remember { MutableInteractionSource() }
                Button(
                    onClick = {
                        val finalTime = if (isCustomTime && customTimeInput.isNotBlank()) {
                            customTimeInput.trim()
                        } else {
                            selectedTime.ifBlank { "10:00 AM" }
                        }
                        if (isEnabled && !hasSmsPermission) {
                            pendingAction = null
                            smsPermissionLauncher.launch(Manifest.permission.SEND_SMS)
                        }
                        onSaveSchedule(isEnabled, selectedFrequency, finalTime)
                        Toast.makeText(
                            context,
                            if (isEnabled) "Auto SMS schedule save ho gaya! ($selectedFrequency • $finalTime)" else "Auto SMS band kar diya gaya",
                            Toast.LENGTH_SHORT
                        ).show()
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = OkGreenPrimary),
                    shape = RoundedCornerShape(14.dp),
                    interactionSource = saveInteraction,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .iosTactilePress(
                            interactionSource = saveInteraction,
                            enabled = springActive,
                            speedScale = animationSpeedScale
                        )
                        .testTag("auto_sms_save_btn")
                ) {
                    Text(
                        text = "Save Schedule",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
fun AutoSmsSettingsCard(
    template: String,
    onlyDueEnabled: Boolean,
    lastSummary: String,
    logEntries: List<AutoSmsLogEntry>,
    isRunningNow: Boolean,
    shopName: String,
    upiId: String,
    animationsEnabled: Boolean,
    buttonSpringEnabled: Boolean,
    animationSpeedScale: Float,
    onTemplateChange: (String) -> Unit,
    onResetTemplate: () -> Unit,
    onOnlyDueChange: (Boolean) -> Unit,
    onRunDueNow: () -> Unit,
    onRefreshStatus: () -> Unit
) {
    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()
    val smsAccent = OkGreenPrimary
    val springActive = animationsEnabled && buttonSpringEnabled

    var hasSmsPermission by remember { mutableStateOf(AutoSmsManager.hasSendSmsPermission(context)) }
    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasSmsPermission = granted
        onRefreshStatus()
        Toast.makeText(
            context,
            if (granted) "Direct Auto SMS ready hai! ✅" else "SMS permission nahi mili",
            Toast.LENGTH_SHORT
        ).show()
    }

    val samplePreview = remember(template, shopName, upiId) {
        AutoSmsManager.renderTemplate(
            template = template,
            customerName = "Ramesh Ji",
            netBalance = 1250.0,
            shopName = shopName,
            upiId = upiId
        )
    }
    val smsParts = remember(samplePreview) {
        if (samplePreview.length <= 160) 1 else ((samplePreview.length + 152) / 153)
    }

    IosGroupedSection(
        borderColor = smsAccent.copy(alpha = if (hasSmsPermission) 0.42f else 0.25f),
        containerColor = if (isDark) {
            smsAccent.copy(alpha = 0.08f)
        } else {
            smsAccent.copy(alpha = 0.06f)
        },
        modifier = Modifier.testTag("auto_sms_settings_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = smsAccent.copy(alpha = 0.20f),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Sms,
                                contentDescription = "Auto SMS Template",
                                tint = smsAccent,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "Auto SMS Template & Control",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp,
                            color = smsAccent
                        )
                        Text(
                            text = "Global message edit & direct SIM reminder status",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Permission pill + button
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (hasSmsPermission) {
                    smsAccent.copy(alpha = 0.14f)
                } else {
                    Color(0xFFFF9800).copy(alpha = 0.15f)
                },
                border = BorderStroke(
                    0.8.dp,
                    if (hasSmsPermission) smsAccent.copy(alpha = 0.35f) else Color(0xFFFF9800).copy(alpha = 0.45f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (hasSmsPermission) Icons.Default.CheckCircle else Icons.Default.Warning,
                            contentDescription = null,
                            tint = if (hasSmsPermission) smsAccent else Color(0xFFF57C00),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (hasSmsPermission) "SIM Auto-Send Ready" else "SEND_SMS permission chahiye",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (!hasSmsPermission) {
                        TextButton(
                            onClick = { smsPermissionLauncher.launch(Manifest.permission.SEND_SMS) },
                            modifier = Modifier.testTag("settings_allow_sms_btn")
                        ) {
                            Text("Allow SMS", fontWeight = FontWeight.Bold, color = Color(0xFFF57C00))
                        }
                    }
                }
            }

            // Editable Template
            OutlinedTextField(
                value = template,
                onValueChange = onTemplateChange,
                label = { Text("Global SMS Template") },
                minLines = 3,
                maxLines = 5,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("auto_sms_template_input")
            )

            // Placeholder chips row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AutoSmsManager.PLACEHOLDERS.forEach { tag ->
                    FilterChip(
                        selected = template.contains(tag, ignoreCase = true),
                        onClick = {
                            val spacer = if (template.isNotEmpty() && !template.endsWith(" ")) " " else ""
                            onTemplateChange("$template$spacer$tag")
                        },
                        label = { Text(tag, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = smsAccent.copy(alpha = 0.20f),
                            selectedLabelColor = smsAccent
                        ),
                        modifier = Modifier.testTag("sms_tag_${tag.trim('{', '}')}")
                    )
                }
                TextButton(
                    onClick = onResetTemplate,
                    modifier = Modifier.testTag("sms_template_reset_btn")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Reset", fontSize = 11.sp)
                }
            }

            // Live preview box
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.55f else 0.9f),
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Preview (Sample Customer)",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = smsAccent
                        )
                        Text(
                            text = "${samplePreview.length} chars • $smsParts SMS",
                            fontSize = 10.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = samplePreview,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Balance guard switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "Sirf pending balance (> ₹0) ko SMS",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Settled / Advance accounts ko automatic skip karega",
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = onlyDueEnabled,
                    onCheckedChange = onOnlyDueChange,
                    colors = SwitchDefaults.colors(checkedThumbColor = smsAccent),
                    modifier = Modifier.testTag("auto_sms_only_due_switch")
                )
            }

            // Manual dispatch button
            val runInteraction = remember { MutableInteractionSource() }
            Button(
                onClick = {
                    if (!hasSmsPermission) {
                        smsPermissionLauncher.launch(Manifest.permission.SEND_SMS)
                    } else {
                        onRunDueNow()
                    }
                },
                enabled = !isRunningNow,
                colors = ButtonDefaults.buttonColors(containerColor = smsAccent),
                shape = RoundedCornerShape(12.dp),
                interactionSource = runInteraction,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .iosTactilePress(
                        interactionSource = runInteraction,
                        enabled = springActive,
                        speedScale = animationSpeedScale
                    )
                    .testTag("run_due_auto_sms_now_btn")
            ) {
                if (isRunningNow) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Checking due reminders...", fontSize = 12.5.sp, color = Color.White)
                } else {
                    Icon(
                        imageVector = Icons.Default.EventRepeat,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Send Due Reminders Now",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp,
                        color = Color.White
                    )
                }
            }

            if (lastSummary.isNotBlank()) {
                Text(
                    text = "Last status: $lastSummary",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (logEntries.isNotEmpty()) {
                val timeFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.US) }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Recent SMS Log",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    logEntries.take(6).forEach { entry ->
                        val amtLabel = if (entry.amount != 0.0) " — ${AutoSmsManager.formatInr(entry.amount)}" else ""
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${entry.customerName}$amtLabel (${entry.status})",
                                fontSize = 11.sp,
                                fontWeight = if (entry.status == "Sent") FontWeight.Medium else FontWeight.Normal,
                                color = if (entry.status == "Sent") smsAccent else MaterialTheme.colorScheme.error,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = timeFmt.format(Date(entry.timestamp)),
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
