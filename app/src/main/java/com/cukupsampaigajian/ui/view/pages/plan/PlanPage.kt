package com.cukupsampaigajian.ui.view.pages.plan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cukupsampaigajian.ui.uistates.MainUiState
import com.cukupsampaigajian.ui.view.components.elements.CutCard
import com.cukupsampaigajian.ui.view.components.elements.SuggestionCard
import com.cukupsampaigajian.utils.CurrencyFormatter

@Composable
fun PlanPage(
    state: MainUiState,
    onRejectCut: (String) -> Unit,
    onResetRejected: () -> Unit,
    onLoadSuggestions: () -> Unit
) {
    val plan = state.cutPlan

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Rencana Hemat",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (!plan?.rejectedCategoryIds.isNullOrEmpty()) {
                    TextButton(onClick = onResetRejected) {
                        Text(text = "Reset penolakan")
                    }
                }
            }
        }

        if (plan == null || plan.cuts.isEmpty()) {
            item {
                Text(
                    text = if (state.forecast?.isOnTrack == true) {
                        "Tidak ada pengeluaran yang perlu dipotong saat ini. Pertahankan ritme belanjamu!"
                    } else {
                        "Belum ada kategori variabel yang bisa dipotong tanpa melewati batas minimum."
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            if (plan.shortfall > 0L) {
                item {
                    Text(
                        text = "Potongan maksimal masih menyisakan kekurangan ${CurrencyFormatter.formatRupiah(plan.shortfall)} sebelum gajian.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            items(plan.cuts, key = { it.categoryId }) { cut ->
                CutCard(
                    cut = cut,
                    onReject = { onRejectCut(cut.categoryId) }
                )
            }
            item {
                Button(
                    onClick = onLoadSuggestions,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(text = "Minta Saran AI")
                }
            }
        }

        if (state.isLoadingSuggestions) {
            item {
                CircularProgressIndicator()
            }
        }

        if (state.suggestions.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Saran Penghematan",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            items(state.suggestions, key = { it.id }) { suggestion ->
                SuggestionCard(suggestion = suggestion)
            }
        }
    }
}
