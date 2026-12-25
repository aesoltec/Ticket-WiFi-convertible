package com.example.domain.parser

import com.example.domain.model.ImportPreviewResult
import com.example.domain.model.ParsedTicketDraft
import com.example.domain.model.UnrecognizedLine

/**
 * Parses Mikhmon / MikroTik ticket text, CSV files, and plain code lists.
 * Strict guarantee: no non-blank line is ever silently ignored — every unparsed
 * line is reported in [ImportPreviewResult.unrecognizedLines].
 */
object TicketTextParser {

    // Matches header like: "SOUL RESTO 1[1]" or "SOUL RESTO 1 [ 42 ]"
    private val headerRegex = Regex("""^(.+?)\s*\[\s*(\d+)\s*]\s*$""")

    // Matches optional label line between header and code
    private val codeLabelRegex = Regex(
        """^(code\s*ticket|voucher\s*code|code\s*wi-?fi|ticket\s*code|code|voucher|identifiant)\s*:?$""",
        RegexOption.IGNORE_CASE
    )

    // Matches footer like: "3h CFA 100.00", "24h FCFA 500", "1j XOF 1 000,00", "7d EUR 2.50"
    private val priceLineWithCurrencyRegex = Regex(
        """^(\S+)\s+([A-Za-z€$£¥]{1,6})\s+([0-9][0-9\s.,]*)$"""
    )

    // Matches footer like: "3h 100.00 CFA" or "3h 100 CFA"
    private val priceLineCurrencyLastRegex = Regex(
        """^(\S+)\s+([0-9][0-9\s.,]*)\s+([A-Za-z€$£¥]{1,6})$"""
    )

    // Matches reasonable voucher code (no spaces inside)
    private val singleTokenCodeRegex = Regex("""^[A-Za-z0-9@._\-+/=:]{2,64}$""")

    /**
     * Automatically detects format (Mikhmon blocks, CSV, or plain list) from raw file/pasted text.
     */
    fun parseAuto(
        rawText: String,
        defaultWifiName: String = "",
        defaultDuration: String = "",
        defaultCurrency: String = "CFA",
        defaultPrice: String = "",
        existingCodesInDb: Set<String> = emptySet(),
    ): ImportPreviewResult {
        val cleaned = rawText.replace("\uFEFF", "").replace("\r\n", "\n").replace("\r", "\n")
        val nonBlankLines = cleaned.lines().filter { it.isNotBlank() }

        if (nonBlankLines.isEmpty()) {
            return emptyResult(defaultWifiName, defaultDuration, defaultCurrency, defaultPrice, "Aucun texte")
        }

        val headerMatches = nonBlankLines.count { headerRegex.matches(it.trim()) }
        if (headerMatches > 0) {
            return parseMikhmon(
                rawText = cleaned,
                fallbackWifiName = defaultWifiName,
                fallbackDuration = defaultDuration,
                fallbackCurrency = defaultCurrency,
                fallbackPrice = defaultPrice,
                existingCodesInDb = existingCodesInDb,
            )
        }

        val delimitedLines = nonBlankLines.count { line ->
            val trimmed = line.trim()
            trimmed.contains(';') || trimmed.contains(',') || trimmed.contains('\t')
        }
        if (delimitedLines >= 1 && delimitedLines >= nonBlankLines.size / 2) {
            return parseCsv(
                rawText = cleaned,
                defaultWifiName = defaultWifiName,
                defaultDuration = defaultDuration,
                defaultCurrency = defaultCurrency,
                defaultPrice = defaultPrice,
                existingCodesInDb = existingCodesInDb,
            )
        }

        return parseSimpleList(
            rawText = cleaned,
            wifiName = defaultWifiName,
            duration = defaultDuration,
            currency = defaultCurrency,
            price = defaultPrice,
            existingCodesInDb = existingCodesInDb,
        )
    }

    /**
     * Parses Mikhmon blocks of the form:
     *   SOUL RESTO 1[1]
     *   Code Ticket
     *   3h12utn379
     *   3h CFA 100.00
     * Tolerates blank lines, extra spaces, and missing/optional "Code Ticket" label.
     */
    fun parseMikhmon(
        rawText: String,
        fallbackWifiName: String = "",
        fallbackDuration: String = "",
        fallbackCurrency: String = "CFA",
        fallbackPrice: String = "",
        existingCodesInDb: Set<String> = emptySet(),
    ): ImportPreviewResult {
        val lines = rawText.replace("\uFEFF", "").replace("\r\n", "\n").replace("\r", "\n").lines()
        val tickets = mutableListOf<ParsedTicketDraft>()
        val unrecognized = mutableListOf<UnrecognizedLine>()

        var i = 0
        while (i < lines.size) {
            val rawLine = lines[i]
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) {
                i++
                continue
            }

            val headerMatch = headerRegex.matchEntire(trimmed)
            if (headerMatch == null) {
                unrecognized.add(
                    UnrecognizedLine(
                        lineNumber = i + 1,
                        content = trimmed,
                        reason = "En-tête attendu (ex. NOM WIFI[1])"
                    )
                )
                i++
                continue
            }

            val wifiName = headerMatch.groupValues[1].trim().replace(Regex("\\s+"), " ")
            val number = headerMatch.groupValues[2].toIntOrNull()
            val headerLineNumber = i + 1
            if (number == null) {
                unrecognized.add(UnrecognizedLine(headerLineNumber, trimmed, "Numéro de ticket invalide"))
                i++
                continue
            }

            // Look ahead through non-blank lines belonging to this block (until next header)
            val blockLines = mutableListOf<Pair<Int, String>>()
            var j = i + 1
            while (j < lines.size) {
                val nextTrimmed = lines[j].trim()
                if (nextTrimmed.isEmpty()) {
                    j++
                    continue
                }
                if (headerRegex.matches(nextTrimmed)) {
                    break
                }
                blockLines.add((j + 1) to nextTrimmed)
                j++
            }

            var code: String? = null
            var codeLineNum = headerLineNumber
            var duration = fallbackDuration
            var currency = fallbackCurrency.ifBlank { "CFA" }
            var price = fallbackPrice
            var footerMatched = false

            for ((lineNum, content) in blockLines) {
                when {
                    codeLabelRegex.matches(content) -> {
                        // Recognized optional label line ("Code Ticket")
                    }
                    code == null && singleTokenCodeRegex.matches(content) && !priceLineWithCurrencyRegex.matches(content) && !priceLineCurrencyLastRegex.matches(content) -> {
                        code = content
                        codeLineNum = lineNum
                    }
                    !footerMatched && priceLineWithCurrencyRegex.matches(content) -> {
                        val m = priceLineWithCurrencyRegex.matchEntire(content)!!
                        duration = m.groupValues[1].trim()
                        currency = m.groupValues[2].trim().uppercase()
                        price = normalizePriceText(m.groupValues[3])
                        footerMatched = true
                    }
                    !footerMatched && priceLineCurrencyLastRegex.matches(content) -> {
                        val m = priceLineCurrencyLastRegex.matchEntire(content)!!
                        duration = m.groupValues[1].trim()
                        price = normalizePriceText(m.groupValues[2])
                        currency = m.groupValues[3].trim().uppercase()
                        footerMatched = true
                    }
                    else -> {
                        unrecognized.add(
                            UnrecognizedLine(
                                lineNumber = lineNum,
                                content = content,
                                reason = "Ligne inattendue dans le bloc [$number]"
                            )
                        )
                    }
                }
            }

            if (code != null) {
                tickets.add(
                    ParsedTicketDraft(
                        wifiName = wifiName.ifBlank { fallbackWifiName },
                        number = number,
                        code = code,
                        duration = duration,
                        currency = currency,
                        price = price,
                        sourceLine = codeLineNum,
                    )
                )
            } else {
                unrecognized.add(
                    UnrecognizedLine(
                        lineNumber = headerLineNumber,
                        content = trimmed,
                        reason = "Bloc [$number] sans code ticket détecté"
                    )
                )
            }

            i = j
        }

        return buildPreview(
            tickets = tickets,
            unrecognized = unrecognized,
            fallbackWifiName = fallbackWifiName,
            fallbackDuration = fallbackDuration,
            fallbackCurrency = fallbackCurrency,
            fallbackPrice = fallbackPrice,
            existingCodesInDb = existingCodesInDb,
            formatLabel = "Format Mikhmon",
        )
    }

    /**
     * Parses CSV/TSV/semicolon files. Supports headers in French or English.
     * Falls back to positional mapping if no header is detected.
     */
    fun parseCsv(
        rawText: String,
        defaultWifiName: String = "",
        defaultDuration: String = "",
        defaultCurrency: String = "CFA",
        defaultPrice: String = "",
        existingCodesInDb: Set<String> = emptySet(),
    ): ImportPreviewResult {
        val lines = rawText.replace("\uFEFF", "").replace("\r\n", "\n").replace("\r", "\n").lines()
        val firstNonBlank = lines.firstOrNull { it.isNotBlank() }
            ?: return emptyResult(defaultWifiName, defaultDuration, defaultCurrency, defaultPrice, "CSV vide")

        val delimiter = detectDelimiter(firstNonBlank)
        val tickets = mutableListOf<ParsedTicketDraft>()
        val unrecognized = mutableListOf<UnrecognizedLine>()

        var headerMap: Map<String, Int>? = null
        var autoNumber = 1

        lines.forEachIndexed { idx, rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) return@forEachIndexed
            val lineNum = idx + 1
            val cols = splitCsvLine(trimmed, delimiter).map { it.trim().removeSurrounding("\"") }

            if (headerMap == null && looksLikeCsvHeader(cols)) {
                headerMap = mapCsvHeader(cols)
                return@forEachIndexed
            }

            val codeIdx = headerMap?.get("code")
            val numIdx = headerMap?.get("number")
            val wifiIdx = headerMap?.get("wifi")
            val durIdx = headerMap?.get("duration")
            val priceIdx = headerMap?.get("price")
            val currIdx = headerMap?.get("currency")

            val code: String?
            val number: Int
            val wifiName: String
            val duration: String
            val price: String
            val currency: String

            if (headerMap != null) {
                code = codeIdx?.let { cols.getOrNull(it) }?.trim().takeIf { !it.isNullOrEmpty() }
                number = numIdx?.let { cols.getOrNull(it)?.trim()?.toIntOrNull() } ?: autoNumber
                wifiName = wifiIdx?.let { cols.getOrNull(it)?.trim() }.takeUnless { it.isNullOrEmpty() } ?: defaultWifiName
                duration = durIdx?.let { cols.getOrNull(it)?.trim() }.takeUnless { it.isNullOrEmpty() } ?: defaultDuration
                price = priceIdx?.let { cols.getOrNull(it)?.trim()?.let(::normalizePriceText) }.takeUnless { it.isNullOrEmpty() } ?: defaultPrice
                currency = currIdx?.let { cols.getOrNull(it)?.trim()?.uppercase() }.takeUnless { it.isNullOrEmpty() } ?: defaultCurrency.ifBlank { "CFA" }
            } else {
                // Positional heuristic:
                // 1 col: code
                // 2 cols: number;code or code;price
                // 3+ cols: wifi;number;code;duration;price;currency OR number;code;duration;price
                when (cols.size) {
                    1 -> {
                        code = cols[0].takeIf { singleTokenCodeRegex.matches(it) }
                        number = autoNumber
                        wifiName = defaultWifiName
                        duration = defaultDuration
                        price = defaultPrice
                        currency = defaultCurrency.ifBlank { "CFA" }
                    }
                    2 -> {
                        val firstInt = cols[0].toIntOrNull()
                        if (firstInt != null && singleTokenCodeRegex.matches(cols[1])) {
                            number = firstInt
                            code = cols[1]
                        } else if (singleTokenCodeRegex.matches(cols[0])) {
                            number = autoNumber
                            code = cols[0]
                        } else {
                            number = autoNumber
                            code = null
                        }
                        wifiName = defaultWifiName
                        duration = defaultDuration
                        price = defaultPrice
                        currency = defaultCurrency.ifBlank { "CFA" }
                    }
                    else -> {
                        val firstInt = cols[0].toIntOrNull()
                        if (firstInt != null) {
                            number = firstInt
                            code = cols.getOrNull(1)?.takeIf { singleTokenCodeRegex.matches(it) }
                            wifiName = defaultWifiName
                            duration = cols.getOrNull(2).orEmpty().ifBlank { defaultDuration }
                            price = cols.getOrNull(3)?.let(::normalizePriceText).orEmpty().ifBlank { defaultPrice }
                            currency = cols.getOrNull(4)?.uppercase().orEmpty().ifBlank { defaultCurrency.ifBlank { "CFA" } }
                        } else {
                            wifiName = cols[0].ifBlank { defaultWifiName }
                            val secondInt = cols.getOrNull(1)?.toIntOrNull()
                            if (secondInt != null) {
                                number = secondInt
                                code = cols.getOrNull(2)?.takeIf { singleTokenCodeRegex.matches(it) }
                                duration = cols.getOrNull(3).orEmpty().ifBlank { defaultDuration }
                                price = cols.getOrNull(4)?.let(::normalizePriceText).orEmpty().ifBlank { defaultPrice }
                                currency = cols.getOrNull(5)?.uppercase().orEmpty().ifBlank { defaultCurrency.ifBlank { "CFA" } }
                            } else {
                                number = autoNumber
                                code = cols.getOrNull(0)?.takeIf { singleTokenCodeRegex.matches(it) }
                                duration = cols.getOrNull(1).orEmpty().ifBlank { defaultDuration }
                                price = cols.getOrNull(2)?.let(::normalizePriceText).orEmpty().ifBlank { defaultPrice }
                                currency = cols.getOrNull(3)?.uppercase().orEmpty().ifBlank { defaultCurrency.ifBlank { "CFA" } }
                            }
                        }
                    }
                }
            }

            if (code == null) {
                unrecognized.add(UnrecognizedLine(lineNum, trimmed, "Code ticket manquant ou invalide dans la ligne CSV"))
            } else {
                tickets.add(
                    ParsedTicketDraft(
                        wifiName = wifiName,
                        number = number,
                        code = code,
                        duration = duration,
                        currency = currency,
                        price = price,
                        sourceLine = lineNum,
                    )
                )
                autoNumber = number + 1
            }
        }

        return buildPreview(
            tickets = tickets,
            unrecognized = unrecognized,
            fallbackWifiName = defaultWifiName,
            fallbackDuration = defaultDuration,
            fallbackCurrency = defaultCurrency,
            fallbackPrice = defaultPrice,
            existingCodesInDb = existingCodesInDb,
            formatLabel = "Fichier CSV",
        )
    }

    /**
     * Parses a plain list of voucher codes (one per line).
     */
    fun parseSimpleList(
        rawText: String,
        wifiName: String = "",
        duration: String = "",
        currency: String = "CFA",
        price: String = "",
        existingCodesInDb: Set<String> = emptySet(),
    ): ImportPreviewResult {
        val lines = rawText.replace("\uFEFF", "").replace("\r\n", "\n").replace("\r", "\n").lines()
        val tickets = mutableListOf<ParsedTicketDraft>()
        val unrecognized = mutableListOf<UnrecognizedLine>()
        var number = 1

        lines.forEachIndexed { idx, rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) return@forEachIndexed
            val lineNum = idx + 1

            if (singleTokenCodeRegex.matches(trimmed)) {
                tickets.add(
                    ParsedTicketDraft(
                        wifiName = wifiName.trim(),
                        number = number++,
                        code = trimmed,
                        duration = duration.trim(),
                        currency = currency.trim().uppercase().ifBlank { "CFA" },
                        price = price.trim(),
                        sourceLine = lineNum,
                    )
                )
            } else {
                unrecognized.add(
                    UnrecognizedLine(
                        lineNumber = lineNum,
                        content = trimmed,
                        reason = "Le code contient des espaces ou caractères non autorisés"
                    )
                )
            }
        }

        return buildPreview(
            tickets = tickets,
            unrecognized = unrecognized,
            fallbackWifiName = wifiName,
            fallbackDuration = duration,
            fallbackCurrency = currency,
            fallbackPrice = price,
            existingCodesInDb = existingCodesInDb,
            formatLabel = "Liste simple",
        )
    }

    private fun buildPreview(
        tickets: List<ParsedTicketDraft>,
        unrecognized: List<UnrecognizedLine>,
        fallbackWifiName: String,
        fallbackDuration: String,
        fallbackCurrency: String,
        fallbackPrice: String,
        existingCodesInDb: Set<String>,
        formatLabel: String,
    ): ImportPreviewResult {
        val seenCodes = mutableSetOf<String>()
        val duplicatesInBatch = linkedSetOf<String>()
        val normalizedDbCodes = existingCodesInDb.map { it.trim().lowercase() }.toSet()
        val existingMatches = linkedSetOf<String>()

        for (ticket in tickets) {
            val key = ticket.code.trim().lowercase()
            if (!seenCodes.add(key)) {
                duplicatesInBatch.add(ticket.code)
            }
            if (key in normalizedDbCodes) {
                existingMatches.add(ticket.code)
            }
        }

        // Detect missing sequence numbers between min and max number
        val missingNumbers = mutableListOf<Int>()
        if (tickets.isNotEmpty()) {
            val numberSet = tickets.map { it.number }.toSet()
            val minNum = numberSet.minOrNull() ?: 1
            val maxNum = numberSet.maxOrNull() ?: minNum
            val span = maxNum - minNum
            if (span in 1..10_000) {
                for (n in minNum..maxNum) {
                    if (n !in numberSet) {
                        missingNumbers.add(n)
                    }
                }
            }
        }

        val detectedWifi = tickets.firstOrNull { it.wifiName.isNotBlank() }?.wifiName ?: fallbackWifiName
        val detectedDuration = tickets.firstOrNull { it.duration.isNotBlank() }?.duration ?: fallbackDuration
        val detectedCurrency = tickets.firstOrNull { it.currency.isNotBlank() }?.currency ?: fallbackCurrency.ifBlank { "CFA" }
        val detectedPrice = tickets.firstOrNull { it.price.isNotBlank() }?.price ?: fallbackPrice

        return ImportPreviewResult(
            detectedTickets = tickets,
            unrecognizedLines = unrecognized,
            missingNumbers = missingNumbers,
            duplicatesInBatch = duplicatesInBatch.toList(),
            existingInDb = existingMatches.toList(),
            detectedWifiName = detectedWifi,
            detectedDuration = detectedDuration,
            detectedCurrency = detectedCurrency,
            detectedPrice = detectedPrice,
            detectedFormatLabel = formatLabel,
        )
    }

    private fun emptyResult(
        wifiName: String,
        duration: String,
        currency: String,
        price: String,
        label: String,
    ) = ImportPreviewResult(
        detectedTickets = emptyList(),
        unrecognizedLines = emptyList(),
        missingNumbers = emptyList(),
        duplicatesInBatch = emptyList(),
        existingInDb = emptyList(),
        detectedWifiName = wifiName,
        detectedDuration = duration,
        detectedCurrency = currency.ifBlank { "CFA" },
        detectedPrice = price,
        detectedFormatLabel = label,
    )

    private fun normalizePriceText(raw: String): String {
        return raw.trim().replace(Regex("\\s+"), "")
    }

    private fun detectDelimiter(line: String): Char {
        val semicolons = line.count { it == ';' }
        val commas = line.count { it == ',' }
        val tabs = line.count { it == '\t' }
        return when {
            semicolons >= commas && semicolons >= tabs && semicolons > 0 -> ';'
            tabs >= commas && tabs > 0 -> '\t'
            else -> ','
        }
    }

    private fun splitCsvLine(line: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        for (c in line) {
            when {
                c == '"' -> inQuotes = !inQuotes
                c == delimiter && !inQuotes -> {
                    result.add(current.toString())
                    current.clear()
                }
                else -> current.append(c)
            }
        }
        result.add(current.toString())
        return result
    }

    private fun looksLikeCsvHeader(cols: List<String>): Boolean {
        val normalized = cols.map { it.trim().lowercase() }
        val headerKeywords = setOf(
            "code", "username", "user", "voucher", "ticket", "wifi", "hotspot",
            "nom", "name", "numero", "numéro", "number", "num", "n",
            "duree", "durée", "duration", "profile", "prix", "price", "devise", "currency"
        )
        return normalized.count { it in headerKeywords } >= 2 ||
            (normalized.size == 1 && normalized[0] in setOf("code", "username", "voucher"))
    }

    private fun mapCsvHeader(cols: List<String>): Map<String, Int> {
        val map = mutableMapOf<String, Int>()
        cols.forEachIndexed { index, raw ->
            when (raw.trim().lowercase()) {
                "code", "username", "user", "voucher", "code ticket" -> map.putIfAbsent("code", index)
                "numero", "numéro", "number", "num", "n", "id" -> map.putIfAbsent("number", index)
                "wifi", "hotspot", "nom", "name", "nom wifi" -> map.putIfAbsent("wifi", index)
                "duree", "durée", "duration", "profile", "profil" -> map.putIfAbsent("duration", index)
                "prix", "price", "tarif", "amount", "montant" -> map.putIfAbsent("price", index)
                "devise", "currency" -> map.putIfAbsent("currency", index)
            }
        }
        return map
    }
}
