package com.cukupsampaigajian.data.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class NotificationKeywordMatchingTest {

    private val parser = NotificationParserService()

    @Test
    fun keywordsInsideLongerWordsDoNotChangeTheCategory() {
        assertEquals("lainnya", parser.inferCategoryId("Business Center"))
        assertEquals("lainnya", parser.inferCategoryId("Toko Kosong"))
        assertEquals("lainnya", parser.inferCategoryId("Before Store"))
    }

    @Test
    fun wholeWordsAndWordStartsStillMatch() {
        assertEquals("jajan", parser.inferCategoryId("Kopi Kenangan"))
        assertEquals("makan", parser.inferCategoryId("Makanan Padang"))
        assertEquals("transport", parser.inferCategoryId("Transjakarta"))
        assertEquals("kost", parser.inferCategoryId("Bayar Kos"))
    }

    @Test
    fun transactionIncomingIsSkippedAsIncome() {
        val incoming = parser.parse(
            packageName = "com.bca",
            title = "Transaksi masuk",
            text = "Dana Rp 750.000 dari Budi",
            nowEpochMs = 1_000L
        )
        assertNull(incoming)
    }

    @Test
    fun outgoingPaymentWithAGenericTransactionWordIsKept() {
        val outgoing = parser.parse(
            packageName = "com.bca",
            title = "Transaksi berhasil",
            text = "Pembayaran QRIS Rp 25.000 di Warteg Bahari",
            nowEpochMs = 2_000L
        )
        assertNotNull(outgoing)
        assertEquals(25_000L, outgoing?.amount)
        assertEquals("makan", outgoing?.categoryId)
    }
}
