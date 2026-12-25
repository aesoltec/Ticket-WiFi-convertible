package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class TicketStatus(val labelFr: String) {
    DISPONIBLE("Disponible"),
    IMPRIME("Imprimé"),
    VENDU("Vendu"),
    ANNULE("Annulé");

    companion object {
        fun fromString(value: String?): TicketStatus {
            return entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: DISPONIBLE
        }
    }
}

@Entity(
    tableName = "wifis",
    indices = [
        Index(value = ["name"], unique = true),
        Index(value = ["isTrashed"]),
    ]
)
data class WifiEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val folderPrefix: String,
    val createdAt: Long = System.currentTimeMillis(),
    val isTrashed: Boolean = false,
    val trashedAt: Long? = null,
    val contactPhone: String = "",
    val instructions: String = "",
    val hotspotUrl: String = "",
    val logoPath: String = "",
)

@Entity(
    tableName = "lots",
    foreignKeys = [
        ForeignKey(
            entity = WifiEntity::class,
            parentColumns = ["id"],
            childColumns = ["wifiId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["wifiId"]),
        Index(value = ["createdAt"]),
        Index(value = ["isTrashed"]),
    ]
)
data class LotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val wifiId: Long,
    val name: String,
    val duration: String,
    val price: String,
    val priceValue: Double = 0.0,
    val currency: String = "CFA",
    val createdAt: Long = System.currentTimeMillis(),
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

@Entity(
    tableName = "tickets",
    foreignKeys = [
        ForeignKey(
            entity = LotEntity::class,
            parentColumns = ["id"],
            childColumns = ["lotId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["lotId"]),
        Index(value = ["code"]),
        Index(value = ["status"]),
    ]
)
data class TicketEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val lotId: Long,
    val number: Int,
    val code: String,
    val status: TicketStatus = TicketStatus.DISPONIBLE,
    val soldAt: Long? = null,
    val soldBy: String = "",
)

data class WifiSummary(
    val id: Long,
    val name: String,
    val folderPrefix: String,
    val createdAt: Long,
    val lotCount: Int,
    val ticketCount: Int,
    val lastPdfAt: Long?,
)

data class LotWithWifi(
    val id: Long,
    val wifiId: Long,
    val wifiName: String,
    val folderPrefix: String,
    val name: String,
    val duration: String,
    val price: String,
    val priceValue: Double,
    val currency: String,
    val createdAt: Long,
    val lastPdfAt: Long?,
    val pdfUri: String?,
    val pdfFileName: String?,
    val ticketCount: Int,
    val printCount: Int,
    val note: String,
    val templateKey: String,
    val isTrashed: Boolean,
    val trashedAt: Long?,
    val trashedWithWifi: Boolean = false,
)

data class TicketSearchResult(
    @ColumnInfo(name = "ticketId") val ticketId: Long,
    @ColumnInfo(name = "lotId") val lotId: Long,
    @ColumnInfo(name = "wifiId") val wifiId: Long,
    @ColumnInfo(name = "number") val number: Int,
    @ColumnInfo(name = "code") val code: String,
    @ColumnInfo(name = "status") val status: TicketStatus,
    @ColumnInfo(name = "wifiName") val wifiName: String,
    @ColumnInfo(name = "lotName") val lotName: String,
    @ColumnInfo(name = "duration") val duration: String,
    @ColumnInfo(name = "price") val price: String,
    @ColumnInfo(name = "currency") val currency: String,
    @ColumnInfo(name = "createdAt") val createdAt: Long,
    @ColumnInfo(name = "ticketCount") val ticketCount: Int,
)

data class StatusCount(
    val status: TicketStatus,
    val count: Int,
)

@Entity(
    tableName = "print_history",
    foreignKeys = [
        ForeignKey(
            entity = LotEntity::class,
            parentColumns = ["id"],
            childColumns = ["lotId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["lotId"]),
        Index(value = ["printedAt"]),
    ]
)
data class PrintHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val lotId: Long,
    val printedAt: Long = System.currentTimeMillis(),
    val ticketCount: Int = 0,
    val isDuplicata: Boolean = false,
    val label: String = "",
    val ticketNumbersSummary: String = "",
)

data class PrintHistoryWithLot(
    val id: Long,
    val lotId: Long,
    val wifiId: Long,
    val wifiName: String,
    val lotName: String,
    val duration: String,
    val price: String,
    val currency: String,
    val printedAt: Long,
    val ticketCount: Int,
    val isDuplicata: Boolean,
    val label: String,
    val ticketNumbersSummary: String,
)
