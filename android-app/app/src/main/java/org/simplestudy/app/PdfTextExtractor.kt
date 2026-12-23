package org.simplestudy.app

import android.content.Context
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File

/**
 * Extracts selectable text from text-based PDFs entirely on the device.
 * Scanned/image-only PDFs will need OCR, which is the next milestone.
 */
object PdfTextExtractor {
    @Volatile
    private var initialized = false

    @Synchronized
    private fun initialize(context: Context) {
        if (!initialized) {
            PDFBoxResourceLoader.init(context.applicationContext)
            initialized = true
        }
    }

    fun extract(context: Context, file: File): String {
        require(file.isFile && file.extension.equals("pdf", ignoreCase = true)) {
            "Please choose a PDF file."
        }
        initialize(context)

        PDDocument.load(file).use { document ->
            require(!document.isEncrypted) {
                "This PDF is password-protected and cannot be read yet."
            }
            val stripper = PDFTextStripper().apply {
                sortByPosition = true
            }
            return stripper.getText(document).trim()
        }
    }
}
