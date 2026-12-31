package dev.denison.applianceloop

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.widget.Button
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.io.FileOutputStream

class DocumentViewerActivity : Activity() {
    companion object {
        const val EXTRA_DOCUMENT_FILENAME = "extra_document_filename"
        const val EXTRA_DOCUMENT_TITLE = "extra_document_title"
        private const val REQUEST_EXPORT_DOCUMENT = 4101
    }

    private var filename: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_document_viewer)

        filename = intent.getStringExtra(EXTRA_DOCUMENT_FILENAME)
        val title = intent.getStringExtra(EXTRA_DOCUMENT_TITLE) ?: getString(R.string.document_preview)
        findViewById<TextView>(R.id.documentViewerTitle).text = title

        findViewById<ImageButton>(R.id.documentViewerBack).setOnClickListener { finish() }

        val exportButton = findViewById<Button>(R.id.documentExportButton)
        exportButton.setOnClickListener { startExport() }

        val file = resolveDocument(filename)
        val status = findViewById<TextView>(R.id.documentViewerStatus)
        if (file == null) {
            status.text = getString(R.string.document_missing)
            exportButton.isEnabled = false
            findViewById<ZoomableImageView>(R.id.documentZoomView).setImageResource(R.drawable.ic_receipt)
            return
        }

        val bitmap = decodeForViewer(file)
        val view = findViewById<ZoomableImageView>(R.id.documentZoomView)
        if (bitmap == null) {
            status.text = getString(R.string.document_missing)
            exportButton.isEnabled = false
            view.setImageResource(R.drawable.ic_receipt)
        } else {
            status.text = getString(R.string.zoom_hint)
            view.setImageBitmap(bitmap)
        }
    }

    private fun resolveDocument(filename: String?): File? {
        if (filename.isNullOrBlank()) return null
        val file = File(filesDir, "photos/$filename")
        return file.takeIf { it.isFile }
    }

    private fun decodeForViewer(file: File): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1600) sample *= 2

        return BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        })
    }

    private fun startExport() {
        val file = resolveDocument(filename) ?: return
        val extension = file.extension.lowercase()
        val mime = if (extension == "png") "image/png" else "image/jpeg"
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = mime
            putExtra(Intent.EXTRA_TITLE, file.name)
        }
        startActivityForResult(intent, REQUEST_EXPORT_DOCUMENT)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_EXPORT_DOCUMENT || resultCode != RESULT_OK) return

        val destination = data?.data ?: return
        val file = resolveDocument(filename) ?: return
        try {
            contentResolver.openOutputStream(destination, "w")?.use { output ->
                file.inputStream().use { input -> input.copyTo(output) }
            } ?: throw IllegalStateException("Could not open export destination")

            Toast.makeText(this, R.string.export_success, Toast.LENGTH_SHORT).show()
        } catch (error: Exception) {
            Toast.makeText(this, R.string.export_failed, Toast.LENGTH_LONG).show()
        }
    }
}
