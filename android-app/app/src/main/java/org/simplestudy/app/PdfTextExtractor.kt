package org.simplestudy.app

import android.content.Context
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File

/**
 * Extracts selectable PDF text one original page at a time.
 * Scanned/image-only pages require OCR and are not interpreted as text.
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

    fun extractPageRange(context: Context, file: File, startPage: Int, endPage: Int): String {
        require(file.isFile && file.extension.equals("pdf", ignoreCase = true)) {
            "Please choose a PDF file."
        }
        require(startPage >= 1 && endPage >= startPage) {
            "Please choose a valid page range."
        }
        initialize(context)

        PDDocument.load(file).use { document ->
            require(!document.isEncrypted) {
                "This PDF is password-protected and cannot be read yet."
            }
            require(endPage <= document.numberOfPages) {
                "The ending page is beyond this document's ${document.numberOfPages} pages."
            }

            val output = StringBuilder()
            for (pageNumber in startPage..endPage) {
                val stripper = PDFTextStripper().apply {
                    sortByPosition = true
                    setStartPage(pageNumber)
                    setEndPage(pageNumber)
                }
                val pageText = stripper.getText(document).trim()
                if (pageText.isNotBlank()) {
                    output.append("========== ORIGINAL PDF PAGE ")
                        .append(pageNumber)
                        .append(" ==========\n")
                        .append(pageText)
                        .append("\n\n")
                }
            }
            return output.toString().trim()
        }
    }
}
