package com.cukupsampaigajian.data.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class NotificationParserServiceTest {

    @Test
    fun parsesOutgoingAndSkipsDuplicatePendingAndIncoming() {
        val parser = NotificationParserService()
        val first = parser.parse(
            packageName = "com.gojek.app",
            title = "Pembayaran GoPay berhasil",
            text = "Kamu bayar Rp 25.000 di Kopi Kenangan",
            nowEpochMs = 1_000L
        )
        assertNotNull(first)
        assertEquals(25_000L, first?.amount)
        assertEquals("jajan", first?.categoryId)

        val duplicate = parser.parse(
            packageName = "com.gojek.app",
            title = "Pembayaran GoPay berhasil",
            text = "Kamu bayar Rp 25.000 di Kopi Kenangan",
            nowEpochMs = 5_000L
        )
        assertNull(duplicate)

        val failed = parser.parse(
            packageName = "com.bca",
            title = "Transaksi gagal",
            text = "Pembayaran Rp 50.000 gagal",
            nowEpochMs = 10_000L
        )
        assertNull(failed)

        val incoming = parser.parse(
            packageName = "com.bca",
            title = "Transfer masuk",
            text = "Dana masuk Rp 500.000",
            nowEpochMs = 20_000L
        )
        assertNull(incoming)
    }
}
