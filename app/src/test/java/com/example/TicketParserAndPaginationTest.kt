package com.example

import com.example.domain.model.PdfPagination
import com.example.domain.model.PdfTemplate
import com.example.domain.parser.TicketTextParser
import com.example.domain.util.FormatUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TicketParserAndPaginationTest {

    @Test
    fun `pagination default 50 tickets per page`() {
        assertEquals(0, PdfPagination.pageCount(0, 50))
        assertEquals(1, PdfPagination.pageCount(1, 50))
        assertEquals(1, PdfPagination.pageCount(50, 50))
        assertEquals(2, PdfPagination.pageCount(51, 50))
        assertEquals(10, PdfPagination.pageCount(500, 50))
        assertEquals(40, PdfPagination.pageCount(2000, 50))

        assertEquals(1, PdfTemplate.A4_50.pageCount(50))
        assertEquals(2, PdfTemplate.A4_50.pageCount(51))
        assertEquals(10, PdfTemplate.A4_50.pageCount(500))
    }

    @Test
    fun `a4 default 5x10 geometry matches spec dimensions`() {
        val tpl = PdfTemplate.A4_50
        assertEquals(5, tpl.columns)
        assertEquals(10, tpl.rows)
        assertEquals(50, tpl.ticketsPerPage)
        assertEquals(38.0f, tpl.ticketWidthMm, 0.05f)
        assertEquals(26.95f, tpl.ticketHeightMm, 0.1f)
    }

    @Test
    fun `parse mikhmon format with blank lines and extra spaces`() {
        val sample = """
            
              SOUL RESTO 1[1]  
            Code Ticket
              3h12utn379  
            3h CFA 100.00

            SOUL RESTO 1 [2]
            Code Ticket
            3h88kpa102
            3h CFA 100.00

            SOUL RESTO 1[4]
            Code Ticket
            3h99xyz444
            3h CFA 100.00
        """.trimIndent()

        val result = TicketTextParser.parseMikhmon(sample)

        assertEquals(3, result.detectedTickets.size)
        assertTrue(result.unrecognizedLines.isEmpty())
        assertEquals("SOUL RESTO 1", result.detectedWifiName)
        assertEquals("3h", result.detectedDuration)
        assertEquals("CFA", result.detectedCurrency)
        assertEquals("100.00", result.detectedPrice)
        assertEquals(listOf(3), result.missingNumbers)

        val first = result.detectedTickets[0]
        assertEquals(1, first.number)
        assertEquals("3h12utn379", first.code)
        assertEquals("SOUL RESTO 1", first.wifiName)
    }

    @Test
    fun `parse mikhmon reports unrecognized lines and duplicates`() {
        val sample = """
            LIGNE PARASITE INCONNUE
            CAFE DU PORT[1]
            Code Ticket
            abc12345
            1j CFA 200.00
            CAFE DU PORT[2]
            Code Ticket
            abc12345
            1j CFA 200.00
            CAFE DU PORT[3]
            Code Ticket
            def67890
            1j CFA 200.00
        """.trimIndent()

        val result = TicketTextParser.parseMikhmon(
            rawText = sample,
            existingCodesInDb = setOf("DEF67890"),
        )

        assertEquals(3, result.detectedTickets.size)
        assertEquals(1, result.unrecognizedLines.size)
        assertEquals(1, result.unrecognizedLines[0].lineNumber)
        assertEquals(listOf("abc12345"), result.duplicatesInBatch)
        assertEquals(listOf("def67890"), result.existingInDb)
    }

    @Test
    fun `parse csv with french headers`() {
        val csv = """
            wifi;numero;code;duree;prix;devise
            HOTEL PALM;1;codeA111;24h;500.00;CFA
            HOTEL PALM;2;codeB222;24h;500.00;CFA
        """.trimIndent()

        val result = TicketTextParser.parseAuto(csv)
        assertEquals(2, result.detectedTickets.size)
        assertTrue(result.unrecognizedLines.isEmpty())
        assertEquals("HOTEL PALM", result.detectedWifiName)
        assertEquals("codeB222", result.detectedTickets[1].code)
    }

    @Test
    fun `parse simple list flags invalid spaced lines`() {
        val raw = """
            abc123
            ligne invalide avec espaces
            xyz789
        """.trimIndent()

        val result = TicketTextParser.parseSimpleList(
            rawText = raw,
            wifiName = "TEST WIFI",
            duration = "2h",
            currency = "CFA",
            price = "50.00",
        )

        assertEquals(2, result.detectedTickets.size)
        assertEquals(1, result.unrecognizedLines.size)
        assertEquals(1, result.detectedTickets[0].number)
        assertEquals(2, result.detectedTickets[1].number)
    }

    @Test
    fun `parse french number range expressions`() {
        val range1 = FormatUtils.parseNumberRange("12 à 15")
        assertEquals(setOf(12, 13, 14, 15), range1)

        val range2 = FormatUtils.parseNumberRange("1, 3, 5-7")
        assertEquals(setOf(1, 3, 5, 6, 7), range2)
    }

    @Test
    fun `pdf filename format sanitizes accents and spaces`() {
        val fileName = FormatUtils.buildPdfFileName(
            wifiName = "Café Résidence / 1",
            duration = "3h",
            timestampMillis = 1766620800000L,
        )
        assertTrue(fileName.startsWith("Cafe_Residence_1_3h_"))
        assertTrue(fileName.endsWith(".pdf"))
    }
}
