package com.cukupsampaigajian.utils

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

object CurrencyFormatter {
    private val indonesianLocale = Locale("in", "ID")

    fun formatRupiah(amount: Long): String {
        val formatter = NumberFormat.getIntegerInstance(indonesianLocale)
        return "Rp ${formatter.format(abs(amount))}"
    }
}
