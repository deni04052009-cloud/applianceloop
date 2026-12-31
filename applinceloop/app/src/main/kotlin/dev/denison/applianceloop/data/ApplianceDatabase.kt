package dev.denison.applianceloop.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import dev.denison.applianceloop.model.Appliance
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Stores appliance records locally in SQLite.
 *
 * Database v1 is additive and migration-safe: future upgrades must alter tables in
 * place or create new tables and never DROP appliance data.
 */
class ApplianceDatabase(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DATABASE_NAME,
    null,
    DATABASE_VERSION
) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_APPLIANCES (
                $COLUMN_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COLUMN_NAME TEXT NOT NULL CHECK(length(trim($COLUMN_NAME)) BETWEEN 1 AND 80),
                $COLUMN_PURCHASE_DATE TEXT NOT NULL
                    CHECK(length($COLUMN_PURCHASE_DATE) = 10
                      AND $COLUMN_PURCHASE_DATE GLOB '[0-9][0-9][0-9][0-9]-[0-9][0-9]-[0-9][0-9]'),
                $COLUMN_WARRANTY_MONTHS INTEGER NOT NULL
                    CHECK($COLUMN_WARRANTY_MONTHS BETWEEN 1 AND 1200),
                $COLUMN_EXPIRY_DATE TEXT NOT NULL
                    CHECK(length($COLUMN_EXPIRY_DATE) = 10
                      AND $COLUMN_EXPIRY_DATE GLOB '[0-9][0-9][0-9][0-9]-[0-9][0-9]-[0-9][0-9]'),
                $COLUMN_SERVICE_PHONE TEXT
                    CHECK($COLUMN_SERVICE_PHONE IS NULL OR
                          (($COLUMN_SERVICE_PHONE NOT GLOB '*[^0-9]*'
                            AND length($COLUMN_SERVICE_PHONE) BETWEEN 5 AND 20)
                           OR
                           (substr($COLUMN_SERVICE_PHONE, 1, 1) = '+'
                            AND substr($COLUMN_SERVICE_PHONE, 2) NOT GLOB '*[^0-9]*'
                            AND length(substr($COLUMN_SERVICE_PHONE, 2)) BETWEEN 5 AND 20))),
                $COLUMN_BILL_PATH TEXT
                    CHECK($COLUMN_BILL_PATH IS NULL OR
                          (length(trim($COLUMN_BILL_PATH)) > 0
                           AND substr($COLUMN_BILL_PATH, 1, 1) != '/'
                           AND instr($COLUMN_BILL_PATH, '/') = 0
                           AND instr($COLUMN_BILL_PATH, char(92)) = 0)),
                $COLUMN_WARRANTY_CARD_PATH TEXT
                    CHECK($COLUMN_WARRANTY_CARD_PATH IS NULL OR
                          (length(trim($COLUMN_WARRANTY_CARD_PATH)) > 0
                           AND substr($COLUMN_WARRANTY_CARD_PATH, 1, 1) != '/'
                           AND instr($COLUMN_WARRANTY_CARD_PATH, '/') = 0
                           AND instr($COLUMN_WARRANTY_CARD_PATH, char(92)) = 0)),
                $COLUMN_EXPIRY_OVERRIDE INTEGER NOT NULL DEFAULT 0
                    CHECK($COLUMN_EXPIRY_OVERRIDE IN (0, 1))
            )
            """.trimIndent()
        )

        db.execSQL(
            "CREATE INDEX IF NOT EXISTS $INDEX_EXPIRY " +
                "ON $TABLE_APPLIANCES($COLUMN_EXPIRY_DATE)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Future migrations must be additive and must preserve every appliance row.
        // Base release 1 never discards or recreates existing records.
        if (oldVersion < 1) {
            onCreate(db)
            return
        }

        // Insert future ALTER TABLE / CREATE INDEX migrations here, in version order.
        // Do not use DROP TABLE or DELETE FROM this table.
    }

    override fun onDowngrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Downgrades deliberately keep the existing schema and records intact.
        // Unknown newer columns must not be removed.
    }

    fun insert(appliance: Appliance): Long {
        val values = applianceValues(appliance)
        return writableDatabase.insertOrThrow(TABLE_APPLIANCES, null, values)
    }

    fun update(appliance: Appliance): Boolean {
        val values = applianceValues(appliance)
        val rows = writableDatabase.update(
            TABLE_APPLIANCES,
            values,
            "$COLUMN_ID = ?",
            arrayOf(appliance.id.toString())
        )
        return rows == 1
    }

    fun replaceAll(records: List<Appliance>): Boolean {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete(TABLE_APPLIANCES, null, null)
            records.forEach { appliance ->
                db.insertOrThrow(TABLE_APPLIANCES, null, applianceValues(appliance))
            }
            db.setTransactionSuccessful()
            return true
        } finally {
            db.endTransaction()
        }
    }

    fun delete(id: Long): Boolean {
        val rows = writableDatabase.delete(
            TABLE_APPLIANCES,
            "$COLUMN_ID = ?",
            arrayOf(id.toString())
        )
        return rows == 1
    }

    fun getAll(): List<Appliance> {
        readableDatabase.query(
            TABLE_APPLIANCES,
            null,
            null,
            null,
            null,
            null,
            "$COLUMN_EXPIRY_DATE ASC, $COLUMN_NAME COLLATE NOCASE ASC"
        ).use { cursor ->
            val records = mutableListOf<Appliance>()
            while (cursor.moveToNext()) {
                records += applianceFromCursor(cursor)
            }
            return records
        }
    }

    fun findById(id: Long): Appliance? {
        readableDatabase.query(
            TABLE_APPLIANCES,
            null,
            "$COLUMN_ID = ?",
            arrayOf(id.toString()),
            null,
            null,
            null,
            "1"
        ).use { cursor ->
            return if (cursor.moveToFirst()) applianceFromCursor(cursor) else null
        }
    }

    private fun applianceValues(appliance: Appliance): ContentValues {
        val purchaseIso = millisToIsoDate(appliance.purchaseDate)
        val expiryIso = if (appliance.expiryOverride) {
            millisToIsoDate(appliance.expiryDate)
        } else {
            millisToIsoDate(Appliance.calculateExpiryDate(appliance.purchaseDate, appliance.warrantyMonths))
        }

        return ContentValues().apply {
            if (appliance.id > 0L) put(COLUMN_ID, appliance.id)
            put(COLUMN_NAME, appliance.name.trim())
            put(COLUMN_PURCHASE_DATE, purchaseIso)
            put(COLUMN_WARRANTY_MONTHS, appliance.warrantyMonths)
            put(COLUMN_EXPIRY_DATE, expiryIso)
            put(COLUMN_SERVICE_PHONE, Appliance.normalizeServicePhone(appliance.servicePhone))
            put(COLUMN_BILL_PATH, appliance.billPath?.let(::relativeFilename))
            put(COLUMN_WARRANTY_CARD_PATH, appliance.warrantyCardPath?.let(::relativeFilename))
            put(COLUMN_EXPIRY_OVERRIDE, if (appliance.expiryOverride) 1 else 0)
        }
    }

    private fun applianceFromCursor(cursor: android.database.Cursor): Appliance {
        val purchaseText = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_PURCHASE_DATE))
        val expiryText = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_EXPIRY_DATE))

        return Appliance(
            id = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_ID)),
            name = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_NAME)),
            purchaseDate = isoDateToMillis(purchaseText),
            warrantyMonths = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_WARRANTY_MONTHS)),
            expiryDate = isoDateToMillis(expiryText),
            servicePhone = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_SERVICE_PHONE)),
            billPath = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_BILL_PATH)),
            warrantyCardPath = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_WARRANTY_CARD_PATH)),
            expiryOverride = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_EXPIRY_OVERRIDE)) != 0
        )
    }

    private fun relativeFilename(path: String): String {
        val trimmed = path.trim()
        require(trimmed.isNotEmpty()) { "Document filename must not be empty" }

        val filename = trimmed.replace('\\', '/').substringAfterLast('/')
        require(filename.isNotEmpty()) { "Document filename must not be empty" }
        require(!filename.contains('/') && filename != "." && filename != "..") {
            "Document path must be a relative filename"
        }
        return filename
    }

    private fun millisToIsoDate(millis: Long): String {
        require(millis >= 0L) { "Date must not be negative" }
        return LocalDate.ofInstant(Instant.ofEpochMilli(millis), ZoneOffset.UTC).toString()
    }

    private fun isoDateToMillis(isoDate: String): Long {
        return LocalDate.parse(isoDate).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }

    companion object {
        const val DATABASE_NAME = "applianceloop.db"
        const val DATABASE_VERSION = 1

        const val TABLE_APPLIANCES = "appliances"
        const val INDEX_EXPIRY = "idx_appliances_expiry_date"

        const val COLUMN_ID = "id"
        const val COLUMN_NAME = "name"
        const val COLUMN_PURCHASE_DATE = "purchase_date"
        const val COLUMN_WARRANTY_MONTHS = "warranty_months"
        const val COLUMN_EXPIRY_DATE = "expiry_date"
        const val COLUMN_SERVICE_PHONE = "service_phone"
        const val COLUMN_BILL_PATH = "bill_path"
        const val COLUMN_WARRANTY_CARD_PATH = "warranty_card_path"
        const val COLUMN_EXPIRY_OVERRIDE = "expiry_override"
    }
}
