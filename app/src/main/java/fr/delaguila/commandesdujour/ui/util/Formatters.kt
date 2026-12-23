package fr.delaguila.commandesdujour.ui.util

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import java.text.NumberFormat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

object Formatters {
    private val frLocale = Locale.FRANCE
    private val apiDateFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)
    private val apiDateTimeFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.US)
    private val displayDayFmt = DateTimeFormatter.ofPattern("EEE d MMM", frLocale)
    private val displayDayYearFmt = DateTimeFormatter.ofPattern("EEE d MMM yyyy", frLocale)
    private val displayFullDateFmt = DateTimeFormatter.ofPattern("d MMM yyyy 'à' HH:mm", frLocale)
    private val displayMonthFmt = DateTimeFormatter.ofPattern("MMMM yyyy", frLocale)

    fun apiDate(date: LocalDate): String = date.format(apiDateFmt)

    fun currencySymbol(isoCode: String): String = when (isoCode.uppercase(Locale.US)) {
        "EUR", "" -> "€"
        "USD" -> "$"
        "GBP" -> "£"
        "CHF" -> "CHF"
        "CAD" -> "CA$"
        else -> isoCode.uppercase(Locale.US)
    }

    fun formatPrice(amount: Double, currencyIso: String = "EUR"): String {
        val nf = NumberFormat.getNumberInstance(frLocale).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
        return "${nf.format(amount)} ${currencySymbol(currencyIso)}"
    }

    fun formatCurrencyMap(map: Map<String, Double>, defaultCurrency: String = "EUR"): String {
        if (map.isEmpty()) return formatPrice(0.0, defaultCurrency)
        return map.entries.joinToString(" · ") { (iso, amount) ->
            formatPrice(amount, iso)
        }
    }

    fun formatDateChip(date: LocalDate, today: LocalDate = LocalDate.now()): String {
        val pattern = if (date.year == today.year) displayDayFmt else displayDayYearFmt
        val formatted = date.format(pattern).replaceFirstChar { it.titlecase(frLocale) }
        return when (date) {
            today -> "Aujourd'hui · $formatted"
            today.minusDays(1) -> "Hier · $formatted"
            today.plusDays(1) -> "Demain · $formatted"
            else -> formatted
        }
    }

    fun formatMonthLabel(date: LocalDate): String =
        YearMonth.from(date).format(displayMonthFmt).replaceFirstChar { it.titlecase(frLocale) }

    fun extractTime(dateTimeStr: String): String {
        val trimmed = dateTimeStr.trim()
        if (trimmed.contains(' ')) {
            val timePart = trimmed.substringAfter(' ')
            if (timePart.count { it == ':' } >= 2) {
                return timePart.substringBeforeLast(':')
            }
            return timePart
        }
        return trimmed
    }

    fun formatDateTime(dateTimeStr: String): String {
        return try {
            val dt = LocalDateTime.parse(dateTimeStr.trim(), apiDateTimeFmt)
            dt.format(displayFullDateFmt)
        } catch (_: Exception) {
            dateTimeStr.trim()
        }
    }

    fun parsePrestaColor(rawHex: String?, fallback: Color = Color(0xFF64748B)): Color {
        val cleaned = rawHex?.trim()?.removePrefix("#").orEmpty()
        if (cleaned.length != 6 && cleaned.length != 8) return fallback
        return try {
            val value = cleaned.toLong(16)
            if (cleaned.length == 6) {
                Color(0xFF000000L or value)
            } else {
                Color(value)
            }
        } catch (_: Exception) {
            fallback
        }
    }

    /**
     * Retourne une couleur de texte garantie lisible sur un badge teinté,
     * même pour les statuts PrestaShop jaune clair ou vert fluo.
     */
    fun readableBadgeTextColor(base: Color, isDarkTheme: Boolean): Color {
        return if (isDarkTheme) {
            lerp(base, Color.White, 0.58f)
        } else {
            lerp(base, Color(0xFF0B172A), 0.42f)
        }
    }
}
