package com.cukupsampaigajian.data.repository

import com.cukupsampaigajian.data.local.CategoryDao
import com.cukupsampaigajian.data.local.CategoryEntity
import com.cukupsampaigajian.ui.model.Category
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

interface CategoryRepository {
    fun observeAll(): Flow<List<Category>>
    suspend fun ensureDefaults()
    suspend fun updateCategory(category: Category)
    suspend fun getAll(): List<Category>
}

class DefaultCategoryRepository(
    private val dao: CategoryDao
) : CategoryRepository {

    override fun observeAll(): Flow<List<Category>> {
        return dao.observeAll().map { list -> list.map { it.toDomain() } }
    }

    override suspend fun ensureDefaults() {
        if (dao.getAll().isNotEmpty()) return
        dao.upsertAll(defaultCategories())
    }

    override suspend fun updateCategory(category: Category) {
        dao.upsert(
            CategoryEntity(
                id = category.id,
                name = category.name,
                isFixed = category.isFixed,
                floorPerDay = category.floorPerDay
            )
        )
    }

    override suspend fun getAll(): List<Category> {
        ensureDefaults()
        return dao.getAll().map { it.toDomain() }
    }

    private fun CategoryEntity.toDomain(): Category {
        return Category(id = id, name = name, isFixed = isFixed, floorPerDay = floorPerDay)
    }

    companion object {
        fun defaultCategories(): List<CategoryEntity> = listOf(
            CategoryEntity("kost", "Kost & Tagihan", true, 0L),
            CategoryEntity("kuliah", "Kuliah & Pulsa", true, 0L),
            CategoryEntity("makan", "Makan", false, 20_000L),
            CategoryEntity("jajan", "Jajan & Kopi", false, 5_000L),
            CategoryEntity("transport", "Transport", false, 10_000L),
            CategoryEntity("hiburan", "Hiburan", false, 0L),
            CategoryEntity("belanja", "Belanja", false, 0L),
            CategoryEntity("lainnya", "Lainnya", false, 0L)
        )
    }
}
