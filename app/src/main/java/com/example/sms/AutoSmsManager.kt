package com.example.sms

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.telephony.SmsManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.data.CustomerEntity
import com.example.data.KhataDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

sealed class SmsSendResult {
    data object Sent : SmsSendResult()
    data object PermissionMissing : SmsSendResult()
    data object InvalidPhone : SmsSendResult()
    data class Failed(val reason: String) : SmsSendResult()
}

data class AutoSmsLogEntry(
    val customerName: String,
    val phone: String,
    val status: String,
    val timestamp: Long,
    val amount: Double = 0.0
)

data class AutoSmsDispatchReport(
    val sentCount: Int,
    val skippedCount: Int,
    val failedCount: Int,
    val permissionMissing: Boolean,
    val timestamp: Long
)

object AutoSmsManager {
    private const val PREFS_NAME = "okkhata_settings"
    const val KEY_TEMPLATE = "auto_sms_template"
    const val KEY_ONLY_DUE = "auto_sms_only_due"
    const val KEY_LAST_SUMMARY = "auto_sms_last_summary"
    const val KEY_SEND_LOG = "auto_sms_send_log"

    private const val WORK_NAME = "okkhata_auto_sms_worker"
    private const val NOTIFICATION_CHANNEL_ID = "okkhata_auto_sms"
    private const val NOTIFICATION_ID = 4102
    private const val MAX_LOG_ENTRIES = 15

    const val DEFAULT_TEMPLATE =
        "Namaste {name}, {shop} me aapka khata balance {balance} baki hai. Kripya samay par bhugtan karein. {upi} - {shop}"

    val PLACEHOLDERS = listOf("{name}", "{balance}", "{shop}", "{upi}")

    val FREQUENCY_OPTIONS = listOf(
        "Daily" to "Daily (हर दिन)",
        "Every 2 Days" to "Every 2 Days (हर 2 दिन में)",
        "Every 4 Days" to "Every 4 Days (हर 4 दिन में)",
        "Every 7 Days" to "Weekly (हर 7 दिन में)",
        "Monthly" to "Monthly (हर महीने / 30 दिन)"
    )

    fun hasSendSmsPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.SEND_SMS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun getTemplate(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_TEMPLATE, null)?.trim()
        return if (saved.isNullOrEmpty()) DEFAULT_TEMPLATE else saved
    }

    fun isOnlyDueEnabled(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_ONLY_DUE, true)
    }

    fun getLastSummary(context: Context): String {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LAST_SUMMARY, "") ?: ""
    }

    fun getSendLog(context: Context): List<AutoSmsLogEntry> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SEND_LOG, "[]") ?: "[]"
        val out = mutableListOf<AutoSmsLogEntry>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                out.add(
                    AutoSmsLogEntry(
                        customerName = obj.optString("name", "Customer"),
                        phone = obj.optString("phone", ""),
                        status = obj.optString("status", ""),
                        timestamp = obj.optLong("ts", 0L),
                        amount = obj.optDouble("amount", 0.0)
                    )
                )
            }
        } catch (_: Exception) {
        }
        return out
    }

    private fun appendLogEntries(context: Context, newEntries: List<AutoSmsLogEntry>, summary: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val merged = (newEntries + getSendLog(context)).take(MAX_LOG_ENTRIES)
        val arr = JSONArray()
        for (entry in merged) {
            arr.put(
                JSONObject().apply {
                    put("name", entry.customerName)
                    put("phone", entry.phone)
                    put("status", entry.status)
                    put("ts", entry.timestamp)
                    put("amount", entry.amount)
                }
            )
        }
        prefs.edit()
            .putString(KEY_LAST_SUMMARY, summary)
            .putString(KEY_SEND_LOG, arr.toString())
            .apply()
    }

    fun formatNotificationDetails(entries: List<AutoSmsLogEntry>): Pair<String, String> {
        val sentEntries = entries.filter { it.status == "Sent" }
        val totalSentAmount = sentEntries.sumOf { kotlin.math.abs(it.amount) }
        val title = when {
            sentEntries.isNotEmpty() -> "SMS Sent (${sentEntries.size}) • ${formatInr(totalSentAmount)}"
            else -> "OkKhata SMS Alert"
        }
        val lines = entries.map { entry ->
            val amtText = if (entry.amount != 0.0) " — ${formatInr(entry.amount)}" else ""
            if (entry.status == "Sent") {
                "✅ ${entry.customerName}$amtText bheja gaya"
            } else {
                "❌ ${entry.customerName}$amtText (${entry.status})"
            }
        }
        return title to lines.joinToString("\n")
    }

    fun recordSingleSendAndNotify(
        context: Context,
        customerName: String,
        phone: String,
        amount: Double,
        status: String
    ) {
        val now = System.currentTimeMillis()
        val entry = AutoSmsLogEntry(
            customerName = customerName,
            phone = phone,
            status = status,
            timestamp = now,
            amount = amount
        )
        val amtLabel = if (amount != 0.0) " • ${formatInr(amount)}" else ""
        val summary = "$customerName$amtLabel ($status)"
        appendLogEntries(context, listOf(entry), summary)
        showBatchNotification(
            context = context,
            sentCount = if (status == "Sent") 1 else 0,
            failedCount = if (status == "Sent") 0 else 1,
            entries = listOf(entry)
        )
    }

    fun formatInr(amount: Double): String {
        val absVal = kotlin.math.abs(amount)
        val fmt = NumberFormat.getNumberInstance(Locale("en", "IN")).apply {
            minimumFractionDigits = if (absVal % 1.0 == 0.0) 0 else 2
            maximumFractionDigits = 2
        }
        return "₹${fmt.format(absVal)}"
    }

    fun renderTemplate(
        template: String,
        customerName: String,
        netBalance: Double,
        shopName: String,
        upiId: String
    ): String {
        val safeShop = shopName.trim().ifBlank { "OkKhata Store" }
        val safeName = customerName.trim().ifBlank { "Customer" }
        val balanceText = when {
            netBalance > 0.0 -> formatInr(netBalance)
            netBalance < 0.0 -> "${formatInr(netBalance)} (Advance)"
            else -> "₹0"
        }
        val upiText = if (upiId.trim().isNotBlank()) "UPI: ${upiId.trim()}" else ""
        val activeTemplate = template.trim().ifBlank { DEFAULT_TEMPLATE }

        return activeTemplate
            .replace("{name}", safeName, ignoreCase = true)
            .replace("{balance}", balanceText, ignoreCase = true)
            .replace("{shop}", safeShop, ignoreCase = true)
            .replace("{upi}", upiText, ignoreCase = true)
            .replace(Regex("\\s{2,}"), " ")
            .replace(Regex("\\s+([.,-])"), "$1")
            .trim()
    }

    fun normalizePhone(rawPhone: String): String {
        val trimmed = rawPhone.trim()
        if (trimmed.isEmpty()) return ""
        val hasPlus = trimmed.startsWith("+")
        val digits = trimmed.filter { it.isDigit() }
        if (digits.length < 7) return ""
        return if (hasPlus) "+$digits" else digits
    }

    /**
     * Parses time labels like "10:00 AM", "08:30 pm", "21:15", or "9:5 AM" into minutes from midnight.
     */
    fun parseScheduledTimeMinutes(timeStr: String): Int? {
        val cleaned = timeStr.trim().uppercase(Locale.US).replace(Regex("\\s+"), " ")
        if (cleaned.isEmpty()) return null
        val patterns = listOf("h:mm a", "hh:mm a", "H:mm", "HH:mm", "h a")
        for (pattern in patterns) {
            try {
                val parser = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }
                val parsed = parser.parse(cleaned) ?: continue
                val cal = Calendar.getInstance().apply { time = parsed }
                return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
            } catch (_: Exception) {
            }
        }
        return null
    }

    fun frequencyDays(frequency: String): Int {
        return when (frequency.trim().lowercase(Locale.US)) {
            "daily" -> 1
            "every 2 days" -> 2
            "every 4 days" -> 4
            "every 7 days", "weekly" -> 7
            "monthly", "every 30 days" -> 30
            else -> 1
        }
    }

    private fun startOfDayMillis(timeMillis: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = timeMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun isCustomerDueForSms(
        customer: CustomerEntity,
        netBalance: Double,
        onlyDue: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (!customer.autoSmsEnabled) return false
        if (normalizePhone(customer.phone).isEmpty()) return false
        if (onlyDue && netBalance <= 0.0) return false

        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val currentMinutes = nowCal.get(Calendar.HOUR_OF_DAY) * 60 + nowCal.get(Calendar.MINUTE)
        val scheduledMinutes = parseScheduledTimeMinutes(customer.autoSmsTime) ?: (10 * 60)
        if (currentMinutes < scheduledMinutes) return false

        val lastSent = customer.lastAutoSmsSent
        if (lastSent <= 0L) return true

        val todayStart = startOfDayMillis(nowMillis)
        val lastDayStart = startOfDayMillis(lastSent)
        val daysElapsed = ((todayStart - lastDayStart) / TimeUnit.DAYS.toMillis(1)).toInt()
        if (daysElapsed <= 0) return false

        return daysElapsed >= frequencyDays(customer.autoSmsFrequency)
    }

    @Suppress("DEPRECATION")
    fun sendDirectSms(context: Context, rawPhone: String, message: String): SmsSendResult {
        if (!hasSendSmsPermission(context)) return SmsSendResult.PermissionMissing
        val phone = normalizePhone(rawPhone)
        if (phone.isEmpty()) return SmsSendResult.InvalidPhone
        val safeMessage = message.trim()
        if (safeMessage.isEmpty()) return SmsSendResult.Failed("Empty message")

        return try {
            val smsManager: SmsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(SmsManager::class.java)
                    ?: SmsManager.getDefault()
            } else {
                SmsManager.getDefault()
            }
            val parts = smsManager.divideMessage(safeMessage)
            if (parts.size > 1) {
                smsManager.sendMultipartTextMessage(phone, null, parts, null, null)
            } else {
                smsManager.sendTextMessage(phone, null, safeMessage, null, null)
            }
            SmsSendResult.Sent
        } catch (se: SecurityException) {
            SmsSendResult.PermissionMissing
        } catch (e: Exception) {
            SmsSendResult.Failed(e.localizedMessage ?: "SMS send error")
        }
    }

    fun openSmsComposerFallback(context: Context, rawPhone: String, message: String): Boolean {
        val phone = normalizePhone(rawPhone)
        if (phone.isEmpty()) return false
        return try {
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("smsto:$phone")
                putExtra("sms_body", message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun schedulePeriodicWork(context: Context) {
        try {
            val workRequest = PeriodicWorkRequestBuilder<AutoSmsWorker>(15, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                workRequest
            )
        } catch (_: Exception) {
        }
    }

    suspend fun dispatchDueReminders(context: Context): AutoSmsDispatchReport = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (!hasSendSmsPermission(context)) {
            val summary = "Permission missing • Allow SMS to send auto reminders"
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_LAST_SUMMARY, summary)
                .apply()
            return@withContext AutoSmsDispatchReport(0, 0, 0, permissionMissing = true, timestamp = now)
        }

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val template = getTemplate(context)
        val onlyDue = isOnlyDueEnabled(context)
        val shopName = prefs.getString("shop_name", "OkKhata Store") ?: "OkKhata Store"
        val upiId = prefs.getString("upi_id", "") ?: ""

        val dao = KhataDatabase.getDatabase(context).khataDao()
        val customers = dao.getAllCustomersFlow().first()
        val aggregates = dao.getCustomerLedgerAggregatesFlow().first().associateBy { it.customerId }

        var sentCount = 0
        var skippedCount = 0
        var failedCount = 0
        val newLogs = mutableListOf<AutoSmsLogEntry>()

        for (customer in customers) {
            if (!customer.autoSmsEnabled) continue
            val netBalance = aggregates[customer.id]?.netBalance ?: 0.0
            if (!isCustomerDueForSms(customer, netBalance, onlyDue, now)) {
                skippedCount++
                continue
            }

            val message = renderTemplate(
                template = template,
                customerName = customer.name,
                netBalance = netBalance,
                shopName = shopName,
                upiId = upiId
            )

            when (val result = sendDirectSms(context, customer.phone, message)) {
                is SmsSendResult.Sent -> {
                    sentCount++
                    dao.updateCustomer(customer.copy(lastAutoSmsSent = now))
                    newLogs.add(
                        AutoSmsLogEntry(
                            customerName = customer.name,
                            phone = customer.phone,
                            status = "Sent",
                            timestamp = now,
                            amount = netBalance
                        )
                    )
                }
                is SmsSendResult.InvalidPhone -> {
                    failedCount++
                    newLogs.add(
                        AutoSmsLogEntry(
                            customerName = customer.name,
                            phone = customer.phone,
                            status = "Invalid phone",
                            timestamp = now,
                            amount = netBalance
                        )
                    )
                }
                is SmsSendResult.PermissionMissing -> {
                    failedCount++
                    newLogs.add(
                        AutoSmsLogEntry(
                            customerName = customer.name,
                            phone = customer.phone,
                            status = "No permission",
                            timestamp = now,
                            amount = netBalance
                        )
                    )
                    break
                }
                is SmsSendResult.Failed -> {
                    failedCount++
                    newLogs.add(
                        AutoSmsLogEntry(
                            customerName = customer.name,
                            phone = customer.phone,
                            status = "Failed",
                            timestamp = now,
                            amount = netBalance
                        )
                    )
                }
            }
        }

        val timeFmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(Date(now))
        val sentSummaryNames = newLogs.filter { it.status == "Sent" }.joinToString(", ") {
            if (it.amount != 0.0) "${it.customerName} ${formatInr(it.amount)}" else it.customerName
        }
        val summary = when {
            sentCount > 0 -> "Sent ($sentCount): $sentSummaryNames ($timeFmt)"
            failedCount > 0 -> "Failed: $failedCount ($timeFmt)"
            else -> "Checked at $timeFmt • No reminders due"
        }

        if (newLogs.isNotEmpty()) {
            appendLogEntries(context, newLogs, summary)
            showBatchNotification(context, sentCount, failedCount, newLogs)
        } else {
            prefs.edit().putString(KEY_LAST_SUMMARY, summary).apply()
        }

        AutoSmsDispatchReport(
            sentCount = sentCount,
            skippedCount = skippedCount,
            failedCount = failedCount,
            permissionMissing = false,
            timestamp = now
        )
    }

    private fun showBatchNotification(
        context: Context,
        sentCount: Int,
        failedCount: Int,
        entries: List<AutoSmsLogEntry> = emptyList()
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        try {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    NOTIFICATION_CHANNEL_ID,
                    "Auto SMS Reminders",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Shows which customers received reminder SMS and the amount"
                }
                manager.createNotificationChannel(channel)
            }
            val (title, bigText) = if (entries.isNotEmpty()) {
                formatNotificationDetails(entries)
            } else {
                val fallback = if (failedCount > 0) "$sentCount reminder SMS sent, $failedCount failed."
                else "$sentCount scheduled reminder SMS sent successfully."
                "OkKhata Auto SMS" to fallback
            }
            val collapsedLine = if (entries.isNotEmpty()) {
                entries.take(3).joinToString(", ") { e ->
                    val amt = if (e.amount != 0.0) " ${formatInr(e.amount)}" else ""
                    "${e.customerName}$amt"
                } + if (entries.size > 3) " +${entries.size - 3} more" else ""
            } else {
                bigText
            }
            val notification = NotificationCompat.Builder(context, NOTIFICATION_CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_email)
                .setContentTitle(title)
                .setContentText(collapsedLine)
                .setStyle(NotificationCompat.BigTextStyle().bigText(bigText).setBigContentTitle(title))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .build()
            manager.notify(NOTIFICATION_ID, notification)
        } catch (_: Exception) {
        }
    }
}
