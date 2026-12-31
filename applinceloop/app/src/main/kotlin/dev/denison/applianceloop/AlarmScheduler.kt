package dev.denison.applianceloop

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import dev.denison.applianceloop.model.Appliance
import java.time.Instant
import java.time.ZoneOffset

class AlarmScheduler(private val context: Context) {
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun reconcile(records: List<Appliance>) {
        val reminderManager = ReminderManager(context)
        if (!reminderManager.remindersEnabled() || !reminderManager.hasPermission()) {
            val previouslyScheduled = prefs.getStringSet(KEY_SCHEDULED, emptySet()).orEmpty().toSet()
            previouslyScheduled.forEach(::cancelKey)
            prefs.edit().putStringSet(KEY_SCHEDULED, emptySet()).apply()
            return
        }

        val wanted = mutableSetOf<String>()

        records.forEach { appliance ->
            OFFSET_DAYS.forEach { offset ->
                val expiryMillis = appliance.expiryDate
                val triggerMillis = expiryMillis - offset * 86_400_000L
                if (triggerMillis > System.currentTimeMillis()) {
                    val key = alarmKey(appliance.id, offset)
                    wanted += key
                    schedule(appliance, offset, triggerMillis)
                }
            }
        }

        val previouslyScheduled = prefs.getStringSet(KEY_SCHEDULED, emptySet()).orEmpty().toSet()
        (previouslyScheduled - wanted).forEach { key -> cancelKey(key) }

        prefs.edit().putStringSet(KEY_SCHEDULED, wanted).apply()
    }

    fun cancelAppliance(applianceId: Long) {
        val previouslyScheduled = prefs.getStringSet(KEY_SCHEDULED, emptySet()).orEmpty().toSet()
        val prefix = "$applianceId|"
        val remaining = previouslyScheduled.filterNot { it.startsWith(prefix) }

        previouslyScheduled.filter { it.startsWith(prefix) }.forEach(::cancelKey)
        prefs.edit().putStringSet(KEY_SCHEDULED, remaining.toSet()).apply()
    }

    private fun schedule(appliance: Appliance, offset: Int, triggerMillis: Long) {
        val intent = Intent(context, WarrantyAlarmReceiver::class.java).apply {
            putExtra(WarrantyAlarmReceiver.EXTRA_APPLIANCE_ID, appliance.id)
            putExtra(WarrantyAlarmReceiver.EXTRA_APPLIANCE_NAME, appliance.name)
            putExtra(WarrantyAlarmReceiver.EXTRA_OFFSET_DAYS, offset)
            putExtra(WarrantyAlarmReceiver.EXTRA_EXPIRY_MILLIS, appliance.expiryDate)
        }
        val requestCode = alarmRequestCode(appliance.id, offset)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        alarmManager.setWindow(
            AlarmManager.RTC_WAKEUP,
            triggerMillis,
            ALARM_WINDOW_MILLIS,
            pendingIntent
        )
    }

    private fun cancelKey(key: String) {
        val separator = key.lastIndexOf('|')
        if (separator <= 0) return
        val applianceId = key.substring(0, separator).toLongOrNull() ?: return
        val offset = key.substring(separator + 1).toIntOrNull() ?: return

        val intent = Intent(context, WarrantyAlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            alarmRequestCode(applianceId, offset),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    private fun alarmKey(applianceId: Long, offset: Int) = "$applianceId|$offset"

    private fun alarmRequestCode(applianceId: Long, offset: Int): Int {
        var hash = 17
        hash = 31 * hash + applianceId.hashCode()
        hash = 31 * hash + offset
        return hash
    }

    companion object {
        private const val PREFS_NAME = "applianceloop_alarms"
        private const val KEY_SCHEDULED = "scheduled_keys"
        private val OFFSET_DAYS = intArrayOf(30, 7, 0)
        private const val ALARM_WINDOW_MILLIS = 6 * 60 * 60 * 1000L
    }
}
