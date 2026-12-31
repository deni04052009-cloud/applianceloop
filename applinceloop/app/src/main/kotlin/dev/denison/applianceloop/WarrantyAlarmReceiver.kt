package dev.denison.applianceloop

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

class WarrantyAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val reminders = ReminderManager(context)
        if (!reminders.remindersEnabled() || !reminders.hasPermission()) return

        val applianceId = intent.getLongExtra(EXTRA_APPLIANCE_ID, -1L)
        val scheduledName = intent.getStringExtra(EXTRA_APPLIANCE_NAME)?.ifBlank { "Appliance" } ?: "Appliance"
        val scheduledExpiry = intent.getLongExtra(EXTRA_EXPIRY_MILLIS, -1L)
        val offset = intent.getIntExtra(EXTRA_OFFSET_DAYS, 0)

        val database = dev.denison.applianceloop.data.ApplianceDatabase(context.applicationContext)
        val record = try { database.findById(applianceId) } finally { database.close() }
        if (record == null || record.name != scheduledName || record.expiryDate != scheduledExpiry) return

        val triggerMillis = record.expiryDate - offset * 86_400_000L
        val dueWindow = 7 * 86_400_000L
        val now = System.currentTimeMillis()
        if (triggerMillis > now + dueWindow) return

        val name = record.name

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ReminderManager(context).ensureChannel()

        val detailsIntent = Intent(context, ApplianceDetailsActivity::class.java).apply {
            putExtra(ApplianceDetailsActivity.EXTRA_APPLIANCE_ID, applianceId)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            applianceId.toInt(),
            detailsIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val text = when (offset) {
            30 -> "$name warranty expires within 30 days"
            7 -> "$name warranty expires within 7 days"
            0 -> "$name warranty expires today"
            else -> "$name warranty date reminder"
        }

        val builder = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_receipt)
            .setContentTitle("Appliance warranty reminder")
            .setContentText(text)
            .setContentIntent(pendingIntent)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setAutoCancel(true)

        val notification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            builder.setStyle(Notification.BigTextStyle().bigText(text)).build()
        } else {
            builder.build()
        }

        manager.notify((applianceId xor offset.toLong()).toInt(), notification)
    }

    private fun createChannel(manager: NotificationManager) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Warranty reminders",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "Reminders before appliance warranties expire" }
            manager.createNotificationChannel(channel)
        }
    }

    companion object {
        const val CHANNEL_ID = "applianceloop_warranty_reminders"
        const val EXTRA_APPLIANCE_ID = "appliance_id"
        const val EXTRA_APPLIANCE_NAME = "appliance_name"
        const val EXTRA_OFFSET_DAYS = "offset_days"
        const val EXTRA_EXPIRY_MILLIS = "expiry_millis"
    }
}
