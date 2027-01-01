package com.cukupsampaigajian.planner

data class CategorySpendInput(
    val categoryId: String,
    val categoryName: String,
    val isFixed: Boolean,
    val currentDailyRupiah: Long,
    val dailyFloorRupiah: Long
) {
    init {
        require(categoryId.isNotBlank()) { "categoryId must not be blank" }
        require(categoryName.isNotBlank()) { "categoryName must not be blank" }
        require(currentDailyRupiah >= 0L) { "currentDailyRupiah must be non-negative" }
        require(dailyFloorRupiah >= 0L) { "dailyFloorRupiah must be non-negative" }
    }
}

data class CategoryCut(
    val categoryId: String,
    val categoryName: String,
    val currentDailyRupiah: Long,
    val targetDailyRupiah: Long,
    val dailyCutRupiah: Long,
    val totalSavedRupiah: Long
)

data class CutPlanResult(
    val cuts: List<CategoryCut>,
    val totalSavedRupiah: Long,
    val remainingShortfallRupiah: Long,
    val isFullyCovered: Boolean
)

class GreedyCutPlanner {

    fun planCuts(
        categories: List<CategorySpendInput>,
        shortfallRupiah: Long,
        remainingDays: Int,
        maxCutPercent: Int = 25
    ): CutPlanResult {
        require(shortfallRupiah >= 0L) { "shortfallRupiah must be non-negative" }
        require(remainingDays >= 1) { "remainingDays must be at least 1" }
        require(maxCutPercent in 1..100) { "maxCutPercent must be in 1..100" }

        if (shortfallRupiah == 0L) {
            return CutPlanResult(
                cuts = emptyList(),
                totalSavedRupiah = 0L,
                remainingShortfallRupiah = 0L,
                isFullyCovered = true
            )
        }

        val candidates = categories
            .filter { !it.isFixed && it.currentDailyRupiah > it.dailyFloorRupiah }
            .sortedByDescending { maxAllowedDailyCut(it, maxCutPercent) }

        var remaining = shortfallRupiah
        val cuts = mutableListOf<CategoryCut>()
        var totalSaved = 0L

        for (cat in candidates) {
            if (remaining <= 0L) break

            val maxDailyCut = maxAllowedDailyCut(cat, maxCutPercent)
            val neededDailyCut = (remaining + remainingDays - 1) / remainingDays
            val actualDailyCut = minOf(maxDailyCut, neededDailyCut)

            if (actualDailyCut > 0L) {
                val saved = actualDailyCut * remainingDays
                cuts.add(
                    CategoryCut(
                        categoryId = cat.categoryId,
                        categoryName = cat.categoryName,
                        currentDailyRupiah = cat.currentDailyRupiah,
                        targetDailyRupiah = cat.currentDailyRupiah - actualDailyCut,
                        dailyCutRupiah = actualDailyCut,
                        totalSavedRupiah = saved
                    )
                )
                totalSaved += saved
                remaining = (remaining - saved).coerceAtLeast(0L)
            }
        }

        return CutPlanResult(
            cuts = cuts,
            totalSavedRupiah = totalSaved,
            remainingShortfallRupiah = remaining,
            isFullyCovered = remaining == 0L
        )
    }

    private fun maxAllowedDailyCut(cat: CategorySpendInput, maxCutPercent: Int): Long {
        val floorSlack = (cat.currentDailyRupiah - cat.dailyFloorRupiah).coerceAtLeast(0L)
        val capSlack = (cat.currentDailyRupiah * maxCutPercent) / 100L
        return minOf(floorSlack, capSlack)
    }
}
