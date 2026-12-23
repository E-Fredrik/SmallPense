package com.cukupsampaigajian.notifications

import com.cukupsampaigajian.data.service.IncomingNotification
import com.cukupsampaigajian.data.service.NotificationFilter
import com.cukupsampaigajian.utils.DateUtils
import java.time.Instant
import java.time.LocalDate

data class ParsedSpending(
    val amountRupiah: Long,
    val merchant: String?,
    val date: LocalDate,
    val sourceApp: String,
    val category: String? = null
)

object SpendingNotificationParser {
    private val outgoing = Regex(
        "\\b(pengeluaran|pembayaran|pembelian|transaksi|transfer ke|bayar ke|dibayar|debet|debit)\\b",
        RegexOption.IGNORE_CASE
    )
    private val notSpending = Regex(
        "\\b(pemasukan|terima|diterima|menerima|masuk|top ?up|isi saldo|otp|kode verifikasi|gagal|ditolak|dibatalkan|pending|diproses|dalam proses|menunggu|refund|pengembalian|promo|diskon|voucher)\\b",
        RegexOption.IGNORE_CASE
    )
    private val amount = Regex(
        "(?<!saldo )(?<!saldo: )\\b(?:Rp|IDR)\\.?\\s*(\\d{1,3}(?:[.,]\\d{3})+|\\d+)(?:[.,]\\d{1,2})?(?!\\d)",
        RegexOption.IGNORE_CASE
    )
    private val merchantPattern = Regex(
        "\\b(?:ke|kepada|di)\\s+(.+?)(?=\\s+(?:berhasil|sebesar|senilai|sejumlah|pada|dengan|menggunakan|via|pakai|Rp|IDR)\\b|[.!,;](?:\\s|$)|$)",
        RegexOption.IGNORE_CASE
    )
    private val categoryPattern = Regex("\\bdi kategori\\s+([^.]+)", RegexOption.IGNORE_CASE)
    private val accountNumber = Regex("\\d{5,}")

    private const val MAX_AMOUNT_DIGITS = 12

    fun parse(notification: IncomingNotification): ParsedSpending? {
        val sourceApp = NotificationFilter.ALLOWED_PACKAGES[notification.packageName] ?: return null
        val message = "${notification.title}. ${notification.text}"
        if (!outgoing.containsMatchIn(message) || notSpending.containsMatchIn(message)) return null

        val digits = amount.find(message)?.groupValues?.get(1)?.filter(Char::isDigit) ?: return null
        if (digits.length > MAX_AMOUNT_DIGITS) return null
        val rupiah = digits.toLong()
        if (rupiah == 0L) return null

        val category = categoryPattern.find(notification.text)?.groupValues?.get(1)?.trim()
        val merchant = merchantPattern.find(notification.text)?.groupValues?.get(1)?.trim()
            ?.takeUnless {
                category != null ||
                    accountNumber.containsMatchIn(it) ||
                    it.startsWith("rekening", ignoreCase = true)
            }

        return ParsedSpending(
            amountRupiah = rupiah,
            merchant = merchant,
            date = Instant.ofEpochMilli(notification.postedAtMillis).atZone(DateUtils.jakartaZone).toLocalDate(),
            sourceApp = sourceApp,
            category = category
        )
    }
}
