package com.cukupsampaigajian.data.service

import com.cukupsampaigajian.BuildConfig
import java.util.concurrent.ConcurrentHashMap
import java.time.LocalDate

data class ParsedNotification(
    val amount: Long,
    val merchant: String,
    val categoryId: String,
    val sourceApp: String,
    val occurredOn: LocalDate
)

class NotificationParserService {

    private val recentFingerprints = LinkedHashMap<String, Long>()

    fun isAllowedPackage(packageName: String): Boolean {
        if (packageName == CHROME_PACKAGE) return BuildConfig.DEBUG
        return packageName in ALLOWED_PACKAGES
    }

    fun parse(
        packageName: String,
        title: String,
        text: String,
        nowEpochMs: Long = System.currentTimeMillis(),
        today: LocalDate = LocalDate.now()
    ): ParsedNotification? {
        if (!isAllowedPackage(packageName)) return null
        val combined = "$title $text".trim()
        if (combined.isBlank()) return null
        val lower = combined.lowercase()

        if (IGNORED_STATUS_KEYWORDS.any { hasKeyword(lower, it) }) return null
        if (INCOMING_KEYWORDS.any { hasKeyword(lower, it) } && OUTGOING_KEYWORDS.none { hasKeyword(lower, it) }) {
            return null
        }

        val amount = extractRupiahAmount(combined) ?: return null
        if (amount <= 0L) return null

        val merchant = extractMerchant(combined, packageName)
        val fingerprint = "$packageName|$amount|${merchant.lowercase()}"
        val lastSeen = recentFingerprints[fingerprint]
        if (lastSeen != null && nowEpochMs - lastSeen < DUPLICATE_WINDOW_MS) {
            return null
        }
        recentFingerprints[fingerprint] = nowEpochMs
        pruneOldFingerprints(nowEpochMs)

        val categoryId = inferCategoryId(merchant)
        val sourceApp = ALLOWED_PACKAGES[packageName] ?: packageName

        return ParsedNotification(
            amount = amount,
            merchant = merchant,
            categoryId = categoryId,
            sourceApp = sourceApp,
            occurredOn = today
        )
    }

    fun extractRupiahAmount(text: String): Long? {
        val rpMatch = RP_REGEX.find(text)
        if (rpMatch != null) {
            val digits = rpMatch.groupValues[1].replace(".", "").replace(",", "")
            return digits.toLongOrNull()
        }
        val shortMatch = SHORT_AMOUNT_REGEX.find(text)
        if (shortMatch != null) {
            val base = shortMatch.groupValues[1].toLongOrNull() ?: return null
            return base * 1000L
        }
        return null
    }

    fun inferCategoryId(merchantOrNote: String): String {
        val lower = merchantOrNote.lowercase()
        return when {
            FOOD_KEYWORDS.any { hasKeyword(lower, it) } -> "makan"
            SNACK_KEYWORDS.any { hasKeyword(lower, it) } -> "jajan"
            TRANSPORT_KEYWORDS.any { hasKeyword(lower, it) } -> "transport"
            FIXED_KEYWORDS.any { hasKeyword(lower, it) } -> "kost"
            ENTERTAINMENT_KEYWORDS.any { hasKeyword(lower, it) } -> "hiburan"
            SHOPPING_KEYWORDS.any { hasKeyword(lower, it) } -> "belanja"
            else -> "lainnya"
        }
    }

    private fun hasKeyword(text: String, keyword: String): Boolean {
        val pattern = keywordPatterns.getOrPut(keyword) {
            val end = if (keyword.length <= SHORT_KEYWORD_LENGTH) "(?![\\p{L}\\p{N}])" else ""
            Regex("(?<![\\p{L}\\p{N}])" + Regex.escape(keyword) + end)
        }
        return pattern.containsMatchIn(text)
    }

    private fun extractMerchant(text: String, packageName: String): String {
        val match = MERCHANT_REGEX.find(text)
        if (match != null) {
            val candidate = match.groupValues[1].trim().trimEnd('.', ',', ';')
            if (candidate.isNotBlank()) return candidate.take(40)
        }
        return ALLOWED_PACKAGES[packageName] ?: "Transaksi"
    }

    private fun pruneOldFingerprints(nowEpochMs: Long) {
        val iterator = recentFingerprints.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (nowEpochMs - entry.value > DUPLICATE_WINDOW_MS) {
                iterator.remove()
            }
        }
    }

    companion object {
        private const val DUPLICATE_WINDOW_MS = 120_000L
        private const val SHORT_KEYWORD_LENGTH = 4
        private const val CHROME_PACKAGE = "com.android.chrome"
        private val keywordPatterns = ConcurrentHashMap<String, Regex>()

        val ALLOWED_PACKAGES = mapOf(
            "com.bca" to "BCA Mobile",
            "id.co.bankmandiri.livin" to "Livin by Mandiri",
            "com.gojek.app" to "GoPay",
            "ovo.id" to "OVO",
            "id.dana" to "DANA",
            "com.shopee.id" to "ShopeePay",
            CHROME_PACKAGE to "Chrome"
        )

        private val RP_REGEX = Regex("""(?i)(?:rp\.?\s*|idr\s*)(\d{1,3}(?:[.,]\d{3})+|\d{3,})""")
        private val SHORT_AMOUNT_REGEX = Regex("""(?i)\b(\d{1,4})\s*(?:rb|ribu|k)\b""")
        private val MERCHANT_REGEX = Regex("""(?i)(?:di|ke|at|to|merchant)\s+([A-Za-z0-9][A-Za-z0-9\s&'._-]{1,35})""")

        private val IGNORED_STATUS_KEYWORDS = listOf("gagal", "failed", "pending", "dibatalkan", "cancelled", "kadaluarsa", "expired", "otp")
        private val INCOMING_KEYWORDS = listOf("masuk", "diterima", "received", "top up berhasil", "cashback", "transfer masuk")
        private val OUTGOING_KEYWORDS = listOf("keluar", "bayar", "pembayaran", "debit", "pembelian", "qris", "transfer ke")

        private val FOOD_KEYWORDS = listOf("makan", "warteg", "nasi", "ayam", "bakso", "mie", "soto", "gofood", "grabfood", "resto", "warung", "kantin")
        private val SNACK_KEYWORDS = listOf("kopi", "coffee", "jajan", "boba", "mixue", "starbucks", "fore", "kenangan", "janji jiwa", "indomaret", "alfamart", "snack")
        private val TRANSPORT_KEYWORDS = listOf("goride", "gocar", "grab", "bensin", "pertamina", "shell", "parkir", "tol", "kereta", "bus", "transjakarta")
        private val FIXED_KEYWORDS = listOf("kost", "kos", "listrik", "pln", "wifi", "internet", "pulsa", "kuota", "ukt", "kuliah")
        private val ENTERTAINMENT_KEYWORDS = listOf("bioskop", "xxi", "cgv", "netflix", "spotify", "steam", "game", "karaoke")
        private val SHOPPING_KEYWORDS = listOf("tokopedia", "shopee", "lazada", "uniqlo", "baju", "sepatu")
    }
}
