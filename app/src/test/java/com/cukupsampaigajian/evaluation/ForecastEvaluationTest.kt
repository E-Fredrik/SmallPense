package com.cukupsampaigajian.evaluation

import com.cukupsampaigajian.data.service.SpendingForecasterService
import com.cukupsampaigajian.enum.TransactionSource
import com.cukupsampaigajian.ui.model.Category
import com.cukupsampaigajian.ui.model.PayCycle
import com.cukupsampaigajian.ui.model.Transaction
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.ceil
import kotlin.random.Random

class ForecastEvaluationTest {
    private val forecaster = SpendingForecasterService()
    private val categories = listOf(Category("makan", "Makan", false, 0L))
    private val start = LocalDate.of(2026, 12, 1)
    private val payday = start.plusDays(30)
    private val income = 2_000_000L
    private val checkpoints = listOf(3, 7, 14, 21)
    private val baseDailySpends = listOf(70_000L, 85_000L, 100_000L)
    private val cyclesPerProfile = 40
    private val estimateBias = 0.7

    private fun isWeekend(day: LocalDate) =
        day.dayOfWeek == DayOfWeek.SATURDAY || day.dayOfWeek == DayOfWeek.SUNDAY

    private fun simulateCycle(base: Long, seed: Int): List<Long> {
        val random = Random(seed)
        return (0 until 30).map { offset ->
            val weekendFactor = if (isWeekend(start.plusDays(offset.toLong()))) 1.3 else 1.0
            val noise = 0.6 + 0.8 * random.nextDouble()
            (base * weekendFactor * noise).toLong()
        }
    }

    private fun trueRunOut(daily: List<Long>): LocalDate {
        var cumulative = 0L
        daily.forEachIndexed { index, spend ->
            cumulative += spend
            if (cumulative >= income) return start.plusDays(index.toLong())
        }
        return payday
    }

    private fun rateBaseline(today: LocalDate, spent: Long, rate: Double): LocalDate {
        val remaining = (income - spent).coerceAtLeast(0L)
        if (remaining == 0L) return today
        val days = ceil(remaining / rate.coerceAtLeast(1.0)).toLong()
        val candidate = today.plusDays(days)
        return if (candidate.isAfter(payday)) payday else candidate
    }

    private fun error(predicted: LocalDate, truth: LocalDate): Long =
        kotlin.math.abs(ChronoUnit.DAYS.between(predicted, truth))

    private data class Row(val checkpoint: Int, val method: String, val mae: Double, val cycles: Int)

    @Test
    fun forecasterBeatsUserEstimateOnceDataAccumulates() {
        val errors = HashMap<Pair<Int, String>, MutableList<Long>>()
        baseDailySpends.forEachIndexed { profile, base ->
            repeat(cyclesPerProfile) { run ->
                val daily = simulateCycle(base, seed = profile * 1000 + run)
                val truth = trueRunOut(daily)
                val estimate = (base * estimateBias).toLong()
                val cycle = PayCycle(start, payday, income, estimate)
                checkpoints.forEach { checkpoint ->
                    val today = start.plusDays((checkpoint - 1).toLong())
                    val observed = daily.take(checkpoint)
                    val spent = observed.sum()
                    val transactions = observed.mapIndexed { index, amount ->
                        Transaction(
                            id = "tx-$profile-$run-$index",
                            amount = amount,
                            categoryId = "makan",
                            merchant = "Simulasi",
                            source = TransactionSource.MANUAL,
                            occurredOn = start.plusDays(index.toLong()),
                            updatedAtEpochMs = index.toLong()
                        )
                    }
                    val model = forecaster.forecast(cycle, transactions, categories, today = today).runOutDate
                    val average = rateBaseline(today, spent, spent.toDouble() / checkpoint)
                    val userOnly = rateBaseline(today, spent, estimate.toDouble())
                    listOf("forecaster" to model, "average" to average, "user_estimate" to userOnly)
                        .forEach { (method, predicted) ->
                            errors.getOrPut(checkpoint to method) { mutableListOf() }.add(error(predicted, truth))
                        }
                }
            }
        }
        val rows = errors.map { (key, values) -> Row(key.first, key.second, values.average(), values.size) }
            .sortedWith(compareBy({ it.checkpoint }, { it.method }))
        val output = File("build/evaluation/forecast_eval.csv")
        output.parentFile?.mkdirs()
        output.writeText(
            "checkpoint_day,method,mae_days,cycles\n" +
                rows.joinToString("\n") { "${it.checkpoint},${it.method},${"%.2f".format(it.mae)},${it.cycles}" } + "\n"
        )
        val expectedCycles = baseDailySpends.size * cyclesPerProfile
        assertTrue(rows.all { it.cycles == expectedCycles && it.mae >= 0.0 })
        val late = checkpoints.last()
        val modelMae = rows.first { it.checkpoint == late && it.method == "forecaster" }.mae
        val userMae = rows.first { it.checkpoint == late && it.method == "user_estimate" }.mae
        assertTrue("forecaster MAE $modelMae vs user estimate $userMae at day $late", modelMae <= userMae)
    }
}
