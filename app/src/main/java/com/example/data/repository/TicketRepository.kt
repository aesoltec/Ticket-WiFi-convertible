package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.local.LotEntity
import com.example.data.local.LotWithWifi
import com.example.data.local.PreferencesManager
import com.example.data.local.PrintHistoryEntity
import com.example.data.local.PrintHistoryWithLot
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
import com.example.domain.export.CsvExportStats
import com.example.domain.export.CsvExporter
import com.example.domain.export.CsvFormatter
import com.example.domain.model.ImportLotGroup
import com.example.domain.model.ParsedTicketDraft
import com.example.domain.model.PdfTemplate
import com.example.domain.pdf.PdfFileManager
import com.example.domain.pdf.PdfGenerationRequest
import com.example.domain.pdf.PdfGenerationResult
import com.example.domain.pdf.PdfProgress
import com.example.domain.pdf.TicketPdfGenerator
import com.example.domain.util.FormatUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

data class CreatedLotOutcome(
    val lotId: Long,
    val wifiName: String,
    val lotName: String,
    val ticketCount: Int,
    val pdfGenerated: Boolean,
    val pdfError: String? = null,
    val pdfCancelled: Boolean = false,
)

class TicketRepository(
    private val context: Context,
    private val dao: TicketDao,
    private val preferences: PreferencesManager,
    private val pdfGenerator: TicketPdfGenerator,
    private val backupManager: BackupManager,
    private val csvExporter: CsvExporter = CsvExporter(context),
) {
    val userSettings: Flow<UserSettings> = preferences.settings

    val wifiSummaries: Flow<List<WifiSummary>> = dao.observeWifiSummaries()
    val activeWifis: Flow<List<WifiEntity>> = dao.observeActiveWifis()
    val allActiveLots: Flow<List<LotWithWifi>> = dao.observeAllActiveLotsWithWifi()
    val printHistory: Flow<List<PrintHistoryWithLot>> = dao.observePrintHistory()
    val distinctDurations: Flow<List<String>> = dao.observeDistinctDurations()
    val distinctPrices: Flow<List<String>> = dao.observeDistinctPrices()

    val trashedWifis: Flow<List<WifiEntity>> = dao.observeTrashedWifis()
    val trashedLots: Flow<List<LotWithWifi>> = dao.observeTrashedLots()
    val allActiveTickets: Flow<List<TicketEntity>> = dao.observeAllActiveTickets()
    val totalTrashCount: Flow<Int> = combine(
        dao.observeTrashedWifiCount(),
        dao.observeTrashedLotCount()
    ) { w, l -> w + l }

    // ---------- Settings ----------
    suspend fun setDefaultCurrency(currency: String) = preferences.setDefaultCurrency(currency)
    suspend fun setDefaultTemplate(template: PdfTemplate) = preferences.setDefaultTemplate(template)
    suspend fun setThemeMode(mode: ThemeMode) = preferences.setThemeMode(mode)
    suspend fun setDuplicataDefault(enabled: Boolean) = preferences.setDuplicataDefault(enabled)
    suspend fun setShowPdfBrandFooter(enabled: Boolean) = preferences.setShowPdfBrandFooter(enabled)
    suspend fun setLowStockThreshold(threshold: Int) = preferences.setLowStockThreshold(threshold)
    suspend fun setLicenseAccepted(accepted: Boolean) = preferences.setLicenseAccepted(accepted)
    suspend fun setLicenseReviewPending(pending: Boolean) = preferences.setLicenseReviewPending(pending)
    suspend fun setPinCredentials(hash: String, salt: String) = preferences.setPinCredentials(hash, salt)
    suspend fun clearPinCredentials() = preferences.clearPinCredentials()

    // ---------- Reads ----------
    fun observeWifiById(wifiId: Long): Flow<WifiEntity?> = dao.observeWifiById(wifiId)
    fun observeLotsForWifi(wifiId: Long): Flow<List<LotWithWifi>> = dao.observeLotsForWifi(wifiId)
    fun observeLotWithWifi(lotId: Long): Flow<LotWithWifi?> = dao.observeLotWithWifi(lotId)
    fun observeTicketsForLot(lotId: Long): Flow<List<TicketEntity>> = dao.observeTicketsForLot(lotId)
    fun observeTicketStatusCounts(lotId: Long): Flow<List<StatusCount>> = dao.observeTicketStatusCounts(lotId)

    suspend fun getAllActiveCodes(): Set<String> = dao.getAllActiveCodes().toSet()

    suspend fun hasExistingData(): Boolean = dao.getWifiCountOnce() > 0 || dao.getLotCountOnce() > 0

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
    ): Flow<List<TicketSearchResult>> = dao.searchTickets(
        query = query.trim(),
        wifiId = wifiId,
        duration = duration,
        price = price,
        status = status,
        fromMillis = fromMillis,
        toMillis = toMillis,
        limit = limit,
        offset = offset,
    )

    fun countSearchTickets(
        query: String,
        wifiId: Long?,
        duration: String?,
        price: String?,
        status: TicketStatus?,
        fromMillis: Long?,
        toMillis: Long?,
    ): Flow<Int> = dao.countSearchTickets(
        query = query.trim(),
        wifiId = wifiId,
        duration = duration,
        price = price,
        status = status,
        fromMillis = fromMillis,
        toMillis = toMillis,
    )

    // ---------- Create / Import Lots (Atomic Transaction + Safe PDF Fallback) ----------

    suspend fun createLotsFromGroups(
        groups: List<ImportLotGroup>,
        baseLotName: String,
        note: String,
        template: PdfTemplate,
        generatePdfNow: Boolean,
        onPdfProgress: (groupIndex: Int, groupCount: Int, progress: PdfProgress) -> Unit = { _, _, _ -> },
    ): List<CreatedLotOutcome> {
        require(groups.isNotEmpty()) { "Aucun groupe de tickets à enregistrer." }

        val outcomes = mutableListOf<CreatedLotOutcome>()
        val multipleGroups = groups.size > 1
        var pdfCancelledInBatch = false

        groups.forEachIndexed { idx, group ->
            val effectiveLotName = when {
                baseLotName.isNotBlank() && multipleGroups -> {
                    val tariff = listOf(group.duration, group.currency, group.price)
                        .filter { it.isNotBlank() }
                        .joinToString(" ")
                    if (tariff.isNotBlank()) "${baseLotName.trim()} — $tariff" else "${baseLotName.trim()} (${idx + 1})"
                }
                baseLotName.isNotBlank() -> baseLotName.trim()
                else -> ""
            }

            val outcome = createSingleLotAtomically(
                wifiName = group.wifiName,
                lotName = effectiveLotName,
                duration = group.duration,
                currency = group.currency,
                price = group.price,
                note = note,
                template = template,
                drafts = group.tickets,
                generatePdfNow = generatePdfNow && !pdfCancelledInBatch,
                onPdfProgress = { progress -> onPdfProgress(idx + 1, groups.size, progress) },
            )
            if (outcome.pdfCancelled) {
                pdfCancelledInBatch = true
            }
            outcomes.add(outcome)
        }

        return outcomes
    }

    /**
     * Saves Wifi + Lot + Tickets in a single atomic Room @Transaction.
     * If PDF generation fails or is cancelled afterward, the lot remains safely saved in DB
     * and the returned [CreatedLotOutcome] lets the UI offer direct PDF regeneration without re-importing.
     */
    suspend fun createSingleLotAtomically(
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
    ): CreatedLotOutcome {
        require(wifiName.isNotBlank()) { "Le nom du Wi-Fi est requis." }
        require(drafts.isNotEmpty()) { "Aucun ticket à enregistrer." }

        val cleanWifi = wifiName.trim().replace(Regex("\\s+"), " ")
        val cleanCurrency = currency.trim().uppercase().ifBlank { "CFA" }
        val cleanDuration = duration.trim()
        val cleanPrice = price.trim()
        val folderPrefix = FormatUtils.sanitizeFileSegment(cleanWifi, "Wifi")
        val now = System.currentTimeMillis()
        val effectiveLotName = lotName.trim().ifBlank {
            val durPart = cleanDuration.ifBlank { "Lot" }
            "$durPart — ${FormatUtils.formatDateShort(now)}"
        }

        val ticketEntities = drafts.map { draft ->
            TicketEntity(
                lotId = 0L, // bound inside @Transaction
                number = draft.number,
                code = draft.code,
                status = TicketStatus.DISPONIBLE,
            )
        }

        val lotId = dao.insertWifiLotAndTicketsTransaction(
            wifiName = cleanWifi,
            folderPrefix = folderPrefix,
            lotName = effectiveLotName,
            duration = cleanDuration,
            price = cleanPrice,
            priceValue = FormatUtils.parsePriceValue(cleanPrice),
            currency = cleanCurrency,
            note = note.trim(),
            templateKey = template.key,
            createdAt = now,
            tickets = ticketEntities,
        )

        if (!generatePdfNow) {
            return CreatedLotOutcome(
                lotId = lotId,
                wifiName = cleanWifi,
                lotName = effectiveLotName,
                ticketCount = drafts.size,
                pdfGenerated = false,
            )
        }

        return try {
            val insertedTickets = dao.getTicketsForLotOnce(lotId)
            val wifiEntity = dao.findWifiByName(cleanWifi)
            val showFooter = preferences.settings.first().showPdfBrandFooter
            val result = pdfGenerator.generate(
                PdfGenerationRequest(
                    wifiName = cleanWifi,
                    folderPrefix = folderPrefix,
                    duration = cleanDuration,
                    currency = cleanCurrency,
                    price = cleanPrice,
                    tickets = insertedTickets,
                    template = template,
                    isDuplicata = false,
                    showBrandFooter = showFooter,
                    contactPhone = wifiEntity?.contactPhone.orEmpty(),
                    instructions = wifiEntity?.instructions.orEmpty(),
                    hotspotUrl = wifiEntity?.hotspotUrl.orEmpty(),
                    logoPath = wifiEntity?.logoPath.orEmpty(),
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
            CreatedLotOutcome(
                lotId = lotId,
                wifiName = cleanWifi,
                lotName = effectiveLotName,
                ticketCount = drafts.size,
                pdfGenerated = true,
            )
        } catch (_: CancellationException) {
            CreatedLotOutcome(
                lotId = lotId,
                wifiName = cleanWifi,
                lotName = effectiveLotName,
                ticketCount = drafts.size,
                pdfGenerated = false,
                pdfCancelled = true,
                pdfError = "Génération PDF annulée. Le lot est enregistré : vous pouvez régénérer le PDF sans réimporter.",
            )
        } catch (e: Exception) {
            CreatedLotOutcome(
                lotId = lotId,
                wifiName = cleanWifi,
                lotName = effectiveLotName,
                ticketCount = drafts.size,
                pdfGenerated = false,
                pdfError = e.localizedMessage
                    ?: "Échec de la génération PDF. Le lot est enregistré : vous pouvez régénérer le PDF sans réimporter.",
            )
        }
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
        val wifiEntity = dao.getWifiById(lot.wifiId)
        val showFooter = preferences.settings.first().showPdfBrandFooter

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
                showBrandFooter = showFooter,
                contactPhone = wifiEntity?.contactPhone.orEmpty(),
                instructions = wifiEntity?.instructions.orEmpty(),
                hotspotUrl = wifiEntity?.hotspotUrl.orEmpty(),
                logoPath = wifiEntity?.logoPath.orEmpty(),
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
        val wifiEntity = dao.getWifiById(lot.wifiId)
        val showFooter = preferences.settings.first().showPdfBrandFooter

        return pdfGenerator.generate(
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
                showBrandFooter = showFooter,
                contactPhone = wifiEntity?.contactPhone.orEmpty(),
                instructions = wifiEntity?.instructions.orEmpty(),
                hotspotUrl = wifiEntity?.hotspotUrl.orEmpty(),
                logoPath = wifiEntity?.logoPath.orEmpty(),
            ),
            onProgress = onProgress,
        )
    }

    /**
     * Records a successful print and logs an entry in print_history.
     * Only transitions tickets currently DISPONIBLE -> IMPRIME.
     * VENDU and ANNULE statuses are NEVER modified.
     */
    suspend fun recordPrint(
        lotId: Long,
        printedTicketIds: List<Long>? = null,
        isDuplicata: Boolean = false,
        label: String = "",
    ) {
        dao.incrementLotPrintCount(lotId)
        val printedTickets = if (printedTicketIds.isNullOrEmpty()) {
            val all = dao.getTicketsForLotOnce(lotId)
            dao.markAvailableTicketsPrinted(lotId, TicketStatus.IMPRIME)
            all
        } else {
            val resolved = mutableListOf<TicketEntity>()
            printedTicketIds.chunked(500).forEach { chunk ->
                dao.updateTicketsStatusIfCurrently(
                    ticketIds = chunk,
                    newStatus = TicketStatus.IMPRIME,
                    onlyFromStatus = TicketStatus.DISPONIBLE,
                )
                resolved.addAll(dao.getTicketsByIds(chunk))
            }
            resolved
        }
        val effectiveLabel = label.ifBlank {
            if (isDuplicata) "Réimpression (DUPLICATA)" else "Impression"
        }
        dao.insertPrintHistory(
            PrintHistoryEntity(
                lotId = lotId,
                printedAt = System.currentTimeMillis(),
                ticketCount = if (printedTickets.isNotEmpty()) printedTickets.size else (printedTicketIds?.size ?: 0),
                isDuplicata = isDuplicata,
                label = effectiveLabel,
                ticketNumbersSummary = CsvFormatter.summarizeTicketNumbers(printedTickets.map { it.number }),
            )
        )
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

    suspend fun updateWifiCustomization(
        wifiId: Long,
        contactPhone: String,
        instructions: String,
        hotspotUrl: String,
        logoPath: String,
    ) = dao.updateWifiCustomization(
        wifiId = wifiId,
        contactPhone = contactPhone.trim(),
        instructions = instructions.trim(),
        hotspotUrl = hotspotUrl.trim(),
        logoPath = logoPath.trim(),
    )

    suspend fun updateLotNote(lotId: Long, note: String) = dao.updateLotNote(lotId, note.trim())

    suspend fun updateTicketStatus(ticketId: Long, status: TicketStatus) =
        dao.updateTicketStatus(ticketId, status)

    suspend fun updateTicketsStatus(ticketIds: List<Long>, status: TicketStatus) {
        if (ticketIds.isEmpty()) return
        ticketIds.chunked(500).forEach { chunk ->
            dao.updateTicketsStatus(chunk, status)
        }
    }

    suspend fun markTicketsSold(
        ticketIds: List<Long>,
        soldBy: String,
        soldAt: Long = System.currentTimeMillis(),
    ) {
        if (ticketIds.isEmpty()) return
        val cleanSeller = soldBy.trim()
        ticketIds.chunked(500).forEach { chunk ->
            dao.markTicketsSold(chunk, soldAt = soldAt, soldBy = cleanSeller)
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

    // ---------- CSV Exports ----------
    suspend fun exportLotsCsv(uri: Uri): CsvExportStats {
        val wifis = dao.getAllWifisOnce()
        val lots = dao.getAllLotsOnce()
        val tickets = dao.getAllTicketsOnce()
        val csv = CsvFormatter.formatLotsCsv(wifis, lots, tickets)
        return csvExporter.writeCsvToUri(uri, csv, rowCount = lots.size)
    }

    suspend fun exportAllTicketsCsv(uri: Uri): CsvExportStats {
        val wifis = dao.getAllWifisOnce()
        val lots = dao.getAllLotsOnce()
        val tickets = dao.getAllTicketsOnce()
        val csv = CsvFormatter.formatTicketsCsv(wifis, lots, tickets)
        return csvExporter.writeCsvToUri(uri, csv, rowCount = tickets.size)
    }

    suspend fun exportLotTicketsCsv(lotId: Long, uri: Uri): CsvExportStats {
        val lot = dao.getLotById(lotId) ?: error("Lot introuvable.")
        val wifi = dao.getWifiById(lot.wifiId) ?: error("Dossier Wi-Fi introuvable.")
        val tickets = dao.getTicketsForLotOnce(lotId)
        val csv = CsvFormatter.formatTicketsCsv(listOf(wifi), listOf(lot), tickets)
        return csvExporter.writeCsvToUri(uri, csv, rowCount = tickets.size)
    }

    suspend fun exportPrintHistoryCsv(uri: Uri): CsvExportStats {
        val history = dao.getAllPrintHistoryWithLotOnce()
        val csv = CsvFormatter.formatPrintHistoryCsv(history)
        return csvExporter.writeCsvToUri(uri, csv, rowCount = history.size)
    }

    // ---------- Backup & Restore ----------
    suspend fun exportBackup(uri: Uri): BackupStats {
        val wifis = dao.getAllWifisOnce()
        val lots = dao.getAllLotsOnce()
        val tickets = dao.getAllTicketsOnce()
        val history = dao.getAllPrintHistoryOnce()
        val stats = backupManager.exportToUri(uri, wifis, lots, tickets, printHistory = history)
        preferences.setLastBackupAt(stats.exportedAt)
        return stats
    }

    /**
     * Validates the incoming JSON strictly BEFORE touching the database.
     * Writes an internal timestamped safety backup of the current database before replacing it.
     */
    suspend fun restoreBackup(uri: Uri): BackupStats {
        val incoming = backupManager.readFullFromUri(uri)

        val currentWifis = dao.getAllWifisOnce()
        val currentLots = dao.getAllLotsOnce()
        val currentTickets = dao.getAllTicketsOnce()
        val currentHistory = dao.getAllPrintHistoryOnce()
        val safetyFile = backupManager.saveSafetyBackup(
            wifis = currentWifis,
            lots = currentLots,
            tickets = currentTickets,
            printHistory = currentHistory,
        )

        dao.replaceAllData(
            wifis = incoming.wifis,
            lots = incoming.lots,
            tickets = incoming.tickets,
            printHistory = incoming.printHistory,
        )
        return BackupStats(
            wifiCount = incoming.wifis.size,
            lotCount = incoming.lots.size,
            ticketCount = incoming.tickets.size,
            exportedAt = System.currentTimeMillis(),
            safetyBackupFileName = safetyFile.name,
        )
    }
}
