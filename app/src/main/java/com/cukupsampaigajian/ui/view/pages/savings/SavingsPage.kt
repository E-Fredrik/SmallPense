package com.cukupsampaigajian.ui.view.pages.savings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cukupsampaigajian.enum.SavingsKind
import com.cukupsampaigajian.ui.uistates.MainUiState
import com.cukupsampaigajian.ui.view.components.elements.SavingsGoalCard

@Composable
fun SavingsPage(
    state: MainUiState,
    onAddDeposit: (SavingsKind, Long) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Tabungan & Dana Darurat",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        items(state.savingsGoals, key = { it.id }) { goal ->
            SavingsGoalCard(
                goal = goal,
                onQuickDeposit = { amount -> onAddDeposit(goal.kind, amount) }
            )
        }
    }
}
