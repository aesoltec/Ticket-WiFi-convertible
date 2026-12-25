package com.example.domain.model

import com.example.data.local.TicketStatus

enum class PeriodFilter(val labelFr: String) {
    ALL("Toutes"),
    TODAY("Aujourd'hui"),
    LAST_7_DAYS("7 jours"),
    THIS_MONTH("Ce mois"),
    CUSTOM("Dates au choix"),
}

enum class SortOption(val labelFr: String) {
    DATE_DESC("Plus récent"),
    DATE_ASC("Plus ancien"),
    NAME_ASC("Nom A → Z"),
    NAME_DESC("Nom Z → A"),
    QTY_DESC("Quantité ↓"),
    QTY_ASC("Quantité ↑"),
}

data class SearchFilters(
    val query: String = "",
    val wifiId: Long? = null,
    val period: PeriodFilter = PeriodFilter.ALL,
    val customStartMillis: Long? = null,
    val customEndMillis: Long? = null,
    val duration: String? = null,
    val price: String? = null,
    val status: TicketStatus? = null,
    val sort: SortOption = SortOption.DATE_DESC,
) {
    val activeFilterCount: Int
        get() = listOfNotNull(
            wifiId,
            if (period != PeriodFilter.ALL) period else null,
            duration,
            price,
            status
        ).size
}
