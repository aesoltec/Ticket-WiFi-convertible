package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.local.LotEntity
import com.example.data.local.LotWithWifi
import com.example.data.local.PreferencesManager
import com.example.data.local.StatusCount
import com.example.data.local.ThemeMode
import com.example.data.local.TicketDao
import com.example.data.local.TicketEntity
import com.example.data.local.TicketSearchResult
import com.example.data.local.TicketStatus
import com.example.data.local.UserSettings
import com.example.data.local.WifiEntity
import com.example.data.local.WifiSummary
import com.example.domain.backup.BackupManager
import com.example.domain.backup.BackupStats
import com.example.domain.model.ParsedTicketDraft
import com.example.domain.model.PdfTemplate
import com.example.domain.pdf.PdfFileManager
import com.example.domain.pdf.PdfGenerationRequest
import com.example.domain.pdf.PdfGenerationResult
import com.example.domain.pdf.PdfProgress
import com.example.domain.pdf.TicketPdfGenerator
import com.example.domain.util.FormatUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class TicketRepository(
    private val context: Context,
    private val dao: TicketDao,
    private val preferences: PreferencesManager,
    private val pdfGenerator: TicketPdfGenerator,
    private val backupManager: BackupManager,
) {
    val userSettings: Flow<UserSettings> = preferences.settings

    val wifiSummaries: Flow<List<WifiSummary>> = dao.observeWifiSummaries()
    val activeWifis: Flow<List<WifiEntity>> = dao.observeActiveWifis()
    val allActiveLots: Flow<List<LotWithWifi>> = dao.observeAllActiveLotsWithWifi()
    val distinctDurations: Flow<List<String>> = dao.observeDistinctDurations()
    val distinctPrices: Flow<List<String>> = dao.observeDistinctPrices()

    val trashedWifis: Flow<List<WifiEntity>> = dao.observeTrashedWifis()
    val trashedLots: Flow<List<LotWithWifi>> = dao.observeTrashedLots()
    val totalTrashCount: Flow<Int> = combine(
        dao.observeTrashedWifiCount(),
        dao.observeTrashedLotCount()
    ) { w, l -> w + l }

    // ---------- Settings ----------
    suspend fun setDefaultCurrency(currency: String) = preferences.setDefaultCurrency(currency)
    suspend fun setDefaultTemplate(template: PdfTemplate) = preferences.setDefaultTemplate(template)
    suspend fun setThemeMode(mode: ThemeMode) = preferences.setThemeMode(mode)
    suspend fun setDuplicataDefault(enabled: Boolean) = preferences.setDuplicataDefault(enabled)

    // ---------- Reads ----------
    fun observeWifiById(wifiId: Long): Flow<WifiEntity?> = dao.observeWifiById(wifiId)
    fun observeLotsForWifi(wifiId: Long): Flow<List<LotWithWifi>> = dao.observeLotsForWifi(wifiId)
    fun observeLotWithWifi(lotId: Long): Flow<LotWithWifi?> = dao.observeLotWithWifi(lotId)
    fun observeTicketsForLot(lotId: Long): Flow<List<TicketEntity>> = dao.observeTicketsForLot(lotId)
    fun observeTicketStatusCounts(lotId: Long): Flow<List<StatusCount>> = dao.observeTicketStatusCounts(lotId)

    suspend fun getAllActiveCodes(): Set<String> = dao.getAllActiveCodes().toSet()

    fun searchTickets(
        query: String,
        wifiId: Long?,
        duration: String?,
        price: String?,
        status: TicketStatus?,
        fromMillis: Long?,
        toMillis: Long?,
    ): Flow<List<TicketSearchResult>> = dao.searchTickets(
        query = query.trim(),
        wifiId = wifiId,
        duration = duration,
        price = price,
        status = status,
        fromMillis = fromMillis,
        toMillis = toMillis,
    )

    // ---------- Create / Import Lot ----------
    suspend fun createLotWithTickets(
        wifiName: String,
        lotName: String,
        duration: String,
        currency: String,
        price: String,
        note: String,
        template: PdfTemplate,
        drafts: List<ParsedTicketDraft>,
        generatePdfNow: Boolean,
        onPdfProgress: (PdfProgress) -> Unit = {},
    ): Pair<Long, PdfGenerationResult?> {
        require(wifiName.isNotBlank()) { "Le nom du Wi-Fi est requis." }
        require(drafts.isNotEmpty()) { "Aucun ticket à enregistrer." }

        val cleanWifi = wifiName.trim().replace(Regex("\\s+"), " ")
        val cleanCurrency = currency.trim().uppercase().ifBlank { "CFA" }
        val cleanDuration = duration.trim()
        val cleanPrice = price.trim()
        val now = System.currentTimeMillis()

        val existingWifi = dao.findWifiByName(cleanWifi)
        val wifiId = if (existingWifi != null) {
            if (existingWifi.isTrashed) {
                dao.restoreWifi(existingWifi.id)
            }
            existingWifi.id
        } else {
            dao.insertWifi(
                WifiEntity(
                    name = cleanWifi,
                    folderPrefix = FormatUtils.sanitizeFileSegment(cleanWifi, "Wifi"),
                    createdAt = now,
                )
            )
        }

        val wifi = dao.getWifiById(wifiId) ?: error("Impossible de récupérer le dossier Wi-Fi.")
        val effectiveLotName = lotName.trim().ifBlank {
            val durPart = cleanDuration.ifBlank { "Lot" }
            "$durPart — ${FormatUtils.formatDateShort(now)}"
        }

        val lotId = dao.insertLot(
            LotEntity(
                wifiId = wifiId,
                name = effectiveLotName,
                duration = cleanDuration,
                price = cleanPrice,
                priceValue = FormatUtils.parsePriceValue(cleanPrice),
                currency = cleanCurrency,
                createdAt = now,
                ticketCount = drafts.size,
                printCount = 0,
                note = note.trim(),
                templateKey = template.key,
            )
        )

        val entities = drafts.map { draft ->
            TicketEntity(
                lotId = lotId,
                number = draft.number,
                code = draft.code,
                status = TicketStatus.DISPONIBLE,
            )
        }
        entities.chunked(500).forEach { chunk ->
            dao.insertTickets(chunk)
        }

        val pdfResult = if (generatePdfNow) {
            val insertedTickets = dao.getTicketsForLotOnce(lotId)
            val result = pdfGenerator.generate(
                PdfGenerationRequest(
                    wifiName = wifi.name,
                    folderPrefix = wifi.folderPrefix,
                    duration = cleanDuration,
                    currency = cleanCurrency,
                    price = cleanPrice,
                    tickets = insertedTickets,
                    template = template,
                    isDuplicata = false,
                ),
                onProgress = onPdfProgress,
            )
            dao.updateLotPdf(
                lotId = lotId,
                uri = result.uri.toString(),
                fileName = result.fileName,
                timestamp = result.createdAt,
                templateKey = template.key,
            )
            result
        } else {
            null
        }

        return lotId to pdfResult
    }

    // ---------- PDF Generation / Regeneration / Reprint ----------
    fun pdfExists(uriString: String?): Boolean = PdfFileManager.exists(context, uriString)

    suspend fun regenerateLotPdf(
        lotId: Long,
        templateOverride: PdfTemplate? = null,
        onProgress: (PdfProgress) -> Unit = {},
    ): PdfGenerationResult {
        val lot = dao.getLotWithWifiOnce(lotId) ?: error("Lot introuvable.")
        val tickets = dao.getTicketsForLotOnce(lotId)
        require(tickets.isNotEmpty()) { "Ce lot ne contient aucun ticket." }
        val template = templateOverride ?: PdfTemplate.fromKey(lot.templateKey)

        val result = pdfGenerator.generate(
            PdfGenerationRequest(
                wifiName = lot.wifiName,
                folderPrefix = lot.folderPrefix,
                duration = lot.duration,
                currency = lot.currency,
                price = lot.price,
                tickets = tickets,
                template = template,
                isDuplicata = false,
            ),
            onProgress = onProgress,
        )
        dao.updateLotPdf(
            lotId = lotId,
            uri = result.uri.toString(),
            fileName = result.fileName,
            timestamp = result.createdAt,
            templateKey = template.key,
        )
        return result
    }

    suspend fun generateReprintPdf(
        lotId: Long,
        selectedTickets: List<TicketEntity>,
        isDuplicata: Boolean,
        templateOverride: PdfTemplate? = null,
        labelSuffix: String = "reimp",
        onProgress: (PdfProgress) -> Unit = {},
    ): PdfGenerationResult {
        val lot = dao.getLotWithWifiOnce(lotId) ?: error("Lot introuvable.")
        require(selectedTickets.isNotEmpty()) { "Aucun ticket sélectionné pour la réimpression." }
        val template = templateOverride ?: PdfTemplate.fromKey(lot.templateKey)

        val result = pdfGenerator.generate(
            PdfGenerationRequest(
                wifiName = lot.wifiName,
                folderPrefix = lot.folderPrefix,
                duration = lot.duration,
                currency = lot.currency,
                price = lot.price,
                tickets = selectedTickets.sortedBy { it.number },
                template = template,
                isDuplicata = isDuplicata,
                fileNameSuffix = if (isDuplicata) "DUPLICATA_$labelSuffix" else labelSuffix,
                saveToTempCache = true,
            ),
            onProgress = onProgress,
        )
        return result
    }

    suspend fun recordPrint(lotId: Long, printedTicketIds: List<Long>? = null) {
        dao.incrementLotPrintCount(lotId)
        if (printedTicketIds.isNullOrEmpty()) {
            dao.markAvailableTicketsPrinted(lotId, TicketStatus.IMPRIME)
        } else {
            // Never overwrite VENDU or ANNULE status when marking reprinted tickets
            dao.updateTicketsStatusExcept(
                ticketIds = printedTicketIds,
                newStatus = TicketStatus.IMPRIME,
                excludedStatus = TicketStatus.VENDU,
            )
        }
    }

    // ---------- Edits ----------
    suspend fun renameWifi(wifiId: Long, newName: String) {
        val clean = newName.trim().replace(Regex("\\s+"), " ")
        require(clean.isNotEmpty()) { "Le nom du Wi-Fi ne peut pas être vide." }
        val existing = dao.findWifiByName(clean)
        if (existing != null && existing.id != wifiId) {
            error("Un dossier Wi-Fi nommé « $clean » existe déjà.")
        }
        dao.renameWifi(wifiId, clean, FormatUtils.sanitizeFileSegment(clean, "Wifi"))
    }

    suspend fun updateLotNote(lotId: Long, note: String) = dao.updateLotNote(lotId, note.trim())

    suspend fun updateTicketStatus(ticketId: Long, status: TicketStatus) =
        dao.updateTicketStatus(ticketId, status)

    suspend fun updateTicketsStatus(ticketIds: List<Long>, status: TicketStatus) {
        if (ticketIds.isEmpty()) return
        ticketIds.chunked(500).forEach { chunk ->
            dao.updateTicketsStatus(chunk, status)
        }
    }

    // ---------- Trash (30 days) ----------
    suspend fun moveWifiToTrash(wifiId: Long) {
        val now = System.currentTimeMillis()
        dao.trashWifi(wifiId, now)
        dao.trashLotsByWifi(wifiId, now)
    }

    suspend fun restoreWifiFromTrash(wifiId: Long) {
        dao.restoreWifi(wifiId)
        dao.restoreLotsByWifi(wifiId)
    }

    suspend fun moveLotToTrash(lotId: Long) = dao.trashLot(lotId, System.currentTimeMillis())

    suspend fun restoreLotFromTrash(lotId: Long) = dao.restoreLot(lotId)

    suspend fun deleteWifiPermanently(wifiId: Long) = dao.deleteWifiPermanently(wifiId)

    suspend fun deleteLotPermanently(lotId: Long) = dao.deleteLotPermanently(lotId)

    suspend fun emptyTrash() {
        dao.emptyTrashedLots()
        dao.emptyTrashedWifis()
    }

    suspend fun purgeExpiredTrash() {
        val cutoff = System.currentTimeMillis() - 30L * 24L * 60L * 60L * 1000L
        dao.purgeExpiredLots(cutoff)
        dao.purgeExpiredWifis(cutoff)
    }

    // ---------- Backup & Restore ----------
    suspend fun exportBackup(uri: Uri): BackupStats {
        val wifis = dao.getAllWifisOnce()
        val lots = dao.getAllLotsOnce()
        val tickets = dao.getAllTicketsOnce()
        return backupManager.exportToUri(uri, wifis, lots, tickets)
    }

    suspend fun restoreBackup(uri: Uri): BackupStats {
        val (wifis, lots, tickets) = backupManager.readFromUri(uri)
        dao.replaceAllData(wifis, lots, tickets)
        return BackupStats(
            wifiCount = wifis.size,
            lotCount = lots.size,
            ticketCount = tickets.size,
            exportedAt = System.currentTimeMillis(),
        )
    }
}
