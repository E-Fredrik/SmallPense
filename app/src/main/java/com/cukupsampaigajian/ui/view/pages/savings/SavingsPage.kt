package com.cukupsampaigajian.ui.view.pages.savings

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.cukupsampaigajian.enum.SavingsKind
import com.cukupsampaigajian.ui.model.SavingsGoal
import com.cukupsampaigajian.ui.uistates.MainUiState
import com.cukupsampaigajian.ui.view.components.elements.SavingsGoalCard
import com.cukupsampaigajian.ui.view.components.elements.TargetEndBalanceDialog
import com.cukupsampaigajian.ui.view.components.elements.targetStatusText
import com.cukupsampaigajian.utils.CurrencyFormatter

@Composable
fun SavingsPage(
    state: MainUiState,
    onAddDeposit: (SavingsKind, Long) -> Unit,
    onUpdateTargetEndBalance: (Long) -> Unit
) {
    var depositTargetGoal by remember { mutableStateOf<SavingsGoal?>(null) }
    var showTargetDialog by remember { mutableStateOf(false) }
    val targetEndBalance = state.profile?.targetEndBalance ?: 0L
    val projectedDelta = state.forecast?.let { (state.profile?.monthlyIncome ?: 0L) - it.projectedTotalSpend }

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
        item {
            TargetEndBalanceCard(
                targetEndBalance = targetEndBalance,
                projectedDelta = projectedDelta,
                onEdit = { showTargetDialog = true }
            )
        }
        items(state.savingsGoals, key = { it.id }) { goal ->
            SavingsGoalCard(
                goal = goal,
                onQuickDeposit = { depositTargetGoal = goal }
            )
        }
    }

    if (showTargetDialog) {
        TargetEndBalanceDialog(
            currentTarget = targetEndBalance,
            onDismiss = { showTargetDialog = false },
            onConfirm = {
                onUpdateTargetEndBalance(it)
                showTargetDialog = false
            }
        )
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
private fun TargetEndBalanceCard(
    targetEndBalance: Long,
    projectedDelta: Long?,
    onEdit: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val hasTarget = targetEndBalance > 0L
    val onTrack = projectedDelta == null || projectedDelta >= 0L
    val pillColor = if (onTrack) colors.primaryContainer else colors.errorContainer
    val pillContent = if (onTrack) colors.onPrimaryContainer else colors.onErrorContainer
    val pillText = when {
        !hasTarget -> "Belum diatur"
        projectedDelta == null -> "Menunggu data"
        onTrack -> "Di jalur"
        else -> "Di bawah target"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.25f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Target Sisa Saat Gajian",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface
                )
                Surface(shape = RoundedCornerShape(999.dp), color = pillColor) {
                    Text(
                        text = pillText,
                        style = MaterialTheme.typography.labelMedium,
                        color = pillContent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            Text(
                text = CurrencyFormatter.formatRupiah(targetEndBalance),
                style = MaterialTheme.typography.headlineSmall,
                color = colors.onSurface
            )
            if (hasTarget && projectedDelta != null) {
                Text(
                    text = targetStatusText(projectedDelta),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            }
            OutlinedButton(onClick = onEdit, modifier = Modifier.fillMaxWidth()) {
                Text("Ubah Target")
            }
        }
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
