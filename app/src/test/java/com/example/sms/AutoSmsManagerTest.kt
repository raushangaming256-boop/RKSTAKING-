package com.example.sms

import com.example.data.CustomerEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class AutoSmsManagerTest {

    @Test
    fun parseScheduledTimeMinutes_handlesStandardAndCustomFormats() {
        assertEquals(10 * 60, AutoSmsManager.parseScheduledTimeMinutes("10:00 AM"))
        assertEquals(20 * 60 + 30, AutoSmsManager.parseScheduledTimeMinutes("08:30 pm"))
        assertEquals(21 * 60 + 15, AutoSmsManager.parseScheduledTimeMinutes("21:15"))
        assertEquals(9 * 60 + 5, AutoSmsManager.parseScheduledTimeMinutes("9:5 AM"))
        assertNull(AutoSmsManager.parseScheduledTimeMinutes("invalid"))
    }

    @Test
    fun renderTemplate_replacesAllPlaceholdersAndCleansEmptyUpi() {
        val msg = AutoSmsManager.renderTemplate(
            template = "Hi {name}, {shop} balance {balance}. {upi}",
            customerName = "Ramesh",
            netBalance = 1250.0,
            shopName = "RK Store",
            upiId = "rk@upi"
        )
        assertTrue(msg.contains("Ramesh"))
        assertTrue(msg.contains("RK Store"))
        assertTrue(msg.contains("₹1,250"))
        assertTrue(msg.contains("UPI: rk@upi"))

        val noUpi = AutoSmsManager.renderTemplate(
            template = "Hi {name}, {balance} {upi} - {shop}",
            customerName = "Suresh",
            netBalance = 500.0,
            shopName = "RK Store",
            upiId = ""
        )
        assertFalse(noUpi.contains("  "))
        assertFalse(noUpi.contains("UPI:"))
    }

    @Test
    fun isCustomerDueForSms_respectsTimeDueBalanceAndFrequency() {
        val baseCal = Calendar.getInstance().apply {
            set(2027, Calendar.JANUARY, 10, 11, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val now = baseCal.timeInMillis
        val twoDaysAgo = Calendar.getInstance().apply {
            timeInMillis = now
            add(Calendar.DAY_OF_YEAR, -2)
        }.timeInMillis
        val earlierToday = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 8)
        }.timeInMillis

        val customer = CustomerEntity(
            id = 1,
            name = "Test",
            phone = "9876543210",
            autoSmsEnabled = true,
            autoSmsFrequency = "Every 2 Days",
            autoSmsTime = "10:00 AM",
            lastAutoSmsSent = 0L
        )

        assertTrue(AutoSmsManager.isCustomerDueForSms(customer, 500.0, onlyDue = true, nowMillis = now))
        assertFalse(AutoSmsManager.isCustomerDueForSms(customer, 0.0, onlyDue = true, nowMillis = now))
        assertTrue(AutoSmsManager.isCustomerDueForSms(customer, 0.0, onlyDue = false, nowMillis = now))
        assertFalse(AutoSmsManager.isCustomerDueForSms(customer.copy(autoSmsTime = "12:00 PM"), 500.0, true, now))
        assertFalse(AutoSmsManager.isCustomerDueForSms(customer.copy(lastAutoSmsSent = earlierToday), 500.0, true, now))
        assertTrue(AutoSmsManager.isCustomerDueForSms(customer.copy(lastAutoSmsSent = twoDaysAgo), 500.0, true, now))
        assertFalse(
            AutoSmsManager.isCustomerDueForSms(
                customer.copy(autoSmsFrequency = "Monthly", lastAutoSmsSent = twoDaysAgo),
                500.0,
                true,
                now
            )
        )
    }

    @Test
    fun frequencyDays_mapsWeeklyAndMonthlyCorrectly() {
        assertEquals(1, AutoSmsManager.frequencyDays("Daily"))
        assertEquals(2, AutoSmsManager.frequencyDays("Every 2 Days"))
        assertEquals(4, AutoSmsManager.frequencyDays("Every 4 Days"))
        assertEquals(7, AutoSmsManager.frequencyDays("Every 7 Days"))
        assertEquals(7, AutoSmsManager.frequencyDays("Weekly"))
        assertEquals(30, AutoSmsManager.frequencyDays("Monthly"))
    }

    @Test
    fun formatNotificationDetails_listsRecipientNamesAmountsAndTotal() {
        val entries = listOf(
            AutoSmsLogEntry("Ramesh", "9876543210", "Sent", 1000L, 1250.0),
            AutoSmsLogEntry("Suresh", "9876543211", "Sent", 1000L, 500.0),
            AutoSmsLogEntry("Mohan", "9876543212", "Failed", 1000L, 300.0)
        )
        val (title, body) = AutoSmsManager.formatNotificationDetails(entries)
        assertTrue(title.contains("SMS Sent (2)"))
        assertTrue(title.contains("₹1,750"))
        assertTrue(body.contains("Ramesh — ₹1,250 bheja gaya"))
        assertTrue(body.contains("Suresh — ₹500 bheja gaya"))
        assertTrue(body.contains("Mohan — ₹300 (Failed)"))
    }
}
