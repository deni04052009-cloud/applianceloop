package dev.denison.applianceloop

import android.content.Context
import android.net.Uri
import dev.denison.applianceloop.data.ApplianceDatabase
import dev.denison.applianceloop.model.Appliance
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class BackupManager(private val context: Context) {
    data class RestoredData(val records: List<Appliance>, val attachments: Map<String, ByteArray>)

    fun exportBackup(output: Uri): Boolean {
        val database = ApplianceDatabase(context)
        val records = database.getAll()
        database.close()

        val root = JSONObject().apply {
            put("format", FORMAT_NAME)
            put("version", FORMAT_VERSION)
            put("createdAt", LocalDate.now(ZoneOffset.UTC).toString())
            put("records", JSONArray().apply {
                records.forEach { appliance -> put(recordToJson(appliance)) }
            })
        }

        context.contentResolver.openOutputStream(output, "w")?.use { outputStream ->
            ZipOutputStream(outputStream).use { zip ->
                zip.putNextEntry(ZipEntry("backup.json"))
                zip.write(root.toString(2).toByteArray(Charsets.UTF_8))
                zip.closeEntry()

                val photosDir = File(context.filesDir, "photos")
                records.forEach { appliance ->
                    listOf(appliance.billPath, appliance.warrantyCardPath).filterNotNull().distinct().forEach { filename ->
                        val file = File(photosDir, filename)
                        if (file.isFile) {
                            zip.putNextEntry(ZipEntry("images/$filename"))
                            file.inputStream().use { it.copyTo(zip) }
                            zip.closeEntry()
                        }
                    }
                }
            }
        } ?: return false
        return true
    }

    fun importBackup(input: Uri): RestoredData {
        val archive = mutableMapOf<String, ByteArray>()
        var manifestText: String? = null
        var totalExpanded = 0L
        var entryCount = 0

        context.contentResolver.openInputStream(input)?.use { inputStream ->
            ZipInputStream(inputStream).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    entryCount++
                    if (entryCount > MAX_ENTRIES) throw IllegalArgumentException("Backup contains too many entries")
                    val name = entry.name
                    validateSafeEntry(name)

                    if (entry.isDirectory) {
                        zip.closeEntry()
                        entry = zip.nextEntry
                        continue
                    }

                    val bytes = readLimitedZip(zip, MAX_EXPANDED_BYTES - totalExpanded)
                    totalExpanded += bytes.size
                    if (totalExpanded > MAX_EXPANDED_BYTES) throw IllegalArgumentException("Backup is too large")

                    when (name) {
                        "backup.json" -> manifestText = bytes.toString(Charsets.UTF_8)
                        else -> {
                            if (!name.startsWith("images/")) throw IllegalArgumentException("Unexpected backup entry")
                            val filename = name.substringAfter("images/")
                            require(filename.isSafeRelativeFilename()) { "Unsafe image path" }
                            require(bytes.size <= 8_000_000) { "Image exceeds 8,000,000 bytes" }
                            validateImageBytes(bytes)
                            archive[filename] = bytes
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        } ?: throw IllegalArgumentException("Backup could not be opened")

        val manifest = JSONObject(manifestText ?: throw IllegalArgumentException("Backup manifest is missing"))
        require(manifest.optString("format") == FORMAT_NAME) { "Unsupported backup format" }
        require(manifest.optInt("version", -1) == FORMAT_VERSION) { "Unsupported backup version" }

        val recordsJson = manifest.optJSONArray("records")
            ?: throw IllegalArgumentException("Backup records are missing")
        require(recordsJson.length() <= MAX_RECORDS) { "Too many appliance records" }

        val records = mutableListOf<Appliance>()
        val seenIds = mutableSetOf<Long>()
        for (index in 0 until recordsJson.length()) {
            val json = recordsJson.getJSONObject(index)
            val appliance = applianceFromJson(json)
            require(seenIds.add(appliance.id)) { "Duplicate appliance ID" }

            appliance.billPath?.let { require(archive.containsKey(it)) { "Missing bill image" } }
            appliance.warrantyCardPath?.let { require(archive.containsKey(it)) { "Missing warranty card image" } }
            records += appliance
        }

        require(archive.size <= MAX_ENTRIES) { "Too many image attachments" }
        return RestoredData(records, archive)
    }

    fun applyRestore(restored: RestoredData): Boolean {
        val photosDir = File(context.filesDir, "photos").apply { mkdirs() }
        val stagedNames = mutableMapOf<String, String>()

        try {
            restored.attachments.forEach { (originalName, bytes) ->
                val extension = when {
                    jpegSignature(bytes) -> "jpg"
                    pngSignature(bytes) -> "png"
                    else -> throw IllegalArgumentException("Invalid image attachment")
                }
                val finalName = "restore_${UUID.randomUUID()}.$extension"
                val stagedFile = File(photosDir, ".restore_$finalName")
                stagedFile.outputStream().use { it.write(bytes) }
                stagedNames[originalName] = stagedFile.name
            }

            val remappedRecords = restored.records.map { appliance ->
                appliance.copy(
                    billPath = appliance.billPath?.let { stagedNames[it]?.removePrefix(".restore_") },
                    warrantyCardPath = appliance.warrantyCardPath?.let { stagedNames[it]?.removePrefix(".restore_") }
                )
            }

            stagedNames.forEach { (originalName, stagedName) ->
                val stagedFile = File(photosDir, stagedName)
                val finalName = stagedName.removePrefix(".restore_")
                val finalFile = File(photosDir, finalName)
                if (!stagedFile.renameTo(finalFile)) {
                    stagedFile.copyTo(finalFile, overwrite = false)
                    stagedFile.delete()
                }
            }

            val database = ApplianceDatabase(context)
            val success = try {
                database.replaceAll(remappedRecords)
            } catch (error: Exception) {
                false
            } finally {
                database.close()
            }

            if (!success) {
                stagedNames.values.forEach { stagedName ->
                    val finalName = stagedName.removePrefix(".restore_")
                    File(photosDir, finalName).delete()
                }
                return false
            }

            val allowedNames = remappedRecords.flatMap { listOfNotNull(it.billPath, it.warrantyCardPath) }.toSet()
            photosDir.listFiles()?.forEach { file ->
                if (file.isFile && file.name != ".staging" && !allowedNames.contains(file.name)) {
                    file.delete()
                }
            }
            AlarmScheduler(context).reconcile(remappedRecords)
            return true
        } catch (error: Exception) {
            photosDir.listFiles()?.filter { it.isFile && it.name.startsWith(".restore_") }?.forEach { it.delete() }
            stagedNames.values.forEach { stagedName ->
                val finalName = stagedName.removePrefix(".restore_")
                val file = File(photosDir, finalName)
                if (file.isFile && !restored.records.any { it.billPath == finalName || it.warrantyCardPath == finalName }) {
                    file.delete()
                }
            }
            return false
        }
    }

    private fun recordToJson(appliance: Appliance): JSONObject = JSONObject().apply {
        put("id", appliance.id)
        put("name", appliance.name)
        put("purchaseDate", millisToIso(appliance.purchaseDate))
        put("warrantyMonths", appliance.warrantyMonths)
        put("expiryDate", millisToIso(appliance.expiryDate))
        put("servicePhone", appliance.servicePhone ?: JSONObject.NULL)
        put("billPath", appliance.billPath ?: JSONObject.NULL)
        put("warrantyCardPath", appliance.warrantyCardPath ?: JSONObject.NULL)
        put("expiryOverride", appliance.expiryOverride)
    }

    private fun applianceFromJson(json: JSONObject): Appliance {
        val id = json.optLong("id", -1L)
        require(id >= 0L) { "Invalid appliance ID" }
        val name = json.optString("name").trim()
        require(name.length in 1..80) { "Invalid appliance name" }

        val purchaseText = json.optString("purchaseDate")
        val expiryText = json.optString("expiryDate")
        val purchase = LocalDate.parse(purchaseText)
        val expiry = LocalDate.parse(expiryText)
        require(!purchase.isAfter(LocalDate.now(ZoneOffset.UTC))) { "Purchase date is in the future" }

        val months = json.optInt("warrantyMonths", 0)
        require(months in 1..1200) { "Invalid warranty months" }

        val override = json.optBoolean("expiryOverride", false)
        require(!expiry.isBefore(purchase)) { "Expiry is before purchase" }

        val servicePhone = json.opt("servicePhone").takeUnless { it == JSONObject.NULL }?.toString()
        val billPath = json.opt("billPath").takeUnless { it == JSONObject.NULL }?.toString()
        val warrantyCardPath = json.opt("warrantyCardPath").takeUnless { it == JSONObject.NULL }?.toString()

        require(billPath?.isSafeRelativeFilename() != false) { "Unsafe bill path" }
        require(warrantyCardPath?.isSafeRelativeFilename() != false) { "Unsafe warranty card path" }

        return Appliance(
            id = id,
            name = name,
            purchaseDate = purchase.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            warrantyMonths = months,
            expiryDate = expiry.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            servicePhone = Appliance.normalizeServicePhone(servicePhone),
            billPath = billPath,
            warrantyCardPath = warrantyCardPath,
            expiryOverride = override
        )
    }

    private fun readLimitedZip(zip: ZipInputStream, remaining: Long): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(32 * 1024)
        var total = 0
        while (true) {
            val count = zip.read(buffer)
            if (count < 0) break
            total += count
            if (total > remaining || total > MAX_EXPANDED_BYTES) throw IllegalArgumentException("Backup expansion is too large")
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }

    private fun validateSafeEntry(name: String) {
        require(name.isNotBlank()) { "Unsafe archive entry" }
        require(!name.startsWith("/") && !name.contains("\\")) { "Unsafe archive entry" }
        require(!name.split('/').any { it == ".." || it == "." }) { "Unsafe archive entry" }
    }

    private fun validateImageBytes(bytes: ByteArray) {
        require(jpegSignature(bytes) || pngSignature(bytes)) { "Unsupported attachment type" }
    }

    private fun jpegSignature(bytes: ByteArray) =
        bytes.size >= 3 && bytes[0].toInt() == 0xff && bytes[1].toInt() == 0xd8 && bytes[2].toInt() == 0xff

    private fun pngSignature(bytes: ByteArray) =
        bytes.size >= 8 && bytes[0].toInt() == 0x89 && bytes[1].toInt() == 0x50 &&
            bytes[2].toInt() == 0x4e && bytes[3].toInt() == 0x47

    private fun millisToIso(millis: Long): String =
        LocalDate.ofInstant(java.time.Instant.ofEpochMilli(millis), ZoneOffset.UTC).toString()

    private fun String.isSafeRelativeFilename(): Boolean =
        isNotBlank() && this == trim() && !contains('/') && !contains('\\') && this != "." && this != ".."

    companion object {
        const val FORMAT_NAME = "applianceloop-backup"
        const val FORMAT_VERSION = 1
        private const val MAX_RECORDS = 10_000
        private const val MAX_ENTRIES = 2_000
        private const val MAX_EXPANDED_BYTES = 64L * 1024 * 1024
    }
}
