package com.cukupsampaigajian.ui.view.pages.savings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.cukupsampaigajian.enum.SavingsKind
import com.cukupsampaigajian.ui.model.SavingsGoal
import com.cukupsampaigajian.ui.uistates.MainUiState
import com.cukupsampaigajian.ui.view.components.elements.SavingsGoalCard

@Composable
fun SavingsPage(
    state: MainUiState,
    onAddDeposit: (SavingsKind, Long) -> Unit
) {
    var depositTargetGoal by remember { mutableStateOf<SavingsGoal?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Tabungan",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        items(state.savingsGoals, key = { it.id }) { goal ->
            SavingsGoalCard(
                goal = goal,
                onQuickDeposit = { depositTargetGoal = goal }
            )
        }
    }

    depositTargetGoal?.let { goal ->
        AddDepositDialog(
            goalTitle = if (goal.kind == SavingsKind.TARGET) "Target Tabungan" else "Dana Darurat",
            onDismiss = { depositTargetGoal = null },
            onConfirm = { amount ->
                onAddDeposit(goal.kind, amount)
                depositTargetGoal = null
            }
        )
    }
}

@Composable
private fun AddDepositDialog(
    goalTitle: String,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    var amountText by remember { mutableStateOf("50000") }
    val presets = listOf(50_000L to "50rb", 100_000L to "100rb", 250_000L to "250rb")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = { Text("Tambah Setoran · $goalTitle") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter(Char::isDigit) },
                    label = { Text("Nominal Setoran (Rp)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presets.forEach { (value, label) ->
                        FilterChip(
                            selected = amountText == value.toString(),
                            onClick = { amountText = value.toString() },
                            label = { Text(label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountText.toLongOrNull() ?: 0L
                    if (amount > 0L) onConfirm(amount)
                }
            ) {
                Text("Setor Sekarang")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
