package dev.denison.applianceloop

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import dev.denison.applianceloop.data.ApplianceRepository
import dev.denison.applianceloop.model.Appliance
import dev.denison.applianceloop.model.WarrantyStatus
import dev.denison.applianceloop.model.calculateWarrantyStatus
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

class ApplianceDetailsActivity : Activity() {
    companion object {
        const val EXTRA_APPLIANCE_ID = "extra_appliance_id"
    }

    private lateinit var repository: ApplianceRepository
    private var applianceId = -1L
    private var appliance: Appliance? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_appliance_details)

        repository = ApplianceRepository(this)
        applianceId = intent.getLongExtra(EXTRA_APPLIANCE_ID, -1L)

        findViewById<ImageButton>(R.id.detailsBackButton).setOnClickListener { finish() }
        findViewById<Button>(R.id.detailsEditButton).setOnClickListener {
            appliance?.let { record ->
                startActivity(Intent(this, AddEditActivity::class.java).apply {
                    putExtra(AddEditActivity.EXTRA_APPLIANCE_ID, record.id)
                })
            }
        }

        findViewById<Button>(R.id.detailsDeleteButton).setOnClickListener {
            appliance?.let { record ->
                AlertDialog.Builder(this)
                    .setTitle(R.string.delete_confirm_title)
                    .setMessage(R.string.delete_confirm_message)
                    .setNegativeButton(R.string.cancel, null)
                    .setPositiveButton(R.string.delete_confirm) { _, _ -> deleteRecord(record) }
                    .show()
            }
        }

        if (applianceId >= 0L) {
            loadDetails(applianceId)
        } else {
            Toast.makeText(this, R.string.record_not_found, Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    override fun onResume() {
        super.onResume()
        if (::repository.isInitialized && applianceId >= 0L) loadDetails(applianceId)
    }

    private fun loadDetails(id: Long) {
        repository.findById(id) { result ->
            result.onSuccess { record ->
                if (record == null) {
                    Toast.makeText(this, R.string.record_not_found, Toast.LENGTH_SHORT).show()
                    finish()
                    return@onSuccess
                }
                appliance = record
                bindDetails(record)
            }.onFailure {
                Toast.makeText(this, R.string.details_load_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun bindDetails(record: Appliance) {
        val today = LocalDate.now(ZoneOffset.UTC)
        val purchase = record.purchaseDate.toLocalDate()
        val expiry = record.expiryDate.toLocalDate()
        val status = calculateWarrantyStatus(today, expiry)

        findViewById<TextView>(R.id.detailsName).text = record.name
        findViewById<TextView>(R.id.detailsPurchaseDate).text = purchase.toString()
        findViewById<TextView>(R.id.detailsWarrantyMonths).text =
            getString(R.string.warranty_months_value, record.warrantyMonths)
        findViewById<TextView>(R.id.detailsExpiryDate).text = expiry.toString()

        val remaining = ChronoUnit.DAYS.between(today, expiry)
        val remainingText = when {
            remaining < 0L -> getString(R.string.expired_days, -remaining)
            remaining == 0L -> getString(R.string.expiry_today)
            remaining == 1L -> getString(R.string.remaining_one_day)
            else -> getString(R.string.remaining_days, remaining)
        }
        findViewById<TextView>(R.id.detailsRemainingDays).text = remainingText

        val statusText = when (status) {
            WarrantyStatus.EXPIRED -> getString(R.string.status_expired)
            WarrantyStatus.EXPIRING_SOON -> getString(R.string.status_expiring_soon)
            WarrantyStatus.ACTIVE -> getString(R.string.status_active)
        }
        findViewById<TextView>(R.id.detailsStatus).text = statusText

        val phoneButton = findViewById<Button>(R.id.detailsPhoneButton)
        val phone = record.servicePhone
        if (phone.isNullOrBlank()) {
            phoneButton.isEnabled = false
            phoneButton.text = getString(R.string.no_service_phone)
        } else {
            phoneButton.isEnabled = true
            phoneButton.text = getString(R.string.call_service, phone)
            phoneButton.setOnClickListener {
                val dialIntent = Intent(Intent.ACTION_DIAL).apply {
                    data = Uri.parse("tel:" + Uri.encode(phone))
                }

                if (dialIntent.resolveActivity(packageManager) == null) {
                    Toast.makeText(this, R.string.no_dialer_available, Toast.LENGTH_LONG).show()
                } else {
                    startActivity(dialIntent)
                }
            }
        }

        loadDocument(record.billPath, R.id.detailsBillImage, R.string.bill_document_unavailable)
        loadDocument(record.warrantyCardPath, R.id.detailsWarrantyImage, R.string.warranty_document_unavailable)

        findViewById<ImageView>(R.id.detailsBillImage).setOnClickListener {
            openDocumentViewer(record.billPath, getString(R.string.bill_document))
        }
        findViewById<ImageView>(R.id.detailsWarrantyImage).setOnClickListener {
            openDocumentViewer(record.warrantyCardPath, getString(R.string.warranty_document))
        }

        val editAction = View.OnClickListener {
            startActivity(Intent(this, AddEditActivity::class.java).apply {
                putExtra(AddEditActivity.EXTRA_APPLIANCE_ID, record.id)
            })
        }
        findViewById<Button>(R.id.detailsBillEditButton).setOnClickListener(editAction)
        findViewById<Button>(R.id.detailsWarrantyEditButton).setOnClickListener(editAction)
    }

    private fun loadDocument(filename: String?, imageId: Int, missingTextId: Int) {
        val image = findViewById<ImageView>(imageId)
        if (filename.isNullOrBlank()) {
            image.setImageResource(R.drawable.ic_receipt)
            image.contentDescription = getString(missingTextId)
            return
        }

        val file = File(filesDir, "photos/$filename")
        if (!file.isFile) {
            image.setImageResource(R.drawable.ic_receipt)
            image.contentDescription = getString(missingTextId)
            return
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        var sample = 1
        while (bounds.outWidth / sample > 1200 || bounds.outHeight / sample > 1200) sample *= 2

        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
        }
        val bitmap = BitmapFactory.decodeFile(file.absolutePath, options)
        if (bitmap == null) {
            image.setImageResource(R.drawable.ic_receipt)
            image.contentDescription = getString(missingTextId)
        } else {
            image.setImageBitmap(bitmap)
            image.contentDescription = getString(if (imageId == R.id.detailsBillImage) R.string.bill_document else R.string.warranty_document)
        }
    }

    private fun openDocumentViewer(filename: String?, title: String) {
        if (filename.isNullOrBlank()) {
            Toast.makeText(this, R.string.document_missing, Toast.LENGTH_SHORT).show()
            return
        }

        val file = File(filesDir, "photos/$filename")
        if (!file.isFile) {
            Toast.makeText(this, R.string.document_missing, Toast.LENGTH_SHORT).show()
            return
        }

        startActivity(Intent(this, DocumentViewerActivity::class.java).apply {
            putExtra(DocumentViewerActivity.EXTRA_DOCUMENT_FILENAME, filename)
            putExtra(DocumentViewerActivity.EXTRA_DOCUMENT_TITLE, title)
        })
    }

    private fun deleteRecord(record: Appliance) {
        repository.delete(record.id) { result ->
            result.onSuccess { deleted ->
                if (!deleted) {
                    Toast.makeText(this, R.string.save_retry, Toast.LENGTH_LONG).show()
                    return@onSuccess
                }

                AlarmScheduler(this).cancelAppliance(record.id)
                record.billPath?.let { PhotoStorage(this).deleteCommitted(it) }
                record.warrantyCardPath?.let { PhotoStorage(this).deleteCommitted(it) }

                repository.list { remainingResult ->
                    remainingResult.onSuccess { records ->
                        AlarmScheduler(this).reconcile(records)
                    }
                    finish()
                }
            }.onFailure {
                Toast.makeText(this, R.string.save_retry, Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (!isChangingConfigurations) repository.close()
    }

    private fun Long.toLocalDate(): LocalDate =
        Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()
}
