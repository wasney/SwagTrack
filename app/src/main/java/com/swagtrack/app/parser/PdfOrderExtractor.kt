package com.swagtrack.app.parser

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.swagtrack.app.util.PhotoStorage
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDResources
import com.tom_roush.pdfbox.pdmodel.graphics.form.PDFormXObject
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class PdfOrderExtraction(
    val parsedOrder: ParsedOrder,
    val rawText: String,
    val savedThumbnailPaths: Map<Int, String> // item index -> local saved jpg path
)

object PdfOrderExtractor {
    @Volatile
    private var initialized = false

    fun ensureInitialized(context: Context) {
        if (!initialized) {
            synchronized(this) {
                if (!initialized) {
                    PDFBoxResourceLoader.init(context.applicationContext)
                    initialized = true
                }
            }
        }
    }

    suspend fun extractFromUri(context: Context, pdfUri: Uri): PdfOrderExtraction =
        withContext(Dispatchers.IO) {
            ensureInitialized(context)

            val inputStream = context.contentResolver.openInputStream(pdfUri)
                ?: throw IllegalArgumentException("Could not open selected PDF file")

            inputStream.use { stream ->
                PDDocument.load(stream).use { document ->
                    val stripper = PDFTextStripper().apply {
                        sortByPosition = true
                    }
                    val extractedText = stripper.getText(document)
                    val parsedOrder = OrderEmailParser.parse(extractedText)

                    // Extract product thumbnail images in page order, skipping header logos & 1x1 spacers
                    val thumbnails = mutableListOf<Bitmap>()
                    for (page in document.pages) {
                        collectProductImages(page.resources, thumbnails)
                    }

                    val savedPaths = mutableMapOf<Int, String>()
                    parsedOrder.items.forEachIndexed { index, _ ->
                        val bmp = thumbnails.getOrNull(index)
                        if (bmp != null) {
                            val path = PhotoStorage.saveBitmap(context, bmp, prefix = "order_thumb")
                            savedPaths[index] = path
                        }
                    }
                    thumbnails.forEach { if (!it.isRecycled) it.recycle() }

                    PdfOrderExtraction(
                        parsedOrder = parsedOrder,
                        rawText = extractedText,
                        savedThumbnailPaths = savedPaths
                    )
                }
            }
        }

    private fun collectProductImages(resources: PDResources?, out: MutableList<Bitmap>) {
        if (resources == null) return
        val names: Iterable<COSName> = resources.xObjectNames ?: return
        for (name in names) {
            try {
                val xObj = resources.getXObject(name)
                when (xObj) {
                    is PDImageXObject -> {
                        val w = xObj.width
                        val h = xObj.height
                        if (isLikelyProductThumbnail(w, h)) {
                            val bmp = xObj.image
                            if (bmp != null) {
                                out.add(bmp)
                            }
                        }
                    }
                    is PDFormXObject -> {
                        collectProductImages(xObj.resources, out)
                    }
                }
            } catch (_: Exception) {
                // Skip malformed or alpha-mask-only image objects gracefully
            }
        }
    }

    /**
     * Samsung Merch Store PDFs embed 250x250 square product thumbnails, while logos are wide (500x93)
     * and layout spacers are 1x1. Filtering for >= 80px and roughly square aspect ratios keeps only product images.
     */
    internal fun isLikelyProductThumbnail(width: Int, height: Int): Boolean {
        if (width < 80 || height < 80) return false
        val aspect = maxOf(width, height).toFloat() / minOf(width, height).toFloat()
        return aspect <= 1.8f
    }
}
