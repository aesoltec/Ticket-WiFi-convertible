package com.example.domain.util

import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object FormatUtils {

    private val frenchLocale = Locale.FRENCH

    fun formatDateTime(millis: Long?): String {
        if (millis == null || millis <= 0L) return "—"
        val fmt = SimpleDateFormat("dd/MM/yyyy 'à' HH:mm", frenchLocale)
        return fmt.format(Date(millis))
    }

    fun formatDateShort(millis: Long?): String {
        if (millis == null || millis <= 0L) return "—"
        val fmt = SimpleDateFormat("dd MMM yyyy", frenchLocale)
        return fmt.format(Date(millis))
    }

    fun formatPdfTimestamp(millis: Long = System.currentTimeMillis()): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.US)
        return fmt.format(Date(millis))
    }

    fun formatRelativeDay(millis: Long?): String {
        if (millis == null || millis <= 0L) return "Aucun PDF"
        val now = Calendar.getInstance()
        val then = Calendar.getInstance().apply { timeInMillis = millis }
        return when {
            now.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
                now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR) ->
                "Aujourd'hui ${SimpleDateFormat("HH:mm", frenchLocale).format(Date(millis))}"
            now.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
                now.get(Calendar.DAY_OF_YEAR) - then.get(Calendar.DAY_OF_YEAR) == 1 ->
                "Hier ${SimpleDateFormat("HH:mm", frenchLocale).format(Date(millis))}"
            else -> formatDateShort(millis)
        }
    }

    /**
     * Generates a clean filename segment compatible with Android MediaStore and FAT/ext4.
     * Preserves letters, digits, hyphens and underscores.
     */
    fun sanitizeFileSegment(raw: String, fallback: String = "Ticket"): String {
        val normalized = Normalizer.normalize(raw.trim(), Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        val cleaned = normalized
            .replace(Regex("[^A-Za-z0-9\\-_\\s]"), "")
            .trim()
            .replace(Regex("\\s+"), "_")
            .replace(Regex("_+"), "_")
        return cleaned.ifEmpty { fallback }.take(48)
    }

    /**
     * Format required by spec: NomWifi_durée_AAAA-MM-JJ_HHmm.pdf
     */
    fun buildPdfFileName(
        wifiName: String,
        duration: String,
        timestampMillis: Long = System.currentTimeMillis(),
        suffix: String = "",
    ): String {
        val safeWifi = sanitizeFileSegment(wifiName, "Wifi")
        val safeDuration = sanitizeFileSegment(duration, "lot")
        val ts = formatPdfTimestamp(timestampMillis)
        val extra = if (suffix.isNotBlank()) "_${sanitizeFileSegment(suffix)}" else ""
        return "${safeWifi}_${safeDuration}_${ts}${extra}.pdf"
    }

    fun parsePriceValue(raw: String): Double {
        val cleaned = raw
            .replace(" ", "")
            .replace('\u00A0', ' ')
            .replace(" ", "")
            .replace(",", ".")
            .replace(Regex("[^0-9.]"), "")
        return cleaned.toDoubleOrNull() ?: 0.0
    }

    /**
     * Parses French or shorthand range syntax such as:
     * "12 à 40", "12-40", "1, 3, 5-10", "12 au 40", "12..40"
     */
    fun parseNumberRange(input: String): Set<Int> {
        val normalized = input
            .lowercase(frenchLocale)
            .replace(Regex("\\s+(à|a|au|jusqu'a|jusqu'à|to)\\s+"), "-")
            .replace("..", "-")
            .replace(";", ",")

        val result = linkedSetOf<Int>()
        normalized.split(",").forEach { token ->
            val trimmed = token.trim()
            if (trimmed.isEmpty()) return@forEach
            val dashParts = trimmed.split("-")
            if (dashParts.size == 2) {
                val start = dashParts[0].trim().toIntOrNull()
                val end = dashParts[1].trim().toIntOrNull()
                if (start != null && end != null) {
                    val low = minOf(start, end)
                    val high = maxOf(start, end)
                    if (high - low <= 10_000) {
                        for (n in low..high) result.add(n)
                    }
                }
            } else {
                trimmed.toIntOrNull()?.let { result.add(it) }
            }
        }
        return result
    }

    fun startOfDayMillis(millis: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun endOfDayMillis(millis: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
    }

    fun startOfMonthMillis(millis: Long = System.currentTimeMillis()): Long {
        return Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun daysRemainingInTrash(trashedAt: Long?, nowMillis: Long = System.currentTimeMillis()): Int {
        if (trashedAt == null) return 30
        val thirtyDaysMs = 30L * 24L * 60L * 60L * 1000L
        val remainingMs = (trashedAt + thirtyDaysMs) - nowMillis
        val days = (remainingMs / (24L * 60L * 60L * 1000L)).toInt()
        return days.coerceIn(0, 30)
    }

    fun formatDurationLabel(count: Int, singular: String, plural: String): String {
        return "$count ${if (count <= 1) singular else plural}"
    }
}
