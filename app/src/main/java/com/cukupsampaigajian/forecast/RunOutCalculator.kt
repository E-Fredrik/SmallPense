package com.cukupsampaigajian.forecast

import java.time.LocalDate

data class RunOutSummary(
    val runOutDate: LocalDate?,
    val projectedSpendByPaydayRupiah: Long,
    val shortfallRupiah: Long,
    val moneyLastsUntilPayday: Boolean,
    val lowConfidence: Boolean
)

fun interface ForecastSnapshotSink {
    suspend fun saveSnapshot(summary: RunOutSummary)
}

class RunOutCalculator(
    private val forecaster: SpendingForecaster = SpendingForecaster()
) {

    fun compute(
        cycleStartDate: LocalDate,
        totalCycleDays: Int,
        startingVariableBudgetRupiah: Long,
        history: List<DailySpendPoint>,
        weekendDayIndices: Set<Int> = emptySet(),
        userDailyEstimateRupiah: Long? = null
    ): RunOutSummary {
        val forecast = forecaster.fitAndProject(
            history = history,
            totalCycleDays = totalCycleDays,
            startingVariableBudgetRupiah = startingVariableBudgetRupiah,
            weekendDayIndices = weekendDayIndices,
            userDailyEstimateRupiah = userDailyEstimateRupiah
        )

        val shortfall = (forecast.projectedSpendByPaydayRupiah - startingVariableBudgetRupiah)
            .coerceAtLeast(0L)
        val runOutDate = forecast.runOutDayIndex?.let { cycleStartDate.plusDays(it.toLong()) }

        return RunOutSummary(
            runOutDate = runOutDate,
            projectedSpendByPaydayRupiah = forecast.projectedSpendByPaydayRupiah,
            shortfallRupiah = shortfall,
            moneyLastsUntilPayday = runOutDate == null && shortfall == 0L,
            lowConfidence = forecast.lowConfidence
        )
    }

    suspend fun computeAndPublish(
        cycleStartDate: LocalDate,
        totalCycleDays: Int,
        startingVariableBudgetRupiah: Long,
        history: List<DailySpendPoint>,
        weekendDayIndices: Set<Int> = emptySet(),
        userDailyEstimateRupiah: Long? = null,
        snapshotSink: ForecastSnapshotSink
    ): RunOutSummary {
        val summary = compute(
            cycleStartDate = cycleStartDate,
            totalCycleDays = totalCycleDays,
            startingVariableBudgetRupiah = startingVariableBudgetRupiah,
            history = history,
            weekendDayIndices = weekendDayIndices,
            userDailyEstimateRupiah = userDailyEstimateRupiah
        )
        snapshotSink.saveSnapshot(summary)
        return summary
    }
}
