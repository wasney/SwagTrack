package com.swagtrack.app.parser

/**
 * Pure-Kotlin parser for Samsung Merch Store (noreply@shopepromos.com) order confirmation emails
 * — works identically on text extracted from Outlook PDFs AND text copy-pasted from Outlook for Android.
 */
data class ParsedOrderLine(
    val name: String,
    val sku: String = "",
    val color: String = "",
    val size: String = "",
    val orderedQty: Int = 1,
    val packSize: Int = 1,
    val lineTotal: Double = 0.0,
    val thumbnailIndex: Int? = null
) {
    val expandedTotalUnits: Int get() = orderedQty * packSize
}

data class ParsedOrder(
    val orderNumber: String = "",
    val orderDate: String = "",
    val orderedBy: String = "",
    val shippingMethod: String = "",
    val totalCost: Double = 0.0,
    val items: List<ParsedOrderLine> = emptyList()
)

object OrderEmailParser {
    private val ORDER_NUMBER_REGEX = Regex(
        """(?i)(?:Order\s*(?:Number|#|Confirmation\s*#)\s*:?\s*#?\s*)([A-Z0-9-]{3,20})"""
    )
    private val ORDER_DATE_REGEX = Regex(
        """(?i)Date:\s*([^\r\n]+)"""
    )
    private val ORDERED_BY_REGEX = Regex(
        """(?i)Ordered\s*By:\s*([^\r\n]+)"""
    )
    private val SHIPPING_REGEX = Regex(
        """(?i)Shipping\s*method:\s*([^\r\n]+)"""
    )
    private val ORDER_TOTAL_REGEX = Regex(
        """(?i)(?:Order\s*total|Total)\s*:\s*\$?\s*([0-9,]+\.\d{2})"""
    )
    private val SKU_LINE_REGEX = Regex(
        """(?i)SKU\s*#?\s*:?\s*([A-Z0-9][A-Z0-9\-_/]{2,})"""
    )
    private val COLOR_REGEX = Regex(
        """(?i)Color\s*:\s*([^\r\n$]+)"""
    )
    private val SIZE_REGEX = Regex(
        """(?i)Size\s*:\s*([^\r\n$]+)"""
    )
    private val PACK_SIZE_REGEX = Regex(
        """(?i)(?:packs?\s*of|set\s*of|box\s*of|case\s*of|pk\s*of|\bpk)\s*[:\-]?\s*(\d{1,4})\b"""
    )
    private val QTY_AND_PRICE_REGEX = Regex(
        """(?:^|\s)(\d{1,5})\s+\$\s*([0-9,]+\.\d{2})\b"""
    )
    private val PRICE_ONLY_REGEX = Regex(
        """\$\s*([0-9,]+\.\d{2})\b"""
    )
    private val PURE_INT_REGEX = Regex("""^\d{1,5}$""")

    private val STOP_MARKERS = listOf(
        "item subtotal",
        "shipping (",
        "order subtotal",
        "coupon savings",
        "order total",
        "budget used"
    )

    private val HEADER_NOISE_PREFIXES = listOf(
        "image",
        "details",
        "qty",
        "total",
        "billed to",
        "shipped to",
        "order information",
        "thank you for your order",
        "united states"
    )

    fun parse(rawText: String): ParsedOrder {
        val normalized = rawText
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace('\u00A0', ' ')
            .replace('\uFFFD', '-') // Handle garbled dash (e.g. "ToolPack of 10")

        val orderNumber = ORDER_NUMBER_REGEX.find(normalized)?.groupValues?.get(1)?.trim().orEmpty()
        val orderDate = ORDER_DATE_REGEX.find(normalized)?.groupValues?.get(1)?.trim()
            ?.substringBefore("Ordered By")?.trim().orEmpty()
        val orderedBy = ORDERED_BY_REGEX.find(normalized)?.groupValues?.get(1)?.trim()
            ?.substringBefore("Shipping")?.trim().orEmpty()
        val shippingMethod = SHIPPING_REGEX.find(normalized)?.groupValues?.get(1)?.trim().orEmpty()
        val totalMatches = ORDER_TOTAL_REGEX.findAll(normalized).toList()
        val totalCost = totalMatches.lastOrNull()?.groupValues?.get(1)
            ?.replace(",", "")?.toDoubleOrNull() ?: 0.0

        val items = parseLineItems(normalized)

        return ParsedOrder(
            orderNumber = orderNumber,
            orderDate = orderDate,
            orderedBy = orderedBy,
            shippingMethod = shippingMethod,
            totalCost = if (totalCost > 0.0) totalCost else items.sumOf { it.lineTotal },
            items = items
        )
    }

    fun detectPackSize(itemName: String): Int {
        val match = PACK_SIZE_REGEX.find(itemName) ?: return 1
        return match.groupValues[1].toIntOrNull()?.takeIf { it in 2..500 } ?: 1
    }

    private fun parseLineItems(text: String): List<ParsedOrderLine> {
        val allLines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (allLines.isEmpty()) return emptyList()

        // Find every line containing "SKU#" — Samsung Merch Store emails always have one SKU line per item!
        val skuIndices = allLines.indices.filter { idx -> SKU_LINE_REGEX.containsMatchIn(allLines[idx]) }
        if (skuIndices.isEmpty()) {
            return parseFallbackWithoutSkus(allLines)
        }

        // Determine where the item table starts (right after the "Image Details Qty Total" header if present)
        val tableHeaderIdx = allLines.indexOfFirst { line ->
            val low = line.lowercase()
            low.contains("details") && (low.contains("qty") || low.contains("total") || low.contains("image"))
        }

        val parsed = mutableListOf<ParsedOrderLine>()

        skuIndices.forEachIndexed { itemIdx, skuLineIdx ->
            val skuLine = allLines[skuLineIdx]
            val sku = SKU_LINE_REGEX.find(skuLine)?.groupValues?.get(1)?.trim()?.uppercase().orEmpty()

            // Search upward from skuLineIdx to collect multi-line item title
            val prevBoundary = if (itemIdx == 0) {
                if (tableHeaderIdx in 0 until skuLineIdx) tableHeaderIdx else (skuLineIdx - 5).coerceAtLeast(-1)
            } else {
                // Stop after the previous item's trailing metadata (Color / Size / Qty / Price)
                findEndOfPreviousItem(allLines, skuIndices[itemIdx - 1], skuLineIdx)
            }

            val nameLines = mutableListOf<String>()
            for (i in (prevBoundary + 1) until skuLineIdx) {
                val candidate = allLines[i]
                if (isNoiseLine(candidate)) continue
                // Skip pure qty/price lines belonging to previous item
                if (QTY_AND_PRICE_REGEX.matches(candidate) || PURE_INT_REGEX.matches(candidate) || PRICE_ONLY_REGEX.matches(candidate)) {
                    continue
                }
                // Strip trailing qty & price if PDFBox merged columns onto the same line as the item name!
                val cleaned = stripInlineQtyPrice(candidate)
                if (cleaned.isNotBlank() && !isNoiseLine(cleaned)) {
                    nameLines.add(cleaned)
                }
            }

            // Look from skuLineIdx..nextSkuIdx for Color, Size, Qty, and Line Total
            val nextLimit = if (itemIdx + 1 < skuIndices.size) skuIndices[itemIdx + 1] else allLines.size
            var color = ""
            var size = ""
            var qty: Int? = null
            var lineTotal: Double? = null

            // Also check lines between prevBoundary+1 and skuLineIdx in case PDFBox placed Qty & $Total on the first name line or SKU line
            for (i in (prevBoundary + 1)..skuLineIdx) {
                val m = QTY_AND_PRICE_REGEX.find(allLines[i])
                if (m != null) {
                    qty = m.groupValues[1].toIntOrNull()
                    lineTotal = m.groupValues[2].replace(",", "").toDoubleOrNull()
                }
            }

            // Scan downward after SKU line until next item's title starts or subtotal footer hits
            var stopScan = false
            for (i in (skuLineIdx + 1) until nextLimit) {
                if (stopScan) break
                val line = allLines[i]
                val low = line.lowercase()
                if (STOP_MARKERS.any { low.startsWith(it) || low.contains("item subtotal") }) {
                    break
                }

                val colorMatch = COLOR_REGEX.find(line)
                if (colorMatch != null && color.isEmpty()) {
                    color = stripInlineQtyPrice(colorMatch.groupValues[1]).trim()
                    val qp = QTY_AND_PRICE_REGEX.find(line)
                    if (qp != null && qty == null) {
                        qty = qp.groupValues[1].toIntOrNull()
                        lineTotal = qp.groupValues[2].replace(",", "").toDoubleOrNull()
                    }
                    continue
                }

                val sizeMatch = SIZE_REGEX.find(line)
                if (sizeMatch != null && size.isEmpty()) {
                    size = stripInlineQtyPrice(sizeMatch.groupValues[1]).trim()
                    val qp = QTY_AND_PRICE_REGEX.find(line)
                    if (qp != null && qty == null) {
                        qty = qp.groupValues[1].toIntOrNull()
                        lineTotal = qp.groupValues[2].replace(",", "").toDoubleOrNull()
                    }
                    continue
                }

                val qpMatch = QTY_AND_PRICE_REGEX.find(line)
                if (qpMatch != null && qty == null) {
                    qty = qpMatch.groupValues[1].toIntOrNull()
                    lineTotal = qpMatch.groupValues[2].replace(",", "").toDoubleOrNull()
                    stopScan = true
                    continue
                }

                if (PURE_INT_REGEX.matches(line) && qty == null) {
                    qty = line.toIntOrNull()
                    continue
                }

                val priceMatch = PRICE_ONLY_REGEX.find(line)
                if (priceMatch != null && lineTotal == null && line.length <= 16) {
                    lineTotal = priceMatch.groupValues[1].replace(",", "").toDoubleOrNull()
                    stopScan = true
                    continue
                }

                // If we already captured color/qty and hit plain alphabetic text, that's the next item's name!
                if (color.isNotEmpty() && qty != null) {
                    break
                }
            }

            val rawName = nameLines.joinToString(" ")
                .replace(Regex("\\s+"), " ")
                .replace("- ", "-")
                .replace(" -", " - ")
                .replace(Regex("\\s+-\\s+"), " - ")
                .trim()
                .ifBlank { "Swag Item ($sku)" }

            val packSize = detectPackSize(rawName)

            parsed.add(
                ParsedOrderLine(
                    name = rawName,
                    sku = sku,
                    color = color,
                    size = size,
                    orderedQty = (qty ?: 1).coerceAtLeast(1),
                    packSize = packSize,
                    lineTotal = lineTotal ?: 0.0,
                    thumbnailIndex = itemIdx
                )
            )
        }

        return parsed
    }

    private fun findEndOfPreviousItem(lines: List<String>, prevSkuIdx: Int, currentSkuIdx: Int): Int {
        var boundary = prevSkuIdx
        for (i in (prevSkuIdx + 1) until currentSkuIdx) {
            val line = lines[i]
            val low = line.lowercase()
            when {
                COLOR_REGEX.containsMatchIn(line) -> boundary = i
                SIZE_REGEX.containsMatchIn(line) -> boundary = i
                QTY_AND_PRICE_REGEX.matches(line) -> {
                    boundary = i
                    return boundary
                }
                PURE_INT_REGEX.matches(line) -> boundary = i
                PRICE_ONLY_REGEX.matches(line) -> {
                    boundary = i
                    return boundary
                }
                STOP_MARKERS.any { low.startsWith(it) } -> return i
                else -> {
                    // As soon as we see non-metadata text after Color/Size/Price, the next item's name has begun!
                    if (boundary > prevSkuIdx) return boundary
                }
            }
        }
        return boundary
    }

    private fun stripInlineQtyPrice(text: String): String {
        return text
            .replace(QTY_AND_PRICE_REGEX, "")
            .replace(PRICE_ONLY_REGEX, "")
            .trim()
    }

    private fun isNoiseLine(line: String): Boolean {
        val low = line.lowercase()
        if (HEADER_NOISE_PREFIXES.any { low == it || low.startsWith("$it ") || low.startsWith("$it:") }) {
            return true
        }
        if (low.contains("@") || low.startsWith("http") || low.matches(Regex("^\\d{10}$"))) {
            return true
        }
        if (STOP_MARKERS.any { low.startsWith(it) }) return true
        return false
    }

    private fun parseFallbackWithoutSkus(lines: List<String>): List<ParsedOrderLine> {
        val result = mutableListOf<ParsedOrderLine>()
        lines.forEachIndexed { idx, line ->
            val low = line.lowercase()
            if (STOP_MARKERS.any { low.contains(it) }) return@forEachIndexed
            val qp = QTY_AND_PRICE_REGEX.find(line)
            if (qp != null) {
                val cleanedName = stripInlineQtyPrice(line).ifBlank {
                    lines.getOrNull(idx - 1)?.takeIf { !isNoiseLine(it) }.orEmpty()
                }
                if (cleanedName.length >= 3 && !isNoiseLine(cleanedName)) {
                    result.add(
                        ParsedOrderLine(
                            name = cleanedName,
                            orderedQty = qp.groupValues[1].toIntOrNull() ?: 1,
                            packSize = detectPackSize(cleanedName),
                            lineTotal = qp.groupValues[2].replace(",", "").toDoubleOrNull() ?: 0.0,
                            thumbnailIndex = result.size
                        )
                    )
                }
            }
        }
        return result
    }
}
