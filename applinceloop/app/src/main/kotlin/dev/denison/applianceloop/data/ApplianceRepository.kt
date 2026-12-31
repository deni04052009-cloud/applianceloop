package dev.denison.applianceloop.data

import android.content.Context
import android.os.Handler
import android.os.Looper
import dev.denison.applianceloop.model.Appliance
import java.util.concurrent.Executor
import java.util.concurrent.Executors

/**
 * Executes appliance database operations away from the UI thread.
 * All callbacks are delivered on Android's main thread.
 */
class ApplianceRepository(
    context: Context,
    private val executor: Executor = Executors.newSingleThreadExecutor(),
    private val mainHandler: Handler = Handler(Looper.getMainLooper())
) {
    private val database = ApplianceDatabase(context.applicationContext)

    fun insert(appliance: Appliance, callback: (Result<Long>) -> Unit) {
        executor.execute {
            val result = runCatching { database.insert(appliance) }
            mainHandler.post { callback(result) }
        }
    }

    fun update(appliance: Appliance, callback: (Result<Boolean>) -> Unit) {
        executor.execute {
            val result = runCatching { database.update(appliance) }
            mainHandler.post { callback(result) }
        }
    }

    fun findById(id: Long, callback: (Result<Appliance?>) -> Unit) {
        executor.execute {
            val result = runCatching { database.findById(id) }
            mainHandler.post { callback(result) }
        }
    }

    fun list(callback: (Result<List<Appliance>>) -> Unit) {
        executor.execute {
            val result = runCatching { database.getAll() }
            mainHandler.post { callback(result) }
        }
    }

    fun delete(id: Long, callback: (Result<Boolean>) -> Unit) {
        executor.execute {
            val result = runCatching { database.delete(id) }
            mainHandler.post { callback(result) }
        }
    }

    fun close() {
        database.close()
    }
}
