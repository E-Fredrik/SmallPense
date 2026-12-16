package com.cukupsampaigajian.data.service

import kotlin.math.min
import kotlin.math.roundToLong

object OutlierCap {
    private const val MIN_SPENDING_DAYS = 3
    private const val MEDIAN_MULTIPLE = 3.0

    fun cap(dailyValues: List<Long>): List<Long> {
        val nonZero = dailyValues.filter { it > 0L }.sorted()
        if (nonZero.size < MIN_SPENDING_DAYS) return dailyValues
        val mid = nonZero.size / 2
        val median = if (nonZero.size % 2 == 1) {
            nonZero[mid].toDouble()
        } else {
            (nonZero[mid - 1] + nonZero[mid]) / 2.0
        }
        val limit = (median * MEDIAN_MULTIPLE).roundToLong().coerceAtLeast(1L)
        return dailyValues.map { min(it, limit) }
    }
}
