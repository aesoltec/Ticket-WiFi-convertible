package com.example.domain.model

enum class ImportMode(val labelFr: String) {
    MIKHMON("Texte Mikhmon"),
    FILE("TXT / CSV"),
    SIMPLE_LIST("Liste simple"),
}

data class ParsedTicketDraft(
    val wifiName: String,
    val number: Int,
    val code: String,
    val duration: String,
    val currency: String,
    val price: String,
    val sourceLine: Int,
)

data class UnrecognizedLine(
    val lineNumber: Int,
    val content: String,
    val reason: String,
)

/**
 * Distinct lot group defined by the combination of (wifiName, duration, price, currency).
 */
data class ImportLotGroup(
    val wifiName: String,
    val duration: String,
    val price: String,
    val currency: String,
    val tickets: List<ParsedTicketDraft>,
) {
    val label: String
        get() {
            val tariff = listOf(duration, currency, price)
                .filter { it.isNotBlank() }
                .joinToString(" ")
            return if (tariff.isNotBlank()) "$wifiName — $tariff" else wifiName
        }
}

data class ImportPreviewResult(
    val detectedTickets: List<ParsedTicketDraft>,
    val unrecognizedLines: List<UnrecognizedLine>,
    val missingNumbers: List<Int>,
    val duplicatesInBatch: List<String>,
    val existingInDb: List<String>,
    val detectedWifiName: String,
    val detectedDuration: String,
    val detectedCurrency: String,
    val detectedPrice: String,
    val detectedFormatLabel: String,
) {
    val detectedGroups: List<ImportLotGroup>
        get() = ImportGrouping.groupTickets(
            tickets = detectedTickets,
            fallbackWifiName = detectedWifiName,
            fallbackDuration = detectedDuration,
            fallbackPrice = detectedPrice,
            fallbackCurrency = detectedCurrency,
        )

    val hasMultipleGroups: Boolean
        get() = detectedGroups.size > 1

    val hasWarnings: Boolean
        get() = unrecognizedLines.isNotEmpty() ||
            missingNumbers.isNotEmpty() ||
            duplicatesInBatch.isNotEmpty() ||
            existingInDb.isNotEmpty()
}

object ImportGrouping {
    private data class GroupKey(
        val wifi: String,
        val duration: String,
        val price: String,
        val currency: String,
    )

    /**
     * Groups tickets into distinct lots by normalized (wifiName, duration, price, currency),
     * preserving first-seen order.
     */
    fun groupTickets(
        tickets: List<ParsedTicketDraft>,
        fallbackWifiName: String = "",
        fallbackDuration: String = "",
        fallbackPrice: String = "",
        fallbackCurrency: String = "CFA",
    ): List<ImportLotGroup> {
        if (tickets.isEmpty()) return emptyList()

        val groups = linkedMapOf<GroupKey, MutableList<ParsedTicketDraft>>()
        val displayValues = linkedMapOf<GroupKey, Triple<String, String, Pair<String, String>>>()

        for (ticket in tickets) {
            val wifi = ticket.wifiName.trim().replace(Regex("\\s+"), " ")
                .ifBlank { fallbackWifiName.trim().replace(Regex("\\s+"), " ") }
            val duration = ticket.duration.trim().ifBlank { fallbackDuration.trim() }
            val price = ticket.price.trim().ifBlank { fallbackPrice.trim() }
            val currency = ticket.currency.trim().uppercase()
                .ifBlank { fallbackCurrency.trim().uppercase().ifBlank { "CFA" } }

            val key = GroupKey(
                wifi = wifi.lowercase(),
                duration = duration.lowercase(),
                price = price.replace(" ", "").replace(",", ".").lowercase(),
                currency = currency,
            )

            val resolvedTicket = ticket.copy(
                wifiName = wifi,
                duration = duration,
                price = price,
                currency = currency,
            )
            groups.getOrPut(key) { mutableListOf() }.add(resolvedTicket)
            displayValues.putIfAbsent(key, Triple(wifi, duration, price to currency))
        }

        return groups.entries.map { (key, list) ->
            val (wifi, duration, priceCurrency) = displayValues.getValue(key)
            ImportLotGroup(
                wifiName = wifi,
                duration = duration,
                price = priceCurrency.first,
                currency = priceCurrency.second,
                tickets = list,
            )
        }
    }
}
