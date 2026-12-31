package dev.denison.applianceloop

import android.app.Activity
import android.app.DatePickerDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import dev.denison.applianceloop.data.ApplianceRepository
import dev.denison.applianceloop.model.Appliance
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Calendar
import java.util.Locale
import java.util.UUID

class AddEditActivity : Activity() {
    companion object {
        const val EXTRA_APPLIANCE_ID = "extra_appliance_id"
        private const val REQUEST_BILL = 1001
        private const val REQUEST_WARRANTY = 1002

        private const val STATE_NAME = "state_name"
        private const val STATE_PURCHASE = "state_purchase"
        private const val STATE_MONTHS = "state_months"
        private const val STATE_EXPIRY_OVERRIDE = "state_expiry_override"
        private const val STATE_EXPIRY = "state_expiry"
        private const val STATE_PHONE = "state_phone"
        private const val STATE_BILL_PATH = "state_bill_path"
        private const val STATE_CARD_PATH = "state_card_path"
        private const val STATE_BILL_STAGED = "state_bill_staged"
        private const val STATE_BILL_FINAL = "state_bill_final"
        private const val STATE_CARD_STAGED = "state_card_staged"
        private const val STATE_CARD_FINAL = "state_card_final"
        private const val STATE_REMOVE_BILL = "state_remove_bill"
        private const val STATE_REMOVE_CARD = "state_remove_card"
    }

    private lateinit var repository: ApplianceRepository
    private var applianceId: Long = -1L
    private var billPath: String? = null
    private var warrantyCardPath: String? = null
    private var stagedBill: PhotoStorage.StagedPhoto? = null
    private var stagedWarranty: PhotoStorage.StagedPhoto? = null
    private lateinit var photoStorage: PhotoStorage
    private var isSaving = false
    private var removeBillPhoto = false
    private var removeWarrantyPhoto = false

    private lateinit var nameField: EditText
    private lateinit var purchaseField: EditText
    private lateinit var monthsField: EditText
    private lateinit var expiryOverride: CheckBox
    private lateinit var expiryField: EditText
    private lateinit var phoneField: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_edit)

        repository = ApplianceRepository(this)
        photoStorage = PhotoStorage(this)
        applianceId = intent.getLongExtra(EXTRA_APPLIANCE_ID, -1L)

        nameField = findViewById(R.id.applianceName)
        purchaseField = findViewById(R.id.purchaseDate)
        monthsField = findViewById(R.id.warrantyMonths)
        expiryOverride = findViewById(R.id.expiryOverride)
        expiryField = findViewById(R.id.expiryDate)
        phoneField = findViewById(R.id.servicePhone)

        val title = findViewById<TextView>(R.id.addEditTitle)
        title.text = if (applianceId >= 0L) getString(R.string.edit_appliance) else getString(R.string.add_appliance)

        expiryOverride.setOnCheckedChangeListener { _, _ ->
            expiryField.error = null
        }

        purchaseField.setOnClickListener { showPurchaseDatePicker() }
        purchaseField.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) showPurchaseDatePicker()
        }

        expiryField.setOnClickListener { showExpiryDatePicker() }

        val recalculationWatcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                updateCalculatedExpiry()
            }
        }
        purchaseField.addTextChangedListener(recalculationWatcher)
        monthsField.addTextChangedListener(recalculationWatcher)

        findViewById<Button>(R.id.resetExpiryButton).setOnClickListener {
            expiryOverride.isChecked = false
            updateCalculatedExpiry()
            expiryField.error = null
        }

        if (savedInstanceState == null && applianceId < 0L) {
            purchaseField.setText(LocalDate.now(ZoneOffset.UTC).toString())
            monthsField.setText("12")
        }

        findViewById<Button>(R.id.selectBillPhoto).setOnClickListener {
            openDocument(REQUEST_BILL)
        }
        findViewById<Button>(R.id.selectWarrantyPhoto).setOnClickListener {
            openDocument(REQUEST_WARRANTY)
        }
        findViewById<Button>(R.id.cancelButton).setOnClickListener { finish() }
        findViewById<Button>(R.id.saveButton).setOnClickListener { saveAppliance() }

        purchaseField.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                if (s != null && s.isNotEmpty()) {
                    updateEstimatedExpiry()
                }
            }

            override fun afterTextChanged(s: Editable?) {}
        })

        monthsField.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                if (s != null && s.isNotEmpty()) {
                    updateEstimatedExpiry()
                }
            }

            override fun afterTextChanged(s: Editable?) {}
        })

        if (savedInstanceState != null) {
            restoreForm(savedInstanceState)
        } else if (applianceId >= 0L) {
            loadForEditing(applianceId)
        }

        findViewById<Button>(R.id.removeBillPhoto).setOnClickListener {
            stagedBill?.let { photoStorage.deleteStaged(it.stagingName) }
            stagedBill = null
            removeBillPhoto = true
            findViewById<TextView>(R.id.billPhotoStatus).setText(R.string.no_document_selected)
            findViewById<Button>(R.id.removeBillPhoto).visibility = android.view.View.GONE
        }

        findViewById<Button>(R.id.removeWarrantyPhoto).setOnClickListener {
            stagedWarranty?.let { photoStorage.deleteStaged(it.stagingName) }
            stagedWarranty = null
            removeWarrantyPhoto = true
            findViewById<TextView>(R.id.warrantyPhotoStatus).setText(R.string.no_document_selected)
            findViewById<Button>(R.id.removeWarrantyPhoto).visibility = android.view.View.GONE
        }
    }

    private fun openDocument(requestCode: Int) {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/jpeg", "image/png"))
            type = "image/*"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        startActivityForResult(intent, requestCode)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return

        val uri = data?.data ?: return
        try {
            val staged = photoStorage.stage(uri, if (requestCode == REQUEST_BILL) "bill" else "warranty")
            if (requestCode == REQUEST_BILL) {
                stagedBill?.let { photoStorage.deleteStaged(it.stagingName) }
                stagedBill = staged
                removeBillPhoto = false
                findViewById<TextView>(R.id.billPhotoStatus).setText(R.string.document_selected)
            } else if (requestCode == REQUEST_WARRANTY) {
                stagedWarranty?.let { photoStorage.deleteStaged(it.stagingName) }
                stagedWarranty = staged
                removeWarrantyPhoto = false
                findViewById<TextView>(R.id.warrantyPhotoStatus).setText(R.string.document_selected)
                findViewById<Button>(R.id.removeWarrantyPhoto).visibility = android.view.View.VISIBLE
            }
        } catch (error: Exception) {
            val message = error.message ?: getString(R.string.invalid_document_image)
            Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_NAME, nameField.text?.toString())
        outState.putString(STATE_PURCHASE, purchaseField.text?.toString())
        outState.putString(STATE_MONTHS, monthsField.text?.toString())
        outState.putBoolean(STATE_EXPIRY_OVERRIDE, expiryOverride.isChecked)
        outState.putString(STATE_EXPIRY, expiryField.text?.toString())
        outState.putString(STATE_PHONE, phoneField.text?.toString())
        outState.putString(STATE_BILL_PATH, billPath)
        outState.putString(STATE_CARD_PATH, warrantyCardPath)
        outState.putString(STATE_BILL_STAGED, stagedBill?.stagingName)
        outState.putString(STATE_BILL_FINAL, stagedBill?.finalName)
        outState.putString(STATE_CARD_STAGED, stagedWarranty?.stagingName)
        outState.putString(STATE_CARD_FINAL, stagedWarranty?.finalName)
        outState.putBoolean(STATE_REMOVE_BILL, removeBillPhoto)
        outState.putBoolean(STATE_REMOVE_CARD, removeWarrantyPhoto)
    }

    private fun restoreForm(state: Bundle) {
        nameField.setText(state.getString(STATE_NAME, ""))
        purchaseField.setText(state.getString(STATE_PURCHASE, ""))
        monthsField.setText(state.getString(STATE_MONTHS, ""))
        expiryOverride.isChecked = state.getBoolean(STATE_EXPIRY_OVERRIDE, false)
        expiryField.setText(state.getString(STATE_EXPIRY, ""))
        phoneField.setText(state.getString(STATE_PHONE, ""))
        billPath = state.getString(STATE_BILL_PATH)
        warrantyCardPath = state.getString(STATE_CARD_PATH)

        val billStaged = state.getString(STATE_BILL_STAGED)
        val billFinal = state.getString(STATE_BILL_FINAL)
        if (billStaged != null && billFinal != null) {
            stagedBill = PhotoStorage.StagedPhoto(billStaged, billFinal)
        }

        val cardStaged = state.getString(STATE_CARD_STAGED)
        val cardFinal = state.getString(STATE_CARD_FINAL)
        if (cardStaged != null && cardFinal != null) {
            stagedWarranty = PhotoStorage.StagedPhoto(cardStaged, cardFinal)
        }

        if (billStaged != null || photoStorage.hasImage(billPath)) {
            findViewById<TextView>(R.id.billPhotoStatus).setText(R.string.document_selected)
        } else if (billPath != null) {
            findViewById<TextView>(R.id.billPhotoStatus).setText(R.string.document_missing)
        }

        if (cardStaged != null || photoStorage.hasImage(warrantyCardPath)) {
            findViewById<TextView>(R.id.warrantyPhotoStatus).setText(R.string.document_selected)
        } else if (warrantyCardPath != null) {
            findViewById<TextView>(R.id.warrantyPhotoStatus).setText(R.string.document_missing)
        }

        removeBillPhoto = state.getBoolean(STATE_REMOVE_BILL, false)
        removeWarrantyPhoto = state.getBoolean(STATE_REMOVE_CARD, false)
    }

    private fun loadForEditing(id: Long) {
        repository.findById(id) { result ->
            result.onSuccess { appliance ->
                appliance ?: return@onSuccess
                nameField.setText(appliance.name)
                purchaseField.setText(appliance.purchaseDate.toIsoDate())
                monthsField.setText(appliance.warrantyMonths.toString())
                expiryOverride.isChecked = appliance.expiryOverride
                expiryField.setText(appliance.expiryDate.toIsoDate())
                phoneField.setText(appliance.servicePhone.orEmpty())
                billPath = appliance.billPath
                warrantyCardPath = appliance.warrantyCardPath
                findViewById<Button>(R.id.removeBillPhoto).visibility = if (billPath == null) android.view.View.GONE else android.view.View.VISIBLE
                findViewById<Button>(R.id.removeWarrantyPhoto).visibility = if (warrantyCardPath == null) android.view.View.GONE else android.view.View.VISIBLE
            }.onFailure {
                Toast.makeText(this, R.string.save_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun saveAppliance() {
        if (isSaving) return
        isSaving = true

        nameField.error = null
        purchaseField.error = null
        monthsField.error = null
        expiryField.error = null
        phoneField.error = null

        val name = nameField.text?.toString()?.trim().orEmpty()
        if (name.isEmpty()) {
            nameField.error = getString(R.string.required_name)
            nameField.requestFocus()
            isSaving = false
            return
        }
        if (name.length > 80) {
            nameField.error = getString(R.string.name_too_long)
            nameField.requestFocus()
            isSaving = false
            return
        }

        val purchaseMillis = try {
            purchaseField.text.toString().trim().toMillis()
        } catch (_: Exception) {
            purchaseField.error = getString(R.string.invalid_purchase_date)
            purchaseField.requestFocus()
            isSaving = false
            return
        }

        val purchaseDate = LocalDate.ofEpochDay(purchaseMillis / 86_400_000L)
        if (purchaseDate.isAfter(LocalDate.now(ZoneOffset.UTC))) {
            purchaseField.error = getString(R.string.future_purchase_date)
            purchaseField.requestFocus()
            isSaving = false
            return
        }

        val months = monthsField.text.toString().trim().toIntOrNull()
        if (months == null || months !in 1..1200) {
            monthsField.error = getString(R.string.invalid_warranty_months)
            monthsField.requestFocus()
            isSaving = false
            return
        }

        val override = expiryOverride.isChecked
        val expiryMillis = if (override) {
            try {
                expiryField.text.toString().trim().toMillis()
            } catch (_: Exception) {
                expiryField.error = getString(R.string.invalid_expiry_date)
                expiryField.requestFocus()
                isSaving = false
                return
            }
        } else {
            Appliance.calculateExpiryDate(purchaseMillis, months)
        }

        val expiryDate = LocalDate.ofInstant(
            java.time.Instant.ofEpochMilli(expiryMillis),
            ZoneOffset.UTC
        )
        if (expiryDate.isBefore(purchaseDate)) {
            expiryField.error = getString(R.string.expiry_before_purchase)
            expiryField.requestFocus()
            isSaving = false
            return
        }

        val servicePhone = try {
            Appliance.normalizeServicePhone(phoneField.text?.toString())
        } catch (_: IllegalArgumentException) {
            phoneField.error = getString(R.string.invalid_phone_number)
            phoneField.requestFocus()
            isSaving = false
            return
        }
        phoneField.setText(servicePhone.orEmpty())

        val oldBillPath = billPath
        val oldWarrantyPath = warrantyCardPath

        val (newBillPath, newWarrantyPath) = try {
            val committed = photoStorage.commitPair(stagedBill, stagedWarranty)
            val billName = if (removeBillPhoto) null else (committed.first ?: oldBillPath)
            val warrantyName = if (removeWarrantyPhoto) null else (committed.second ?: oldWarrantyPath)
            Pair(billName, warrantyName)
        } catch (error: Exception) {
            Toast.makeText(this, error.message ?: getString(R.string.save_failed), Toast.LENGTH_LONG).show()
            isSaving = false
            return
        }

        val appliance = Appliance(
            id = if (applianceId >= 0L) applianceId else 0L,
            name = name,
            purchaseDate = purchaseMillis,
            warrantyMonths = months,
            expiryDate = expiryMillis,
            servicePhone = servicePhone,
            billPath = newBillPath,
            warrantyCardPath = newWarrantyPath,
            expiryOverride = override
        )

        if (applianceId >= 0L) {
            repository.update(appliance) { result ->
                result.onSuccess { saved ->
                    if (saved) {
                        reconcileAlarmsAndFinish(appliance.id)
                    } else {
                        photoStorage.deleteCommitted(newBillPath.takeIf { it != oldBillPath })
                        photoStorage.deleteCommitted(newWarrantyPath.takeIf { it != oldWarrantyPath })
                        showSaveFailure()
                    }
                }.onFailure {
                    photoStorage.deleteCommitted(newBillPath.takeIf { it != oldBillPath })
                    photoStorage.deleteCommitted(newWarrantyPath.takeIf { it != oldWarrantyPath })
                    showSaveFailure()
                }
            }
        } else {
            repository.insert(appliance) { result ->
                result.onSuccess { insertedId ->
                    reconcileAlarmsAndFinish(insertedId)
                }.onFailure {
                    photoStorage.deleteCommitted(newBillPath.takeIf { it != oldBillPath })
                    photoStorage.deleteCommitted(newWarrantyPath.takeIf { it != oldWarrantyPath })
                    showSaveFailure()
                }
            }
        }
    }

    private fun reconcileAlarmsAndFinish(savedId: Long) {
        repository.list { result ->
            result.onSuccess { records -> AlarmScheduler(this).reconcile(records) }
            finishAndOpenDetails(savedId)
        }
    }

    private fun finishAndOpenDetails(savedId: Long) {
        stagedBill?.let { photoStorage.deleteStaged(it.stagingName) }
        stagedWarranty?.let { photoStorage.deleteStaged(it.stagingName) }

        if (savedId != -1L) {
            val intent = Intent(this, ApplianceDetailsActivity::class.java).apply {
                putExtra(ApplianceDetailsActivity.EXTRA_APPLIANCE_ID, savedId)
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            startActivity(intent)
        }
        finish()
    }

    private fun showSaveFailure() {
        Toast.makeText(this, R.string.save_retry, Toast.LENGTH_LONG).show()
        isSaving = false
    }

    override fun onDestroy() {
        super.onDestroy()
        if (!isChangingConfigurations) {
            stagedBill?.let { photoStorage.deleteStaged(it.stagingName) }
            stagedWarranty?.let { photoStorage.deleteStaged(it.stagingName) }
            stagedBill = null
            stagedWarranty = null
            repository.close()
        }
    }

    private fun String.toMillis(): Long {
        return LocalDate.parse(this).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }

    private fun Long.toIsoDate(): String {
        return LocalDate.ofInstant(java.time.Instant.ofEpochMilli(this), ZoneOffset.UTC).toString()
    }

    private fun showDatePicker(isPurchaseDate: Boolean) {
        val currentDate = LocalDate.now()
        val initialDate = if (isPurchaseDate) {
            purchaseField.text.toString().trim().takeIf { it.isNotEmpty() }?.toMillis()?.let { millis ->
                LocalDate.ofInstant(java.time.Instant.ofEpochMilli(millis), ZoneOffset.UTC)
            } ?: currentDate
        } else {
            expiryField.text.toString().trim().takeIf { it.isNotEmpty() }?.toMillis()?.let { millis ->
                LocalDate.ofInstant(java.time.Instant.ofEpochMilli(millis), ZoneOffset.UTC)
            } ?: currentDate
        }

        DatePickerDialog(
            this,
            { _, year, month, dayOfMonth ->
                val selectedDate = LocalDate.of(year, month + 1, dayOfMonth)
                if (isPurchaseDate) {
                    purchaseField.setText(selectedDate.toString())
                } else {
                    expiryField.setText(selectedDate.toString())
                }
            },
            initialDate.year,
            initialDate.monthValue - 1,
            initialDate.dayOfMonth
        ).show()
    }

    private fun showPurchaseDatePicker() {
        val today = LocalDate.now(ZoneOffset.UTC)
        val initial = purchaseField.text?.toString()?.trim()?.toLocalDateOrNull() ?: today
        val initialDate = initial.coerceAtMost(today)

        val calendar = Calendar.getInstance()
        calendar.clear()
        calendar.set(initialDate.year, initialDate.monthValue - 1, initialDate.dayOfMonth)

        val dialog = DatePickerDialog(
            this,
            { _, year, month, dayOfMonth ->
                val selected = LocalDate.of(year, month + 1, dayOfMonth)
                if (selected.isAfter(today)) {
                    purchaseField.error = getString(R.string.future_purchase_date)
                    purchaseField.requestFocus()
                } else {
                    purchaseField.error = null
                    purchaseField.setText(selected.toString())
                }
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        )
        dialog.datePicker.maxDate = System.currentTimeMillis()
        dialog.show()
    }

    private fun showExpiryDatePicker() {
        val purchaseDate = purchaseField.text?.toString()?.trim()?.toLocalDateOrNull()
        if (purchaseDate == null) {
            purchaseField.error = getString(R.string.invalid_purchase_date)
            purchaseField.requestFocus()
            return
        }

        val initial = expiryField.text?.toString()?.trim()?.toLocalDateOrNull()
            ?.takeIf { !it.isBefore(purchaseDate) }
            ?: purchaseDate

        val calendar = Calendar.getInstance()
        calendar.clear()
        calendar.set(initial.year, initial.monthValue - 1, initial.dayOfMonth)

        val dialog = DatePickerDialog(
            this,
            { _, year, month, dayOfMonth ->
                val selected = LocalDate.of(year, month + 1, dayOfMonth)
                if (selected.isBefore(purchaseDate)) {
                    expiryField.error = getString(R.string.expiry_before_purchase)
                    expiryField.requestFocus()
                } else {
                    expiryField.error = null
                    expiryField.setText(selected.toString())
                    expiryOverride.isChecked = true
                }
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        )
        dialog.datePicker.minDate = purchaseDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        dialog.show()
    }

    private fun String.toLocalDateOrNull(): LocalDate? {
        return try {
            LocalDate.parse(this)
        } catch (_: Exception) {
            null
        }
    }

    private fun updateEstimatedExpiry() {
        val purchaseText = purchaseField.text.toString().trim()
        val monthsText = monthsField.text.toString().trim()

        if (purchaseText.isEmpty() || monthsText.isEmpty()) {
            expiryField.setText("")
            return
        }

        val purchaseMillis = try {
            purchaseText.toMillis()
        } catch (_: Exception) {
            expiryField.setText("")
            return
        }

        val months = monthsText.toIntOrNull() ?: run {
            expiryField.setText("")
            return
        }

        val expiryMillis = Appliance.calculateExpiryDate(purchaseMillis, months)
        expiryField.setText(expiryMillis.toIsoDate())
    }

    private fun updateCalculatedExpiry() {
        if (expiryOverride.isChecked) return

        val purchaseMillis = purchaseField.text?.toString()?.trim()?.toLocalDateOrNull()?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli()
        val months = monthsField.text?.toString()?.trim()?.toIntOrNull()

        if (purchaseMillis != null && months != null && months in 1..1200) {
            val calculated = Appliance.calculateExpiryDate(purchaseMillis, months)
            expiryField.setText(calculated.toIsoDate())
            expiryField.error = null
        }
    }
}
