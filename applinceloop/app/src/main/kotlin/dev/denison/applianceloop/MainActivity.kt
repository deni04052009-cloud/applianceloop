package dev.denison.applianceloop

import android.Manifest
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.widget.AdapterView
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ListView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import dev.denison.applianceloop.data.ApplianceRepository
import dev.denison.applianceloop.model.Appliance
import dev.denison.applianceloop.model.WarrantyStatus
import dev.denison.applianceloop.model.calculateWarrantyStatus
import dev.denison.applianceloop.model.sortAppliancesForDashboard
import dev.denison.applianceloop.ui.ApplianceAdapter
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class MainActivity : Activity() {
    private lateinit var repository: ApplianceRepository
    private var appliances: List<Appliance> = emptyList()
    private var allAppliances: List<Appliance> = emptyList()

    private var dashboardDate = LocalDate.now(ZoneOffset.UTC)
    private var isDateReceiverRegistered = false

    private lateinit var applianceAdapter: ApplianceAdapter

    private lateinit var reminderManager: ReminderManager

    private val dateChangeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val currentDate = LocalDate.now(ZoneOffset.UTC)
            if (currentDate != dashboardDate) {
                dashboardDate = currentDate
                loadAppliances()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        repository = ApplianceRepository(this)

        findViewById<ImageButton>(R.id.backupAction).setOnClickListener {
            startActivity(Intent(this, BackupActivity::class.java))
        }

        findViewById<Button>(R.id.addApplianceButton).setOnClickListener { openAddEdit() }
        findViewById<Button>(R.id.emptyAddApplianceButton).setOnClickListener { openAddEdit() }

        findViewById<ListView>(R.id.applianceList).setOnItemClickListener { _, _, position, _ ->
            val appliance = appliances.getOrNull(position) ?: return@setOnItemClickListener
            startActivity(Intent(this, ApplianceDetailsActivity::class.java).apply {
                putExtra(ApplianceDetailsActivity.EXTRA_APPLIANCE_ID, appliance.id)
            })
        }

        val applianceList = findViewById<ListView>(R.id.applianceList)
        applianceAdapter = ApplianceAdapter(this)
        applianceList.adapter = applianceAdapter

        val searchField = findViewById<EditText>(R.id.applianceSearch)
        searchField.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) = applyFilters()
        })

        findViewById<Spinner>(R.id.statusSelector).onItemSelectedListener =
            object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                    applyFilters()
                }
                override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            }

        findViewById<Button>(R.id.resetFiltersButton).setOnClickListener { resetFilters() }
        applianceList.emptyView = findViewById(R.id.applianceEmptyState)

        reminderManager = ReminderManager(this)
        reminderManager.ensureChannel()

        setupReminderControls()

        loadAppliances()
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        registerReceiver(dateChangeReceiver, filter)
        isDateReceiverRegistered = true
    }

    override fun onResume() {
        super.onResume()
        val currentDate = LocalDate.now(ZoneOffset.UTC)
        if (::repository.isInitialized && currentDate != dashboardDate) {
            dashboardDate = currentDate
        }
        if (::repository.isInitialized) loadAppliances()
    }

    override fun onStop() {
        if (isDateReceiverRegistered) {
            unregisterReceiver(dateChangeReceiver)
            isDateReceiverRegistered = false
        }
        super.onStop()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (!isChangingConfigurations) {
            repository.close()
        }
    }

    private fun openAddEdit(applianceId: Long? = null) {
        val intent = Intent(this, AddEditActivity::class.java)
        if (applianceId != null) {
            intent.putExtra(AddEditActivity.EXTRA_APPLIANCE_ID, applianceId)
        }
        startActivity(intent)
    }

    private fun loadAppliances() {
        repository.list { result ->
            val applianceList = findViewById<ListView>(R.id.applianceList)

            result.onSuccess { records ->
                dashboardDate = LocalDate.now(ZoneOffset.UTC)
                allAppliances = sortAppliancesForDashboard(records, dashboardDate)
                applyFilters()

                val unexpiredAppliances = allAppliances.mapNotNull { appliance ->
                    val expiry = Instant.ofEpochMilli(appliance.expiryDate)
                        .atZone(ZoneOffset.UTC)
                        .toLocalDate()
                    val status = calculateWarrantyStatus(dashboardDate, expiry)
                    if (status == WarrantyStatus.EXPIRED) null else appliance to expiry
                }

                val expiringSoonCount = unexpiredAppliances.count { (_, expiry) ->
                    calculateWarrantyStatus(dashboardDate, expiry) == WarrantyStatus.EXPIRING_SOON
                }

                val underWarrantyCount = unexpiredAppliances.size

                val overviewText = when {
                    allAppliances.isEmpty() -> "No appliances yet • 0 expiring soon • 0 under warranty"
                    underWarrantyCount == 0 -> "All warranties expired • $expiringSoonCount expiring soon • 0 under warranty"
                    else -> {
                        val nearestExpiry = unexpiredAppliances
                            .map { (_, expiry) -> expiry }
                            .minOrNull() ?: dashboardDate
                        val daysLeft = java.time.temporal.ChronoUnit.DAYS.between(dashboardDate, nearestExpiry)
                        val nearestLabel = when {
                            daysLeft == 0L -> "Expires today"
                            daysLeft == 1L -> "1 day left"
                            else -> "$daysLeft days left"
                        }
                        "$nearestLabel • $expiringSoonCount expiring soon • $underWarrantyCount under warranty"
                    }
                }

                findViewById<android.widget.TextView>(R.id.warrantyOverviewText).text = overviewText

                AlarmScheduler(this@MainActivity).reconcile(records)
            }.onFailure {
                allAppliances = emptyList()
                appliances = emptyList()
                applianceAdapter.update(emptyList(), dashboardDate)
                findViewById<android.widget.TextView>(R.id.warrantyOverviewText).text =
                    getString(R.string.warranty_overview_placeholder)
            }
        }
    }

    private fun applyFilters() {
        val searchField = findViewById<EditText>(R.id.applianceSearch)
        val statusSelector = findViewById<Spinner>(R.id.statusSelector)
        val query = searchField.text?.toString()?.trim().orEmpty()
            .lowercase(java.util.Locale.ROOT)

        appliances = allAppliances.filter { appliance ->
            val nameMatches = query.isEmpty() || appliance.name
                .lowercase(java.util.Locale.ROOT)
                .contains(query)

            val statusMatches = when (statusSelector.selectedItemPosition) {
                1 -> {
                    val expiry = appliance.expiryDate.toLocalDateUtc()
                    calculateWarrantyStatus(dashboardDate, expiry) == WarrantyStatus.ACTIVE
                }
                2 -> {
                    val expiry = appliance.expiryDate.toLocalDateUtc()
                    calculateWarrantyStatus(dashboardDate, expiry) == WarrantyStatus.EXPIRING_SOON
                }
                3 -> {
                    val expiry = appliance.expiryDate.toLocalDateUtc()
                    calculateWarrantyStatus(dashboardDate, expiry) == WarrantyStatus.EXPIRED
                }
                else -> true
            }

            nameMatches && statusMatches
        }

        applianceAdapter.update(appliances, dashboardDate)

        val emptyTitle = findViewById<TextView>(R.id.emptyStateTitle)
        val emptySubtitle = findViewById<TextView>(R.id.emptyStateSubtitle)
        val emptyAction = findViewById<Button>(R.id.emptyAddApplianceButton)

        if (appliances.isEmpty() && allAppliances.isNotEmpty()) {
            emptyTitle.setText(R.string.no_filter_results)
            emptySubtitle.setText(R.string.no_filter_results_detail)
            emptyAction.setText(R.string.reset_filters)
            emptyAction.setOnClickListener { resetFilters() }
        } else if (appliances.isEmpty()) {
            emptyTitle.setText(R.string.no_appliances_yet)
            emptySubtitle.setText(R.string.start_with_purchase_data)
            emptyAction.setText(R.string.add_first_appliance)
            emptyAction.setOnClickListener { openAddEdit() }
        }
    }

    private fun resetFilters() {
        findViewById<EditText>(R.id.applianceSearch).setText("")
        findViewById<Spinner>(R.id.statusSelector).setSelection(0)
        applyFilters()
    }

    private fun Long.toLocalDateUtc(): LocalDate =
        Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

    private fun setupReminderControls() {
        val enableButton = findViewById<Button>(R.id.enableRemindersButton)
        val settingsButton = findViewById<Button>(R.id.notificationSettingsButton)

        fun refreshLabel() {
            enableButton.setText(
                if (reminderManager.remindersEnabled()) R.string.disable_reminders
                else R.string.enable_reminders
            )
        }

        refreshLabel()

        enableButton.setOnClickListener {
            if (reminderManager.remindersEnabled()) {
                reminderManager.setRemindersEnabled(false)
                AlarmScheduler(this).reconcile(allAppliances)
                Toast.makeText(this, R.string.reminders_disabled, Toast.LENGTH_SHORT).show()
                refreshLabel()
                return@setOnClickListener
            }

            reminderManager.ensureChannel()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissions(
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    ReminderManager.NOTIFICATION_PERMISSION_REQUEST
                )
            } else {
                reminderManager.setRemindersEnabled(true)
                AlarmScheduler(this).reconcile(allAppliances)
                Toast.makeText(this, R.string.reminders_enabled, Toast.LENGTH_SHORT).show()
                refreshLabel()
            }
        }

        settingsButton.setOnClickListener {
            reminderManager.openNotificationSettings()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != ReminderManager.NOTIFICATION_PERMISSION_REQUEST) return

        val granted = grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED
        reminderManager.setRemindersEnabled(granted)

        if (granted) {
            AlarmScheduler(this).reconcile(allAppliances)
            Toast.makeText(this, R.string.reminders_enabled, Toast.LENGTH_SHORT).show()
        } else {
            AlarmScheduler(this).reconcile(allAppliances)
            Toast.makeText(this, R.string.reminders_permission_denied, Toast.LENGTH_LONG).show()
        }

        findViewById<Button>(R.id.enableRemindersButton).setText(
            if (granted) R.string.disable_reminders else R.string.enable_reminders
        )
    }
}
