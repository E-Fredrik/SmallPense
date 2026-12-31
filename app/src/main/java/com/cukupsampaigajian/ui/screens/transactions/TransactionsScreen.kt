package com.cukupsampaigajian.ui.screens.transactions

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.cukupsampaigajian.R
import com.cukupsampaigajian.ui.components.ScreenState
import com.cukupsampaigajian.ui.components.ScreenStateHost

@Composable
fun TransactionsScreen(modifier: Modifier = Modifier, state: ScreenState = ScreenState.Empty) {
    ScreenStateHost(
        state = state,
        emptyTitle = stringResource(R.string.transactions_empty_title),
        emptyBody = stringResource(R.string.transactions_empty_body),
        onRetry = {},
        modifier = modifier
    )
}
