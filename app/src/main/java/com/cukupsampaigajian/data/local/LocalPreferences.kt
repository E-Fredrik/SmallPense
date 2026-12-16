package com.cukupsampaigajian.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class LocalPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("csg_prefs", Context.MODE_PRIVATE)

    private val _captureEnabled = MutableStateFlow(prefs.getBoolean(KEY_CAPTURE_ENABLED, true))
    val captureEnabled: StateFlow<Boolean> = _captureEnabled.asStateFlow()

    var paydayDay: Int
        get() = prefs.getInt(KEY_PAYDAY_DAY, 25)
        set(value) = prefs.edit().putInt(KEY_PAYDAY_DAY, value.coerceIn(1, 28)).apply()

    var monthlyIncome: Long
        get() = prefs.getLong(KEY_MONTHLY_INCOME, 0L)
        set(value) = prefs.edit().putLong(KEY_MONTHLY_INCOME, value.coerceAtLeast(0L)).apply()

    var estimatedDailySpend: Long
        get() = prefs.getLong(KEY_ESTIMATED_DAILY_SPEND, 50_000L)
        set(value) = prefs.edit().putLong(KEY_ESTIMATED_DAILY_SPEND, value.coerceAtLeast(0L)).apply()

    var targetEndBalance: Long
        get() = prefs.getLong(KEY_TARGET_END_BALANCE, 0L)
        set(value) = prefs.edit().putLong(KEY_TARGET_END_BALANCE, value.coerceAtLeast(0L)).apply()

    var onboardingComplete: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDING_COMPLETE, false)
        set(value) = prefs.edit().putBoolean(KEY_ONBOARDING_COMPLETE, value).apply()

    fun setCaptureEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CAPTURE_ENABLED, enabled).apply()
        _captureEnabled.value = enabled
    }

    companion object {
        private const val KEY_CAPTURE_ENABLED = "capture_enabled"
        private const val KEY_PAYDAY_DAY = "payday_day"
        private const val KEY_MONTHLY_INCOME = "monthly_income"
        private const val KEY_ESTIMATED_DAILY_SPEND = "estimated_daily_spend"
        private const val KEY_TARGET_END_BALANCE = "target_end_balance"
        private const val KEY_ONBOARDING_COMPLETE = "onboarding_complete"
    }
}
