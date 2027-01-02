package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class FastLedgerSnapshot(
    val customers: List<CustomerEntity>,
    val aggregates: List<CustomerLedgerAggregate>,
    val savedAt: Long
)

/**
 * Ultra-fast pre-warmed ledger snapshot cache saved in app cacheDir.
 * Allows Frame-1 rendering of customer names & balances immediately on app open
 * while Room initializes on a background thread, eliminating cold-start hang/flash.
 */
object FastLedgerCache {
    private const val CACHE_FILE_NAME = "fast_ledger_cache.json"
    private const val MAX_CACHED_CUSTOMERS = 200

    fun saveSnapshot(
        context: Context,
        customers: List<CustomerEntity>,
        balanceMap: Map<Int, Double>,
        lastTxMap: Map<Int, Long>
    ) {
        try {
            val trimmed = if (customers.size > MAX_CACHED_CUSTOMERS) {
                customers.sortedByDescending { lastTxMap[it.id] ?: it.createdAt }.take(MAX_CACHED_CUSTOMERS)
            } else {
                customers
            }
            val arr = JSONArray()
            for (c in trimmed) {
                arr.put(
                    JSONObject().apply {
                        put("id", c.id)
                        put("name", c.name)
                        put("phone", c.phone)
                        put("address", c.address)
                        put("secondaryPhone", c.secondaryPhone)
                        put("photoUri", c.photoUri ?: "")
                        put("createdAt", c.createdAt)
                        put("autoSmsEnabled", c.autoSmsEnabled)
                        put("autoSmsFrequency", c.autoSmsFrequency)
                        put("autoSmsTime", c.autoSmsTime)
                        put("lastAutoSmsSent", c.lastAutoSmsSent)
                        put("netBalance", balanceMap[c.id] ?: 0.0)
                        put("lastTxTime", lastTxMap[c.id] ?: 0L)
                    }
                )
            }
            val root = JSONObject().apply {
                put("savedAt", System.currentTimeMillis())
                put("items", arr)
            }
            val target = File(context.cacheDir, CACHE_FILE_NAME)
            val tmp = File(context.cacheDir, "$CACHE_FILE_NAME.tmp")
            tmp.writeText(root.toString())
            if (target.exists()) target.delete()
            tmp.renameTo(target)
        } catch (_: Exception) {
        }
    }

    fun loadSnapshot(context: Context): FastLedgerSnapshot? {
        return try {
            val file = File(context.cacheDir, CACHE_FILE_NAME)
            if (!file.exists() || file.length() == 0L) return null
            val root = JSONObject(file.readText())
            val arr = root.optJSONArray("items") ?: return null
            val customers = ArrayList<CustomerEntity>(arr.length())
            val aggregates = ArrayList<CustomerLedgerAggregate>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optInt("id", 0)
                if (id == 0) continue
                val photoRaw = obj.optString("photoUri", "")
                customers.add(
                    CustomerEntity(
                        id = id,
                        name = obj.optString("name", ""),
                        phone = obj.optString("phone", ""),
                        address = obj.optString("address", ""),
                        secondaryPhone = obj.optString("secondaryPhone", ""),
                        photoUri = photoRaw.ifEmpty { null },
                        createdAt = obj.optLong("createdAt", 0L),
                        autoSmsEnabled = obj.optBoolean("autoSmsEnabled", false),
                        autoSmsFrequency = obj.optString("autoSmsFrequency", "Daily"),
                        autoSmsTime = obj.optString("autoSmsTime", "10:00 AM"),
                        lastAutoSmsSent = obj.optLong("lastAutoSmsSent", 0L)
                    )
                )
                aggregates.add(
                    CustomerLedgerAggregate(
                        customerId = id,
                        netBalance = obj.optDouble("netBalance", 0.0),
                        lastTxTime = obj.optLong("lastTxTime", 0L)
                    )
                )
            }
            if (customers.isEmpty()) null
            else FastLedgerSnapshot(customers, aggregates, root.optLong("savedAt", 0L))
        } catch (_: Exception) {
            null
        }
    }

    fun clear(context: Context) {
        try {
            File(context.cacheDir, CACHE_FILE_NAME).delete()
        } catch (_: Exception) {
        }
    }
}
