package com.cukupsampaigajian.ui.view.pages.savings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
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
    val pillColor = if (onTrack) Color(0xFFDCFCE7) else Color(0xFFFEE2E2)
    val pillContent = if (onTrack) Color(0xFF14532D) else Color(0xFF7F1D1D)
    val pillText = when {
        !hasTarget -> "Belum diatur"
        projectedDelta == null -> "Menunggu data"
        onTrack -> "Sesuai target"
        else -> "Di bawah target"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colors.primaryContainer),
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surface),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Flag,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Target sisa saat gajian",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.onPrimaryContainer
                        )
                        Text(
                            text = CurrencyFormatter.formatRupiah(targetEndBalance).replace(' ', '\u00A0'),
                            style = MaterialTheme.typography.headlineSmall,
                            color = colors.onPrimaryContainer
                        )
                    }
                }
                Surface(shape = RoundedCornerShape(999.dp), color = pillColor) {
                    Text(
                        text = pillText,
                        style = MaterialTheme.typography.labelMedium,
                        color = pillContent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (hasTarget && projectedDelta != null) {
                        targetStatusText(projectedDelta)
                    } else {
                        "Atur target saldo sisa akhir bulan"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onPrimaryContainer,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    onClick = onEdit,
                    shape = RoundedCornerShape(12.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.outlineVariant)
                ) {
                    Text(
                        text = "Ubah target",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.primary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                }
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
                    label = { Text("Nominal setoran (Rp)") },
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
                Text("Setor sekarang")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
