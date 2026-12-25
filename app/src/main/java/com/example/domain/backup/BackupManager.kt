package com.example.domain.backup

import android.content.Context
import android.net.Uri
import com.example.data.local.LotEntity
import com.example.data.local.TicketEntity
import com.example.data.local.TicketStatus
import com.example.data.local.WifiEntity
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@JsonClass(generateAdapter = true)
data class BackupPayload(
    val version: Int = 1,
    val app: String = "Ticket",
    val exportedAt: Long = System.currentTimeMillis(),
    val wifis: List<BackupWifi> = emptyList(),
    val lots: List<BackupLot> = emptyList(),
    val tickets: List<BackupTicket> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class BackupWifi(
    val id: Long,
    val name: String,
    val folderPrefix: String,
    val createdAt: Long,
    val isTrashed: Boolean = false,
    val trashedAt: Long? = null,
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
)

@JsonClass(generateAdapter = true)
data class BackupTicket(
    val id: Long,
    val lotId: Long,
    val number: Int,
    val code: String,
    val status: String,
)

data class BackupStats(
    val wifiCount: Int,
    val lotCount: Int,
    val ticketCount: Int,
    val exportedAt: Long,
)

class BackupManager(private val context: Context) {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val adapter = moshi.adapter(BackupPayload::class.java).indent("  ")

    suspend fun exportToUri(
        uri: Uri,
        wifis: List<WifiEntity>,
        lots: List<LotEntity>,
        tickets: List<TicketEntity>,
    ): BackupStats = withContext(Dispatchers.IO) {
        val payload = BackupPayload(
            version = 1,
            app = "Ticket",
            exportedAt = System.currentTimeMillis(),
            wifis = wifis.map {
                BackupWifi(it.id, it.name, it.folderPrefix, it.createdAt, it.isTrashed, it.trashedAt)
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
                )
            },
            tickets = tickets.map {
                BackupTicket(it.id, it.lotId, it.number, it.code, it.status.name)
            },
        )
        val json = adapter.toJson(payload)
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            stream.write(json.toByteArray(Charsets.UTF_8))
            stream.flush()
        } ?: error("Impossible d'écrire le fichier de sauvegarde.")

        BackupStats(
            wifiCount = wifis.size,
            lotCount = lots.size,
            ticketCount = tickets.size,
            exportedAt = payload.exportedAt,
        )
    }

    suspend fun readFromUri(uri: Uri): Triple<List<WifiEntity>, List<LotEntity>, List<TicketEntity>> =
        withContext(Dispatchers.IO) {
            val json = context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.bufferedReader(Charsets.UTF_8).readText()
            } ?: error("Impossible de lire le fichier sélectionné.")

            val payload = adapter.fromJson(json)
                ?: error("Le fichier JSON ne correspond pas à une sauvegarde Ticket valide.")

            if (payload.app != "Ticket") {
                error("Fichier non reconnu : cette sauvegarde ne provient pas de l'application Ticket.")
            }

            val wifis = payload.wifis.map {
                WifiEntity(
                    id = it.id,
                    name = it.name,
                    folderPrefix = it.folderPrefix,
                    createdAt = it.createdAt,
                    isTrashed = it.isTrashed,
                    trashedAt = it.trashedAt,
                )
            }
            val lots = payload.lots.map {
                LotEntity(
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
                )
            }
            val tickets = payload.tickets.map {
                TicketEntity(
                    id = it.id,
                    lotId = it.lotId,
                    number = it.number,
                    code = it.code,
                    status = TicketStatus.fromString(it.status),
                )
            }

            Triple(wifis, lots, tickets)
        }
}
