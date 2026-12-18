package com.cukupsampaigajian.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class LocalPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("csg_prefs", Context.MODE_PRIVATE)

    private val _captureEnabled = MutableStateFlow(prefs.getBoolean(KEY_CAPTURE_ENABLED, true))
    val captureEnabled: StateFlow<Boolean> = _captureEnabled.asStateFlow()

    private val _reminderIntervalHours = MutableStateFlow(prefs.getInt(KEY_REMINDER_INTERVAL_HOURS, 4))
    val reminderIntervalHours: StateFlow<Int> = _reminderIntervalHours.asStateFlow()

    private val _confirmedZeroDates = MutableStateFlow(
        prefs.getStringSet(KEY_CONFIRMED_ZERO_DATES, emptySet())?.toSet() ?: emptySet()
    )
    val confirmedZeroDates: StateFlow<Set<String>> = _confirmedZeroDates.asStateFlow()

    var dismissedEmptyDayPromptDate: String?
        get() = prefs.getString(KEY_DISMISSED_EMPTY_DAY_PROMPT, null)
        set(value) = prefs.edit().putString(KEY_DISMISSED_EMPTY_DAY_PROMPT, value).apply()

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

    fun setReminderIntervalHours(hours: Int) {
        val clamped = hours.coerceIn(1, 24)
        prefs.edit().putInt(KEY_REMINDER_INTERVAL_HOURS, clamped).apply()
        _reminderIntervalHours.value = clamped
    }

    fun addConfirmedZeroDate(isoDate: String) {
        val updated = _confirmedZeroDates.value + isoDate
        prefs.edit().putStringSet(KEY_CONFIRMED_ZERO_DATES, updated).apply()
        _confirmedZeroDates.value = updated
    }

    companion object {
        private const val KEY_CAPTURE_ENABLED = "capture_enabled"
        private const val KEY_PAYDAY_DAY = "payday_day"
        private const val KEY_MONTHLY_INCOME = "monthly_income"
        private const val KEY_ESTIMATED_DAILY_SPEND = "estimated_daily_spend"
        private const val KEY_TARGET_END_BALANCE = "target_end_balance"
        private const val KEY_ONBOARDING_COMPLETE = "onboarding_complete"
        private const val KEY_REMINDER_INTERVAL_HOURS = "reminder_interval_hours"
        private const val KEY_CONFIRMED_ZERO_DATES = "confirmed_zero_dates"
        private const val KEY_DISMISSED_EMPTY_DAY_PROMPT = "dismissed_empty_day_prompt"
    }
}
