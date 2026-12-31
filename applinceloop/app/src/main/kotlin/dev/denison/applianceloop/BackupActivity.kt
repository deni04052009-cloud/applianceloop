package dev.denison.applianceloop

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import java.util.concurrent.Executors

class BackupActivity : Activity() {
    companion object {
        private const val REQUEST_EXPORT = 4201
        private const val REQUEST_IMPORT = 4202
    }

    private val executor = Executors.newSingleThreadExecutor()
    private lateinit var backupManager: BackupManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_backup)
        backupManager = BackupManager(this)

        findViewById<Button>(R.id.backupBackButton).setOnClickListener { finish() }
        findViewById<Button>(R.id.exportBackupButton).setOnClickListener { startExport() }
        findViewById<Button>(R.id.importBackupButton).setOnClickListener { startImport() }
    }

    private fun startExport() {
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/zip"
            putExtra(Intent.EXTRA_TITLE, "applianceloop-backup.zip")
        }
        startActivityForResult(intent, REQUEST_EXPORT)
    }

    private fun startImport() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/zip"
        }
        startActivityForResult(intent, REQUEST_IMPORT)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri = data?.data ?: return

        if (requestCode == REQUEST_EXPORT) {
            findViewById<TextView>(R.id.backupStatus).setText(R.string.backup_exporting)
            executor.execute {
                val success = try { backupManager.exportBackup(uri) } catch (_: Exception) { false }
                runOnUiThread {
                    findViewById<TextView>(R.id.backupStatus).setText(
                        if (success) R.string.backup_export_success else R.string.backup_export_failed
                    )
                }
            }
        } else if (requestCode == REQUEST_IMPORT) {
            findViewById<TextView>(R.id.backupStatus).setText(R.string.backup_validating)
            executor.execute {
                val restored = try {
                    backupManager.importBackup(uri)
                } catch (error: Exception) {
                    runOnUiThread {
                        findViewById<TextView>(R.id.backupStatus).text =
                            getString(R.string.backup_invalid, error.message ?: "Unknown validation error")
                    }
                    return@execute
                }

                runOnUiThread {
                    AlertDialog.Builder(this)
                        .setTitle(R.string.restore_confirm_title)
                        .setMessage(R.string.restore_confirm_message)
                        .setNegativeButton(R.string.cancel, null)
                        .setPositiveButton(R.string.restore_confirm) { _, _ -> applyRestore(restored) }
                        .show()
                }
            }
        }
    }

    private fun applyRestore(restored: BackupManager.RestoredData) {
        findViewById<TextView>(R.id.backupStatus).setText(R.string.backup_restoring)
        executor.execute {
            val success = backupManager.applyRestore(restored)
            runOnUiThread {
                findViewById<TextView>(R.id.backupStatus).setText(
                    if (success) R.string.backup_restore_success else R.string.backup_restore_failed
                )
                if (success) {
                    Toast.makeText(this, R.string.backup_restore_success, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        executor.shutdown()
    }
}
