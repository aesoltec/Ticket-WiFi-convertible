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
    val hasWarnings: Boolean
        get() = unrecognizedLines.isNotEmpty() ||
            missingNumbers.isNotEmpty() ||
            duplicatesInBatch.isNotEmpty() ||
            existingInDb.isNotEmpty()
}
