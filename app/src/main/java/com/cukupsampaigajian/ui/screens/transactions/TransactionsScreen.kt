package com.cukupsampaigajian.ui.screens.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.cukupsampaigajian.R
import com.cukupsampaigajian.budget.CategoryRepository
import com.cukupsampaigajian.data.repository.AuthProfileRepository
import com.cukupsampaigajian.data.repository.TransactionRepository
import com.cukupsampaigajian.ui.components.ScreenState
import com.cukupsampaigajian.ui.components.ScreenStateHost
import com.cukupsampaigajian.ui.model.Transaction
import com.cukupsampaigajian.utils.CurrencyFormatter
import com.cukupsampaigajian.utils.DateUtils

@Composable
fun TransactionsScreen(
    transactions: TransactionRepository,
    auth: AuthProfileRepository,
    categories: CategoryRepository,
    modifier: Modifier = Modifier
) {
    val profile by auth.profile.collectAsState()
    val (start, end) = remember(profile.paydayDay) { DateUtils.currentCycleRange(profile.paydayDay) }
    val flow = remember(start, end) { transactions.observeByCycle(start, end.minusDays(1)) }
    val loaded by flow.collectAsState(initial = null)
    val categoryList by categories.observeCategories().collectAsState(initial = categories.getCategories())
    var filter by rememberSaveable { mutableStateOf<String?>(null) }

    val all = loaded
    val shown = all.orEmpty().filter { filter == null || it.categoryId == filter }
    val state = when {
        all == null -> ScreenState.Loading
        shown.isEmpty() -> ScreenState.Empty
        else -> ScreenState.Content
    }
    val names = categoryList.associate { it.id to it.name }

    Column(modifier.fillMaxSize()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = filter == null,
                    onClick = { filter = null },
                    label = { Text(stringResource(R.string.transactions_filter_all)) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
            items(categoryList, key = { it.id }) { category ->
                FilterChip(
                    selected = filter == category.id,
                    onClick = { filter = category.id },
                    label = { Text(category.name) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        ScreenStateHost(
            state = state,
            emptyTitle = stringResource(R.string.transactions_empty_title),
            emptyBody = stringResource(R.string.transactions_empty_body),
            onRetry = {}
        ) {
            val byDay = shown.sortedByDescending { it.updatedAtEpochMs }.groupBy { it.occurredOn }.toSortedMap(compareByDescending { it })
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                byDay.forEach { (day, rows) ->
                    item(key = day.toString()) {
                        Text(
                            text = DateUtils.formatDayDate(day),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    items(rows, key = { it.id }) { TransactionRow(it, names[it.categoryId] ?: it.categoryId) }
                }
            }
        }
    }
}

@Composable
private fun TransactionRow(transaction: Transaction, categoryName: String) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = transaction.merchant.ifBlank { categoryName },
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                text = "$categoryName · ${transaction.source.label}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = CurrencyFormatter.formatRupiah(transaction.amount).replace(' ', '\u00A0'),
            style = MaterialTheme.typography.titleMedium
        )
    }
}
