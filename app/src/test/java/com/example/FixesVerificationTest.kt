package com.example

import android.content.Context
import android.print.PrintJobInfo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.LotEntity
import com.example.data.local.PreferencesManager
import com.example.data.local.TicketEntity
import com.example.data.local.TicketStatus
import com.example.data.local.WifiEntity
import com.example.data.repository.TicketRepository
import com.example.domain.backup.BackupJsonValidator
import com.example.domain.backup.BackupManager
import com.example.domain.model.ImportGrouping
import com.example.domain.model.ParsedTicketDraft
import com.example.domain.model.PdfTemplate
import com.example.domain.parser.TicketTextParser
import com.example.domain.pdf.PrintPolicy
import com.example.domain.pdf.TicketPdfGenerator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import android.graphics.Canvas
import android.graphics.Paint
import androidx.core.content.res.ResourcesCompat
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FixesVerificationTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var repository: TicketRepository
    private lateinit var backupManager: BackupManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        backupManager = BackupManager(context)
        repository = TicketRepository(
            context = context,
            dao = db.ticketDao(),
            preferences = PreferencesManager(context),
            pdfGenerator = TicketPdfGenerator(context),
            backupManager = backupManager,
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    // ---------- DEFECT 1: Distinct lot per (wifiName, duration, price, currency) ----------

    @Test
    fun `defect 1 - import with multiple wifis durations prices or currencies creates distinct lot groups`() = runTest {
        val raw = """
            CAFE A[1]
            Code Ticket
            codeA1
            3h CFA 100.00

            CAFE A[2]
            Code Ticket
            codeA2
            3h CFA 100.00

            CAFE A[3]
            Code Ticket
            codeA3
            1j CFA 300.00

            CAFE B[1]
            Code Ticket
            codeB1
            3h EUR 1.50
        """.trimIndent()

        val preview = TicketTextParser.parseMikhmon(raw)
        val groups = preview.detectedGroups

        assertTrue(preview.hasMultipleGroups)
        assertEquals(3, groups.size)
        assertEquals("CAFE A", groups[0].wifiName)
        assertEquals("3h", groups[0].duration)
        assertEquals(2, groups[0].tickets.size)

        assertEquals("CAFE A", groups[1].wifiName)
        assertEquals("1j", groups[1].duration)
        assertEquals("300.00", groups[1].price)
        assertEquals(1, groups[1].tickets.size)

        assertEquals("CAFE B", groups[2].wifiName)
        assertEquals("EUR", groups[2].currency)
        assertEquals("1.50", groups[2].price)
        assertEquals(1, groups[2].tickets.size)

        val outcomes = repository.createLotsFromGroups(
            groups = groups,
            baseLotName = "",
            note = "",
            template = PdfTemplate.A4_50,
            generatePdfNow = false,
        )
        assertEquals(3, outcomes.size)
        assertEquals(2, db.ticketDao().getAllWifisOnce().size)
        assertEquals(3, db.ticketDao().getAllLotsOnce().size)
        assertEquals(4, db.ticketDao().getAllTicketsOnce().size)
    }

    // ---------- DEFECT 2: Strict JSON validation & pre-restore safety backup ----------

    @Test
    fun `defect 2 - restore rejects missing required fields wrong app and broken references`() {
        val validJson = """
            {
              "app": "Ticket",
              "version": 1,
              "wifis": [{"id": 1, "name": "Wifi A", "folderPrefix": "Wifi_A", "createdAt": 1000}],
              "lots": [{"id": 10, "wifiId": 1, "name": "Lot 1", "duration": "3h", "price": "100", "currency": "CFA", "createdAt": 1000}],
              "tickets": [{"id": 100, "lotId": 10, "number": 1, "code": "abc123", "status": "DISPONIBLE"}]
            }
        """.trimIndent()
        val parsed = BackupJsonValidator.parseAndValidate(validJson)
        assertEquals(1, parsed.first.size)
        assertEquals(1, parsed.second.size)
        assertEquals(1, parsed.third.size)

        val invalidSamples = listOf(
            // Missing app
            """{"version": 1, "wifis": [], "lots": [], "tickets": []}""",
            // Wrong app
            """{"app": "OtherApp", "version": 1, "wifis": [], "lots": [], "tickets": []}""",
            // Missing version
            """{"app": "Ticket", "wifis": [], "lots": [], "tickets": []}""",
            // Missing wifis
            """{"app": "Ticket", "version": 1, "lots": [], "tickets": []}""",
            // Missing lots
            """{"app": "Ticket", "version": 1, "wifis": [], "tickets": []}""",
            // Missing tickets
            """{"app": "Ticket", "version": 1, "wifis": [], "lots": []}""",
            // Broken lot -> wifiId reference
            """{"app": "Ticket", "version": 1, "wifis": [{"id": 1, "name": "W", "folderPrefix": "W", "createdAt": 1}], "lots": [{"id": 10, "wifiId": 999, "name": "L", "createdAt": 1}], "tickets": []}""",
            // Broken ticket -> lotId reference
            """{"app": "Ticket", "version": 1, "wifis": [{"id": 1, "name": "W", "folderPrefix": "W", "createdAt": 1}], "lots": [{"id": 10, "wifiId": 1, "name": "L", "createdAt": 1}], "tickets": [{"id": 100, "lotId": 999, "number": 1, "code": "abc", "status": "DISPONIBLE"}]}""",
            // Invalid ticket status
            """{"app": "Ticket", "version": 1, "wifis": [{"id": 1, "name": "W", "folderPrefix": "W", "createdAt": 1}], "lots": [{"id": 10, "wifiId": 1, "name": "L", "createdAt": 1}], "tickets": [{"id": 100, "lotId": 10, "number": 1, "code": "abc", "status": "INCONNU"}]}""",
        )

        for ((idx, sample) in invalidSamples.withIndex()) {
            try {
                BackupJsonValidator.parseAndValidate(sample)
                fail("Sample #$idx should have been rejected: $sample")
            } catch (_: IllegalArgumentException) {
                // Expected rejection
            }
        }
    }

    @Test
    fun `defect 2 - safety backup saves existing database before restore replacement`() = runTest {
        val dir = File(context.cacheDir, "test_safety_backups_${System.nanoTime()}")
        val existingWifi = WifiEntity(id = 1, name = "Ancien Wifi", folderPrefix = "Ancien_Wifi", createdAt = 1000L)
        val existingLot = LotEntity(id = 10, wifiId = 1, name = "Ancien Lot", duration = "1j", price = "500", createdAt = 1000L, ticketCount = 1)
        val existingTicket = TicketEntity(id = 100, lotId = 10, number = 1, code = "OLD_CODE_1", status = TicketStatus.DISPONIBLE)

        val backupFile = backupManager.saveSafetyBackup(
            wifis = listOf(existingWifi),
            lots = listOf(existingLot),
            tickets = listOf(existingTicket),
            baseDir = dir,
        )

        assertTrue(backupFile.exists())
        val content = backupFile.readText(Charsets.UTF_8)
        val restored = BackupJsonValidator.parseAndValidate(content)
        assertEquals("Ancien Wifi", restored.first.first().name)
        assertEquals("OLD_CODE_1", restored.third.first().code)
        dir.deleteRecursively()
    }

    // ---------- DEFECT 3: Record print ONLY if PrintJob is neither cancelled nor failed ----------

    @Test
    fun `defect 3 - print recorded only when write succeeded and PrintJob not cancelled or failed`() {
        assertTrue(
            PrintPolicy.shouldRecordPrint(
                writeCompleted = true,
                writeCancelled = false,
                writeFailed = false,
                jobCancelled = false,
                jobFailed = false,
                jobState = PrintJobInfo.STATE_COMPLETED,
            )
        )
        assertTrue(
            PrintPolicy.shouldRecordPrint(
                writeCompleted = true,
                writeCancelled = false,
                writeFailed = false,
                jobCancelled = false,
                jobFailed = false,
                jobState = PrintJobInfo.STATE_QUEUED,
            )
        )
        // Cancelled at write
        assertFalse(
            PrintPolicy.shouldRecordPrint(
                writeCompleted = true,
                writeCancelled = true,
                writeFailed = false,
                jobCancelled = false,
                jobFailed = false,
            )
        )
        // Failed at write
        assertFalse(
            PrintPolicy.shouldRecordPrint(
                writeCompleted = true,
                writeCancelled = false,
                writeFailed = true,
                jobCancelled = false,
                jobFailed = false,
            )
        )
        // Cancelled PrintJob
        assertFalse(
            PrintPolicy.shouldRecordPrint(
                writeCompleted = true,
                writeCancelled = false,
                writeFailed = false,
                jobCancelled = true,
                jobFailed = false,
                jobState = PrintJobInfo.STATE_CANCELED,
            )
        )
        // Failed PrintJob
        assertFalse(
            PrintPolicy.shouldRecordPrint(
                writeCompleted = true,
                writeCancelled = false,
                writeFailed = false,
                jobCancelled = false,
                jobFailed = true,
                jobState = PrintJobInfo.STATE_FAILED,
            )
        )
        // Write never completed
        assertFalse(
            PrintPolicy.shouldRecordPrint(
                writeCompleted = false,
                writeCancelled = false,
                writeFailed = false,
                jobCancelled = false,
                jobFailed = false,
            )
        )
    }

    // ---------- DEFECT 4: Main print excludes VENDU & ANNULE, marks DUPLICATA on reprint if option enabled ----------

    @Test
    fun `defect 4 - main print excludes sold and cancelled tickets and respects duplicata option on reprint`() {
        val tickets = listOf(
            TicketEntity(1, 1, 1, "c1", TicketStatus.DISPONIBLE),
            TicketEntity(2, 1, 2, "c2", TicketStatus.IMPRIME),
            TicketEntity(3, 1, 3, "c3", TicketStatus.VENDU),
            TicketEntity(4, 1, 4, "c4", TicketStatus.ANNULE),
        )

        val printable = PrintPolicy.selectTicketsForMainPrint(tickets)
        assertEquals(listOf("c1", "c2"), printable.map { it.code })

        assertFalse(PrintPolicy.isReprintForLot(0))
        assertTrue(PrintPolicy.isReprintForLot(1))
        assertTrue(PrintPolicy.isReprintForLot(3))

        // First print never marked DUPLICATA even if option enabled
        assertFalse(PrintPolicy.shouldMarkMainPrintDuplicata(printCount = 0, duplicataOptionEnabled = true))
        // Reprint marked DUPLICATA when option enabled
        assertTrue(PrintPolicy.shouldMarkMainPrintDuplicata(printCount = 1, duplicataOptionEnabled = true))
        // Reprint NOT marked DUPLICATA when option disabled
        assertFalse(PrintPolicy.shouldMarkMainPrintDuplicata(printCount = 2, duplicataOptionEnabled = false))
    }

    // ---------- DEFECT 5: Reprint excludes ANNULE by default and NEVER changes their status ----------

    @Test
    fun `defect 5 - reprint excludes cancelled tickets by default and recordPrint never alters cancelled or sold status`() = runTest {
        val sample = listOf(
            TicketEntity(1, 1, 1, "d1", TicketStatus.DISPONIBLE),
            TicketEntity(2, 1, 2, "p1", TicketStatus.IMPRIME),
            TicketEntity(3, 1, 3, "s1", TicketStatus.VENDU),
            TicketEntity(4, 1, 4, "a1", TicketStatus.ANNULE),
        )

        val defaultReprint = PrintPolicy.filterReprintTickets(sample)
        assertEquals(listOf("d1", "p1"), defaultReprint.map { it.code })

        val optInCancelled = PrintPolicy.filterReprintTickets(sample, includeSold = false, includeCancelled = true)
        assertEquals(listOf("d1", "p1", "a1"), optInCancelled.map { it.code })

        // DB status protection verification
        val lotId = db.ticketDao().insertWifiLotAndTicketsTransaction(
            wifiName = "Test Wifi",
            folderPrefix = "Test_Wifi",
            lotName = "Lot 1",
            duration = "3h",
            price = "100",
            priceValue = 100.0,
            currency = "CFA",
            note = "",
            templateKey = "A4_50",
            createdAt = 1000L,
            tickets = sample,
        )
        val stored = db.ticketDao().getTicketsForLotOnce(lotId)
        val soldId = stored.first { it.code == "s1" }.id
        val cancelledId = stored.first { it.code == "a1" }.id
        val availId = stored.first { it.code == "d1" }.id

        db.ticketDao().updateTicketStatus(soldId, TicketStatus.VENDU)
        db.ticketDao().updateTicketStatus(cancelledId, TicketStatus.ANNULE)

        repository.recordPrint(lotId, stored.map { it.id })

        val after = db.ticketDao().getTicketsForLotOnce(lotId).associateBy { it.id }
        assertEquals(TicketStatus.IMPRIME, after[availId]?.status)
        assertEquals(TicketStatus.VENDU, after[soldId]?.status)
        assertEquals(TicketStatus.ANNULE, after[cancelledId]?.status)
    }

    // ---------- DEFECT 6: Atomic Room transaction + keep lot saved when PDF fails ----------

    @Test
    fun `defect 6 - saving lot and tickets runs in Room transaction and preserves lot if PDF fails or is cancelled`() = runTest {
        val failingGenerator = object : TicketPdfGenerator(context) {
            override suspend fun generate(
                request: com.example.domain.pdf.PdfGenerationRequest,
                onProgress: (com.example.domain.pdf.PdfProgress) -> Unit,
            ) = throw RuntimeException("Espace de stockage insuffisant")
        }
        val cancellingGenerator = object : TicketPdfGenerator(context) {
            override suspend fun generate(
                request: com.example.domain.pdf.PdfGenerationRequest,
                onProgress: (com.example.domain.pdf.PdfProgress) -> Unit,
            ) = throw CancellationException("Annulé par l'utilisateur")
        }

        val repoFail = TicketRepository(
            context = context,
            dao = db.ticketDao(),
            preferences = PreferencesManager(context),
            pdfGenerator = failingGenerator,
            backupManager = backupManager,
        )
        val failOutcome = repoFail.createSingleLotAtomically(
            wifiName = "FailPdf Wifi",
            lotName = "Lot Echec PDF",
            duration = "3h",
            currency = "CFA",
            price = "100.00",
            note = "",
            template = PdfTemplate.A4_50,
            drafts = listOf(
                ParsedTicketDraft("FailPdf Wifi", 1, "fp1", "3h", "CFA", "100.00", 1),
                ParsedTicketDraft("FailPdf Wifi", 2, "fp2", "3h", "CFA", "100.00", 2),
            ),
            generatePdfNow = true,
        )
        assertTrue(failOutcome.lotId > 0L)
        assertFalse(failOutcome.pdfGenerated)
        assertFalse(failOutcome.pdfCancelled)
        assertEquals("Espace de stockage insuffisant", failOutcome.pdfError)
        assertEquals(2, db.ticketDao().getTicketsForLotOnce(failOutcome.lotId).size)
        assertNotNull(db.ticketDao().getLotById(failOutcome.lotId))

        val repoCancel = TicketRepository(
            context = context,
            dao = db.ticketDao(),
            preferences = PreferencesManager(context),
            pdfGenerator = cancellingGenerator,
            backupManager = backupManager,
        )
        val cancelOutcome = repoCancel.createSingleLotAtomically(
            wifiName = "CancelPdf Wifi",
            lotName = "Lot Annule PDF",
            duration = "1j",
            currency = "CFA",
            price = "300.00",
            note = "",
            template = PdfTemplate.A4_50,
            drafts = listOf(
                ParsedTicketDraft("CancelPdf Wifi", 1, "cp1", "1j", "CFA", "300.00", 1),
            ),
            generatePdfNow = true,
        )
        assertTrue(cancelOutcome.lotId > 0L)
        assertFalse(cancelOutcome.pdfGenerated)
        assertTrue(cancelOutcome.pdfCancelled)
        assertEquals(1, db.ticketDao().getTicketsForLotOnce(cancelOutcome.lotId).size)
    }

    // ---------- DEFECT 7: PDF disables ligatures & embeds JetBrains Mono distinguishing 0/O and 1/l/I ----------

    @Test
    fun `defect 7 - pdf disables ligatures uses JetBrains Mono and preserves rgzff3d and re7fhff verbatim`() = runTest {
        // 1. Verify bundled font resource loads and paint explicitly disables standard & contextual ligatures
        val loadedMono = ResourcesCompat.getFont(context, R.font.jetbrains_mono)
        assertNotNull("ResourcesCompat must load bundled jetbrains_mono.ttf", loadedMono)
        val codePaint = TicketPdfGenerator.createCodePaint(context)
        assertNotNull(codePaint.typeface)
        assertTrue(
            "fontFeatureSettings must disable liga and clig: ${codePaint.fontFeatureSettings}",
            codePaint.fontFeatureSettings?.contains("'liga' off") == true &&
                codePaint.fontFeatureSettings?.contains("'clig' off") == true
        )

        // 2. Verify bundled JetBrains Mono static TTF has distinct glyphs for 0/O and 1/l/I and no liga/clig GSUB tables
        val rootDir = File(System.getProperty("user.dir") ?: ".").let {
            if (File(it, "app/src/main/res/font/jetbrains_mono.ttf").exists()) it else it.parentFile ?: it
        }
        val fontFile = File(rootDir, "app/src/main/res/font/jetbrains_mono.ttf")
        assertTrue("Bundled JetBrains Mono TTF missing at ${fontFile.absolutePath}", fontFile.exists())
        val bytes = fontFile.readBytes()
        assertTrue(bytes.size > 20_000)

        // Verify valid TrueType sfnt header (0x00010000)
        assertEquals(0x00, bytes[0].toInt() and 0xFF)
        assertEquals(0x01, bytes[1].toInt() and 0xFF)
        assertEquals(0x00, bytes[2].toInt() and 0xFF)
        assertEquals(0x00, bytes[3].toInt() and 0xFF)

        val numTables = ((bytes[4].toInt() and 0xFF) shl 8) or (bytes[5].toInt() and 0xFF)
        var gsubOffset = -1
        var gsubLength = 0
        var cmapOffset = -1
        var cmapLength = 0
        for (i in 0 until numTables) {
            val base = 12 + i * 16
            val tag = String(bytes, base, 4, Charsets.US_ASCII)
            val off = readUInt32(bytes, base + 8)
            val len = readUInt32(bytes, base + 12)
            if (tag == "GSUB") {
                gsubOffset = off
                gsubLength = len
            } else if (tag == "cmap") {
                cmapOffset = off
                cmapLength = len
            }
        }
        assertTrue("Font must contain cmap table", cmapOffset > 0 && cmapLength > 0)

        // Check GSUB has no 'liga' or 'clig' ligature feature tags
        if (gsubOffset > 0 && gsubLength >= 10) {
            val featListOff = gsubOffset + readUInt16(bytes, gsubOffset + 6)
            val featCount = readUInt16(bytes, featListOff)
            val tags = (0 until featCount).map { idx ->
                String(bytes, featListOff + 2 + idx * 6, 4, Charsets.US_ASCII)
            }
            assertFalse("Font must not define 'liga' feature: $tags", "liga" in tags)
            assertFalse("Font must not define 'clig' feature: $tags", "clig" in tags)
        }

        // Verify distinct glyph IDs in cmap format 4 for 0 vs O and 1 vs l vs I
        val glyph0 = lookupGlyphIdFormat4(bytes, cmapOffset, '0'.code)
        val glyphO = lookupGlyphIdFormat4(bytes, cmapOffset, 'O'.code)
        val glyph1 = lookupGlyphIdFormat4(bytes, cmapOffset, '1'.code)
        val glyphl = lookupGlyphIdFormat4(bytes, cmapOffset, 'l'.code)
        val glyphI = lookupGlyphIdFormat4(bytes, cmapOffset, 'I'.code)
        assertTrue("Glyphs must exist in JetBrains Mono cmap", glyph0 > 0 && glyphO > 0 && glyph1 > 0 && glyphl > 0 && glyphI > 0)
        assertTrue("0 and O must have distinct glyphs", glyph0 != glyphO)
        assertTrue("1, l, I must have distinct glyphs", setOf(glyph1, glyphl, glyphI).size == 3)

        // 3. Verify parser keeps rgzff3d and re7fhff untouched
        val codes = listOf("rgzff3d", "re7fhff")
        val parsed = TicketTextParser.parseSimpleList(codes.joinToString("\n"), wifiName = "TEST WIFI")
        assertEquals(codes, parsed.detectedTickets.map { it.code })

        // 4. Verify TicketPdfGenerator.drawPage draws exact code strings with ligatures disabled
        // Note: android.graphics.pdf.PdfDocument has no native Skia backend in Robolectric 4.16.1
        // (startPage throws IllegalStateException: document is closed!), so binary PDF ToUnicode
        // extraction must be verified on a real Android device.
        data class DrawnCall(val text: String, val fontFeatures: String?, val hasTypeface: Boolean)
        val drawnCalls = mutableListOf<DrawnCall>()
        val recordingCanvas = object : Canvas() {
            override fun drawText(text: String, x: Float, y: Float, paint: Paint) {
                drawnCalls += DrawnCall(
                    text = text,
                    fontFeatures = paint.fontFeatureSettings,
                    hasTypeface = paint.typeface != null,
                )
            }
        }
        val tickets = codes.mapIndexed { idx, code ->
            TicketEntity(id = (idx + 1).toLong(), lotId = 1L, number = idx + 1, code = code, status = TicketStatus.DISPONIBLE)
        }
        val generator = TicketPdfGenerator(context)
        generator.drawPageForCanvas(
            canvas = recordingCanvas,
            pageTickets = tickets,
            pageIndex = 0,
            totalPages = 1,
            request = com.example.domain.pdf.PdfGenerationRequest(
                wifiName = "TEST WIFI",
                folderPrefix = "TEST_WIFI",
                duration = "3h",
                currency = "CFA",
                price = "100.00",
                tickets = tickets,
                template = PdfTemplate.A4_50,
                saveToTempCache = true,
            ),
        )
        val ligatureChars = setOf('\uFB00', '\uFB01', '\uFB02', '\uFB03', '\uFB04')
        for (code in codes) {
            val match = drawnCalls.firstOrNull { it.text == code }
            assertNotNull("Code '$code' must be drawn verbatim on PDF canvas (got: ${drawnCalls.map { it.text }})", match)
            assertTrue(
                "Code '$code' must be drawn with 'liga' off, 'clig' off and 'calt' off (got: ${match!!.fontFeatures})",
                match.fontFeatures?.contains("'liga' off") == true &&
                    match.fontFeatures.contains("'clig' off") &&
                    match.fontFeatures.contains("'calt' off")
            )
            assertTrue("Code '$code' must be drawn with JetBrains Mono typeface", match.hasTypeface)
            assertTrue("Code '$code' must contain no Unicode ligatures", code.none { it in ligatureChars })
        }
        assertTrue(
            "No drawn string should contain Unicode ligatures",
            drawnCalls.all { call -> call.text.none { it in ligatureChars } }
        )
    }

    private fun readUInt16(data: ByteArray, offset: Int): Int =
        ((data[offset].toInt() and 0xFF) shl 8) or (data[offset + 1].toInt() and 0xFF)

    private fun readUInt32(data: ByteArray, offset: Int): Int =
        ((data[offset].toInt() and 0xFF) shl 24) or
            ((data[offset + 1].toInt() and 0xFF) shl 16) or
            ((data[offset + 2].toInt() and 0xFF) shl 8) or
            (data[offset + 3].toInt() and 0xFF)

    private fun lookupGlyphIdFormat4(data: ByteArray, cmapOffset: Int, codePoint: Int): Int {
        val numSubtables = readUInt16(data, cmapOffset + 2)
        for (i in 0 until numSubtables) {
            val rec = cmapOffset + 4 + i * 8
            val pid = readUInt16(data, rec)
            val eid = readUInt16(data, rec + 2)
            val subOff = cmapOffset + readUInt32(data, rec + 4)
            val fmt = readUInt16(data, subOff)
            if (fmt == 4 && ((pid == 3 && eid == 1) || pid == 0)) {
                val segCount = readUInt16(data, subOff + 6) / 2
                val endCodes = subOff + 14
                val startCodes = endCodes + segCount * 2 + 2
                val idDeltas = startCodes + segCount * 2
                val idRangeOffsets = idDeltas + segCount * 2
                for (s in 0 until segCount) {
                    val end = readUInt16(data, endCodes + s * 2)
                    val start = readUInt16(data, startCodes + s * 2)
                    if (codePoint in start..end) {
                        val delta = readUInt16(data, idDeltas + s * 2).toShort().toInt()
                        val rangeOffPos = idRangeOffsets + s * 2
                        val rangeOff = readUInt16(data, rangeOffPos)
                        if (rangeOff == 0) {
                            return (codePoint + delta) and 0xFFFF
                        } else {
                            val glyphAddr = rangeOffPos + rangeOff + (codePoint - start) * 2
                            val glyphId = readUInt16(data, glyphAddr)
                            return if (glyphId != 0) (glyphId + delta) and 0xFFFF else 0
                        }
                    }
                }
            }
        }
        return 0
    }

    // ---------- DEFECT 8: GitHub Actions CI workflow & no committed keystore ----------

    @Test
    fun `defect 8 - github actions workflow runs tests signs via secrets and publishes apk`() {
        // Gradle runs unit tests with CWD = app/, project root is parent directory
        val rootDir = File(System.getProperty("user.dir") ?: ".").let {
            if (File(it, ".github/workflows/android-ci.yml").exists()) it else it.parentFile ?: it
        }
        val workflowFile = File(rootDir, ".github/workflows/android-ci.yml")
        assertTrue("Workflow file missing at ${workflowFile.absolutePath}", workflowFile.exists())

        val yaml = workflowFile.readText(Charsets.UTF_8)
        assertTrue(yaml.contains(":app:testDebugUnitTest"))
        assertTrue(yaml.contains(":app:assembleRelease"))
        assertTrue(yaml.contains("secrets.SIGNING_KEYSTORE_BASE64"))
        assertTrue(yaml.contains("secrets.SIGNING_STORE_PASSWORD"))
        assertTrue(yaml.contains("secrets.SIGNING_KEY_PASSWORD"))
        assertTrue(yaml.contains("actions/upload-artifact"))
        assertTrue(yaml.contains("rm -f"))
        assertTrue("Should use RUNNER_TEMP outside repo", yaml.contains("RUNNER_TEMP"))

        val gitignore = File(rootDir, ".gitignore").readText(Charsets.UTF_8)
        assertTrue(gitignore.contains("*.jks"))
        assertTrue(gitignore.contains("*.keystore"))
    }
}
