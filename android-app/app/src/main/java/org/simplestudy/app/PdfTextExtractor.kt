package org.simplestudy.app

import android.content.Context
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File

/**
 * Page-aware extraction result. Pages without selectable text are reported separately
 * so the UI can warn the learner without injecting warning text into study content.
 */
data class PdfExtractionResult(
    val text: String,
    val pagesWithText: List<Int>,
    val pagesWithoutText: List<Int>
)

/**
 * Extracts selectable PDF text one original page at a time.
 *
 * The content-stream order is used rather than positional sorting. Positional sorting
 * can interleave lines from separate columns in multi-column handbooks. This is a
 * conservative first repair; PDFs with unusual content streams still require review.
 * Scanned/image-only pages require OCR and are reported as pages without selectable text.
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

    fun extractPageRange(
        context: Context,
        file: File,
        startPage: Int,
        endPage: Int
    ): String = extractPageRangeWithReport(context, file, startPage, endPage).text

    fun extractPageRangeWithReport(
        context: Context,
        file: File,
        startPage: Int,
        endPage: Int
    ): PdfExtractionResult {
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
            val pagesWithText = mutableListOf<Int>()
            val pagesWithoutText = mutableListOf<Int>()

            for (pageNumber in startPage..endPage) {
                val stripper = PDFTextStripper().apply {
                    // Preserve the PDF's authored content order. Sorting by x/y position
                    // may weave together separate columns on some multi-column pages.
                    sortByPosition = false
                    setStartPage(pageNumber)
                    setEndPage(pageNumber)
                }
                val pageText = stripper.getText(document).trim()
                if (pageText.isNotBlank()) {
                    pagesWithText.add(pageNumber)
                    output.append("========== ORIGINAL PDF PAGE ")
                        .append(pageNumber)
                        .append(" ==========\n")
                        .append(pageText)
                        .append("\n\n")
                } else {
                    pagesWithoutText.add(pageNumber)
                }
            }

            return PdfExtractionResult(
                text = output.toString().trim(),
                pagesWithText = pagesWithText,
                pagesWithoutText = pagesWithoutText
            )
        }
    }
}
