package com.cukupsampaigajian.budget

data class SpendingCategory(
    val id: String,
    val name: String,
    val isFixed: Boolean,
    val dailyFloorRupiah: Long = 0L
) {
    init {
        require(id.isNotBlank()) { "Category id must not be blank" }
        require(name.isNotBlank()) { "Category name must not be blank" }
        require(dailyFloorRupiah >= 0L) { "Daily floor must be non-negative" }
    }
}
