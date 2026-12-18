package com.cukupsampaigajian.budget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InMemoryCategoryRepositoryTest {

    @Test
    fun defaultCategoriesIncludeAllNineWithExpectedFixedFlags() {
        val repo = InMemoryCategoryRepository()
        val categories = repo.getCategories()

        assertEquals(9, categories.size)
        val fixedIds = categories.filter { it.isFixed }.map { it.id }.toSet()
        assertEquals(setOf("kost", "kuliah", "pulsa"), fixedIds)
    }

    @Test
    fun renameCategoryUpdatesNameAndIgnoresBlank() {
        val repo = InMemoryCategoryRepository()

        repo.renameCategory("jajan", "  Kopi & Camilan  ")
        assertEquals("Kopi & Camilan", repo.getCategory("jajan")?.name)

        repo.renameCategory("jajan", "   ")
        assertEquals("Kopi & Camilan", repo.getCategory("jajan")?.name)
    }

    @Test
    fun setFixedTogglesFixedFlag() {
        val repo = InMemoryCategoryRepository()

        assertFalse(repo.getCategory("makan")!!.isFixed)
        repo.setFixed("makan", true)
        assertTrue(repo.getCategory("makan")!!.isFixed)
    }

    @Test
    fun setDailyFloorUpdatesFloorAndRejectsNegative() {
        val repo = InMemoryCategoryRepository()

        repo.setDailyFloor("makan", 25_000L)
        assertEquals(25_000L, repo.getCategory("makan")?.dailyFloorRupiah)

        var threw = false
        try {
            repo.setDailyFloor("makan", -1L)
        } catch (_: IllegalArgumentException) {
            threw = true
        }
        assertTrue(threw)
    }

    @Test
    fun resetToDefaultsRestoresOriginalState() {
        val repo = InMemoryCategoryRepository()
        repo.renameCategory("makan", "Food")
        repo.setFixed("makan", true)
        repo.setDailyFloor("makan", 50_000L)

        repo.resetToDefaults()

        val makan = repo.getCategory("makan")!!
        assertEquals("Makan", makan.name)
        assertFalse(makan.isFixed)
        assertEquals(15_000L, makan.dailyFloorRupiah)
    }
}
