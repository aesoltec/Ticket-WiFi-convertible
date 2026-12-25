package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TicketDao {

    // ---------- WIFI ----------

    @Query("""
        SELECT w.id, w.name, w.folderPrefix, w.createdAt,
               COUNT(DISTINCT CASE WHEN l.isTrashed = 0 THEN l.id END) AS lotCount,
               COALESCE(SUM(CASE WHEN l.isTrashed = 0 THEN l.ticketCount ELSE 0 END), 0) AS ticketCount,
               MAX(CASE WHEN l.isTrashed = 0 THEN l.lastPdfAt ELSE NULL END) AS lastPdfAt
        FROM wifis w
        LEFT JOIN lots l ON l.wifiId = w.id
        WHERE w.isTrashed = 0
        GROUP BY w.id
        ORDER BY COALESCE(MAX(CASE WHEN l.isTrashed = 0 THEN l.createdAt ELSE NULL END), w.createdAt) DESC
    """)
    fun observeWifiSummaries(): Flow<List<WifiSummary>>

    @Query("SELECT * FROM wifis WHERE isTrashed = 0 ORDER BY name COLLATE NOCASE ASC")
    fun observeActiveWifis(): Flow<List<WifiEntity>>

    @Query("SELECT * FROM wifis WHERE isTrashed = 1 ORDER BY trashedAt DESC")
    fun observeTrashedWifis(): Flow<List<WifiEntity>>

    @Query("SELECT * FROM wifis WHERE id = :wifiId LIMIT 1")
    fun observeWifiById(wifiId: Long): Flow<WifiEntity?>

    @Query("SELECT * FROM wifis WHERE id = :wifiId LIMIT 1")
    suspend fun getWifiById(wifiId: Long): WifiEntity?

    @Query("SELECT * FROM wifis WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun findWifiByName(name: String): WifiEntity?

    @Query("SELECT * FROM wifis ORDER BY id ASC")
    suspend fun getAllWifisOnce(): List<WifiEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertWifi(wifi: WifiEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWifisReplace(wifis: List<WifiEntity>)

    @Update
    suspend fun updateWifi(wifi: WifiEntity)

    @Query("UPDATE wifis SET name = :newName, folderPrefix = :newPrefix WHERE id = :wifiId")
    suspend fun renameWifi(wifiId: Long, newName: String, newPrefix: String)

    @Query("""
        UPDATE wifis
        SET contactPhone = :contactPhone,
            instructions = :instructions,
            hotspotUrl = :hotspotUrl,
            logoPath = :logoPath
        WHERE id = :wifiId
    """)
    suspend fun updateWifiCustomization(
        wifiId: Long,
        contactPhone: String,
        instructions: String,
        hotspotUrl: String,
        logoPath: String,
    )

    @Query("UPDATE wifis SET isTrashed = 1, trashedAt = :trashedAt WHERE id = :wifiId")
    suspend fun trashWifi(wifiId: Long, trashedAt: Long)

    @Query("UPDATE wifis SET isTrashed = 0, trashedAt = NULL WHERE id = :wifiId")
    suspend fun restoreWifi(wifiId: Long)

    @Query("DELETE FROM wifis WHERE id = :wifiId")
    suspend fun deleteWifiPermanently(wifiId: Long)

    @Query("DELETE FROM wifis WHERE isTrashed = 1 AND trashedAt IS NOT NULL AND trashedAt < :cutoffMillis")
    suspend fun purgeExpiredWifis(cutoffMillis: Long)

    // ---------- LOTS ----------

    @Query("""
        SELECT l.*, w.name AS wifiName, w.folderPrefix AS folderPrefix
        FROM lots l
        INNER JOIN wifis w ON w.id = l.wifiId
        WHERE l.wifiId = :wifiId AND l.isTrashed = 0 AND w.isTrashed = 0
        ORDER BY l.createdAt DESC
    """)
    fun observeLotsForWifi(wifiId: Long): Flow<List<LotWithWifi>>

    @Query("""
        SELECT l.*, w.name AS wifiName, w.folderPrefix AS folderPrefix
        FROM lots l
        INNER JOIN wifis w ON w.id = l.wifiId
        WHERE l.id = :lotId
        LIMIT 1
    """)
    fun observeLotWithWifi(lotId: Long): Flow<LotWithWifi?>

    @Query("""
        SELECT l.*, w.name AS wifiName, w.folderPrefix AS folderPrefix
        FROM lots l
        INNER JOIN wifis w ON w.id = l.wifiId
        WHERE l.id = :lotId
        LIMIT 1
    """)
    suspend fun getLotWithWifiOnce(lotId: Long): LotWithWifi?

    @Query("""
        SELECT l.*, w.name AS wifiName, w.folderPrefix AS folderPrefix
        FROM lots l
        INNER JOIN wifis w ON w.id = l.wifiId
        WHERE l.isTrashed = 1 AND w.isTrashed = 0
        ORDER BY l.trashedAt DESC
    """)
    fun observeTrashedLots(): Flow<List<LotWithWifi>>

    @Query("""
        SELECT l.*, w.name AS wifiName, w.folderPrefix AS folderPrefix
        FROM lots l
        INNER JOIN wifis w ON w.id = l.wifiId
        WHERE l.isTrashed = 0 AND w.isTrashed = 0
        ORDER BY l.createdAt DESC
    """)
    fun observeAllActiveLotsWithWifi(): Flow<List<LotWithWifi>>

    @Query("SELECT DISTINCT duration FROM lots WHERE isTrashed = 0 ORDER BY duration ASC")
    fun observeDistinctDurations(): Flow<List<String>>

    @Query("SELECT DISTINCT price FROM lots WHERE isTrashed = 0 ORDER BY priceValue ASC")
    fun observeDistinctPrices(): Flow<List<String>>

    @Query("SELECT * FROM lots WHERE id = :lotId LIMIT 1")
    suspend fun getLotById(lotId: Long): LotEntity?

    @Query("SELECT * FROM lots ORDER BY id ASC")
    suspend fun getAllLotsOnce(): List<LotEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertLot(lot: LotEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLotsReplace(lots: List<LotEntity>)

    @Update
    suspend fun updateLot(lot: LotEntity)

    @Query("UPDATE lots SET pdfUri = :uri, pdfFileName = :fileName, lastPdfAt = :timestamp, templateKey = :templateKey WHERE id = :lotId")
    suspend fun updateLotPdf(lotId: Long, uri: String, fileName: String, timestamp: Long, templateKey: String)

    @Query("UPDATE lots SET printCount = printCount + 1 WHERE id = :lotId")
    suspend fun incrementLotPrintCount(lotId: Long)

    @Query("UPDATE lots SET note = :note WHERE id = :lotId")
    suspend fun updateLotNote(lotId: Long, note: String)

    @Query("UPDATE lots SET isTrashed = 1, trashedAt = :trashedAt, trashedWithWifi = 0 WHERE id = :lotId")
    suspend fun trashLot(lotId: Long, trashedAt: Long)

    @Query("UPDATE lots SET isTrashed = 1, trashedAt = :trashedAt, trashedWithWifi = 1 WHERE wifiId = :wifiId AND isTrashed = 0")
    suspend fun trashLotsByWifi(wifiId: Long, trashedAt: Long)

    @Query("UPDATE lots SET isTrashed = 0, trashedAt = NULL, trashedWithWifi = 0 WHERE id = :lotId")
    suspend fun restoreLot(lotId: Long)

    @Query("UPDATE lots SET isTrashed = 0, trashedAt = NULL, trashedWithWifi = 0 WHERE wifiId = :wifiId AND isTrashed = 1 AND trashedWithWifi = 1")
    suspend fun restoreLotsByWifi(wifiId: Long)

    @Query("DELETE FROM lots WHERE id = :lotId")
    suspend fun deleteLotPermanently(lotId: Long)

    @Query("DELETE FROM lots WHERE isTrashed = 1 AND trashedAt IS NOT NULL AND trashedAt < :cutoffMillis")
    suspend fun purgeExpiredLots(cutoffMillis: Long)

    @Query("SELECT COUNT(*) FROM wifis WHERE isTrashed = 1")
    fun observeTrashedWifiCount(): Flow<Int>

    @Query("""
        SELECT COUNT(*) FROM lots l
        INNER JOIN wifis w ON w.id = l.wifiId
        WHERE l.isTrashed = 1 AND w.isTrashed = 0
    """)
    fun observeTrashedLotCount(): Flow<Int>

    @Query("DELETE FROM wifis WHERE isTrashed = 1")
    suspend fun emptyTrashedWifis()

    @Query("DELETE FROM lots WHERE isTrashed = 1")
    suspend fun emptyTrashedLots()

    // ---------- TICKETS ----------

    @Query("SELECT * FROM tickets WHERE lotId = :lotId ORDER BY number ASC, id ASC")
    fun observeTicketsForLot(lotId: Long): Flow<List<TicketEntity>>

    @Query("SELECT * FROM tickets WHERE lotId = :lotId ORDER BY number ASC, id ASC")
    suspend fun getTicketsForLotOnce(lotId: Long): List<TicketEntity>

    @Query("SELECT status, COUNT(*) AS count FROM tickets WHERE lotId = :lotId GROUP BY status")
    fun observeTicketStatusCounts(lotId: Long): Flow<List<StatusCount>>

    @Query("SELECT * FROM tickets ORDER BY id ASC")
    suspend fun getAllTicketsOnce(): List<TicketEntity>

    @Query("""
        SELECT t.code FROM tickets t
        INNER JOIN lots l ON l.id = t.lotId
        INNER JOIN wifis w ON w.id = l.wifiId
        WHERE l.isTrashed = 0 AND w.isTrashed = 0
    """)
    suspend fun getAllActiveCodes(): List<String>

    @Query("""
        SELECT t.code FROM tickets t
        INNER JOIN lots l ON l.id = t.lotId
        INNER JOIN wifis w ON w.id = l.wifiId
        WHERE t.code IN (:codes) AND l.isTrashed = 0 AND w.isTrashed = 0
    """)
    suspend fun findExistingCodes(codes: List<String>): List<String>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTickets(tickets: List<TicketEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTicketsReplace(tickets: List<TicketEntity>)

    @Query("UPDATE tickets SET status = :status WHERE id = :ticketId")
    suspend fun updateTicketStatus(ticketId: Long, status: TicketStatus)

    @Query("UPDATE tickets SET status = :status WHERE id IN (:ticketIds)")
    suspend fun updateTicketsStatus(ticketIds: List<Long>, status: TicketStatus)

    @Query("UPDATE tickets SET status = 'VENDU', soldAt = :soldAt, soldBy = :soldBy WHERE id IN (:ticketIds) AND status != 'ANNULE'")
    suspend fun markTicketsSold(ticketIds: List<Long>, soldAt: Long, soldBy: String)

    @Query("""
        SELECT t.* FROM tickets t
        INNER JOIN lots l ON l.id = t.lotId
        INNER JOIN wifis w ON w.id = l.wifiId
        WHERE l.isTrashed = 0 AND w.isTrashed = 0
    """)
    fun observeAllActiveTickets(): Flow<List<TicketEntity>>

    @Query("SELECT COUNT(*) FROM wifis")
    suspend fun getWifiCountOnce(): Int

    @Query("SELECT COUNT(*) FROM lots")
    suspend fun getLotCountOnce(): Int

    @Query("UPDATE tickets SET status = :newStatus WHERE id IN (:ticketIds) AND status = :onlyFromStatus")
    suspend fun updateTicketsStatusIfCurrently(
        ticketIds: List<Long>,
        newStatus: TicketStatus,
        onlyFromStatus: TicketStatus,
    )

    @Query("UPDATE tickets SET status = :newStatus WHERE lotId = :lotId AND status = 'DISPONIBLE'")
    suspend fun markAvailableTicketsPrinted(lotId: Long, newStatus: TicketStatus = TicketStatus.IMPRIME)

    /**
     * Atomically creates or reuses the Wifi folder, creates the Lot, and inserts all Tickets.
     * Any failure rolls back the entire transaction so no orphan Wifi/Lot is left behind.
     */
    @Transaction
    suspend fun insertWifiLotAndTicketsTransaction(
        wifiName: String,
        folderPrefix: String,
        lotName: String,
        duration: String,
        price: String,
        priceValue: Double,
        currency: String,
        note: String,
        templateKey: String,
        createdAt: Long,
        tickets: List<TicketEntity>,
    ): Long {
        val existingWifi = findWifiByName(wifiName)
        val wifiId = if (existingWifi != null) {
            if (existingWifi.isTrashed) {
                restoreWifi(existingWifi.id)
            }
            existingWifi.id
        } else {
            insertWifi(
                WifiEntity(
                    name = wifiName,
                    folderPrefix = folderPrefix,
                    createdAt = createdAt,
                )
            )
        }

        val lotId = insertLot(
            LotEntity(
                wifiId = wifiId,
                name = lotName,
                duration = duration,
                price = price,
                priceValue = priceValue,
                currency = currency,
                createdAt = createdAt,
                ticketCount = tickets.size,
                printCount = 0,
                note = note,
                templateKey = templateKey,
            )
        )

        val boundTickets = tickets.map { it.copy(lotId = lotId) }
        boundTickets.chunked(500).forEach { chunk ->
            insertTickets(chunk)
        }
        return lotId
    }

    // ---------- GLOBAL SEARCH ----------

    @Query("""
        SELECT t.id AS ticketId, t.lotId, l.wifiId, t.number, t.code, t.status,
               w.name AS wifiName, l.name AS lotName, l.duration, l.price, l.currency,
               l.createdAt, l.ticketCount
        FROM tickets t
        INNER JOIN lots l ON l.id = t.lotId
        INNER JOIN wifis w ON w.id = l.wifiId
        WHERE l.isTrashed = 0 AND w.isTrashed = 0
          AND (:query = '' OR t.code LIKE '%' || :query || '%' OR w.name LIKE '%' || :query || '%' OR l.name LIKE '%' || :query || '%')
          AND (:wifiId IS NULL OR l.wifiId = :wifiId)
          AND (:duration IS NULL OR l.duration = :duration)
          AND (:price IS NULL OR l.price = :price)
          AND (:status IS NULL OR t.status = :status)
          AND (:fromMillis IS NULL OR l.createdAt >= :fromMillis)
          AND (:toMillis IS NULL OR l.createdAt <= :toMillis)
        ORDER BY l.createdAt DESC, t.number ASC
        LIMIT :limit OFFSET :offset
    """)
    fun searchTickets(
        query: String,
        wifiId: Long?,
        duration: String?,
        price: String?,
        status: TicketStatus?,
        fromMillis: Long?,
        toMillis: Long?,
        limit: Int = 50,
        offset: Int = 0,
    ): Flow<List<TicketSearchResult>>

    @Query("""
        SELECT COUNT(*)
        FROM tickets t
        INNER JOIN lots l ON l.id = t.lotId
        INNER JOIN wifis w ON w.id = l.wifiId
        WHERE l.isTrashed = 0 AND w.isTrashed = 0
          AND (:query = '' OR t.code LIKE '%' || :query || '%' OR w.name LIKE '%' || :query || '%' OR l.name LIKE '%' || :query || '%')
          AND (:wifiId IS NULL OR l.wifiId = :wifiId)
          AND (:duration IS NULL OR l.duration = :duration)
          AND (:price IS NULL OR l.price = :price)
          AND (:status IS NULL OR t.status = :status)
          AND (:fromMillis IS NULL OR l.createdAt >= :fromMillis)
          AND (:toMillis IS NULL OR l.createdAt <= :toMillis)
    """)
    fun countSearchTickets(
        query: String,
        wifiId: Long?,
        duration: String?,
        price: String?,
        status: TicketStatus?,
        fromMillis: Long?,
        toMillis: Long?,
    ): Flow<Int>

    @Query("SELECT * FROM tickets WHERE id IN (:ticketIds) ORDER BY number ASC")
    suspend fun getTicketsByIds(ticketIds: List<Long>): List<TicketEntity>

    // ---------- PRINT HISTORY ----------

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPrintHistory(entry: PrintHistoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPrintHistoryReplace(entries: List<PrintHistoryEntity>)

    @Query("""
        SELECT h.id, h.lotId, l.wifiId, w.name AS wifiName, l.name AS lotName,
               l.duration, l.price, l.currency, h.printedAt, h.ticketCount,
               h.isDuplicata, h.label, h.ticketNumbersSummary
        FROM print_history h
        INNER JOIN lots l ON l.id = h.lotId
        INNER JOIN wifis w ON w.id = l.wifiId
        ORDER BY h.printedAt DESC, h.id DESC
    """)
    fun observePrintHistory(): Flow<List<PrintHistoryWithLot>>

    @Query("""
        SELECT h.id, h.lotId, l.wifiId, w.name AS wifiName, l.name AS lotName,
               l.duration, l.price, l.currency, h.printedAt, h.ticketCount,
               h.isDuplicata, h.label, h.ticketNumbersSummary
        FROM print_history h
        INNER JOIN lots l ON l.id = h.lotId
        INNER JOIN wifis w ON w.id = l.wifiId
        ORDER BY h.printedAt DESC, h.id DESC
    """)
    suspend fun getAllPrintHistoryWithLotOnce(): List<PrintHistoryWithLot>

    @Query("SELECT * FROM print_history ORDER BY id ASC")
    suspend fun getAllPrintHistoryOnce(): List<PrintHistoryEntity>

    @Query("DELETE FROM print_history")
    suspend fun deleteAllPrintHistory()

    // ---------- BACKUP TRANSACTION ----------

    @Query("DELETE FROM tickets")
    suspend fun deleteAllTickets()

    @Query("DELETE FROM lots")
    suspend fun deleteAllLots()

    @Query("DELETE FROM wifis")
    suspend fun deleteAllWifis()

    @Transaction
    suspend fun replaceAllData(
        wifis: List<WifiEntity>,
        lots: List<LotEntity>,
        tickets: List<TicketEntity>,
        printHistory: List<PrintHistoryEntity> = emptyList(),
    ) {
        deleteAllPrintHistory()
        deleteAllTickets()
        deleteAllLots()
        deleteAllWifis()
        insertWifisReplace(wifis)
        insertLotsReplace(lots)
        // Batch insert tickets in chunks of 500 to avoid SQLite bind limit
        tickets.chunked(500).forEach { chunk ->
            insertTicketsReplace(chunk)
        }
        if (printHistory.isNotEmpty()) {
            printHistory.chunked(500).forEach { chunk ->
                insertPrintHistoryReplace(chunk)
            }
        }
    }
}
