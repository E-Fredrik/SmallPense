package com.cukupsampaigajian.ui.route

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.cukupsampaigajian.data.service.EmptyDayReminderScheduler
import com.cukupsampaigajian.utils.DateUtils
import java.time.LocalDate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cukupsampaigajian.data.container.AppContainer
import com.cukupsampaigajian.enum.AppTab
import com.cukupsampaigajian.ui.view.pages.home.HomePage
import com.cukupsampaigajian.ui.view.pages.onboarding.OnboardingPage
import com.cukupsampaigajian.ui.view.pages.plan.AiSuggestionsPage
import com.cukupsampaigajian.ui.view.pages.plan.PlanPage
import com.cukupsampaigajian.ui.view.pages.savings.SavingsPage
import com.cukupsampaigajian.ui.view.pages.settings.SettingsPage
import com.cukupsampaigajian.ui.view.pages.transactions.AddTransactionDialog
import com.cukupsampaigajian.ui.view.pages.transactions.TransactionsPage
import com.cukupsampaigajian.ui.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppRouter(container: AppContainer) {
    val vm: MainViewModel = viewModel(factory = MainViewModel.Factory(container))
    val state by vm.uiState.collectAsState()

    if (!state.isOnboardingComplete) {
        OnboardingPage(
            state = state,
            onSignIn = vm::signIn,
            onSignUp = vm::signUp,
            onClearAuthError = vm::clearAuthError,
            onComplete = { payday, income, daily, target ->
                vm.completeOnboarding(payday, income, daily, target)
            }
        )
        return
    }

    val context = LocalContext.current
    var currentTab by remember { mutableStateOf(AppTab.HOME) }
    var showSettings by remember { mutableStateOf(false) }
    var showAiSuggestions by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var addDialogDate by remember { mutableStateOf<LocalDate?>(null) }

    if (showSettings) {
        SettingsPage(
            state = state,
            onToggleCapture = vm::toggleNotificationCapture,
            onConnectTelegram = vm::generateTelegramCode,
            onRefreshTelegram = vm::refreshTelegramStatus,
            onSelectReminderChannel = vm::setReminderChannel,
            onSelectReminderInterval = { hours ->
                vm.setReminderIntervalHours(hours)
                EmptyDayReminderScheduler.schedule(context, hours)
            },
            onOpenAuth = vm::openAuthFlow,
            onSignOut = vm::signOut,
            onBack = { showSettings = false }
        )
        return
    }

    if (showAiSuggestions) {
        AiSuggestionsPage(
            state = state,
            onRequestNewAdvice = vm::loadSuggestions,
            onBack = { showAiSuggestions = false }
        )
        return
    }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            text = when (currentTab) {
                                AppTab.HOME -> "SmallPense"
                                AppTab.TRANSACTIONS -> "Transaksi"
                                AppTab.PLAN -> "Rencana Hemat"
                                AppTab.SAVINGS -> "Tabungan"
                            },
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    },
                    actions = {
                        IconButton(onClick = { showSettings = true }) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Pengaturan",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp
            ) {
                AppTab.entries.forEach { tab ->
                    val icon = when (tab) {
                        AppTab.HOME -> Icons.Rounded.Home
                        AppTab.TRANSACTIONS -> Icons.AutoMirrored.Rounded.ReceiptLong
                        AppTab.PLAN -> Icons.Rounded.AutoGraph
                        AppTab.SAVINGS -> Icons.Rounded.AccountBalanceWallet
                    }
                    NavigationBarItem(
                        selected = currentTab == tab,
                        onClick = { currentTab = tab },
                        icon = { Icon(icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }
        },
        floatingActionButton = {
            if (currentTab == AppTab.HOME || currentTab == AppTab.TRANSACTIONS) {
                FloatingActionButton(
                    onClick = { showAddDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Tambah transaksi")
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            when (currentTab) {
                AppTab.HOME -> HomePage(
                    state = state,
                    onOpenSettings = { showSettings = true },
                    onSeeAllTransactions = { currentTab = AppTab.TRANSACTIONS },
                    onDeleteTransaction = vm::deleteTransaction,
                    onUpdateTargetEndBalance = vm::updateTargetEndBalance
                )
                AppTab.TRANSACTIONS -> TransactionsPage(
                    state = state,
                    onDeleteTransaction = vm::deleteTransaction,
                    onUndoDelete = vm::undoDelete
                )
                AppTab.PLAN -> PlanPage(
                    state = state,
                    onRejectCut = vm::rejectCut,
                    onSetManualLimit = vm::setManualLimit,
                    onResetRejected = vm::resetRejectedCuts,
                    onLoadSuggestions = {
                        showAiSuggestions = true
                        if (state.suggestions.isEmpty() && !state.isLoadingSuggestions) {
                            vm.loadSuggestions()
                        }
                    },
                    onSeeTransactions = { currentTab = AppTab.TRANSACTIONS }
                )
                AppTab.SAVINGS -> SavingsPage(
                    state = state,
                    onAddDeposit = vm::addSavingsDeposit,
                    onUpdateTargetEndBalance = vm::updateTargetEndBalance
                )
            }
        }
    }

    if (showAddDialog) {
        AddTransactionDialog(
            categories = state.categories,
            onDismiss = {
                showAddDialog = false
                addDialogDate = null
            },
            onSave = { amount, categoryId, merchant ->
                vm.addTransaction(
                    amount = amount,
                    categoryId = categoryId,
                    merchant = merchant,
                    occurredOn = addDialogDate ?: DateUtils.todayJakarta()
                )
                addDialogDate = null
            }
        )
    }

    state.pendingEmptyDayDate?.let { emptyDate ->
        AlertDialog(
            onDismissRequest = vm::dismissEmptyDayPrompt,
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(text = "Apakah kemarin kamu tidak membeli apa-apa?")
            },
            text = {
                Text(
                    text = "Belum ada transaksi tercatat pada ${DateUtils.formatShortDate(emptyDate)}. Jika belum dikonfirmasi dalam 24 jam, sistem akan mengisi sementara dengan rata-rata 3 hari terakhir."
                )
            },
            confirmButton = {
                Button(onClick = { vm.confirmZeroSpendDay(emptyDate) }) {
                    Text(text = "Ya (Rp 0)")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        vm.dismissEmptyDayPrompt()
                        addDialogDate = emptyDate
                        showAddDialog = true
                    }
                ) {
                    Text(text = "Tidak, Catat")
                }
            }
        )
    }
}
