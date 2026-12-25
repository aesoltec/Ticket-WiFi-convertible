package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.LotEntity
import com.example.data.local.PreferencesManager
import com.example.data.local.PrintHistoryEntity
import com.example.data.local.PrintHistoryWithLot
import com.example.data.local.TicketEntity
import com.example.data.local.TicketStatus
import com.example.data.local.WifiEntity
import com.example.data.repository.TicketRepository
import com.example.domain.backup.BackupJsonValidator
import com.example.domain.backup.BackupManager
import com.example.domain.export.CsvFormatter
import com.example.domain.pdf.TicketPdfGenerator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CsvExportAndHistoryTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var repository: TicketRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = TicketRepository(
            context = context,
            dao = db.ticketDao(),
            preferences = PreferencesManager(context),
            pdfGenerator = TicketPdfGenerator(context),
            backupManager = BackupManager(context),
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `csv lots export includes BOM semicolon delimiter status counts and escapes formulas`() {
        val wifis = listOf(WifiEntity(id = 1, name = "=CAFE;\"PRO\"", folderPrefix = "CAFE", createdAt = 1_700_000_000_000L))
        val lots = listOf(
            LotEntity(
                id = 10,
                wifiId = 1,
                name = "Lot Matin",
                duration = "3h",
                price = "100.00",
                priceValue = 100.0,
                currency = "CFA",
                createdAt = 1_700_000_000_000L,
                ticketCount = 4,
                printCount = 2,
                note = "+info importante",
            )
        )
        val tickets = listOf(
            TicketEntity(1, 10, 1, "rgzff3d", TicketStatus.DISPONIBLE),
            TicketEntity(2, 10, 2, "re7fhff", TicketStatus.IMPRIME),
            TicketEntity(3, 10, 3, "sold001", TicketStatus.VENDU),
            TicketEntity(4, 10, 4, "canc001", TicketStatus.ANNULE),
        )

        val csv = CsvFormatter.formatLotsCsv(wifis, lots, tickets)
        assertTrue("CSV should start with UTF-8 BOM", csv.startsWith("\uFEFF"))
        val lines = csv.removePrefix("\uFEFF").trim().lines()
        assertEquals(2, lines.size)
        assertTrue(lines[0].contains("ID Lot;Nom Wi-Fi;Nom du lot"))
        assertTrue(lines[0].contains("Disponibles;Imprimés;Vendus;Annulés"))

        val row = lines[1]
        // Formula injection neutralized + quotes doubled for ; and "
        assertTrue("Wi-Fi cell should be neutralized and quoted: $row", row.contains("\"'=CAFE;\"\"PRO\"\"\""))
        assertTrue("Note cell should neutralize leading '+': $row", row.contains("'+info importante"))
        // Exact total;dispo;imprime;vendu;annule;printCount
        assertTrue("Per-status counts must be 4;1;1;1;1;2: $row", row.contains(";4;1;1;1;1;2;"))
    }

    @Test
    fun `csv tickets export keeps voucher codes verbatim`() {
        val wifis = listOf(WifiEntity(id = 1, name = "Salon Central", folderPrefix = "Salon_Central", createdAt = 1000L))
        val lots = listOf(LotEntity(id = 5, wifiId = 1, name = "Soir", duration = "1j", price = "300", currency = "CFA", createdAt = 1000L, ticketCount = 2))
        val tickets = listOf(
            TicketEntity(100, 5, 1, "rgzff3d", TicketStatus.DISPONIBLE),
            TicketEntity(101, 5, 2, "re7fhff", TicketStatus.IMPRIME),
        )

        val csv = CsvFormatter.formatTicketsCsv(wifis, lots, tickets)
        val lines = csv.removePrefix("\uFEFF").trim().lines()
        assertEquals(3, lines.size)
        assertTrue(lines[1].contains(";1;rgzff3d;Disponible;"))
        assertTrue(lines[2].contains(";2;re7fhff;Imprimé;"))
    }

    @Test
    fun `csv print history export and number range summarizer work accurately`() {
        assertEquals("1-3, 5, 8-10", CsvFormatter.summarizeTicketNumbers(listOf(10, 1, 2, 3, 5, 8, 9, 5)))
        assertEquals("", CsvFormatter.summarizeTicketNumbers(emptyList()))

        val entries = listOf(
            PrintHistoryWithLot(
                id = 7,
                lotId = 10,
                wifiId = 1,
                wifiName = "Bar du Port",
                lotName = "Week-end",
                duration = "2h",
                price = "150",
                currency = "CFA",
                printedAt = 1_700_000_000_000L,
                ticketCount = 5,
                isDuplicata = true,
                label = "Réimpression plage (DUPLICATA)",
                ticketNumbersSummary = "1-3, 5, 8",
            )
        )
        val csv = CsvFormatter.formatPrintHistoryCsv(entries)
        val lines = csv.removePrefix("\uFEFF").trim().lines()
        assertEquals(2, lines.size)
        assertTrue(lines[0].contains("ID Impression;Date et heure;Nom Wi-Fi;Nom du lot"))
        assertTrue(lines[1].contains("Bar du Port;Week-end;2h;150;CFA;Réimpression plage (DUPLICATA);Oui;5;\"1-3, 5, 8\""))
    }

    @Test
    fun `recordPrint inserts print_history entry and instant search finds ticket by code or wifi`() = runTest {
        val lotId = db.ticketDao().insertWifiLotAndTicketsTransaction(
            wifiName = "Cafe Horizon",
            folderPrefix = "Cafe_Horizon",
            lotName = "Matinee",
            duration = "3h",
            price = "100",
            priceValue = 100.0,
            currency = "CFA",
            note = "",
            templateKey = "A4_50",
            createdAt = 2000L,
            tickets = listOf(
                TicketEntity(0, 0, 1, "rgzff3d", TicketStatus.DISPONIBLE),
                TicketEntity(0, 0, 2, "re7fhff", TicketStatus.DISPONIBLE),
                TicketEntity(0, 0, 3, "sold999", TicketStatus.VENDU),
            ),
        )
        val stored = db.ticketDao().getTicketsForLotOnce(lotId)
        val toPrint = stored.filter { it.status == TicketStatus.DISPONIBLE }.map { it.id }

        repository.recordPrint(
            lotId = lotId,
            printedTicketIds = toPrint,
            isDuplicata = true,
            label = "Impression principale (DUPLICATA)",
        )

        val history = repository.printHistory.first()
        assertEquals(1, history.size)
        assertEquals("Cafe Horizon", history[0].wifiName)
        assertEquals(2, history[0].ticketCount)
        assertTrue(history[0].isDuplicata)
        assertEquals("1-2", history[0].ticketNumbersSummary)

        // Instant quick search by partial code
        val byCode = repository.searchTickets("ff3d", null, null, null, null, null, null).first()
        assertEquals(listOf("rgzff3d"), byCode.map { it.code })

        // Instant quick search by Wi-Fi name
        val byWifi = repository.searchTickets("horizon", null, null, null, null, null, null).first()
        assertEquals(3, byWifi.size)
    }

    @Test
    fun `backup validator stays compatible with v1 and validates v2 printHistory references`() {
        val v1Json = """
            {
              "app": "Ticket",
              "version": 1,
              "wifis": [{"id": 1, "name": "Wifi A", "folderPrefix": "Wifi_A", "createdAt": 1000}],
              "lots": [{"id": 10, "wifiId": 1, "name": "Lot 1", "createdAt": 1000}],
              "tickets": [{"id": 100, "lotId": 10, "number": 1, "code": "abc", "status": "DISPONIBLE"}]
            }
        """.trimIndent()
        val parsedV1 = BackupJsonValidator.parseAndValidateFull(v1Json)
        assertEquals(0, parsedV1.printHistory.size)

        val v2Valid = """
            {
              "app": "Ticket",
              "version": 2,
              "wifis": [{"id": 1, "name": "Wifi A", "folderPrefix": "Wifi_A", "createdAt": 1000}],
              "lots": [{"id": 10, "wifiId": 1, "name": "Lot 1", "createdAt": 1000}],
              "tickets": [{"id": 100, "lotId": 10, "number": 1, "code": "abc", "status": "IMPRIME"}],
              "printHistory": [{"id": 50, "lotId": 10, "printedAt": 2000, "ticketCount": 1, "isDuplicata": false, "label": "Impression", "ticketNumbersSummary": "1"}]
            }
        """.trimIndent()
        val parsedV2 = BackupJsonValidator.parseAndValidateFull(v2Valid)
        assertEquals(1, parsedV2.printHistory.size)
        assertEquals(10L, parsedV2.printHistory[0].lotId)

        val v2BrokenRef = """
            {
              "app": "Ticket",
              "version": 2,
              "wifis": [{"id": 1, "name": "Wifi A", "folderPrefix": "Wifi_A", "createdAt": 1000}],
              "lots": [{"id": 10, "wifiId": 1, "name": "Lot 1", "createdAt": 1000}],
              "tickets": [],
              "printHistory": [{"id": 50, "lotId": 999, "printedAt": 2000}]
            }
        """.trimIndent()
        try {
            BackupJsonValidator.parseAndValidateFull(v2BrokenRef)
            fail("Broken printHistory.lotId reference must be rejected")
        } catch (_: IllegalArgumentException) {
            // Expected
        }
    }

    @Test
    fun `migration 1 to 2 creates print_history and preserves existing wifi lot and ticket data`() {
        val dbFile = File(context.cacheDir, "migration_test_${System.nanoTime()}.db")
        try {
            // Seed v1 schema manually
            val rawDb = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
            rawDb.execSQL("CREATE TABLE `wifis` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `folderPrefix` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `isTrashed` INTEGER NOT NULL, `trashedAt` INTEGER)")
            rawDb.execSQL("CREATE TABLE `lots` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `wifiId` INTEGER NOT NULL, `name` TEXT NOT NULL, `duration` TEXT NOT NULL, `price` TEXT NOT NULL, `priceValue` REAL NOT NULL, `currency` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `lastPdfAt` INTEGER, `pdfUri` TEXT, `pdfFileName` TEXT, `ticketCount` INTEGER NOT NULL, `printCount` INTEGER NOT NULL, `note` TEXT NOT NULL, `templateKey` TEXT NOT NULL, `isTrashed` INTEGER NOT NULL, `trashedAt` INTEGER, FOREIGN KEY(`wifiId`) REFERENCES `wifis`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
            rawDb.execSQL("CREATE TABLE `tickets` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `lotId` INTEGER NOT NULL, `number` INTEGER NOT NULL, `code` TEXT NOT NULL, `status` TEXT NOT NULL, FOREIGN KEY(`lotId`) REFERENCES `lots`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
            rawDb.execSQL("INSERT INTO wifis (id, name, folderPrefix, createdAt, isTrashed, trashedAt) VALUES (1, 'Ancien Wifi', 'Ancien_Wifi', 1000, 0, NULL)")
            rawDb.execSQL("INSERT INTO lots (id, wifiId, name, duration, price, priceValue, currency, createdAt, lastPdfAt, pdfUri, pdfFileName, ticketCount, printCount, note, templateKey, isTrashed, trashedAt) VALUES (10, 1, 'Lot Existant', '1h', '100', 100.0, 'CFA', 1000, NULL, NULL, NULL, 1, 1, '', 'A4_50', 0, NULL)")
            rawDb.execSQL("INSERT INTO tickets (id, lotId, number, code, status) VALUES (100, 10, 1, 'KEEP_ME_1', 'IMPRIME')")
            rawDb.version = 1
            rawDb.close()

            // Open with Room MIGRATION_1_2
            val helper = FrameworkSQLiteOpenHelperFactory().create(
                androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                    .name(dbFile.absolutePath)
                    .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(2) {
                        override fun onCreate(db: SupportSQLiteDatabase) {}
                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                            AppDatabase.MIGRATION_1_2.migrate(db)
                        }
                    })
                    .build()
            )
            val upgraded = helper.writableDatabase
            upgraded.query("SELECT code FROM tickets WHERE id = 100").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("KEEP_ME_1", c.getString(0))
            }
            upgraded.execSQL("INSERT INTO print_history (lotId, printedAt, ticketCount, isDuplicata, label, ticketNumbersSummary) VALUES (10, 2000, 1, 0, 'Test', '1')")
            upgraded.query("SELECT COUNT(*) FROM print_history").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(1, c.getInt(0))
            }
            helper.close()
        } finally {
            dbFile.delete()
        }
    }
}
