package com.example.domain.backup

import android.content.Context
import android.net.Uri
import com.example.data.local.LotEntity
import com.example.data.local.PrintHistoryEntity
import com.example.data.local.TicketEntity
import com.example.data.local.TicketStatus
import com.example.data.local.WifiEntity
import com.example.domain.util.FormatUtils
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@JsonClass(generateAdapter = true)
data class BackupPayload(
    val version: Int = 3,
    val app: String = "Ticket",
    val exportedAt: Long = System.currentTimeMillis(),
    val wifis: List<BackupWifi> = emptyList(),
    val lots: List<BackupLot> = emptyList(),
    val tickets: List<BackupTicket> = emptyList(),
    val printHistory: List<BackupPrintHistory> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class BackupWifi(
    val id: Long,
    val name: String,
    val folderPrefix: String,
    val createdAt: Long,
    val isTrashed: Boolean = false,
    val trashedAt: Long? = null,
    val contactPhone: String = "",
    val instructions: String = "",
    val hotspotUrl: String = "",
    val logoPath: String = "",
)

@JsonClass(generateAdapter = true)
data class BackupLot(
    val id: Long,
    val wifiId: Long,
    val name: String,
    val duration: String,
    val price: String,
    val priceValue: Double = 0.0,
    val currency: String = "CFA",
    val createdAt: Long,
    val lastPdfAt: Long? = null,
    val pdfUri: String? = null,
    val pdfFileName: String? = null,
    val ticketCount: Int = 0,
    val printCount: Int = 0,
    val note: String = "",
    val templateKey: String = "A4_50",
    val isTrashed: Boolean = false,
    val trashedAt: Long? = null,
    val trashedWithWifi: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class BackupTicket(
    val id: Long,
    val lotId: Long,
    val number: Int,
    val code: String,
    val status: String,
    val soldAt: Long? = null,
    val soldBy: String = "",
)

@JsonClass(generateAdapter = true)
data class BackupPrintHistory(
    val id: Long,
    val lotId: Long,
    val printedAt: Long,
    val ticketCount: Int = 0,
    val isDuplicata: Boolean = false,
    val label: String = "",
    val ticketNumbersSummary: String = "",
)

data class BackupStats(
    val wifiCount: Int,
    val lotCount: Int,
    val ticketCount: Int,
    val exportedAt: Long,
    val safetyBackupFileName: String? = null,
)

data class ParsedBackupData(
    val wifis: List<WifiEntity>,
    val lots: List<LotEntity>,
    val tickets: List<TicketEntity>,
    val printHistory: List<PrintHistoryEntity> = emptyList(),
)

/**
 * Pure validator/parser for backup JSON strings.
 * Rejects any payload missing required root keys ("app", "version", "wifis", "lots", "tickets"),
 * invalid app/version values, duplicate IDs, duplicate Wi-Fi names, invalid ticket statuses,
 * or broken foreign-key references (lot.wifiId -> wifi.id, ticket.lotId -> lot.id).
 */
object BackupJsonValidator {

    private val requiredRootKeys = listOf("app", "version", "wifis", "lots", "tickets")
    private val validStatuses = TicketStatus.entries.map { it.name }.toSet()

    fun parseAndValidate(rawJson: String): Triple<List<WifiEntity>, List<LotEntity>, List<TicketEntity>> {
        if (rawJson.isBlank()) {
            throw IllegalArgumentException("Le fichier JSON est vide.")
        }

        val root = try {
            JSONObject(rawJson)
        } catch (e: Exception) {
            throw IllegalArgumentException("Le fichier sélectionné n'est pas un JSON valide.")
        }

        // 1. Strict presence check for all required root fields
        for (key in requiredRootKeys) {
            if (!root.has(key) || root.isNull(key)) {
                throw IllegalArgumentException("Champ obligatoire manquant dans la sauvegarde : « $key ».")
            }
        }

        // 2. app must be exact string "Ticket"
        val appValue = root.opt("app")
        if (appValue !is String || appValue != "Ticket") {
            throw IllegalArgumentException("Sauvegarde invalide : le champ « app » doit valoir \"Ticket\".")
        }

        // 3. version must be a positive integer
        val versionValue = root.opt("version")
        if (versionValue !is Number || versionValue.toDouble() % 1.0 != 0.0 || versionValue.toInt() < 1) {
            throw IllegalArgumentException("Sauvegarde invalide : le champ « version » doit être un entier positif.")
        }

        // 4. wifis, lots, tickets must be JSON arrays
        val wifisArray = root.opt("wifis") as? JSONArray
            ?: throw IllegalArgumentException("Sauvegarde invalide : « wifis » doit être une liste.")
        val lotsArray = root.opt("lots") as? JSONArray
            ?: throw IllegalArgumentException("Sauvegarde invalide : « lots » doit être une liste.")
        val ticketsArray = root.opt("tickets") as? JSONArray
            ?: throw IllegalArgumentException("Sauvegarde invalide : « tickets » doit être une liste.")

        // 5. Parse and validate Wifis
        val wifiIds = mutableSetOf<Long>()
        val wifiNames = mutableSetOf<String>()
        val wifis = mutableListOf<WifiEntity>()
        for (i in 0 until wifisArray.length()) {
            val obj = wifisArray.optJSONObject(i)
                ?: throw IllegalArgumentException("Entrée Wi-Fi invalide à l'index $i.")
            val id = requirePositiveLong(obj, "id", "wifis[$i]")
            if (!wifiIds.add(id)) {
                throw IllegalArgumentException("Identifiant Wi-Fi en doublon : $id.")
            }
            val name = requireNonBlankString(obj, "name", "wifis[$i]").trim()
            if (!wifiNames.add(name.lowercase(Locale.ROOT))) {
                throw IllegalArgumentException("Nom de Wi-Fi en doublon dans la sauvegarde : « $name ».")
            }
            val folderPrefix = obj.optString("folderPrefix", "").ifBlank {
                FormatUtils.sanitizeFileSegment(name, "Wifi")
            }
            val createdAt = requireNonNegativeLong(obj, "createdAt", "wifis[$i]")
            wifis.add(
                WifiEntity(
                    id = id,
                    name = name,
                    folderPrefix = folderPrefix,
                    createdAt = createdAt,
                    isTrashed = obj.optBoolean("isTrashed", false),
                    trashedAt = optNullableLong(obj, "trashedAt"),
                    contactPhone = optStringOrEmpty(obj, "contactPhone"),
                    instructions = optStringOrEmpty(obj, "instructions"),
                    hotspotUrl = optStringOrEmpty(obj, "hotspotUrl"),
                    logoPath = optStringOrEmpty(obj, "logoPath"),
                )
            )
        }

        // 6. Parse and validate Lots (including wifiId reference check)
        val lotIds = mutableSetOf<Long>()
        val lots = mutableListOf<LotEntity>()
        for (i in 0 until lotsArray.length()) {
            val obj = lotsArray.optJSONObject(i)
                ?: throw IllegalArgumentException("Entrée lot invalide à l'index $i.")
            val id = requirePositiveLong(obj, "id", "lots[$i]")
            if (!lotIds.add(id)) {
                throw IllegalArgumentException("Identifiant de lot en doublon : $id.")
            }
            val wifiId = requirePositiveLong(obj, "wifiId", "lots[$i]")
            if (wifiId !in wifiIds) {
                throw IllegalArgumentException("Référence incohérente : le lot #$id pointe vers un Wi-Fi inexistant ($wifiId).")
            }
            val name = requireNonBlankString(obj, "name", "lots[$i]").trim()
            val createdAt = requireNonNegativeLong(obj, "createdAt", "lots[$i]")
            val duration = optStringOrEmpty(obj, "duration")
            val price = optStringOrEmpty(obj, "price")
            val currency = optStringOrEmpty(obj, "currency").ifBlank { "CFA" }
            val priceValue = if (obj.has("priceValue") && !obj.isNull("priceValue")) {
                obj.optDouble("priceValue", FormatUtils.parsePriceValue(price))
            } else {
                FormatUtils.parsePriceValue(price)
            }
            val ticketCount = obj.optInt("ticketCount", 0).coerceAtLeast(0)
            val printCount = obj.optInt("printCount", 0).coerceAtLeast(0)
            lots.add(
                LotEntity(
                    id = id,
                    wifiId = wifiId,
                    name = name,
                    duration = duration,
                    price = price,
                    priceValue = priceValue,
                    currency = currency,
                    createdAt = createdAt,
                    lastPdfAt = optNullableLong(obj, "lastPdfAt"),
                    pdfUri = optNullableString(obj, "pdfUri"),
                    pdfFileName = optNullableString(obj, "pdfFileName"),
                    ticketCount = ticketCount,
                    printCount = printCount,
                    note = optStringOrEmpty(obj, "note"),
                    templateKey = optStringOrEmpty(obj, "templateKey").ifBlank { "A4_50" },
                    isTrashed = obj.optBoolean("isTrashed", false),
                    trashedAt = optNullableLong(obj, "trashedAt"),
                    trashedWithWifi = obj.optBoolean("trashedWithWifi", false),
                )
            )
        }

        // 7. Parse and validate Tickets (including lotId reference check and status check)
        val ticketIds = mutableSetOf<Long>()
        val tickets = mutableListOf<TicketEntity>()
        for (i in 0 until ticketsArray.length()) {
            val obj = ticketsArray.optJSONObject(i)
                ?: throw IllegalArgumentException("Entrée ticket invalide à l'index $i.")
            val id = requirePositiveLong(obj, "id", "tickets[$i]")
            if (!ticketIds.add(id)) {
                throw IllegalArgumentException("Identifiant de ticket en doublon : $id.")
            }
            val lotId = requirePositiveLong(obj, "lotId", "tickets[$i]")
            if (lotId !in lotIds) {
                throw IllegalArgumentException("Référence incohérente : le ticket #$id pointe vers un lot inexistant ($lotId).")
            }
            if (!obj.has("number") || obj.isNull("number") || obj.opt("number") !is Number) {
                throw IllegalArgumentException("Numéro de ticket manquant ou invalide dans tickets[$i].")
            }
            val number = obj.getInt("number")
            val code = requireNonBlankString(obj, "code", "tickets[$i]").trim()
            val statusRaw = requireNonBlankString(obj, "status", "tickets[$i]").trim().uppercase(Locale.ROOT)
            if (statusRaw !in validStatuses) {
                throw IllegalArgumentException("Statut de ticket inconnu dans tickets[$i] : « $statusRaw ».")
            }
            tickets.add(
                TicketEntity(
                    id = id,
                    lotId = lotId,
                    number = number,
                    code = code,
                    status = TicketStatus.valueOf(statusRaw),
                    soldAt = optNullableLong(obj, "soldAt"),
                    soldBy = optStringOrEmpty(obj, "soldBy"),
                )
            )
        }

        return Triple(wifis, lots, tickets)
    }

    fun parseAndValidateFull(rawJson: String): ParsedBackupData {
        val (wifis, lots, tickets) = parseAndValidate(rawJson)
        val root = JSONObject(rawJson)
        val lotIds = lots.map { it.id }.toSet()
        val historyEntries = mutableListOf<PrintHistoryEntity>()

        if (root.has("printHistory") && !root.isNull("printHistory")) {
            val arr = root.opt("printHistory") as? JSONArray
                ?: throw IllegalArgumentException("Sauvegarde invalide : « printHistory » doit être une liste.")
            val seenIds = mutableSetOf<Long>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i)
                    ?: throw IllegalArgumentException("Entrée d'historique invalide à l'index $i.")
                val id = requirePositiveLong(obj, "id", "printHistory[$i]")
                if (!seenIds.add(id)) {
                    throw IllegalArgumentException("Identifiant d'historique en doublon : $id.")
                }
                val lotId = requirePositiveLong(obj, "lotId", "printHistory[$i]")
                if (lotId !in lotIds) {
                    throw IllegalArgumentException("Référence incohérente : l'historique #$id pointe vers un lot inexistant ($lotId).")
                }
                val printedAt = requireNonNegativeLong(obj, "printedAt", "printHistory[$i]")
                historyEntries.add(
                    PrintHistoryEntity(
                        id = id,
                        lotId = lotId,
                        printedAt = printedAt,
                        ticketCount = obj.optInt("ticketCount", 0).coerceAtLeast(0),
                        isDuplicata = obj.optBoolean("isDuplicata", false),
                        label = optStringOrEmpty(obj, "label"),
                        ticketNumbersSummary = optStringOrEmpty(obj, "ticketNumbersSummary"),
                    )
                )
            }
        }
        return ParsedBackupData(wifis, lots, tickets, historyEntries)
    }

    private fun requirePositiveLong(obj: JSONObject, key: String, ctx: String): Long {
        if (!obj.has(key) || obj.isNull(key)) {
            throw IllegalArgumentException("Champ « $key » manquant dans $ctx.")
        }
        val raw = obj.opt(key)
        if (raw !is Number || raw.toDouble() % 1.0 != 0.0 || raw.toLong() <= 0L) {
            throw IllegalArgumentException("Champ « $key » invalide dans $ctx (entier > 0 requis).")
        }
        return raw.toLong()
    }

    private fun requireNonNegativeLong(obj: JSONObject, key: String, ctx: String): Long {
        if (!obj.has(key) || obj.isNull(key)) {
            throw IllegalArgumentException("Champ « $key » manquant dans $ctx.")
        }
        val raw = obj.opt(key)
        if (raw !is Number || raw.toDouble() % 1.0 != 0.0 || raw.toLong() < 0L) {
            throw IllegalArgumentException("Champ « $key » invalide dans $ctx.")
        }
        return raw.toLong()
    }

    private fun requireNonBlankString(obj: JSONObject, key: String, ctx: String): String {
        if (!obj.has(key) || obj.isNull(key)) {
            throw IllegalArgumentException("Champ « $key » manquant dans $ctx.")
        }
        val raw = obj.opt(key)
        if (raw !is String || raw.isBlank()) {
            throw IllegalArgumentException("Champ « $key » vide ou invalide dans $ctx.")
        }
        return raw
    }

    private fun optNullableLong(obj: JSONObject, key: String): Long? {
        if (!obj.has(key) || obj.isNull(key)) return null
        val raw = obj.opt(key)
        return if (raw is Number) raw.toLong() else null
    }

    private fun optNullableString(obj: JSONObject, key: String): String? {
        if (!obj.has(key) || obj.isNull(key)) return null
        val raw = obj.opt(key)
        return if (raw is String) raw else null
    }

    private fun optStringOrEmpty(obj: JSONObject, key: String): String {
        return optNullableString(obj, key).orEmpty()
    }
}

class BackupManager(private val context: Context) {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val adapter = moshi.adapter(BackupPayload::class.java).indent("  ")

    fun serializePayload(
        wifis: List<WifiEntity>,
        lots: List<LotEntity>,
        tickets: List<TicketEntity>,
        exportedAt: Long = System.currentTimeMillis(),
        printHistory: List<PrintHistoryEntity> = emptyList(),
    ): String {
        val payload = BackupPayload(
            version = 3,
            app = "Ticket",
            exportedAt = exportedAt,
            wifis = wifis.map {
                BackupWifi(
                    id = it.id,
                    name = it.name,
                    folderPrefix = it.folderPrefix,
                    createdAt = it.createdAt,
                    isTrashed = it.isTrashed,
                    trashedAt = it.trashedAt,
                    contactPhone = it.contactPhone,
                    instructions = it.instructions,
                    hotspotUrl = it.hotspotUrl,
                    logoPath = it.logoPath,
                )
            },
            lots = lots.map {
                BackupLot(
                    id = it.id,
                    wifiId = it.wifiId,
                    name = it.name,
                    duration = it.duration,
                    price = it.price,
                    priceValue = it.priceValue,
                    currency = it.currency,
                    createdAt = it.createdAt,
                    lastPdfAt = it.lastPdfAt,
                    pdfUri = it.pdfUri,
                    pdfFileName = it.pdfFileName,
                    ticketCount = it.ticketCount,
                    printCount = it.printCount,
                    note = it.note,
                    templateKey = it.templateKey,
                    isTrashed = it.isTrashed,
                    trashedAt = it.trashedAt,
                    trashedWithWifi = it.trashedWithWifi,
                )
            },
            tickets = tickets.map {
                BackupTicket(
                    id = it.id,
                    lotId = it.lotId,
                    number = it.number,
                    code = it.code,
                    status = it.status.name,
                    soldAt = it.soldAt,
                    soldBy = it.soldBy,
                )
            },
            printHistory = printHistory.map {
                BackupPrintHistory(
                    id = it.id,
                    lotId = it.lotId,
                    printedAt = it.printedAt,
                    ticketCount = it.ticketCount,
                    isDuplicata = it.isDuplicata,
                    label = it.label,
                    ticketNumbersSummary = it.ticketNumbersSummary,
                )
            },
        )
        return adapter.toJson(payload)
    }

    suspend fun exportToUri(
        uri: Uri,
        wifis: List<WifiEntity>,
        lots: List<LotEntity>,
        tickets: List<TicketEntity>,
        printHistory: List<PrintHistoryEntity> = emptyList(),
    ): BackupStats = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val json = serializePayload(wifis, lots, tickets, exportedAt = now, printHistory = printHistory)
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            stream.write(json.toByteArray(Charsets.UTF_8))
            stream.flush()
        } ?: error("Impossible d'écrire le fichier de sauvegarde.")

        BackupStats(
            wifiCount = wifis.size,
            lotCount = lots.size,
            ticketCount = tickets.size,
            exportedAt = now,
        )
    }

    /**
     * Writes an internal timestamped safety backup of the current database before replacing it.
     * Keeps the 5 most recent safety backups.
     */
    suspend fun saveSafetyBackup(
        wifis: List<WifiEntity>,
        lots: List<LotEntity>,
        tickets: List<TicketEntity>,
        baseDir: File = File(context.filesDir, "backups"),
        printHistory: List<PrintHistoryEntity> = emptyList(),
    ): File = withContext(Dispatchers.IO) {
        baseDir.mkdirs()
        val stamp = SimpleDateFormat("yyyy-MM-dd_HHmmss_SSS", Locale.US).format(Date())
        val outFile = File(baseDir, "pre_restore_$stamp.json")
        val json = serializePayload(wifis, lots, tickets, printHistory = printHistory)
        outFile.writeText(json, Charsets.UTF_8)

        // Retain only the 5 most recent safety backups
        val existing = baseDir.listFiles { f -> f.isFile && f.name.startsWith("pre_restore_") && f.name.endsWith(".json") }
            ?.sortedByDescending { it.lastModified() }
            .orEmpty()
        existing.drop(5).forEach { old -> runCatching { old.delete() } }

        outFile
    }

    suspend fun readFromUri(uri: Uri): Triple<List<WifiEntity>, List<LotEntity>, List<TicketEntity>> =
        withContext(Dispatchers.IO) {
            val parsed = readFullFromUri(uri)
            Triple(parsed.wifis, parsed.lots, parsed.tickets)
        }

    suspend fun readFullFromUri(uri: Uri): ParsedBackupData =
        withContext(Dispatchers.IO) {
            val json = context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.bufferedReader(Charsets.UTF_8).readText()
            } ?: error("Impossible de lire le fichier sélectionné.")

            BackupJsonValidator.parseAndValidateFull(json)
        }
}
