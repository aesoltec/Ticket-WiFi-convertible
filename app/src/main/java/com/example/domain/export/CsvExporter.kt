package com.example.domain.export

import android.content.Context
import android.net.Uri
import com.example.data.local.LotEntity
import com.example.data.local.PrintHistoryWithLot
import com.example.data.local.TicketEntity
import com.example.data.local.TicketStatus
import com.example.data.local.WifiEntity
import com.example.domain.model.PdfTemplate
import com.example.domain.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class CsvExportStats(
    val rowCount: Int,
    val exportedAt: Long,
)

/**
 * Pure CSV formatter using UTF-8 BOM and semicolon delimiter for French Excel / LibreOffice / Sheets.
 * Applies RFC 4180 quoting and neutralizes spreadsheet formula injection on text cells.
 */
object CsvFormatter {
    private const val UTF8_BOM = "\uFEFF"
    private const val DELIMITER = ";"

    fun formatLotsCsv(
        wifis: List<WifiEntity>,
        lots: List<LotEntity>,
        tickets: List<TicketEntity>,
    ): String {
        val wifiById = wifis.associateBy { it.id }
        val ticketsByLot = tickets.groupBy { it.lotId }

        val sb = StringBuilder()
        sb.append(UTF8_BOM)
        sb.appendLine(
            listOf(
                "ID Lot",
                "Nom Wi-Fi",
                "Nom du lot",
                "Durée",
                "Prix",
                "Devise",
                "Tickets total",
                "Disponibles",
                "Imprimés",
                "Vendus",
                "Annulés",
                "Impressions",
                "Modèle PDF",
                "Créé le",
                "Dernier PDF",
                "Nom PDF",
                "Corbeille",
                "Note",
            ).joinToString(DELIMITER) { escapeTextCell(it) }
        )

        val sortedLots = lots.sortedWith(
            compareByDescending<LotEntity> { it.createdAt }.thenByDescending { it.id }
        )

        for (lot in sortedLots) {
            val wifiName = wifiById[lot.wifiId]?.name.orEmpty()
            val lotTickets = ticketsByLot[lot.id].orEmpty()
            val counts = TicketStatus.entries.associateWith { st ->
                lotTickets.count { it.status == st }
            }
            val totalTickets = if (lotTickets.isNotEmpty()) lotTickets.size else lot.ticketCount
            val templateLabel = PdfTemplate.fromKey(lot.templateKey).labelFr

            sb.appendLine(
                listOf(
                    lot.id.toString(),
                    escapeTextCell(wifiName),
                    escapeTextCell(lot.name),
                    escapeTextCell(lot.duration),
                    escapeTextCell(lot.price),
                    escapeTextCell(lot.currency),
                    totalTickets.toString(),
                    (counts[TicketStatus.DISPONIBLE] ?: 0).toString(),
                    (counts[TicketStatus.IMPRIME] ?: 0).toString(),
                    (counts[TicketStatus.VENDU] ?: 0).toString(),
                    (counts[TicketStatus.ANNULE] ?: 0).toString(),
                    lot.printCount.toString(),
                    escapeTextCell(templateLabel),
                    escapeTextCell(FormatUtils.formatDateTime(lot.createdAt)),
                    escapeTextCell(FormatUtils.formatDateTime(lot.lastPdfAt)),
                    escapeTextCell(lot.pdfFileName.orEmpty()),
                    escapeTextCell(if (lot.isTrashed) "Oui" else "Non"),
                    escapeTextCell(lot.note),
                ).joinToString(DELIMITER)
            )
        }
        return sb.toString()
    }

    fun formatTicketsCsv(
        wifis: List<WifiEntity>,
        lots: List<LotEntity>,
        tickets: List<TicketEntity>,
    ): String {
        val wifiById = wifis.associateBy { it.id }
        val lotById = lots.associateBy { it.id }

        val sb = StringBuilder()
        sb.append(UTF8_BOM)
        sb.appendLine(
            listOf(
                "ID Ticket",
                "Nom Wi-Fi",
                "Nom du lot",
                "Numéro",
                "Code",
                "Statut",
                "Durée",
                "Prix",
                "Devise",
                "Lot créé le",
            ).joinToString(DELIMITER) { escapeTextCell(it) }
        )

        val sorted = tickets.sortedWith(
            compareByDescending<TicketEntity> { lotById[it.lotId]?.createdAt ?: 0L }
                .thenBy { it.lotId }
                .thenBy { it.number }
        )

        for (ticket in sorted) {
            val lot = lotById[ticket.lotId]
            val wifiName = lot?.let { wifiById[it.wifiId]?.name }.orEmpty()
            sb.appendLine(
                listOf(
                    ticket.id.toString(),
                    escapeTextCell(wifiName),
                    escapeTextCell(lot?.name.orEmpty()),
                    ticket.number.toString(),
                    escapeTextCell(ticket.code),
                    escapeTextCell(ticket.status.labelFr),
                    escapeTextCell(lot?.duration.orEmpty()),
                    escapeTextCell(lot?.price.orEmpty()),
                    escapeTextCell(lot?.currency.orEmpty()),
                    escapeTextCell(FormatUtils.formatDateTime(lot?.createdAt)),
                ).joinToString(DELIMITER)
            )
        }
        return sb.toString()
    }

    fun formatPrintHistoryCsv(entries: List<PrintHistoryWithLot>): String {
        val sb = StringBuilder()
        sb.append(UTF8_BOM)
        sb.appendLine(
            listOf(
                "ID Impression",
                "Date et heure",
                "Nom Wi-Fi",
                "Nom du lot",
                "Durée",
                "Prix",
                "Devise",
                "Type",
                "DUPLICATA",
                "Nb tickets",
                "Numéros / Plage",
            ).joinToString(DELIMITER) { escapeTextCell(it) }
        )

        val sorted = entries.sortedWith(
            compareByDescending<PrintHistoryWithLot> { it.printedAt }.thenByDescending { it.id }
        )

        for (entry in sorted) {
            sb.appendLine(
                listOf(
                    entry.id.toString(),
                    escapeTextCell(FormatUtils.formatDateTime(entry.printedAt)),
                    escapeTextCell(entry.wifiName),
                    escapeTextCell(entry.lotName),
                    escapeTextCell(entry.duration),
                    escapeTextCell(entry.price),
                    escapeTextCell(entry.currency),
                    escapeTextCell(entry.label.ifBlank { if (entry.isDuplicata) "Réimpression" else "Impression" }),
                    escapeTextCell(if (entry.isDuplicata) "Oui" else "Non"),
                    entry.ticketCount.toString(),
                    escapeTextCell(entry.ticketNumbersSummary),
                ).joinToString(DELIMITER)
            )
        }
        return sb.toString()
    }

    /**
     * Escapes a text value for RFC 4180 CSV with semicolon delimiter and neutralizes
     * leading spreadsheet formula triggers (=, +, -, @, tab, CR).
     */
    fun escapeTextCell(raw: String): String {
        val safe = if (raw.isNotEmpty() && raw[0] in charArrayOf('=', '+', '-', '@', '\t', '\r')) {
            "'$raw"
        } else {
            raw
        }
        val needsQuotes = safe.contains(DELIMITER) ||
            safe.contains('"') ||
            safe.contains('\n') ||
            safe.contains('\r') ||
            safe.contains(',')
        return if (needsQuotes) {
            "\"${safe.replace("\"", "\"\"")}\""
        } else {
            safe
        }
    }

    /**
     * Summarizes a collection of ticket numbers into compact ranges (e.g., "1-3, 5, 8-10").
     */
    fun summarizeTicketNumbers(numbers: Collection<Int>): String {
        val sorted = numbers.distinct().sorted()
        if (sorted.isEmpty()) return ""
        val parts = mutableListOf<String>()
        var start = sorted[0]
        var end = sorted[0]
        for (i in 1 until sorted.size) {
            val current = sorted[i]
            if (current == end + 1) {
                end = current
            } else {
                parts.add(if (start == end) "$start" else "$start-$end")
                start = current
                end = current
            }
        }
        parts.add(if (start == end) "$start" else "$start-$end")
        val joined = parts.joinToString(", ")
        return if (joined.length > 120) "${joined.take(117)}…" else joined
    }
}

class CsvExporter(private val context: Context) {

    suspend fun writeCsvToUri(uri: Uri, content: String, rowCount: Int): CsvExportStats =
        withContext(Dispatchers.IO) {
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(content.toByteArray(Charsets.UTF_8))
                stream.flush()
            } ?: error("Impossible d'écrire le fichier CSV.")

            CsvExportStats(
                rowCount = rowCount,
                exportedAt = System.currentTimeMillis(),
            )
        }
}
