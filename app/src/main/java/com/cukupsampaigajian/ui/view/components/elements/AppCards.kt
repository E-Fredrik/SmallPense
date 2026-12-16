package com.cukupsampaigajian.ui.view.components.elements

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.cukupsampaigajian.enum.TransactionSource
import java.time.temporal.ChronoUnit
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cukupsampaigajian.ui.model.CutItem
import com.cukupsampaigajian.ui.model.ForecastResult
import com.cukupsampaigajian.ui.model.SavingsGoal
import com.cukupsampaigajian.ui.model.Suggestion
import com.cukupsampaigajian.ui.model.Transaction
import com.cukupsampaigajian.ui.theme.AmountTextStyle
import com.cukupsampaigajian.utils.CurrencyFormatter
import com.cukupsampaigajian.utils.DateUtils

@Composable
fun RunOutCard(
    forecast: ForecastResult,
    modifier: Modifier = Modifier,
    targetEndBalance: Long = 0L,
    projectedDelta: Long = 0L,
    onEditTarget: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val onTrack = forecast.isOnTrack
    val containerColor = if (onTrack) colors.primaryContainer else colors.errorContainer
    val contentColor = if (onTrack) colors.onPrimaryContainer else colors.onErrorContainer
    val accentColor = if (onTrack) colors.primary else colors.error
    val daysToPayday = ChronoUnit.DAYS.between(DateUtils.todayJakarta(), forecast.paydayDate).coerceAtLeast(1L)
    val coveredDays = ChronoUnit.DAYS.between(DateUtils.todayJakarta(), forecast.runOutDate).coerceIn(0L, daysToPayday)
    val coverage = coveredDays.toFloat() / daysToPayday.toFloat()

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Uang cukup sampai",
                style = MaterialTheme.typography.bodyMedium,
                color = contentColor
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = DateUtils.formatShortDate(forecast.runOutDate),
                style = MaterialTheme.typography.displayLarge,
                color = contentColor
            )
            Spacer(modifier = Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { coverage },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .semantics { contentDescription = "Uang cukup $coveredDays dari $daysToPayday hari sampai gajian" },
                color = accentColor,
                trackColor = colors.surface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Hari ini",
                    style = MaterialTheme.typography.labelMedium,
                    color = contentColor
                )
                Text(
                    text = "Gajian ${DateUtils.formatShortDate(forecast.paydayDate)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = contentColor
                )
            }
            if (forecast.lowConfidence) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Perkiraan masih belajar",
                    style = MaterialTheme.typography.bodyMedium,
                    color = contentColor
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            val summary = if (onTrack) {
                "Pengeluaranmu masih aman sampai gajian."
            } else {
                "Perlu hemat ${CurrencyFormatter.formatRupiah(forecast.gapToPayday)} agar cukup sampai gajian."
            }
            Text(
                text = summary,
                style = MaterialTheme.typography.bodyLarge,
                color = contentColor
            )
            if (onEditTarget != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Target sisa saat gajian: ${CurrencyFormatter.formatRupiah(targetEndBalance)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = contentColor
                        )
                        if (targetEndBalance > 0L) {
                            Text(
                                text = targetStatusText(projectedDelta),
                                style = MaterialTheme.typography.labelMedium,
                                color = contentColor
                            )
                        }
                    }
                    TextButton(onClick = onEditTarget) {
                        Text(text = "Ubah", color = accentColor)
                    }
                }
            }
        }
    }
}

fun targetStatusText(projectedDelta: Long): String = if (projectedDelta >= 0L) {
    "Perkiraan surplus ${CurrencyFormatter.formatRupiah(projectedDelta)} dari target"
} else {
    "Perkiraan kurang ${CurrencyFormatter.formatRupiah(-projectedDelta)} dari target"
}

@Composable
fun TargetEndBalanceDialog(
    currentTarget: Long,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    var amountText by remember { mutableStateOf(if (currentTarget > 0L) currentTarget.toString() else "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = { Text("Target Sisa Saat Gajian") },
        text = {
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it.filter(Char::isDigit) },
                label = { Text("Target sisa (Rp)") },
                supportingText = { Text("Isi 0 jika hanya ingin uang cukup sampai gajian") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(onClick = { onConfirm(amountText.toLongOrNull() ?: 0L) }) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

private fun categoryIcon(categoryId: String): ImageVector = when (categoryId) {
    "makan" -> Icons.Rounded.Restaurant
    "jajan" -> Icons.Rounded.LocalCafe
    "transport" -> Icons.Rounded.DirectionsBus
    "hiburan" -> Icons.Rounded.SportsEsports
    "belanja" -> Icons.Rounded.ShoppingBag
    "kost" -> Icons.Rounded.Home
    "kuliah" -> Icons.Rounded.School
    else -> Icons.Rounded.MoreHoriz
}

private fun sourceBadge(source: TransactionSource): String = when (source) {
    TransactionSource.MANUAL -> "Manual"
    TransactionSource.NOTIFICATION -> "Notif"
    TransactionSource.TELEGRAM -> "TG"
}

@Composable
fun TransactionRow(
    transaction: Transaction,
    categoryName: String,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = categoryIcon(transaction.categoryId),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = transaction.merchant,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "$categoryName · ${DateUtils.formatDayDate(transaction.occurredOn)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = sourceBadge(transaction.source),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = CurrencyFormatter.formatRupiah(transaction.amount),
                    style = AmountTextStyle,
                    color = MaterialTheme.colorScheme.onSurface
                )
                TextButton(
                    onClick = onDelete,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(text = "Hapus", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
fun CutCard(
    cut: CutItem,
    onReject: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = cut.categoryName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedButton(
                    onClick = onReject,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(text = "Tolak")
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Saat ini ${CurrencyFormatter.formatRupiah(cut.currentDailySpend)}/hari → batas ${CurrencyFormatter.formatRupiah(cut.suggestedDailyLimit)}/hari",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Batas minimum: ${CurrencyFormatter.formatRupiah(cut.floorPerDay)}/hari",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = cut.reason,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
fun SuggestionCard(
    suggestion: Suggestion,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = "Saran AI · ${suggestion.categoryName}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = suggestion.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = suggestion.tip,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun SavingsGoalCard(
    goal: SavingsGoal,
    onQuickDeposit: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = goal.kind.label,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "${CurrencyFormatter.formatRupiah(goal.savedAmount)} / ${CurrencyFormatter.formatRupiah(goal.targetAmount)}",
                style = AmountTextStyle,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { goal.progress },
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.secondary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Sisa ${CurrencyFormatter.formatRupiah(goal.remainingAmount)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = { onQuickDeposit(50_000L) },
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(text = "+ Tambah Rp 50.000")
            }
        }
    }
}
