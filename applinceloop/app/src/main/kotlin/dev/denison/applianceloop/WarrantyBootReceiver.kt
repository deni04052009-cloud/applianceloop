package dev.denison.applianceloop

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dev.denison.applianceloop.data.ApplianceDatabase
import java.util.concurrent.Executors

class WarrantyBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED &&
            intent.action != Intent.ACTION_TIMEZONE_CHANGED
        ) return

        val pendingResult = goAsync()
        Executors.newSingleThreadExecutor().execute {
            try {
                val database = ApplianceDatabase(context.applicationContext)
                val records = database.getAll()
                database.close()
                AlarmScheduler(context.applicationContext).reconcile(records)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
