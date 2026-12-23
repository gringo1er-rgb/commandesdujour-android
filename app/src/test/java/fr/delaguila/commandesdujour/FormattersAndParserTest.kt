package fr.delaguila.commandesdujour

import fr.delaguila.commandesdujour.data.OrderAddress
import fr.delaguila.commandesdujour.data.PrestaShopApi
import fr.delaguila.commandesdujour.ui.util.Formatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class FormattersAndParserTest {

    @Test
    fun formatCurrencySymbols() {
        assertEquals("€", Formatters.currencySymbol("EUR"))
        assertEquals("€", Formatters.currencySymbol(""))
        assertEquals("$", Formatters.currencySymbol("usd"))
        assertEquals("£", Formatters.currencySymbol("GBP"))
        assertEquals("CHF", Formatters.currencySymbol("CHF"))
        assertEquals("JPY", Formatters.currencySymbol("JPY"))
    }

    @Test
    fun formatPriceUsesTwoDecimals() {
        val formatted = Formatters.formatPrice(149.9, "EUR")
        assertTrue(formatted.contains("149,90"))
        assertTrue(formatted.endsWith("€"))
    }

    @Test
    fun formatCurrencyMapHandlesEmptyAndMultiCurrency() {
        val empty = Formatters.formatCurrencyMap(emptyMap())
        assertTrue(empty.contains("0,00"))

        val multi = Formatters.formatCurrencyMap(linkedMapOf("EUR" to 120.5, "CHF" to 40.0))
        assertTrue(multi.contains("120,50 €"))
        assertTrue(multi.contains("40,00 CHF"))
        assertTrue(multi.contains("·"))
    }

    @Test
    fun extractTimeFromSqlDateTime() {
        assertEquals("14:32", Formatters.extractTime("2026-12-23 14:32:10"))
        assertEquals("09:05", Formatters.extractTime("2026-12-23 09:05:00"))
    }

    @Test
    fun formatDateChipRelativeLabels() {
        val today = LocalDate.of(2026, 12, 23)
        assertTrue(Formatters.formatDateChip(today, today).startsWith("Aujourd'hui"))
        assertTrue(Formatters.formatDateChip(today.minusDays(1), today).startsWith("Hier"))
        assertTrue(Formatters.formatDateChip(today.plusDays(1), today).startsWith("Demain"))
        assertFalse(Formatters.formatDateChip(today.minusDays(3), today).startsWith("Aujourd'hui"))
    }

    @Test
    fun parsePrestaColorHandlesHashAndInvalidHex() {
        val c1 = Formatters.parsePrestaColor("#3498DB")
        val c2 = Formatters.parsePrestaColor("3498DB")
        assertEquals(c1, c2)

        val fallback = Formatters.parsePrestaColor("not-a-color")
        assertEquals(Formatters.parsePrestaColor(null), fallback)
    }

    @Test
    fun encodeParamsEncodesSpecialCharacters() {
        val encoded = PrestaShopApi.encodeParams(linkedMapOf("q" to "Jean-Luc & Co", "date" to "2026-12-23"))
        assertEquals("q=Jean-Luc+%26+Co&date=2026-12-23", encoded)
    }

    @Test
    fun addressComparisonDetectsIdenticalAddresses() {
        val a = OrderAddress("Maison", "Camille", "Laurent", "", "18 Rue Test", "", "69002", "Lyon", "France", "", "")
        val b = OrderAddress("Facturation", "camille", "laurent", "", "18 rue test", "", "69002", "LYON", "France", "", "")
        val c = OrderAddress("Bureau", "Camille", "Laurent", "", "5 Avenue Autre", "", "75001", "Paris", "France", "", "")
        assertTrue(a.sameLocationAs(b))
        assertFalse(a.sameLocationAs(c))
    }
}
