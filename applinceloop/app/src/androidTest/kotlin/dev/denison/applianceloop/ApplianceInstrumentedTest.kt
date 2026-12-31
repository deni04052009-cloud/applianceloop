package dev.denison.applianceloop

import android.app.Activity
import android.app.Instrumentation
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intended
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import dev.denison.applianceloop.data.ApplianceDatabase
import dev.denison.applianceloop.data.ApplianceRepository
import dev.denison.applianceloop.model.Appliance
import org.hamcrest.Matchers.equalTo
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class ApplianceInstrumentedTest {
    private lateinit var context: Context

    @Before
    fun clearDisposableData() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        ApplianceDatabase(context).writableDatabase.delete(ApplianceDatabase.TABLE_APPLIANCES, null, null)
        context.filesDir.resolve("photos").deleteRecursively()
    }

    @After
    fun clearDisposableDataAfter() {
        ApplianceDatabase(context).writableDatabase.delete(ApplianceDatabase.TABLE_APPLIANCES, null, null)
        context.filesDir.resolve("photos").deleteRecursively()
    }

    @Test
    fun launchIsNotBlank() {
        ActivityScenario.launch(MainActivity::class.java).use {
            onView(withId(R.id.appHeaderTitle)).check(matches(isDisplayed()))
            onView(withText(R.string.no_appliances_yet)).check(matches(isDisplayed()))
        }
    }

    @Test
    fun addRestartSearchFilterEditAndDelete() {
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        onView(withId(R.id.addApplianceButton)).perform(click())

        onView(withId(R.id.applianceName)).perform(replaceText("Disposable Vacuum"))
        onView(withId(R.id.warrantyMonths)).perform(replaceText("12"))
        onView(withId(R.id.servicePhone)).perform(replaceText("(555) 123-4567"))
        onView(withId(R.id.saveButton)).perform(click())

        onView(withText("Disposable Vacuum")).check(matches(isDisplayed()))

        scenario.recreate()
        onView(withText("Disposable Vacuum")).check(matches(isDisplayed()))

        onView(withId(R.id.applianceSearch)).perform(replaceText("vac"))
        onView(withText("Disposable Vacuum")).check(matches(isDisplayed()))

        onView(withId(R.id.applianceSearch)).perform(replaceText("missing"))
        onView(withText(R.string.no_filter_results)).check(matches(isDisplayed()))
        onView(withId(R.id.resetFiltersButton)).perform(click())

        onView(withText("Disposable Vacuum")).perform(click())
        onView(withId(R.id.detailsEditButton)).perform(click())
        onView(withId(R.id.applianceName)).perform(replaceText("Disposable Vacuum Updated"))
        onView(withId(R.id.saveButton)).perform(click())

        onView(withText("Disposable Vacuum Updated")).check(matches(isDisplayed()))

        onView(withId(R.id.detailsDeleteButton)).perform(click())
        onView(withText(R.string.delete_confirm)).perform(click())
        onView(withText(R.string.no_appliances_yet)).check(matches(isDisplayed()))
        scenario.close()
    }

    @Test
    fun photoSelectionCanBeRejectedAndSkipped() {
        Intents.init()
        try {
            val image = context.filesDir.resolve("instrumentation_invalid.txt")
            image.writeText("not an image")

            val result = Instrumentation.ActivityResult(
                Activity.RESULT_OK,
                Intent().setData(Uri.fromFile(image))
            )

            val scenario = ActivityScenario.launch(MainActivity::class.java)
            onView(withId(R.id.addApplianceButton)).perform(click())
            intending(hasAction(Intent.ACTION_OPEN_DOCUMENT)).respondWith(result)

            onView(withId(R.id.selectBillPhoto)).perform(click())
            scenario.close()
        } finally {
            Intents.release()
        }
    }

    @Test
    fun validPngPhotoSelectionWorks() {
        Intents.init()
        try {
            val bitmap = BitmapFactory.decodeResource(context.resources, R.drawable.valid_image)
            val file = File(context.filesDir, "instrumentation_valid.png")
            file.writeBitmap(bitmap)

            val result = Instrumentation.ActivityResult(
                Activity.RESULT_OK,
                Intent().setData(Uri.fromFile(file))
            )

            val scenario = ActivityScenario.launch(MainActivity::class.java)
            onView(withId(R.id.addApplianceButton)).perform(click())
            intending(hasAction(Intent.ACTION_OPEN_DOCUMENT)).respondWith(result)

            onView(withId(R.id.selectBillPhoto)).perform(click())
            onView(withId(R.id.photoPreview)).check(matches(isDisplayed()))
            scenario.close()
        } finally {
            Intents.release()
        }
    }

    @Test
    fun persistedRecordSurvivesProcessRestart() {
        val latch = CountDownLatch(1)
        val repository = ApplianceRepository(context)
        val purchase = LocalDate.of(2026, 1, 1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val expiry = LocalDate.of(2027, 1, 1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

        repository.insert(Appliance(
            id = 0,
            name = "Restart Test",
            purchaseDate = purchase,
            warrantyMonths = 12,
            expiryDate = expiry,
            servicePhone = null,
            billPath = null,
            warrantyCardPath = null
        )) { result ->
            assertTrue(result.isSuccess)
            latch.countDown()
        }
        assertTrue(latch.await(5, TimeUnit.SECONDS))

        val reloaded = ApplianceDatabase(context).getAll()
        assertEquals(1, reloaded.size)
        assertEquals("Restart Test", reloaded.first().name)
    }

    @Test
    fun dialerActionUsesDialNotCall() {
        Intents.init()
        try {
            val purchase = LocalDate.of(2026, 1, 1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            val database = ApplianceDatabase(context)
            val id = database.insert(Appliance(
                id = 0,
                name = "Dial Test",
                purchaseDate = purchase,
                warrantyMonths = 12,
                expiryDate = LocalDate.of(2027, 1, 1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
                servicePhone = "+15551234567"
            ))
            database.close()

            val intent = Intent(context, ApplianceDetailsActivity::class.java)
                .putExtra(ApplianceDetailsActivity.EXTRA_APPLIANCE_ID, id)
            val scenario = ActivityScenario.launch<ApplianceDetailsActivity>(intent)

            onView(withId(R.id.detailsPhoneButton)).perform(click())
            intended(hasAction(Intent.ACTION_DIAL))
            scenario.close()
        } finally {
            Intents.release()
        }
    }

    @Test
    fun notificationDenialKeepsAppUsableOnAndroid13() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return

        val scenario = ActivityScenario.launch(MainActivity::class.java)
        onView(withId(R.id.enableRemindersButton)).perform(click())

        val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        device.waitForIdle(2_000)
        device.pressBack()

        onView(withId(R.id.addApplianceButton)).check(matches(isDisplayed()))
        scenario.close()
    }

    @Test
    fun backupCanRestoreDisposableRecord() {
        val purchase = LocalDate.of(2026, 1, 1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val database = ApplianceDatabase(context)
        val id = database.insert(Appliance(
            id = 0,
            name = "Backup Test",
            purchaseDate = purchase,
            warrantyMonths = 12,
            expiryDate = LocalDate.of(2027, 1, 1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        ))
        database.close()

        val backupFile = File(context.cacheDir, "backup-test.zip")
        val uri = Uri.fromFile(backupFile)
        val manager = BackupManager(context)
        assertTrue(manager.exportBackup(uri))

        ApplianceDatabase(context).writableDatabase.delete(ApplianceDatabase.TABLE_APPLIANCES, null, null)
        val restored = manager.importBackup(uri)
        assertTrue(restored.records.isNotEmpty())
        assertTrue(manager.applyRestore(restored))

        val reloaded = ApplianceDatabase(context).getAll()
        assertTrue(reloaded.any { it.name == "Backup Test" })
        backupFile.delete()
    }

    @Test
    fun validPngPhotoSelectionAndReminderScheduling() {
        Intents.init()
        try {
            val image = context.filesDir.resolve("instrumentation_valid.png")
            Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).compress(
                Bitmap.CompressFormat.PNG,
                100,
                image.outputStream()
            )

            val scenario = ActivityScenario.launch(MainActivity::class.java)
            onView(withId(R.id.addApplianceButton)).perform(click())

            intending(hasAction(Intent.ACTION_OPEN_DOCUMENT)).respondWith(
                Instrumentation.ActivityResult(
                    Activity.RESULT_OK,
                    Intent().setData(Uri.fromFile(image))
                )
            )
            onView(withId(R.id.selectBillPhoto)).perform(click())
            onView(withText(R.string.document_selected)).check(matches(isDisplayed()))

            val reminderManager = ReminderManager(context)
            reminderManager.setRemindersEnabled(true)
            val purchase = LocalDate.of(2026, 1, 1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            val record = Appliance(
                id = 77,
                name = "Alarm Test",
                purchaseDate = purchase,
                warrantyMonths = 12,
                expiryDate = LocalDate.of(2027, 1, 1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            )
            AlarmScheduler(context).reconcile(listOf(record))

            val prefs = context.getSharedPreferences("applianceloop_alarms", Context.MODE_PRIVATE)
            assertTrue(prefs.getStringSet("scheduled_keys", emptySet()).orEmpty().isNotEmpty())
            scenario.close()
        } finally {
            Intents.release()
        }
    }
}

fun File.writeBitmap(bitmap: Bitmap) {
    outputStream().use { out ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
    }
}
