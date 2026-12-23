package com.swagtrack.app

import com.swagtrack.app.parser.OrderEmailParser
import com.swagtrack.app.parser.PdfOrderExtractor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OrderEmailParserTest {

    @Test
    fun parsesPastedSamsungMerchStoreEmail() {
        val sample = """
            Thank you for your order at Samsung Merch Store.
            Order Information
            Order Number: 1042
            Date: Wed, Dec 09, 2026 07:54AM (EST)
            Total: $360.94
            Ordered By: Alex Rivera
            Shipping method: UPS Ground

            Image Details Qty Total
            Recycled Aluminum Pen
            With Bamboo Plunger
            (Packs of 20)
            SKU# SFSM5032-BK
            Color: Black
            2 $42.00
            Executive Aruba Pen
            (Packs of 10)
            SKU# SFSM6010-BK
            Color: Black
            2 $42.00
            6-In-1 Quest Multi Tool-Pack of 10
            SKU# SFSM6006-BL
            Color: Blue
            2 $56.00
            Earbud Cleaner Set -
            Pack of 5
            SKU# SFSM4008-WH
            Color: White
            2 $29.00
            Half Crew Sock, Pair
            SKU# SFSM1046-WH
            Color: White
            2 $19.50
            Premium Beanie
            SKU# SFSM1047-BK
            Color: Black
            5 $58.75
            Item Subtotal: $337.75
            Order total: $360.94
        """.trimIndent()

        val parsed = OrderEmailParser.parse(sample)
        assertEquals("1042", parsed.orderNumber)
        assertEquals("UPS Ground", parsed.shippingMethod)
        assertEquals(360.94, parsed.totalCost, 0.01)
        assertEquals(6, parsed.items.size)

        val first = parsed.items[0]
        assertEquals("SFSM5032-BK", first.sku)
        assertEquals("Black", first.color)
        assertEquals(2, first.orderedQty)
        assertEquals(20, first.packSize)
        assertEquals(40, first.expandedTotalUnits)

        val beanie = parsed.items.last()
        assertEquals("SFSM1047-BK", beanie.sku)
        assertEquals(5, beanie.orderedQty)
        assertEquals(1, beanie.packSize)
        assertEquals(5, beanie.expandedTotalUnits)
    }

    @Test
    fun parsesMergedPdfBoxTableLayout() {
        // Mirrors the exact sortByPosition text extraction PDFBox produces from multi-column HTML order emails,
        // including merged Date/Ordered By lines, garbled dash characters, and inline qty/price columns.
        val pdfBoxLayout = """
            Order Information
            Order Number: 1042
            Date: Wed, Dec 09, 2026 Ordered By: Alex Rivera
            07:54AM (EST) Shipping method: UPS Ground
            Total: $360.94
            Shipped To: Billed To:
            Jordan Taylor Alex Rivera
            123 Market St 456 Commerce Way
            Anywhere, US 12345 Anywhere, US 12345
            Image Details Qty Total
            Recycled Aluminum Pen
            With Bamboo Plunger
            (Packs of 20) 2 $42.00
            SKU# SFSM5032-BK
            Color: Black
            Executive Aruba Pen
            (Packs of 10)
            2 $42.00
            SKU# SFSM6010-BK
            Color: Black
            Spin Top Gel Pen With
            Stylus (Packs of 10)
            2 $34.00
            SKU# SFSM6009-BK
            Color: Black
            Wavy Spinner Fidget
            Pen with Stylus - Pack
            of 10 2 $37.00
            SKU# SFSM6003-BK
            Color: Black
            6-In-1 Quest Multi Tool${'\uFFFD'}
            Pack of 10
            2 $56.00
            SKU# SFSM6006-BL
            Color: Blue
            Earbud Cleaner Set -
            Pack of 5
            2 $29.00
            SKU# SFSM4008-WH
            Color: White
            Half Crew Sock, Pair
            SKU# SFSM1046-WH 2 $19.50
            Color: White
            Half Crew Sock, Pair
            SKU# SFSM1046-BL 2 $19.50
            Color: Blue
            Premium Beanie
            SKU# SFSM1047-BK 5 $58.75
            Color: Black
            Item Subtotal: $337.75
            Shipping (UPS Ground): $23.19
            Order Subtotal: $360.94
            Coupon Savings: $0.00
            Order total: $360.94
            Budget Used: -$360.94
        """.trimIndent()

        val parsed = OrderEmailParser.parse(pdfBoxLayout)
        assertEquals("1042", parsed.orderNumber)
        assertEquals("Wed, Dec 09, 2026", parsed.orderDate)
        assertEquals("Alex Rivera", parsed.orderedBy)
        assertEquals("UPS Ground", parsed.shippingMethod)
        assertEquals(360.94, parsed.totalCost, 0.01)
        assertEquals(9, parsed.items.size)
        assertEquals(139, parsed.items.sumOf { it.expandedTotalUnits })
        assertEquals("SFSM5032-BK", parsed.items[0].sku)
        assertEquals("SFSM1047-BK", parsed.items[8].sku)
        assertEquals(5, parsed.items[8].orderedQty)
    }

    @Test
    fun filtersProductThumbnailsFromLogosAndSpacers() {
        assertTrue(PdfOrderExtractor.isLikelyProductThumbnail(250, 250))
        assertTrue(PdfOrderExtractor.isLikelyProductThumbnail(180, 120))
        assertFalse(PdfOrderExtractor.isLikelyProductThumbnail(500, 93))
        assertFalse(PdfOrderExtractor.isLikelyProductThumbnail(1, 1))
        assertFalse(PdfOrderExtractor.isLikelyProductThumbnail(60, 60))
    }
}
