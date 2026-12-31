package dev.denison.applianceloop

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import kotlin.math.ceil

class PhotoStorage(private val context: Context) {
    data class StagedPhoto(val stagingName: String, val finalName: String)

    private val photosDir = File(context.filesDir, "photos").apply { mkdirs() }
    private val stagingDir = File(photosDir, ".staging").apply { mkdirs() }

    fun stage(uri: Uri, prefix: String): StagedPhoto {
        var extension = "jpg"
        var stagingName = ".${prefix}_${java.util.UUID.randomUUID()}.tmp"
        var stagingFile = File(stagingDir, stagingName)
        var size = 0L

        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(stagingFile).use { output ->
                val buffer = ByteArray(32 * 1024)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    size += count
                    if (size > MAX_FILE_BYTES) {
                        throw IllegalArgumentException("Image exceeds 8,000,000 bytes")
                    }
                    output.write(buffer, 0, count)
                }
            }
        } ?: throw IllegalArgumentException("Selected image could not be opened")

        val header = stagingFile.inputStream().use { it.readNBytes(8) }
        extension = when {
            header.size >= 3 && header[0].toInt() == 0xff && header[1].toInt() == 0xd8 && header[2].toInt() == 0xff -> "jpg"
            header.size == 8 && header[0].toInt() == 0x89 && header[1].toInt() == 0x50 &&
                header[2].toInt() == 0x4e && header[3].toInt() == 0x47 -> "png"
            else -> throw IllegalArgumentException("Only JPEG and PNG images are accepted")
        }

        val namedFile = File(stagingDir, stagingName.removeSuffix(".tmp") + ".$extension")
        if (!stagingFile.renameTo(namedFile)) throw IllegalStateException("Selected image could not be staged")
        stagingFile = namedFile
        stagingName = namedFile.name

        validateSignature(stagingFile, extension)

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(stagingFile.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw IllegalArgumentException("Selected image is invalid")
        }
        if (bounds.outWidth.toLong() * bounds.outHeight.toLong() > MAX_PIXELS) {
            throw IllegalArgumentException("Decoded image dimensions are too large")
        }

        createThumbnail(stagingFile, extension)

        val finalName = "${prefix}_${java.util.UUID.randomUUID()}.$extension"
        return StagedPhoto(stagingName, finalName)
    }

    fun commit(staged: StagedPhoto?): String? {
        if (staged == null) return null
        val stagedFile = File(stagingDir, staged.stagingName)
        if (!stagedFile.isFile) throw IllegalStateException("Selected image is missing")

        val finalFile = File(photosDir, staged.finalName)
        if (!finalFile.exists()) {
            stagedFile.copyTo(finalFile, overwrite = false)
        }

        return staged.finalName
    }

    fun commitPair(
        stagedBill: StagedPhoto?,
        stagedWarranty: StagedPhoto?
    ): Pair<String?, String?> {
        val billName = commit(stagedBill)
        val warrantyName = try {
            commit(stagedWarranty)
        } catch (error: Exception) {
            billName?.let { File(photosDir, it).delete() }
            throw error
        }
        return billName to warrantyName
    }

    fun hasImage(filename: String?): Boolean {
        return filename?.let { File(photosDir, it).isFile } == true
    }

    fun deleteStaged(name: String?) {
        if (name.isNullOrBlank()) return
        File(stagingDir, name).delete()
        File(stagingDir, name.substringBeforeLast('.') + "_thumb.jpg").delete()
    }

    fun deleteCommitted(filename: String?) {
        if (filename.isNullOrBlank()) return
        File(photosDir, filename).takeIf { it.isFile }?.delete()
    }

    fun cleanupAbandonedStaging() {
        stagingDir.listFiles()?.forEach { it.delete() }
    }

    private fun validateSignature(file: File, extension: String) {
        file.inputStream().use { input ->
            val header = input.readNBytes(8)
            val valid = if (extension == "png") {
                header.size == 8 && header[0].toInt() == 0x89 && header[1].toInt() == 0x50 &&
                    header[2].toInt() == 0x4e && header[3].toInt() == 0x47
            } else {
                header.size >= 3 && header[0].toInt() == 0xff && header[1].toInt() == 0xd8 && header[2].toInt() == 0xff
            }
            if (!valid) throw IllegalArgumentException("Invalid $extension image")
        }
    }

    private fun createThumbnail(file: File, extension: String) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)

        val maxSide = 512
        var sample = 1
        while (bounds.outWidth / sample > maxSide || bounds.outHeight / sample > maxSide) {
            sample *= 2
        }

        val decode = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = if (extension == "png") Bitmap.Config.ARGB_8888 else Bitmap.Config.RGB_565
        }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, decode)
            ?: throw IllegalArgumentException("Invalid or unsupported image")

        val oriented = orientBitmap(file, decoded)
        val thumbName = file.name.substringBeforeLast('.') + "_thumb.jpg"
        val thumbFile = File(stagingDir, thumbName)
        FileOutputStream(thumbFile).use { output ->
            oriented.compress(Bitmap.CompressFormat.JPEG, 82, output)
        }

        if (oriented !== decoded) decoded.recycle()
        oriented.recycle()
    }

    private fun orientBitmap(file: File, bitmap: Bitmap): Bitmap {
        val exif = ExifInterface(file.absolutePath)
        val degrees = when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }
        if (degrees == 0) return bitmap

        val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    companion object {
        const val MAX_FILE_BYTES = 8_000_000L
        const val MAX_PIXELS = 80_000_000L
    }
}
