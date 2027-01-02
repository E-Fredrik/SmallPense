package com.cukupsampaigajian.evaluation

import java.io.File
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EvaluationTest {

    @Test
    fun runOutDayIsTheFirstDayThatExceedsTheBudget() {
        assertEquals(2, runOutDay(listOf(5L, 5L, 5L), 10L))
        assertNull(runOutDay(listOf(5L, 5L), 10L))
    }

    @Test
    fun naiveForecastIsExactForConstantSpend() {
        val cycle = PayCycle(List(CYCLE_DAYS) { 10L }, emptySet(), 200L)

        val error = forecastError(listOf(cycle), 7, naiveAverageForecast)

        assertEquals(ForecastError(1, 0.0, 0.0), error)
    }

    @Test
    fun greedyPlannerMatchesBruteForce() {
        val result = comparePlanner(PLANNER_CASES, SEED)

        assertEquals(result.cases, result.sameCoverage)
        assertEquals(result.coverable, result.sameCategoryCount)
    }

    @Test
    fun writesTheReportTables() {
        val cycles = simulateCycles(CYCLES, SEED)
        val planner = comparePlanner(PLANNER_CASES, SEED)
        val rows = listOf(3, 7, 14, 21).flatMap { knownDays ->
            listOf("Ridge regression" to ridgeForecast, "Naive average" to naiveAverageForecast)
                .map { (name, forecast) ->
                    val error = forecastError(cycles, knownDays, forecast)
                    String.format(
                        Locale.US,
                        "| %d | %s | %d | %.2f | %,.0f |",
                        knownDays, name, error.cases, error.runOutDayMae, error.paydaySpendMae
                    )
                }
        }
        val report = buildString {
            appendLine("# Evaluation results")
            appendLine()
            appendLine("Simulated data: $CYCLES pay cycles of $CYCLE_DAYS days, seed $SEED. No real user data.")
            appendLine()
            appendLine("## Forecast error against the naive baseline (lower is better)")
            appendLine()
            appendLine("| Days known | Method | Cycles | Run-out day MAE (days) | Payday spend MAE (Rp) |")
            appendLine("| --- | --- | --- | --- | --- |")
            rows.forEach(::appendLine)
            appendLine()
            appendLine("## Greedy planner against brute force")
            appendLine()
            appendLine("| Cases | Same covered or not | Coverable cases | Same number of categories cut |")
            appendLine("| --- | --- | --- | --- |")
            appendLine("| ${planner.cases} | ${planner.sameCoverage} | ${planner.coverable} | ${planner.sameCategoryCount} |")
        }

        File("../evaluation/results").apply { mkdirs() }.resolve("results.md").writeText(report)
    }

    private companion object {
        const val SEED = 2027
        const val CYCLES = 500
        const val PLANNER_CASES = 1_000
    }
}
