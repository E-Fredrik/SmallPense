package com.cukupsampaigajian.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cukupsampaigajian.data.container.AppContainer
import com.cukupsampaigajian.enum.ReminderChannel
import com.cukupsampaigajian.enum.SavingsKind
import com.cukupsampaigajian.enum.TransactionSource
import com.cukupsampaigajian.ui.model.ForecastResult
import com.cukupsampaigajian.ui.model.SavingsGoal
import com.cukupsampaigajian.ui.model.Transaction
import com.cukupsampaigajian.ui.uistates.MainUiState
import com.cukupsampaigajian.utils.DateUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

class MainViewModel(
    private val container: AppContainer
) : ViewModel() {

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val rejectedCategories = MutableStateFlow<Set<String>>(emptySet())
    private val manualLimits = MutableStateFlow<Map<String, Long>>(emptyMap())
    private var lastUploadedForecast: ForecastResult? = null

    init {
        viewModelScope.launch {
            container.categoryRepository.ensureDefaults()
            container.savingsRepository.ensureDefaults()
            container.telegramLinkRepository.refreshStatus()
        }

        viewModelScope.launch {
            container.authProfileRepository.profile
                .map { it.userId }
                .distinctUntilChanged()
                .collectLatest { userId ->
                    if (userId == "local-user") {
                        container.telegramLinkRepository.clear()
                    } else {
                        container.telegramLinkRepository.refreshStatus()
                        while (true) {
                            container.transactionRepository.syncPending()
                            container.transactionRepository.pullRemote()
                            delay(REMOTE_SYNC_INTERVAL_MS)
                        }
                    }
                }
        }
        viewModelScope.launch {
            combine(
                container.authProfileRepository.profile,
                container.authProfileRepository.isOnboardingComplete,
                container.categoryRepository.observeAll(),
                container.transactionRepository.observeAll(),
                container.savingsRepository.observeGoals(),
                rejectedCategories,
                container.localPreferences.captureEnabled,
                container.telegramLinkRepository.status,
                manualLimits,
                container.localPreferences.confirmedZeroDates,
                container.localPreferences.reminderIntervalHours
            ) { values ->
                @Suppress("UNCHECKED_CAST")
                val profile = values[0] as com.cukupsampaigajian.ui.model.UserProfile
                val onboardingDone = values[1] as Boolean
                @Suppress("UNCHECKED_CAST")
                val categories = values[2] as List<com.cukupsampaigajian.ui.model.Category>
                @Suppress("UNCHECKED_CAST")
                val transactions = values[3] as List<Transaction>
                @Suppress("UNCHECKED_CAST")
                val goals = values[4] as List<SavingsGoal>
                @Suppress("UNCHECKED_CAST")
                val rejected = values[5] as Set<String>
                val captureEnabled = values[6] as Boolean
                val telegramStatus = values[7] as com.cukupsampaigajian.ui.model.TelegramLinkStatus
                @Suppress("UNCHECKED_CAST")
                val manual = values[8] as Map<String, Long>
                @Suppress("UNCHECKED_CAST")
                val confirmedZeroRaw = values[9] as Set<String>
                val reminderIntervalHours = values[10] as Int

                val confirmedZeroDates = confirmedZeroRaw.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.toSet()
                val today = DateUtils.todayJakarta()
                val yesterday = today.minusDays(1)
                val cycle = container.authProfileRepository.currentPayCycle()
                val plannedSavings = (goals
                    .firstOrNull { it.kind == SavingsKind.TARGET }
                    ?.remainingAmount
                    ?: 0L) + profile.targetEndBalance

                val forecast = container.forecaster.forecast(
                    cycle = cycle,
                    transactions = transactions,
                    categories = categories,
                    plannedSavings = plannedSavings,
                    today = today,
                    confirmedZeroDates = confirmedZeroDates
                )
                val cutPlan = container.cutPlanner.plan(
                    forecast = forecast,
                    categories = categories,
                    transactions = transactions,
                    cycleStart = cycle.startDate,
                    rejectedCategoryIds = rejected,
                    today = today,
                    manualDailyLimits = manual
                )
                val hasYesterdayTx = transactions.any { !it.deleted && it.occurredOn == yesterday }
                val pendingEmptyDay = if (
                    onboardingDone &&
                    !yesterday.isBefore(cycle.startDate) &&
                    !hasYesterdayTx &&
                    yesterday !in confirmedZeroDates &&
                    container.localPreferences.dismissedEmptyDayPromptDate != today.toString()
                ) {
                    yesterday
                } else {
                    null
                }

                _uiState.value.copy(
                    isLoading = false,
                    isOnboardingComplete = onboardingDone,
                    isSignedIn = profile.userId != "local-user",
                    userEmail = container.authProfileRepository.userEmail.value,
                    profile = profile,
                    categories = categories,
                    transactions = transactions,
                    forecast = forecast,
                    cutPlan = cutPlan,
                    savingsGoals = goals,
                    telegramStatus = telegramStatus,
                    captureEnabled = captureEnabled,
                    reminderIntervalHours = reminderIntervalHours,
                    pendingEmptyDayDate = pendingEmptyDay,
                    errorMessage = null
                )
            }.collect { newState ->
                _uiState.value = newState
                newState.forecast?.let { forecast ->
                    if (forecast != lastUploadedForecast) {
                        lastUploadedForecast = forecast
                        viewModelScope.launch {
                            container.transactionRepository.uploadForecastSnapshot(forecast)
                        }
                    }
                }
            }
        }
    }

    fun signIn(email: String, password: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(authLoading = true, authError = null, authNotice = null) }
            val result = container.authProfileRepository.signInWithEmail(email, password)
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            authLoading = false,
                            authError = null,
                            authNotice = null,
                            pendingVerificationEmail = null,
                            isSignedIn = true
                        )
                    }
                    onSuccess()
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            authLoading = false,
                            authError = err.message ?: "Gagal masuk. Periksa email, kata sandi, atau verifikasi emailmu."
                        )
                    }
                }
            )
        }
    }

    fun signUp(email: String, password: String, onVerified: () -> Unit, onNeedsVerification: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(authLoading = true, authError = null, authNotice = null) }
            val result = container.authProfileRepository.signUpWithEmail(email, password)
            result.fold(
                onSuccess = { hasSession ->
                    if (hasSession) {
                        _uiState.update {
                            it.copy(
                                authLoading = false,
                                authError = null,
                                authNotice = null,
                                pendingVerificationEmail = null,
                                isSignedIn = true
                            )
                        }
                        onVerified()
                    } else {
                        _uiState.update {
                            it.copy(
                                authLoading = false,
                                authError = null,
                                pendingVerificationEmail = email.trim(),
                                authNotice = "Akun dibuat! Cek email ${email.trim()} untuk klik link verifikasi, lalu tekan Masuk."
                            )
                        }
                        onNeedsVerification()
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            authLoading = false,
                            authError = err.message ?: "Gagal mendaftar. Coba lagi."
                        )
                    }
                }
            )
        }
    }

    fun signOut() {
        viewModelScope.launch {
            container.authProfileRepository.signOut()
            _uiState.update {
                it.copy(
                    isSignedIn = false,
                    authError = null,
                    authNotice = null,
                    pendingVerificationEmail = null
                )
            }
        }
    }

    fun openAuthFlow() {
        container.authProfileRepository.openAuthFlow()
    }

    fun clearAuthError() {
        _uiState.update { it.copy(authError = null, authNotice = null) }
    }

    fun completeOnboarding(
        paydayDay: Int,
        monthlyIncome: Long,
        estimatedDailySpend: Long,
        targetEndBalance: Long = 0L
    ) {
        viewModelScope.launch {
            container.authProfileRepository.saveProfile(
                paydayDay = paydayDay,
                monthlyIncome = monthlyIncome,
                estimatedDailySpend = estimatedDailySpend,
                targetEndBalance = targetEndBalance
            )
        }
    }

    fun updateTargetEndBalance(targetEndBalance: Long) {
        viewModelScope.launch {
            container.authProfileRepository.updateTargetEndBalance(targetEndBalance)
        }
    }

    fun addTransaction(amount: Long, categoryId: String, merchant: String, occurredOn: LocalDate = DateUtils.todayJakarta()) {
        if (amount <= 0L) return
        viewModelScope.launch {
            container.transactionRepository.add(
                amount = amount,
                categoryId = categoryId,
                merchant = merchant.ifBlank { "Pengeluaran" },
                source = TransactionSource.MANUAL,
                occurredOn = occurredOn
            )
        }
    }

    fun updateTransaction(transaction: Transaction) {
        viewModelScope.launch {
            container.transactionRepository.update(transaction)
        }
    }

    fun deleteTransaction(id: String) {
        viewModelScope.launch {
            container.transactionRepository.softDelete(id)
            _uiState.update { it.copy(lastDeletedTransactionId = id) }
        }
    }

    fun undoDelete() {
        val id = _uiState.value.lastDeletedTransactionId ?: return
        viewModelScope.launch {
            container.transactionRepository.restore(id)
            _uiState.update { it.copy(lastDeletedTransactionId = null) }
        }
    }

    fun rejectCut(categoryId: String) {
        manualLimits.update { it - categoryId }
        rejectedCategories.update { it + categoryId }
    }

    fun setManualLimit(categoryId: String, dailyLimit: Long) {
        rejectedCategories.update { it - categoryId }
        manualLimits.update { it + (categoryId to dailyLimit) }
    }

    fun clearManualLimit(categoryId: String) {
        manualLimits.update { it - categoryId }
    }

    fun resetRejectedCuts() {
        rejectedCategories.value = emptySet()
        manualLimits.value = emptyMap()
    }

    fun confirmZeroSpendDay(date: LocalDate) {
        container.localPreferences.addConfirmedZeroDate(date.toString())
        container.localPreferences.dismissedEmptyDayPromptDate = DateUtils.todayJakarta().toString()
        _uiState.update { it.copy(pendingEmptyDayDate = null) }
    }

    fun dismissEmptyDayPrompt() {
        container.localPreferences.dismissedEmptyDayPromptDate = DateUtils.todayJakarta().toString()
        _uiState.update { it.copy(pendingEmptyDayDate = null) }
    }

    fun setReminderIntervalHours(hours: Int) {
        container.localPreferences.setReminderIntervalHours(hours)
    }

    fun loadSuggestions() {
        val plan = _uiState.value.cutPlan
        val cuts = plan?.cuts.orEmpty().ifEmpty { plan?.adjustable.orEmpty() }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingSuggestions = true) }
            val result = container.suggestionRepository.suggest(cuts)
            _uiState.update { current ->
                val merged = (result + current.suggestions).distinctBy { it.id }
                current.copy(suggestions = merged, isLoadingSuggestions = false)
            }
        }
    }

    fun addSavingsDeposit(kind: SavingsKind, amount: Long) {
        viewModelScope.launch {
            container.savingsRepository.addDeposit(kind, amount)
        }
    }

    fun updateSavingsGoal(goal: SavingsGoal) {
        viewModelScope.launch {
            container.savingsRepository.saveGoal(goal)
        }
    }

    fun generateTelegramCode() {
        viewModelScope.launch {
            container.telegramLinkRepository.generateLinkCode()
            repeat(TELEGRAM_POLL_ATTEMPTS) {
                delay(TELEGRAM_POLL_INTERVAL_MS)
                container.telegramLinkRepository.refreshStatus()
                if (container.telegramLinkRepository.status.value.isLinked) return@launch
            }
        }
    }

    fun refreshTelegramStatus() {
        viewModelScope.launch {
            container.telegramLinkRepository.refreshStatus()
        }
    }

    fun setReminderChannel(channel: ReminderChannel) {
        viewModelScope.launch {
            container.telegramLinkRepository.setReminderChannel(channel)
        }
    }

    fun toggleNotificationCapture(enabled: Boolean) {
        container.localPreferences.setCaptureEnabled(enabled)
    }

    private var demoNotificationIndex = 0

    fun simulateBankNotification(): String {
        val samples = listOf(
            Triple("com.bca", "BCA Mobile", "Pembayaran QRIS berhasil Rp 25.000 di Warteg Bahari"),
            Triple("com.gojek.app", "GoPay", "Pembayaran berhasil Rp 28.000 di Kopi Kenangan"),
            Triple("id.dana", "DANA", "Transaksi berhasil Rp 14.000 ke GoRide Kampus")
        )
        val (pkg, title, text) = samples[demoNotificationIndex % samples.size]
        demoNotificationIndex += 1
        val parsed = container.notificationParser.parse(
            packageName = pkg,
            title = title,
            text = text,
            nowEpochMs = System.currentTimeMillis() + demoNotificationIndex * 180_000L,
            today = DateUtils.todayJakarta()
        ) ?: return "Parser menolak notifikasi simulasi."
        viewModelScope.launch {
            container.categoryRepository.ensureDefaults()
            container.transactionRepository.add(
                amount = parsed.amount,
                categoryId = parsed.categoryId,
                merchant = parsed.merchant,
                source = TransactionSource.NOTIFICATION,
                occurredOn = parsed.occurredOn
            )
        }
        return "Tercatat dari $title: ${parsed.merchant} (Rp ${parsed.amount})"
    }

    private companion object {
        const val TELEGRAM_POLL_ATTEMPTS = 40
        const val TELEGRAM_POLL_INTERVAL_MS = 3_000L
        const val REMOTE_SYNC_INTERVAL_MS = 10_000L
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(container) as T
        }
    }
}
