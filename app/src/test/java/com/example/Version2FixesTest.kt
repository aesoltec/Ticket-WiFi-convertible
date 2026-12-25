package com.example

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Build
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.LotEntity
import com.example.data.local.LotWithWifi
import com.example.data.local.TicketEntity
import com.example.data.local.TicketStatus
import com.example.data.local.WifiEntity
import com.example.domain.backup.BackupJsonValidator
import com.example.domain.backup.BackupManager
import com.example.domain.model.PdfTemplate
import com.example.domain.pdf.PdfGenerationRequest
import com.example.domain.pdf.TicketPdfGenerator
import com.example.domain.security.LicenseGatePolicy
import com.example.domain.security.PinSecurity
import com.example.ui.screens.dashboard.DashboardViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Build.VERSION_CODES.TIRAMISU])
class Version2FixesTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    /**
     * Correction 8:
     * Simulates an existing v1 SQLite database with saved wifi, lot, and ticket rows,
     * runs MIGRATION_1_2 and MIGRATION_2_3 (NO fallbackToDestructiveMigration),
     * and asserts all existing rows are preserved with safe defaults for new v3 columns.
     */
    @Test
    fun fix8_migrationV1ToV2ToV3_preservesExistingData() = runTest {
        val dbName = "migration_test_v1_to_v3.db"
        context.deleteDatabase(dbName)

        // Create raw v1 schema and seed data
        val helperConfig = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(sqDb: SupportSQLiteDatabase) {
                    sqDb.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `wifis` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `name` TEXT NOT NULL,
                            `folderPrefix` TEXT NOT NULL,
                            `createdAt` INTEGER NOT NULL,
                            `isTrashed` INTEGER NOT NULL,
                            `trashedAt` INTEGER
                        )
                        """.trimIndent()
                    )
                    sqDb.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_wifis_name` ON `wifis` (`name`)")
                    sqDb.execSQL("CREATE INDEX IF NOT EXISTS `index_wifis_isTrashed` ON `wifis` (`isTrashed`)")
                    sqDb.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `lots` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `wifiId` INTEGER NOT NULL,
                            `name` TEXT NOT NULL,
                            `duration` TEXT NOT NULL,
                            `price` TEXT NOT NULL,
                            `priceValue` REAL NOT NULL,
                            `currency` TEXT NOT NULL,
                            `createdAt` INTEGER NOT NULL,
                            `lastPdfAt` INTEGER,
                            `pdfUri` TEXT,
                            `pdfFileName` TEXT,
                            `ticketCount` INTEGER NOT NULL,
                            `printCount` INTEGER NOT NULL,
                            `note` TEXT NOT NULL,
                            `templateKey` TEXT NOT NULL,
                            `isTrashed` INTEGER NOT NULL,
                            `trashedAt` INTEGER,
                            FOREIGN KEY(`wifiId`) REFERENCES `wifis`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                        )
                        """.trimIndent()
                    )
                    sqDb.execSQL("CREATE INDEX IF NOT EXISTS `index_lots_wifiId` ON `lots` (`wifiId`)")
                    sqDb.execSQL("CREATE INDEX IF NOT EXISTS `index_lots_createdAt` ON `lots` (`createdAt`)")
                    sqDb.execSQL("CREATE INDEX IF NOT EXISTS `index_lots_isTrashed` ON `lots` (`isTrashed`)")
                    sqDb.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `tickets` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `lotId` INTEGER NOT NULL,
                            `number` INTEGER NOT NULL,
                            `code` TEXT NOT NULL,
                            `status` TEXT NOT NULL,
                            FOREIGN KEY(`lotId`) REFERENCES `lots`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                        )
                        """.trimIndent()
                    )
                    sqDb.execSQL("CREATE INDEX IF NOT EXISTS `index_tickets_lotId` ON `tickets` (`lotId`)")
                    sqDb.execSQL("CREATE INDEX IF NOT EXISTS `index_tickets_code` ON `tickets` (`code`)")
                    sqDb.execSQL("CREATE INDEX IF NOT EXISTS `index_tickets_status` ON `tickets` (`status`)")

                    sqDb.execSQL("INSERT INTO wifis (id, name, folderPrefix, createdAt, isTrashed, trashedAt) VALUES (1, 'OuagaWifi', 'OuagaWifi', 1000, 0, NULL)")
                    sqDb.execSQL("INSERT INTO lots (id, wifiId, name, duration, price, priceValue, currency, createdAt, ticketCount, printCount, note, templateKey, isTrashed) VALUES (10, 1, 'Lot v1', '1H', '100', 100.0, 'CFA', 2000, 1, 0, 'archive', 'A4_50', 0)")
                    sqDb.execSQL("INSERT INTO tickets (id, lotId, number, code, status) VALUES (100, 10, 1, 'rgzff3d', 'DISPONIBLE')")
                }

                override fun onUpgrade(sqDb: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val rawHelper = FrameworkSQLiteOpenHelperFactory().create(helperConfig)
        rawHelper.writableDatabase.close()
        rawHelper.close()

        // Reopen with Room v3 migrations ONLY (no destructive fallback)
        val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = migratedDb.ticketDao()
            val wifis = dao.getAllWifisOnce()
            val lots = dao.getAllLotsOnce()
            val tickets = dao.getAllTicketsOnce()

            assertEquals(1, wifis.size)
            assertEquals("OuagaWifi", wifis.first().name)
            assertEquals("", wifis.first().contactPhone)
            assertEquals("", wifis.first().instructions)
            assertEquals("", wifis.first().hotspotUrl)
            assertEquals("", wifis.first().logoPath)

            assertEquals(1, lots.size)
            assertEquals("Lot v1", lots.first().name)
            assertFalse(lots.first().trashedWithWifi)

            assertEquals(1, tickets.size)
            assertEquals("rgzff3d", tickets.first().code)
            assertEquals(TicketStatus.DISPONIBLE, tickets.first().status)
            assertNull(tickets.first().soldAt)
            assertEquals("", tickets.first().soldBy)

            // Confirm print_history table from MIGRATION_1_2 exists and accepts writes
            assertEquals(0, dao.getAllPrintHistoryOnce().size)
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
        }
    }

    /**
     * Correction 9:
     * Search must paginate cleanly beyond 500 results without silently truncating.
     */
    @Test
    fun fix9_paginatedSearch_returnsAll550TicketsAcrossPages() = runTest {
        val dao = db.ticketDao()
        val tickets = (1..550).map { idx ->
            TicketEntity(lotId = 0L, number = idx, code = "CODE${idx.toString().padStart(4, '0')}")
        }
        dao.insertWifiLotAndTicketsTransaction(
            wifiName = "GrandZone",
            folderPrefix = "GrandZone",
            lotName = "Gros lot 550",
            duration = "24H",
            price = "500",
            priceValue = 500.0,
            currency = "CFA",
            note = "",
            templateKey = "A4_50",
            createdAt = 5000L,
            tickets = tickets,
        )

        val total = dao.countSearchTickets("", null, null, null, null, null, null).first()
        assertEquals(550, total)

        val page1 = dao.searchTickets("", null, null, null, null, null, null, limit = 50, offset = 0).first()
        assertEquals(50, page1.size)
        assertEquals(1, page1.first().number)
        assertEquals(50, page1.last().number)

        val page11 = dao.searchTickets("", null, null, null, null, null, null, limit = 50, offset = 500).first()
        assertEquals(50, page11.size)
        assertEquals(501, page11.first().number)
        assertEquals(550, page11.last().number)
    }

    /**
     * Correction 10:
     * Restoring a trashed Wi-Fi folder MUST NOT restore a lot that was trashed separately
     * before the folder itself was moved to the trash.
     */
    @Test
    fun fix10_restoreWifi_doesNotRestoreSeparatelyTrashedLot() = runTest {
        val dao = db.ticketDao()
        val wifiId = dao.insertWifi(WifiEntity(name = "CafeNet", folderPrefix = "CafeNet", createdAt = 100L))
        val lotAId = dao.insertLot(LotEntity(wifiId = wifiId, name = "Lot A (supprimé seul)", duration = "1H", price = "100", createdAt = 200L))
        val lotBId = dao.insertLot(LotEntity(wifiId = wifiId, name = "Lot B (actif)", duration = "24H", price = "500", createdAt = 300L))

        // 1. Trash Lot A individually
        dao.trashLot(lotAId, trashedAt = 1000L)
        assertTrue(dao.getLotById(lotAId)!!.isTrashed)
        assertFalse(dao.getLotById(lotAId)!!.trashedWithWifi)

        // 2. Trash the entire Wi-Fi folder (should mark only active Lot B as trashedWithWifi=true)
        dao.trashWifi(wifiId, trashedAt = 2000L)
        dao.trashLotsByWifi(wifiId, trashedAt = 2000L)
        assertTrue(dao.getLotById(lotAId)!!.isTrashed)
        assertFalse(dao.getLotById(lotAId)!!.trashedWithWifi)
        assertTrue(dao.getLotById(lotBId)!!.isTrashed)
        assertTrue(dao.getLotById(lotBId)!!.trashedWithWifi)

        // 3. Restore the Wi-Fi folder
        dao.restoreWifi(wifiId)
        dao.restoreLotsByWifi(wifiId)

        // Lot B is restored; Lot A MUST stay in the trash!
        assertFalse(dao.getWifiById(wifiId)!!.isTrashed)
        assertFalse(dao.getLotById(lotBId)!!.isTrashed)
        assertFalse(dao.getLotById(lotBId)!!.trashedWithWifi)
        assertTrue(dao.getLotById(lotAId)!!.isTrashed)
    }

    @Test
    fun quickSale_marksSoldWithMetadataAndSkipsCancelled() = runTest {
        val dao = db.ticketDao()
        val lotId = dao.insertWifiLotAndTicketsTransaction(
            wifiName = "VenteZone",
            folderPrefix = "VenteZone",
            lotName = "Lot test",
            duration = "1H",
            price = "100",
            priceValue = 100.0,
            currency = "CFA",
            note = "",
            templateKey = "A4_50",
            createdAt = 1000L,
            tickets = listOf(
                TicketEntity(lotId = 0L, number = 1, code = "AAA1", status = TicketStatus.DISPONIBLE),
                TicketEntity(lotId = 0L, number = 2, code = "AAA2", status = TicketStatus.ANNULE),
                TicketEntity(lotId = 0L, number = 3, code = "AAA3", status = TicketStatus.IMPRIME),
            ),
        )
        val inserted = dao.getTicketsForLotOnce(lotId)
        val now = 9_999_000L
        dao.markTicketsSold(inserted.map { it.id }, soldAt = now, soldBy = "Moussa")

        val after = dao.getTicketsForLotOnce(lotId).associateBy { it.number }
        assertEquals(TicketStatus.VENDU, after[1]!!.status)
        assertEquals("Moussa", after[1]!!.soldBy)
        assertEquals(now, after[1]!!.soldAt)

        // Cancelled ticket MUST remain ANNULE
        assertEquals(TicketStatus.ANNULE, after[2]!!.status)
        assertNull(after[2]!!.soldAt)

        assertEquals(TicketStatus.VENDU, after[3]!!.status)
        assertEquals("Moussa", after[3]!!.soldBy)
    }

    @Test
    fun dashboard_computesStockRevenueAndLowStockAlert() {
        val now = 1_700_000_000_000L
        val lot = LotWithWifi(
            id = 1L,
            wifiId = 10L,
            wifiName = "Central",
            folderPrefix = "Central",
            name = "Lot 1",
            duration = "2H",
            price = "200",
            priceValue = 200.0,
            currency = "CFA",
            createdAt = now,
            lastPdfAt = null,
            pdfUri = null,
            pdfFileName = null,
            ticketCount = 5,
            printCount = 0,
            note = "",
            templateKey = "A4_50",
            isTrashed = false,
            trashedAt = null,
        )
        val tickets = listOf(
            TicketEntity(1L, 1L, 1, "C1", TicketStatus.DISPONIBLE),
            TicketEntity(2L, 1L, 2, "C2", TicketStatus.IMPRIME),
            TicketEntity(3L, 1L, 3, "C3", TicketStatus.VENDU, soldAt = now, soldBy = "Awa"),
            TicketEntity(4L, 1L, 4, "C4", TicketStatus.VENDU, soldAt = now - 2L * 86_400_000L, soldBy = "Awa"),
            TicketEntity(5L, 1L, 5, "C5", TicketStatus.ANNULE),
        )

        val state = DashboardViewModel.computeDashboard(
            lots = listOf(lot),
            tickets = tickets,
            lowStockThreshold = 5,
            lastBackupAt = 0L,
            nowMillis = now,
        )
        assertEquals(2, state.totalRemaining)
        assertEquals(2, state.totalSold)
        assertEquals(1, state.totalCancelled)
        assertEquals(1, state.lowStockRows.size)
        assertEquals(200.0, state.revenue.todayRevenueByCurrency["CFA"] ?: 0.0, 0.01)
        assertEquals(400.0, state.revenue.weekRevenueByCurrency["CFA"] ?: 0.0, 0.01)
        assertEquals(400.0, state.revenue.totalRevenueByCurrency["CFA"] ?: 0.0, 0.01)
    }

    @Test
    fun pinSecurity_and_licenseGatePolicy_behaveSafely() {
        assertTrue(PinSecurity.isValidPinFormat("1234"))
        assertFalse(PinSecurity.isValidPinFormat("12a4"))
        assertFalse(PinSecurity.isValidPinFormat("12"))

        val salt = PinSecurity.generateSaltHex()
        val hash = PinSecurity.hashPin("2468", salt)
        assertTrue(PinSecurity.verifyPin("2468", salt, hash))
        assertFalse(PinSecurity.verifyPin("9999", salt, hash))

        // Existing users upgrading from v1 with saved data must NEVER be blocked
        assertFalse(LicenseGatePolicy.shouldRequireBlockingAcceptance(licenseAccepted = false, hasExistingData = true))
        assertTrue(LicenseGatePolicy.shouldShowNonBlockingReviewBanner(licenseAccepted = false, hasExistingData = true, licenseReviewPending = false))
        // Brand new install with zero data shows first-launch license acceptance
        assertTrue(LicenseGatePolicy.shouldRequireBlockingAcceptance(licenseAccepted = false, hasExistingData = false))
    }

    @Test
    fun pdfFooter_respectsToggleSetting() {
        val generator = TicketPdfGenerator(context)
        val tickets = listOf(TicketEntity(id = 1L, lotId = 1L, number = 1, code = "rgzff3d"))

        val drawnWithFooter = mutableListOf<String>()
        val canvasOn = object : Canvas() {
            override fun drawText(text: String, x: Float, y: Float, paint: Paint) {
                drawnWithFooter.add(text)
            }
        }
        generator.drawPageForCanvas(
            canvas = canvasOn,
            pageTickets = tickets,
            pageIndex = 0,
            totalPages = 1,
            request = PdfGenerationRequest(
                wifiName = "ZoneA",
                folderPrefix = "ZoneA",
                duration = "1H",
                currency = "CFA",
                price = "100",
                tickets = tickets,
                template = PdfTemplate.A4_50,
                showBrandFooter = true,
            ),
        )
        assertTrue(drawnWithFooter.contains(TicketPdfGenerator.BRAND_FOOTER_TEXT))

        val drawnWithoutFooter = mutableListOf<String>()
        val canvasOff = object : Canvas() {
            override fun drawText(text: String, x: Float, y: Float, paint: Paint) {
                drawnWithoutFooter.add(text)
            }
        }
        generator.drawPageForCanvas(
            canvas = canvasOff,
            pageTickets = tickets,
            pageIndex = 0,
            totalPages = 1,
            request = PdfGenerationRequest(
                wifiName = "ZoneA",
                folderPrefix = "ZoneA",
                duration = "1H",
                currency = "CFA",
                price = "100",
                tickets = tickets,
                template = PdfTemplate.A4_50,
                showBrandFooter = false,
            ),
        )
        assertFalse(drawnWithoutFooter.contains(TicketPdfGenerator.BRAND_FOOTER_TEXT))
    }

    @Test
    fun backupV3_roundTripAndLegacyCompatibility() {
        val manager = BackupManager(context)
        val wifi = WifiEntity(
            id = 1L,
            name = "AESOL",
            folderPrefix = "AESOL",
            createdAt = 100L,
            contactPhone = "+226 54 94 78 78",
            instructions = "Connectez-vous",
            hotspotUrl = "http://wifi.local",
            logoPath = "/data/logo.png",
        )
        val lot = LotEntity(id = 2L, wifiId = 1L, name = "Lot", duration = "1H", price = "100", createdAt = 200L, trashedWithWifi = true)
        val ticket = TicketEntity(id = 3L, lotId = 2L, number = 1, code = "re7fhff", status = TicketStatus.VENDU, soldAt = 500L, soldBy = "Ali")

        val jsonV3 = manager.serializePayload(listOf(wifi), listOf(lot), listOf(ticket))
        val parsedV3 = BackupJsonValidator.parseAndValidateFull(jsonV3)
        assertEquals("+226 54 94 78 78", parsedV3.wifis.first().contactPhone)
        assertTrue(parsedV3.lots.first().trashedWithWifi)
        assertEquals("Ali", parsedV3.tickets.first().soldBy)
        assertEquals(500L, parsedV3.tickets.first().soldAt)

        // Legacy v1 JSON without v2/v3 optional columns still imports cleanly
        val legacyJson = """
            {
              "app": "Ticket",
              "version": 1,
              "wifis": [{"id": 1, "name": "OldWifi", "folderPrefix": "OldWifi", "createdAt": 10}],
              "lots": [{"id": 2, "wifiId": 1, "name": "OldLot", "duration": "1H", "price": "100", "createdAt": 20}],
              "tickets": [{"id": 3, "lotId": 2, "number": 1, "code": "abc123", "status": "DISPONIBLE"}]
            }
        """.trimIndent()
        val parsedLegacy = BackupJsonValidator.parseAndValidateFull(legacyJson)
        assertNotNull(parsedLegacy)
        assertEquals("", parsedLegacy.wifis.first().contactPhone)
        assertFalse(parsedLegacy.lots.first().trashedWithWifi)
        assertEquals("", parsedLegacy.tickets.first().soldBy)
    }
}
