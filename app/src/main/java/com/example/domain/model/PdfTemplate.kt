package com.example.domain.model

import kotlin.math.ceil

enum class PdfTemplate(
    val key: String,
    val labelFr: String,
    val columns: Int,
    val rows: Int,
    val marginMm: Float = 7f,
    val gapMm: Float = 1.5f,
) {
    A4_50(
        key = "A4_50",
        labelFr = "50 tickets / page (5 × 10 — Défaut)",
        columns = 5,
        rows = 10,
        marginMm = 7f,
        gapMm = 1.5f,
    ),
    A4_30(
        key = "A4_30",
        labelFr = "30 tickets / page (3 × 10 — Confort)",
        columns = 3,
        rows = 10,
        marginMm = 7f,
        gapMm = 2.0f,
    ),
    A4_80(
        key = "A4_80",
        labelFr = "80 tickets / page (5 × 16 — Compact)",
        columns = 5,
        rows = 16,
        marginMm = 6f,
        gapMm = 1.2f,
    );

    val ticketsPerPage: Int
        get() = columns * rows

    val pageWidthMm: Float = 210f
    val pageHeightMm: Float = 297f

    val ticketWidthMm: Float
        get() {
            val usable = pageWidthMm - 2f * marginMm - (columns - 1) * gapMm
            return usable / columns
        }

    val ticketHeightMm: Float
        get() {
            val usable = pageHeightMm - 2f * marginMm - (rows - 1) * gapMm
            return usable / rows
        }

    fun pageCount(totalTickets: Int): Int {
        if (totalTickets <= 0) return 0
        return ceil(totalTickets.toDouble() / ticketsPerPage.toDouble()).toInt()
    }

    fun ticketsOnPage(totalTickets: Int, pageIndexZeroBased: Int): IntRange? {
        if (totalTickets <= 0 || pageIndexZeroBased < 0) return null
        val start = pageIndexZeroBased * ticketsPerPage
        if (start >= totalTickets) return null
        val end = minOf(start + ticketsPerPage - 1, totalTickets - 1)
        return start..end
    }

    companion object {
        fun fromKey(key: String?): PdfTemplate =
            entries.firstOrNull { it.key == key } ?: A4_50
    }
}

object PdfPagination {
    fun pageCount(totalTickets: Int, ticketsPerPage: Int = PdfTemplate.A4_50.ticketsPerPage): Int {
        if (totalTickets <= 0 || ticketsPerPage <= 0) return 0
        return ceil(totalTickets.toDouble() / ticketsPerPage.toDouble()).toInt()
    }

    fun <T> paginate(items: List<T>, ticketsPerPage: Int = PdfTemplate.A4_50.ticketsPerPage): List<List<T>> {
        if (items.isEmpty() || ticketsPerPage <= 0) return emptyList()
        return items.chunked(ticketsPerPage)
    }
}
