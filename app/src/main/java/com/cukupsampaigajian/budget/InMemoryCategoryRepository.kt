package com.cukupsampaigajian.budget

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class InMemoryCategoryRepository : CategoryRepository {

    private val categoriesFlow = MutableStateFlow(DEFAULT_CATEGORIES)

    override fun observeCategories(): Flow<List<SpendingCategory>> = categoriesFlow.asStateFlow()

    override fun getCategories(): List<SpendingCategory> = categoriesFlow.value

    override fun getCategory(id: String): SpendingCategory? =
        categoriesFlow.value.firstOrNull { it.id == id }

    override fun renameCategory(id: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        updateCategory(id) { it.copy(name = trimmed) }
    }

    override fun setFixed(id: String, isFixed: Boolean) {
        updateCategory(id) { it.copy(isFixed = isFixed) }
    }

    override fun setDailyFloor(id: String, floorRupiah: Long) {
        require(floorRupiah >= 0L) { "Daily floor must be non-negative" }
        updateCategory(id) { it.copy(dailyFloorRupiah = floorRupiah) }
    }

    override fun resetToDefaults() {
        categoriesFlow.value = DEFAULT_CATEGORIES
    }

    private inline fun updateCategory(
        id: String,
        transform: (SpendingCategory) -> SpendingCategory
    ) {
        categoriesFlow.update { list ->
            list.map { category ->
                if (category.id == id) transform(category) else category
            }
        }
    }

    companion object {
        val DEFAULT_CATEGORIES: List<SpendingCategory> = listOf(
            SpendingCategory(id = "makan", name = "Makan", isFixed = false, dailyFloorRupiah = 15_000L),
            SpendingCategory(id = "transport", name = "Transport", isFixed = false, dailyFloorRupiah = 10_000L),
            SpendingCategory(id = "jajan", name = "Jajan", isFixed = false, dailyFloorRupiah = 0L),
            SpendingCategory(id = "belanja", name = "Belanja", isFixed = false, dailyFloorRupiah = 0L),
            SpendingCategory(id = "hiburan", name = "Hiburan", isFixed = false, dailyFloorRupiah = 0L),
            SpendingCategory(id = "pulsa", name = "Pulsa", isFixed = true, dailyFloorRupiah = 0L),
            SpendingCategory(id = "kost", name = "Kost", isFixed = true, dailyFloorRupiah = 0L),
            SpendingCategory(id = "kuliah", name = "Kuliah", isFixed = true, dailyFloorRupiah = 0L),
            SpendingCategory(id = "lainnya", name = "Lainnya", isFixed = false, dailyFloorRupiah = 0L)
        )
    }
}
