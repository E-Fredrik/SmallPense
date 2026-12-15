package com.cukupsampaigajian.utils

import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object DateUtils {
    val jakartaZone: ZoneId = ZoneId.of("Asia/Jakarta")
    private val indonesianLocale = Locale("in", "ID")
    private val shortDateFormatter = DateTimeFormatter.ofPattern("d MMM", indonesianLocale)
    private val fullDayDateFormatter = DateTimeFormatter.ofPattern("EEE, d MMM", indonesianLocale)

    fun todayJakarta(): LocalDate = LocalDate.now(jakartaZone)

    fun formatShortDate(date: LocalDate): String = date.format(shortDateFormatter)

    fun formatDayDate(date: LocalDate): String = date.format(fullDayDateFormatter)

    fun currentCycleRange(paydayDay: Int, today: LocalDate = todayJakarta()): Pair<LocalDate, LocalDate> {
        val clampedDay = paydayDay.coerceIn(1, 28)
        val start = if (today.dayOfMonth >= clampedDay) {
            today.withDayOfMonth(clampedDay)
        } else {
            today.minusMonths(1).withDayOfMonth(clampedDay)
        }
        val nextPayday = start.plusMonths(1)
        return start to nextPayday
    }
}
