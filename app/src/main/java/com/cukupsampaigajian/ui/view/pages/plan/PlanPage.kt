package com.cukupsampaigajian.ui.view.pages.plan

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import com.cukupsampaigajian.ui.theme.AmountTextStyle
import com.cukupsampaigajian.ui.uistates.MainUiState
import com.cukupsampaigajian.ui.view.components.elements.SuggestionCard
import com.cukupsampaigajian.utils.CurrencyFormatter
import com.cukupsampaigajian.utils.DateUtils
import java.time.temporal.ChronoUnit
import kotlin.math.roundToLong

@Composable
fun PlanPage(
    state: MainUiState,
    onRejectCut: (String) -> Unit,
    onSetManualLimit: (String, Long) -> Unit,
    onResetRejected: () -> Unit,
    onLoadSuggestions: () -> Unit,
    onSeeTransactions: () -> Unit
) {
    val plan = state.cutPlan
    val forecast = state.forecast
    val displayedCuts = plan?.adjustable.orEmpty().filter { it.categoryId !in plan?.rejectedCategoryIds.orEmpty() }
    val customTargets = remember(plan?.adjustable) { mutableStateMapOf<String, Long>() }
    var recalculatingMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(recalculatingMessage) {
        if (recalculatingMessage != null) {
            delay(350L)
            recalculatingMessage = null
        }
    }

    val daysLeft = if (forecast != null) {
        ChronoUnit.DAYS.between(DateUtils.todayJakarta(), forecast.paydayDate).coerceAtLeast(1L)
    } else {
        1L
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Rencana hemat",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (!plan?.rejectedCategoryIds.isNullOrEmpty() || customTargets.isNotEmpty() || plan?.cuts?.any { it.isManual } == true) {
                    TextButton(
                        onClick = {
                            recalculatingMessage = "Mengembalikan semua kategori…"
                            customTargets.clear()
                            onResetRejected()
                        }
                    ) {
                        Text(text = "Reset")
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Saran penghematan harian",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "Atur batas belanja harian dengan slider di bawah, atau tekan Biarkan untuk tidak memotong kategori tertentu.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )
                }
            }
        }

        if (plan == null || displayedCuts.isEmpty() || (forecast?.isOnTrack == true && plan.cuts.isEmpty())) {
            item {
                val safeDaily = ((forecast?.remainingBudget ?: 0L).coerceAtLeast(0L) / daysLeft)
                val surplusDaily = (safeDaily - (forecast?.dailyBurnRate ?: 0L)).coerceAtLeast(0L)

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "Pengeluaran aman hari ini",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Text(
                            text = if (forecast?.isOnTrack == true) {
                                "Belum perlu kurangi pengeluaran"
                            } else {
                                "Belum ada kategori yang bisa dipotong"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (forecast != null && forecast.isOnTrack) {
                                "Belanja harianmu masih di bawah batas aman ${CurrencyFormatter.formatRupiah(safeDaily)}/hari. Uangmu diprediksi cukup sampai gajian ${DateUtils.formatShortDate(forecast.paydayDate)}."
                            } else {
                                "Semua kategori sudah dibiarkan atau berada di batas minimum. Tekan Reset untuk melihat saran lagi."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onLoadSuggestions,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text(text = "Minta saran AI")
                        }
                        OutlinedButton(
                            onClick = onSeeTransactions,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text(text = "Lihat transaksi")
                        }
                        if (surplusDaily > 0L) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Karena anggaran harianmu masih surplus ${CurrencyFormatter.formatRupiah(surplusDaily)}, kamu bisa sisihkan langsung ke Dana Darurat malam ini.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }
            }
        } else {
            val totalGap = (forecast?.gapToPayday ?: 0L).coerceAtLeast(0L)
            val totalPlannedSaving = displayedCuts.sumOf { cut ->
                val target = customTargets[cut.categoryId] ?: cut.suggestedDailyLimit
                ((cut.currentDailySpend - target).coerceAtLeast(0L)) * daysLeft
            }
            val remainingGap = (totalGap - totalPlannedSaving).coerceAtLeast(0L)

            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (remainingGap == 0L) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.errorContainer
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (remainingGap == 0L) {
                            "Rencana ini menghemat ${CurrencyFormatter.formatRupiah(totalPlannedSaving)} — cukup untuk menutup defisit sampai gajian!"
                        } else {
                            "Rencana ini menghemat ${CurrencyFormatter.formatRupiah(totalPlannedSaving)}. Masih kurang ${CurrencyFormatter.formatRupiah(remainingGap)} lagi — geser slider ke kiri untuk hemat lebih banyak."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (remainingGap == 0L) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onErrorContainer
                        },
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }

            itemsIndexed(displayedCuts, key = { _, cut -> cut.categoryId }) { index, cut ->
                val currentLimit = customTargets[cut.categoryId] ?: cut.suggestedDailyLimit
                val dailySaving = (cut.currentDailySpend - currentLimit).coerceAtLeast(0L)
                val minBound = 0L
                val maxBound = cut.currentDailySpend.coerceAtLeast(1000L)

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                            Column {
                                Text(
                                    text = cut.categoryName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (dailySaving > 0L) {
                                        "Potensi hemat ${CurrencyFormatter.formatRupiah(dailySaving)} / hari"
                                    } else {
                                        "Tidak perlu dipotong"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (dailySaving > 0L) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (dailySaving > 0L) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                }
                            ) {
                                Text(
                                    text = if (dailySaving > 0L) "Prioritas ${index + 1}" else "Aman",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (dailySaving > 0L) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Belanja saat ini",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${CurrencyFormatter.formatRupiah(cut.currentDailySpend)}/hari",
                                    style = AmountTextStyle,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "→",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "Batas harian baru",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${CurrencyFormatter.formatRupiah(currentLimit)}/hari",
                                    style = AmountTextStyle,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        Slider(
                            value = currentLimit.coerceIn(minBound, maxBound).toFloat(),
                            onValueChange = { raw ->
                                val rounded = ((raw / 1000f).roundToLong() * 1000L).coerceIn(minBound, maxBound)
                                customTargets[cut.categoryId] = rounded
                            },
                            onValueChangeFinished = {
                                val chosen = customTargets[cut.categoryId] ?: cut.suggestedDailyLimit
                                onSetManualLimit(cut.categoryId, chosen)
                            },
                            valueRange = minBound.toFloat()..maxBound.toFloat(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics {
                                    contentDescription = "Batas harian ${cut.categoryName}"
                                    stateDescription = "${CurrencyFormatter.formatRupiah(currentLimit)} per hari"
                                }
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    recalculatingMessage = "Membiarkan ${cut.categoryName} dan menghitung ulang…"
                                    customTargets.remove(cut.categoryId)
                                    onRejectCut(cut.categoryId)
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(text = "Biarkan (Jangan Potong)")
                            }
                            IconButton(
                                onClick = {
                                    recalculatingMessage = "Menurunkan ${cut.categoryName} ke Rp 0..."
                                    customTargets[cut.categoryId] = 0L
                                    onSetManualLimit(cut.categoryId, 0L)
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Hentikan pengeluaran ${cut.categoryName} (Rp 0)",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }

            item {
                Button(
                    onClick = onLoadSuggestions,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text(text = "Minta saran AI")
                }
            }
        }

        if (state.isLoadingSuggestions) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp
                        )
                        Column {
                            Text(
                                text = "Menganalisis pengeluaranmu…",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Menyiapkan saran hemat dari Asisten AI",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        if (state.suggestions.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Saran AI · Asisten Hemat",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            items(state.suggestions, key = { it.id }) { suggestion ->
                SuggestionCard(suggestion = suggestion)
            }
        }
    }

    recalculatingMessage?.let { message ->
        AlertDialog(
            onDismissRequest = {},
            containerColor = MaterialTheme.colorScheme.surface,
            confirmButton = {},
            text = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.5.dp
                    )
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        )
    }
}
