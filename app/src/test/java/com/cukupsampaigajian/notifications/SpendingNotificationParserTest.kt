package com.cukupsampaigajian.notifications

import com.cukupsampaigajian.data.service.IncomingNotification
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpendingNotificationParserTest {
    private val postedAt = Instant.parse("2026-12-21T18:00:00Z").toEpochMilli()

    private fun parse(text: String, packageName: String = "com.gojek.app", title: String = "Info") =
        SpendingNotificationParser.parse(IncomingNotification(packageName, title, text, postedAt))

    @Test
    fun readsAmountMerchantSourceAndJakartaDate() {
        assertEquals(
            ParsedSpending(25_000L, "Warung Contoh", LocalDate.of(2026, 12, 22), "GoPay"),
            parse("Pembayaran Rp25.000 ke Warung Contoh berhasil.")
        )
    }

    @Test
    fun readsCommonAmountFormats() {
        assertEquals(1_250_000L, parse("Transaksi Rp 1.250.000,00 di Toko Contoh")?.amountRupiah)
        assertEquals(25_000L, parse("Transaksi IDR 25,000.00 berhasil", "com.bca")?.amountRupiah)
        assertEquals(5_000L, parse("Pembayaran Rp. 5000.")?.amountRupiah)
    }

    @Test
    fun skipsBalanceAndTakesThePaidAmount() {
        assertEquals(10_000L, parse("Saldo Rp500.000. Pembayaran Rp10.000 berhasil")?.amountRupiah)
    }

    @Test
    fun dropsAccountNumbersFromMerchant() {
        val parsed = parse("Transfer ke 1234567890 sebesar Rp50.000", "com.bca")

        assertEquals(50_000L, parsed?.amountRupiah)
        assertNull(parsed?.merchant)
    }

    @Test
    fun ignoresMessagesThatAreNotSpending() {
        listOf(
            "Kamu menerima transfer Rp50.000",
            "Transaksi top up Rp100.000 berhasil",
            "Pembayaran Rp20.000 gagal",
            "Kode OTP transaksi Rp20.000 adalah 000000",
            "Promo diskon transaksi Rp10.000",
            "Bayar pakai GoPay, hemat Rp10.000",
            "Pembayaran berhasil",
            "Pembayaran Rp0 berhasil",
            "Pembayaran Rp9999999999999999999 berhasil",
            ""
        ).forEach { assertNull(it, parse(it)) }
    }

    @Test
    fun readsBcaFinancialDiaryExpenseWithItsCategory() {
        assertEquals(
            ParsedSpending(1_234_500L, null, LocalDate.of(2026, 12, 22), "BCA Mobile", "Belanja Bulanan"),
            parse(
                "Financial Diary: Pengeluaran sebesar IDR 1,234,500.00 di kategori Belanja Bulanan.",
                "com.bca",
                "BCA mobile"
            )
        )
    }

    @Test
    fun ignoresBcaFinancialDiaryIncome() {
        assertNull(
            parse(
                "Financial Diary: Pemasukan sebesar IDR 75,000.00 dari ****DOE ***JOHN di kategori Transfer Rekening.",
                "com.bca",
                "BCA mobile"
            )
        )
    }

    @Test
    fun ignoresAppsOutsideTheAllowList() {
        assertNull(parse("Pembayaran Rp25.000 berhasil", "com.example.chat"))
    }
}
