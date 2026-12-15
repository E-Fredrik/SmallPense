package com.cukupsampaigajian.data.repository

import com.cukupsampaigajian.data.local.SavingsGoalDao
import com.cukupsampaigajian.data.local.SavingsGoalEntity
import com.cukupsampaigajian.enum.SavingsKind
import com.cukupsampaigajian.ui.model.SavingsGoal
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

interface SavingsRepository {
    fun observeGoals(): Flow<List<SavingsGoal>>
    suspend fun ensureDefaults()
    suspend fun saveGoal(goal: SavingsGoal)
    suspend fun addDeposit(kind: SavingsKind, amount: Long)
    suspend fun plannedMonthlySavings(): Long
}

class DefaultSavingsRepository(
    private val dao: SavingsGoalDao
) : SavingsRepository {

    override fun observeGoals(): Flow<List<SavingsGoal>> {
        return dao.observeAll().map { list -> list.map { it.toDomain() } }
    }

    override suspend fun ensureDefaults() {
        if (dao.getAll().isNotEmpty()) return
        dao.upsert(
            SavingsGoalEntity(
                id = "goal_target",
                kind = SavingsKind.TARGET.wireValue,
                targetAmount = 500_000L,
                savedAmount = 0L,
                dueOn = null
            )
        )
        dao.upsert(
            SavingsGoalEntity(
                id = "goal_emergency",
                kind = SavingsKind.EMERGENCY.wireValue,
                targetAmount = 1_500_000L,
                savedAmount = 0L,
                dueOn = null
            )
        )
    }

    override suspend fun saveGoal(goal: SavingsGoal) {
        dao.upsert(
            SavingsGoalEntity(
                id = goal.id,
                kind = goal.kind.wireValue,
                targetAmount = goal.targetAmount.coerceAtLeast(0L),
                savedAmount = goal.savedAmount.coerceAtLeast(0L),
                dueOn = goal.dueOn?.toString()
            )
        )
    }

    override suspend fun addDeposit(kind: SavingsKind, amount: Long) {
        if (amount <= 0L) return
        ensureDefaults()
        val existing = dao.getAll().firstOrNull { SavingsKind.fromWire(it.kind) == kind } ?: return
        dao.upsert(existing.copy(savedAmount = existing.savedAmount + amount))
    }

    override suspend fun plannedMonthlySavings(): Long {
        ensureDefaults()
        val target = dao.getAll().firstOrNull { SavingsKind.fromWire(it.kind) == SavingsKind.TARGET }
        return target?.let { (it.targetAmount - it.savedAmount).coerceAtLeast(0L) } ?: 0L
    }

    private fun SavingsGoalEntity.toDomain(): SavingsGoal {
        return SavingsGoal(
            id = id,
            kind = SavingsKind.fromWire(kind),
            targetAmount = targetAmount,
            savedAmount = savedAmount,
            dueOn = dueOn?.let { LocalDate.parse(it) }
        )
    }
}
