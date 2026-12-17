package com.souvikdutta.expensetracker.data.invoice

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class InvoiceSourcesTest {

    // Shaped like a real Blinkit link. The signature values are made up.
    private val blinkit = "https://blinkit-invoicing-service.s3.ap-southeast-1.amazonaws.com/invoicing-service/order-merged-invoices/" +
        "2026-12-17/RetailForwardOrder_1_merged.pdf?X-Amz-Algorithm=AWS4-HMAC-SHA256&X-Amz-Expires=3600&X-Amz-Signature=abc123"

    @Test fun `finds the first link in shared text and drops trailing punctuation`() {
        assertEquals(blinkit, InvoiceSources.findLink("Here is your invoice: $blinkit."))
        assertEquals(blinkit, InvoiceSources.findLink("($blinkit)"))
        assertNull(InvoiceSources.findLink("no link here"))
    }

    @Test fun `the Blinkit invoice host is allowed, in any region`() {
        assertTrue(InvoiceSources.check(blinkit) is InvoiceSources.LinkCheck.Allowed)
        val otherRegion = blinkit.replace("ap-southeast-1", "ap-south-1")
        assertTrue(InvoiceSources.check(otherRegion) is InvoiceSources.LinkCheck.Allowed)
    }

    @Test fun `other hosts, look-alike hosts and plain http are refused`() {
        assertEquals(InvoiceSources.LinkCheck.NotHttps, InvoiceSources.check(blinkit.replace("https://", "http://")))
        assertEquals(InvoiceSources.LinkCheck.NotAllowedHost, InvoiceSources.check("https://example.com/invoice.pdf"))
        assertEquals(InvoiceSources.LinkCheck.NotAllowedHost, InvoiceSources.check("https://blinkit-invoicing-service.s3.ap-southeast-1.amazonaws.com.evil.com/x.pdf"))
        assertEquals(InvoiceSources.LinkCheck.NotAllowedHost, InvoiceSources.check("https://other-bucket.s3.ap-southeast-1.amazonaws.com/x.pdf"))
        assertEquals(InvoiceSources.LinkCheck.NotAllowedHost, InvoiceSources.check("https://user@blinkit-invoicing-service.s3.ap-southeast-1.amazonaws.com/x.pdf"))
        assertEquals(InvoiceSources.LinkCheck.NotAllowedHost, InvoiceSources.check("https://blinkit-invoicing-service.s3.ap-southeast-1.amazonaws.com:8443/x.pdf"))
        assertEquals(InvoiceSources.LinkCheck.NoLink, InvoiceSources.check("just text"))
    }

    @Test fun `pdf header check`() {
        assertTrue(InvoiceReader.isPdf("%PDF-1.7 rest".toByteArray()))
        assertFalse(InvoiceReader.isPdf("<html>".toByteArray()))
        assertFalse(InvoiceReader.isPdf(ByteArray(2)))
    }

    @Test fun `reading stops above the size limit`() {
        val data = ByteArray(1000) { 1 }
        assertArrayEquals(data, InvoiceReader.readLimited(ByteArrayInputStream(data), limit = 1000))
        assertNull(InvoiceReader.readLimited(ByteArrayInputStream(data), limit = 999))
    }

    @Test fun `sha256 is stable hex`() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", InvoiceReader.sha256("abc".toByteArray()))
    }
}
