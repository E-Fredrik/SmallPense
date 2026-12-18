package com.cukupsampaigajian.budget

import kotlinx.coroutines.flow.Flow

interface CategoryRepository {
    fun observeCategories(): Flow<List<SpendingCategory>>
    fun getCategories(): List<SpendingCategory>
    fun getCategory(id: String): SpendingCategory?
    fun renameCategory(id: String, newName: String)
    fun setFixed(id: String, isFixed: Boolean)
    fun setDailyFloor(id: String, floorRupiah: Long)
    fun resetToDefaults()
}
