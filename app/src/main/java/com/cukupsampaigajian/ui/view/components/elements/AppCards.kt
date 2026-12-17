package com.cukupsampaigajian.ui.view.components.elements

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
    val statusBg = if (onTrack) Color(0xFFDCFCE7) else Color(0xFFFEE2E2)
    val statusFg = if (onTrack) Color(0xFF14532D) else Color(0xFF7F1D1D)
    val barColor = if (onTrack) Color(0xFF16A34A) else colors.error
    val statusLabel = when {
        onTrack && targetEndBalance > 0L -> "Target sisa tercapai"
        onTrack -> "Aman sampai gajian"
        else -> "Perlu hemat"
    }
    val today = DateUtils.todayJakarta()
    val daysToPayday = ChronoUnit.DAYS.between(today, forecast.paydayDate).coerceAtLeast(1L)
    val coveredDays = ChronoUnit.DAYS.between(today, forecast.runOutDate).coerceIn(0L, daysToPayday)
    val coverage = coveredDays.toFloat() / daysToPayday.toFloat()

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Status uang bulanan",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = statusBg
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (onTrack) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = statusFg,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = statusFg
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (onTrack && projectedDelta >= 0L) {
                        "Proyeksi sisa ${CurrencyFormatter.formatRupiah(projectedDelta + targetEndBalance).replace(' ', '\u00A0')}"
                    } else {
                        "Habis ${DateUtils.formatShortDate(forecast.runOutDate)}"
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.onSurface
                )
                val subtitle = if (onTrack) {
                    "Saat gajian ${DateUtils.formatShortDate(forecast.paydayDate)} • Pengeluaran aman"
                } else {
                    "Gajian ${DateUtils.formatShortDate(forecast.paydayDate)} • Kurang ${CurrencyFormatter.formatRupiah(forecast.gapToPayday)}"
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
                if (forecast.lowConfidence) {
                    Text(
                        text = "Perkiraan masih belajar (< 7 hari)",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.primary
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LinearProgressIndicator(
                    progress = { coverage },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .semantics { contentDescription = "Uang cukup $coveredDays dari $daysToPayday hari sampai gajian" },
                    color = barColor,
                    trackColor = colors.surfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Hari ini (${DateUtils.formatShortDate(today)})",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant
                    )
                    Text(
                        text = "Gajian (${DateUtils.formatShortDate(forecast.paydayDate)})",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant
                    )
                }
            }

            if (onEditTarget != null) {
                HorizontalDivider(color = colors.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Target sisa saat gajian: ${CurrencyFormatter.formatRupiah(targetEndBalance)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant
                        )
                        if (targetEndBalance > 0L) {
                            Text(
                                text = targetStatusText(projectedDelta),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (projectedDelta >= 0L) colors.primary else colors.error
                            )
                        }
                    }
                    Surface(
                        onClick = onEditTarget,
                        shape = RoundedCornerShape(10.dp),
                        color = colors.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = null,
                                tint = colors.onPrimaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Ubah",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onPrimaryContainer
                            )
                        }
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
        title = { Text("Target sisa saat gajian") },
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
    TransactionSource.NOTIFICATION -> "Notifikasi"
    TransactionSource.TELEGRAM -> "Telegram"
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
    val colors = MaterialTheme.colorScheme
    val isEmergency = goal.kind == com.cukupsampaigajian.enum.SavingsKind.EMERGENCY
    val badgeBg = if (isEmergency) Color(0xFFDCFCE7) else colors.primaryContainer
    val badgeFg = if (isEmergency) Color(0xFF14532D) else colors.onPrimaryContainer
    val barColor = if (isEmergency) Color(0xFF16A34A) else colors.primary
    val pct = (goal.progress * 100f).toInt().coerceIn(0, 100)

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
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
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(badgeBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isEmergency) Icons.Rounded.Shield else Icons.Rounded.Savings,
                            contentDescription = null,
                            tint = badgeFg,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = goal.kind.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface
                        )
                        Text(
                            text = if (isEmergency) "Cadangan biaya kost & makan" else "Target tabungan bulanan",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = badgeBg
                ) {
                    Text(
                        text = "$pct%",
                        style = MaterialTheme.typography.labelMedium,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LinearProgressIndicator(
                    progress = { goal.progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = barColor,
                    trackColor = colors.surfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = CurrencyFormatter.formatRupiah(goal.savedAmount).replace(' ', '\u00A0'),
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.onSurface
                    )
                    Text(
                        text = "Target: ${CurrencyFormatter.formatRupiah(goal.targetAmount)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (goal.remainingAmount > 0L) {
                        "Kurang ${CurrencyFormatter.formatRupiah(goal.remainingAmount)} lagi"
                    } else {
                        "Target tercapai"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = { onQuickDeposit(50_000L) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(text = "Tambah setoran")
                }
            }
        }
    }
}
