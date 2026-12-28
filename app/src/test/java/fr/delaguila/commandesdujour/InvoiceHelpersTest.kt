package fr.delaguila.commandesdujour

import fr.delaguila.commandesdujour.data.PrestaShopApi
import fr.delaguila.commandesdujour.ui.util.InvoiceFileHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InvoiceHelpersTest {

    @Test
    fun detectsPdfMagicHeader() {
        assertTrue(PrestaShopApi.isPdfBytes("%PDF-1.7\n...".toByteArray()))
        assertFalse(PrestaShopApi.isPdfBytes("""{"ok":false,"error":"no_invoice"}""".toByteArray()))
        assertFalse(PrestaShopApi.isPdfBytes(byteArrayOf()))
        assertFalse(PrestaShopApi.isPdfBytes("%PD".toByteArray()))
    }

    @Test
    fun parsesContentDispositionQuotedAndBareFilenames() {
        assertEquals(
            "facture-FA000142.pdf",
            PrestaShopApi.parseContentDispositionFilename(
                """attachment; filename="facture-FA000142.pdf"""",
                "fallback.pdf",
            ),
        )
        assertEquals(
            "facture-KQXJ.pdf",
            PrestaShopApi.parseContentDispositionFilename(
                "attachment; filename=facture-KQXJ.pdf; size=1234",
                "fallback.pdf",
            ),
        )
        assertEquals(
            "fallback.pdf",
            PrestaShopApi.parseContentDispositionFilename(null, "fallback.pdf"),
        )
        assertEquals(
            "fallback.pdf",
            PrestaShopApi.parseContentDispositionFilename("inline", "fallback.pdf"),
        )
    }

    @Test
    fun sanitizesInvoiceFilenamesSafely() {
        assertEquals("facture-FA000142.pdf", InvoiceFileHelper.sanitizeFilename("facture-FA000142.pdf"))
        assertEquals("evil.pdf", InvoiceFileHelper.sanitizeFilename("../../evil.pdf"))
        assertEquals("FA-001.pdf", InvoiceFileHelper.sanitizeFilename("#FA 001"))
        assertEquals("facture.pdf", InvoiceFileHelper.sanitizeFilename("///..."))
    }
}
